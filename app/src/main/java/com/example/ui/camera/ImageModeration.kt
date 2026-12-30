package com.example.ui.camera

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class ModerationResult {
    data object Allowed : ModerationResult()
    data class Blocked(val category: String) : ModerationResult()
    data class Error(val reason: String) : ModerationResult()
}

object ImageModeration {
    private const val TAG = "ImageModeration"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private const val MODERATION_PROMPT = """
You are a content safety classifier for a mobile camera and chat app.
Review the attached image and decide whether it is safe for general users.

Set "allowed" to false ONLY if the image clearly contains:
- explicit adult sexual content or nudity (NSFW)
- minors in inappropriate or sexualized contexts
- graphic violence, severe gore, or serious self-harm
- illegal drugs, dangerous weapons, or clearly illegal activity
- hate symbols or abusive extremist content

Set "allowed" to true for normal everyday photos: faces, selfies, clothed people, landscapes, pets, food, objects, screenshots, documents, and harmless art.

Respond ONLY with a single JSON object and no extra text:
{"allowed": true, "category": "safe"}
or
{"allowed": false, "category": "sexual|nudity|violence|self_harm|illegal|hate|minors"}
"""

    suspend fun checkUri(context: Context, uri: Uri): ModerationResult = withContext(Dispatchers.IO) {
        val b64 = SecureImageLoader.compressUriToBase64(
            context = context,
            uri = uri,
            maxSidePx = 512,
            maxBase64Chars = 180_000
        ) ?: return@withContext ModerationResult.Error("decode_failed")
        checkBase64(b64)
    }

    suspend fun checkBase64(imageBase64: String): ModerationResult = withContext(Dispatchers.IO) {
        if (imageBase64.isBlank()) return@withContext ModerationResult.Allowed
        val apiKey = com.example.ui.camera.GeminiKey.get()
        if (apiKey.isBlank() || apiKey == "MY_GEMINI_API_KEY") {
            Log.w(TAG, "Nessuna chiave Gemini: controllo AI saltato")
            return@withContext ModerationResult.Allowed
        }

        val cleanB64 = imageBase64.replace("\n", "").replace("\r", "")

        return@withContext try {
            val raw = GeminiClient.generate(httpClient, apiKey, GeminiModels.visionFast) { model ->
                JSONObject().apply {
                    put("contents", JSONArray().put(
                        JSONObject().put("parts", JSONArray().apply {
                            put(JSONObject().put("text", MODERATION_PROMPT))
                            put(JSONObject().put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", cleanB64)
                            }))
                        })
                    ))
                    put("generationConfig", JSONObject().apply {
                        put("responseMimeType", "application/json")
                        GeminiModels.thinkingConfig(model)?.let { put("thinkingConfig", it) }
                    })
                }
            }
            parseGeminiModerationResponse(raw)
        } catch (t: Throwable) {
            Log.w(TAG, "Moderation request failed: ${t.javaClass.simpleName}: ${t.message}")
            ModerationResult.Error("moderation_unavailable")
        }
    }

    private fun parseGeminiModerationResponse(rawJson: String): ModerationResult {
        return try {
            val root = JSONObject(rawJson)

            // Se Gemini stesso blocca il prompt/immagine per safety/prohibited_content -> BLOCCATA
            val promptBlock = root.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            if (promptBlock.isNotBlank() && !promptBlock.equals("BLOCK_REASON_UNSPECIFIED", true)) {
                Log.w(TAG, "Prompt blocked by Gemini: $promptBlock")
                return ModerationResult.Blocked("safety_filter")
            }

            val candidates = root.optJSONArray("candidates")
            if (candidates == null || candidates.length() == 0) {
                Log.w(TAG, "No candidates returned by Gemini moderation")
                return ModerationResult.Error("moderation_unavailable")
            }
            val first = candidates.getJSONObject(0)
            val finishReason = first.optString("finishReason").orEmpty().uppercase()
            if (finishReason in setOf("SAFETY", "PROHIBITED_CONTENT", "BLOCKLIST")) {
                Log.w(TAG, "Candidate blocked by Gemini finishReason: $finishReason")
                return ModerationResult.Blocked("safety_filter")
            }

            val parts = first.optJSONObject("content")?.optJSONArray("parts")
            val text = extractResponseText(parts)
            if (text.isBlank()) {
                Log.w(TAG, "Empty text part in Gemini moderation response (finishReason=$finishReason)")
                return ModerationResult.Error("moderation_unavailable")
            }

            val jsonObjectStr = extractJsonObject(text)
            if (jsonObjectStr == null) {
                Log.w(TAG, "Could not locate JSON object in moderation response: ${text.take(200)}")
                return ModerationResult.Error("moderation_unavailable")
            }

            val verdict = JSONObject(jsonObjectStr)
            if (!verdict.has("allowed")) {
                Log.w(TAG, "Moderation JSON missing 'allowed' field: $jsonObjectStr")
                return ModerationResult.Error("moderation_unavailable")
            }
            val allowed = verdict.optBoolean("allowed", false)
            val category = verdict.optString("category", "restricted").ifBlank { "restricted" }
            if (allowed) ModerationResult.Allowed else ModerationResult.Blocked(category)
        } catch (t: Throwable) {
            // Fail-closed: se la risposta non è leggibile non approvare la foto
            Log.w(TAG, "Failed to parse moderation response: ${t.javaClass.simpleName}: ${t.message}")
            ModerationResult.Error("moderation_unavailable")
        }
    }

    /** Salta eventuali blocchi "thought": true emessi dai modelli con thinkingConfig attivo. */
    private fun extractResponseText(parts: JSONArray?): String {
        if (parts == null) return ""
        var fallback = ""
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val value = part.optString("text").orEmpty().trim()
            if (value.isEmpty()) continue
            if (!part.optBoolean("thought", false)) {
                return value
            }
            fallback = value
        }
        return fallback
    }

    private fun extractJsonObject(raw: String): String? {
        val cleaned = raw
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start == -1 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }
}
