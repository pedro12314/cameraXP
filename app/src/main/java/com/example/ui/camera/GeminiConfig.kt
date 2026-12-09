package com.example.ui.camera

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Un solo posto per i modelli Gemini usati dall'app.
 *
 * Perche' esiste: gemini-2.5-flash e gemini-2.5-flash-image sono stati ritirati o limitati da
 * Google (404 "no longer available"), e i modelli 3.x rifiutano i parametri vecchi:
 *   - temperature / top_p / top_k  -> deprecati (ignorati, in futuro HTTP 400)
 *   - thinkingBudget               -> sostituito da thinkingLevel
 * Quando Google cambia di nuovo i modelli basta aggiornare questo file.
 */
object GeminiModels {
    /** Veloce ed economico: scansione live, riquadri JSON. */
    const val FAST = "gemini-3.5-flash-lite"

    /** Piu' preciso: consigli di posa, analisi singole. */
    const val SMART = "gemini-3.8-flash"

    /** Ripiego se SMART non risponde. */
    const val SMART_PREV = "gemini-3.6-flash"

    /** Modifica immagini ("Migliora con Gemini", interpolazione fotogrammi). */
    const val IMAGE = "gemini-nano-banana-2.1"
    const val IMAGE_PREV = "gemini-3.1-flash-image"

    val visionFast: List<String> = listOf(FAST, SMART, SMART_PREV)
    val visionSmart: List<String> = listOf(SMART, SMART_PREV, FAST)
    val imageEdit: List<String> = listOf(IMAGE, IMAGE_PREV)

    /**
     * Ragionamento: i modelli "lite" partono gia' al minimo. Gli altri vanno a "low"
     * (il livello "minimal" NON e' supportato da 3.8 Flash e darebbe errore).
     */
    fun thinkingConfig(model: String): JSONObject? =
        if (model.contains("lite")) null else JSONObject().put("thinkingLevel", "low")
}

/**
 * Chiamata generateContent con ripiego automatico sul modello successivo quando
 * quello corrente risponde 404 (ritirato), 400 (parametro non supportato) o 403.
 * 429 (troppe richieste) e 401 (chiave non valida) vengono rilanciati subito.
 * I messaggi delle eccezioni ("HTTP 429", ...) sono gli stessi che il resto del codice gia' legge.
 */
object GeminiClient {
    private const val TAG = "GeminiClient"

    @Volatile
    private var dead: Set<String> = emptySet()

    suspend fun generate(
        http: OkHttpClient,
        apiKey: String,
        models: List<String>,
        build: (model: String) -> JSONObject
    ): String = withContext(Dispatchers.IO) {
        var last: Exception = IllegalStateException("NO_MODEL")
        val ordered = models.filter { it !in dead } + models.filter { it in dead }
        for (model in ordered) {
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(build(model).toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            try {
                http.newCall(request).execute().use { resp ->
                    val txt = resp.body?.string() ?: ""
                    if (resp.isSuccessful) return@withContext txt
                    Log.w(TAG, "$model -> HTTP ${resp.code}: ${txt.take(300)}")
                    when (resp.code) {
                        429 -> throw IllegalStateException("HTTP 429")
                        401 -> throw IllegalStateException("HTTP 401")
                        404 -> {
                            dead = dead + model
                            last = IllegalStateException("HTTP 404")
                        }
                        else -> last = IllegalStateException("HTTP ${resp.code}")
                    }
                }
            } catch (e: java.io.IOException) {
                throw e // rete assente o timeout: inutile provare gli altri modelli
            } catch (e: IllegalStateException) {
                if (e.message == "HTTP 429" || e.message == "HTTP 401") throw e
                last = e
            }
        }
        throw last
    }
}
