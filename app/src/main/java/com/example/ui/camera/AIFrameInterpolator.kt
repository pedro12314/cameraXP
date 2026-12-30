package com.example.ui.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class AIFrameInterpolator(private val apiKey: String = com.example.ui.camera.GeminiKey.get()) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Genera un frame intermedio tra due frame reali usando Gemini
     */
    suspend fun generateIntermediateFrame(
        frameABase64: String,
        frameBBase64: String,
        position: Float
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            throw IllegalStateException("API key missing or invalid")
        }

        val responseBody = GeminiClient.generate(client, apiKey, GeminiModels.imageEdit) { model ->
            JSONObject().apply {
                val contentsArray = JSONArray().apply {
                    val contentObj = JSONObject().apply {
                        val partsArray = JSONArray().apply {
                            put(JSONObject().apply {
                                put(
                                    "text",
                                    "Queste sono due immagini consecutive di un video. Genera il fotogramma intermedio esatto che si troverebbe tra queste due, a metà del movimento (posizione temporale $position). Mantieni identici stile, luce e soggetti, interpolando solo il movimento."
                                )
                            })
                            put(JSONObject().apply {
                                put("inline_data", JSONObject().apply {
                                    put("mime_type", "image/jpeg")
                                    put("data", frameABase64)
                                })
                            })
                            put(JSONObject().apply {
                                put("inline_data", JSONObject().apply {
                                    put("mime_type", "image/jpeg")
                                    put("data", frameBBase64)
                                })
                            })
                        }
                        put("parts", partsArray)
                    }
                    put(contentObj)
                }
                put("contents", contentsArray)
                put("generationConfig", JSONObject().apply {
                    put("responseModalities", JSONArray().apply {
                        put("IMAGE")
                    })
                    GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                })
            }
        }

        val responseJson = JSONObject(responseBody)
        val candidates = responseJson.optJSONArray("candidates")
        val content = candidates?.optJSONObject(0)?.optJSONObject("content")
        val parts = content?.optJSONArray("parts") ?: JSONArray()

        var generatedBase64: String? = null
        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            val inlineData = part.optJSONObject("inline_data") ?: part.optJSONObject("inlineData")
            if (inlineData != null) {
                generatedBase64 = inlineData.optString("data")
                if (!generatedBase64.isNullOrEmpty()) break
            }
        }

        if (generatedBase64.isNullOrEmpty()) {
            throw IOException("Nessun frame generato dall'API Gemini")
        }

        generatedBase64
    }

    /**
     * Processa l'intera sequenza, generando i frame mancanti per raggiungere il target fps
     */
    suspend fun interpolateSequence(
        framesBase64: List<String>,
        multiplier: Int,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): List<String> = withContext(Dispatchers.IO) {
        if (framesBase64.size < 2 || multiplier <= 1) return@withContext framesBase64

        val result = mutableListOf<String>()
        val totalPairs = framesBase64.size - 1

        for (i in 0 until totalPairs) {
            result.add(framesBase64[i])

            for (step in 1 until multiplier) {
                val position = step.toFloat() / multiplier.toFloat()
                try {
                    val newFrame = generateIntermediateFrame(
                        framesBase64[i],
                        framesBase64[i + 1],
                        position
                    )
                    result.add(newFrame)
                } catch (e: Exception) {
                    Log.e("AIFrameInterpolator", "Failed to interpolate frame between $i and ${i + 1}", e)
                    result.add(framesBase64[i])
                }

                onProgress?.invoke(i * multiplier + step, totalPairs * multiplier)
            }
        }

        result.add(framesBase64.last())
        result
    }

    /**
     * Helper to process Bitmap sequence
     */
    suspend fun interpolateBitmaps(
        bitmaps: List<Bitmap>,
        multiplier: Int,
        onProgress: ((done: Int, total: Int) -> Unit)? = null
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val base64s = bitmaps.map { bitmapToBase64(it) }
        val interpolatedBase64s = interpolateSequence(base64s, multiplier, onProgress)
        interpolatedBase64s.map { base64ToBitmap(it) }
    }

    companion object {
        fun bitmapToBase64(bitmap: Bitmap, quality: Int = 85): String {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }

        fun base64ToBitmap(base64Str: String): Bitmap {
            val bytes = Base64.decode(base64Str, Base64.DEFAULT)
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }
    }
}
