package com.example.ui.camera

/*
 * Utility chiave Gemini locale per i soli strumenti AI della fotocamera.
 * La moderazione immagini in chat/profilo NON usa mai chiavi lato client:
 * avviene esclusivamente tramite endpoint server-side autenticato.
 */

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

object GeminiKey {
    @Volatile private var prefs: SharedPreferences? = null

    @Suppress("DEPRECATION")
    fun init(context: Context) {
        prefs = runCatching {
            EncryptedSharedPreferences.create(
                "cameraxp_ai_key", MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC), context.applicationContext,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrNull()          // niente ripiego in chiaro
    }

    @Volatile private var cached: String? = null   // evita di decifrare a ogni ridisegno della schermata

    fun get(): String {
        val user = cached ?: runCatching { prefs?.getString("key", "") }.getOrNull().orEmpty().also { cached = it }
        if (user.isNotBlank()) return user
        return if (com.example.BuildConfig.DEBUG) com.example.BuildConfig.GEMINI_API_KEY else ""
    }

    fun save(value: String): Boolean {
        val p = prefs ?: return false
        val clean = value.trim().take(200)
        p.edit().putString("key", clean).apply()
        cached = clean
        return true
    }
}

