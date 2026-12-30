package com.example.ui.camera

// =============================================================================
//  ANTI-ABUSO (RATE LIMITER IN-MEMORY) E PULIZIA SESSIONE / CACHE AL LOGOUT
// =============================================================================

import android.content.Context
import android.os.SystemClock
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object ChatSession {
    private const val TEXT_MIN_INTERVAL_MS = 800L
    private const val TEXT_WINDOW_MS = 10_000L
    private const val TEXT_MAX_IN_WINDOW = 8

    private const val PHOTO_MIN_INTERVAL_MS = 2_500L
    private const val PHOTO_WINDOW_MS = 30_000L
    private const val PHOTO_MAX_IN_WINDOW = 5

    private const val REQUEST_MIN_INTERVAL_MS = 1_500L

    private val lock = Any()
    private val textTimestamps = ArrayDeque<Long>()
    private val photoTimestamps = ArrayDeque<Long>()
    private var lastRequestAtMs = 0L

    fun checkTextSendAllowed(): Long = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        prune(textTimestamps, now - TEXT_WINDOW_MS)
        val last = textTimestamps.lastOrNull() ?: 0L
        if (last > 0L && now - last < TEXT_MIN_INTERVAL_MS) {
            return@synchronized TEXT_MIN_INTERVAL_MS - (now - last)
        }
        if (textTimestamps.size >= TEXT_MAX_IN_WINDOW) {
            val oldest = textTimestamps.first()
            return@synchronized (oldest + TEXT_WINDOW_MS - now).coerceAtLeast(1L)
        }
        0L
    }

    fun recordTextSend() = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        prune(textTimestamps, now - TEXT_WINDOW_MS)
        textTimestamps.addLast(now)
    }

    fun checkPhotoSendAllowed(): Long = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        prune(photoTimestamps, now - PHOTO_WINDOW_MS)
        val last = photoTimestamps.lastOrNull() ?: 0L
        if (last > 0L && now - last < PHOTO_MIN_INTERVAL_MS) {
            return@synchronized PHOTO_MIN_INTERVAL_MS - (now - last)
        }
        if (photoTimestamps.size >= PHOTO_MAX_IN_WINDOW) {
            val oldest = photoTimestamps.first()
            return@synchronized (oldest + PHOTO_WINDOW_MS - now).coerceAtLeast(1L)
        }
        0L
    }

    fun recordPhotoSend() = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        prune(photoTimestamps, now - PHOTO_WINDOW_MS)
        photoTimestamps.addLast(now)
    }

    fun checkFriendRequestAllowed(): Long = synchronized(lock) {
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastRequestAtMs
        if (lastRequestAtMs > 0L && delta < REQUEST_MIN_INTERVAL_MS) REQUEST_MIN_INTERVAL_MS - delta else 0L
    }

    fun recordFriendRequest() = synchronized(lock) {
        lastRequestAtMs = SystemClock.elapsedRealtime()
    }

    fun resetRateLimits() = synchronized(lock) {
        textTimestamps.clear()
        photoTimestamps.clear()
        lastRequestAtMs = 0L
    }

    suspend fun clearSessionCaches(context: Context) {
        resetRateLimits()
        SecureImageLoader.clearAll(context)
        withContext(Dispatchers.IO) {
            runCatching {
                val firestore = FirebaseFirestore.getInstance()
                firestore.terminate().await()
                firestore.clearPersistence().await()
            }
        }
    }

    private fun prune(queue: ArrayDeque<Long>, cutoffMs: Long) {
        while (queue.isNotEmpty() && queue.first() < cutoffMs) {
            queue.removeFirst()
        }
    }
}
