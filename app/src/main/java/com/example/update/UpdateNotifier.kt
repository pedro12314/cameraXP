package com.example.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity

/**
 * Mostra UNA notifica per ogni nuova versione (non la ripete ai controlli successivi).
 * Toccandola si apre l'app, dove il dialog chiede se installare.
 */
object UpdateNotifier {
    private const val CHANNEL_ID = "app_updates"
    private const val NOTIFICATION_ID = 4242
    private const val PREFS = "cameraxp_update_notify"
    private const val KEY_LAST_TAG = "last_notified_tag"

    fun notifyIfNew(context: Context, release: GitHubReleaseInfo) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LAST_TAG, null) == release.versionTag) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Aggiornamenti app", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Avvisa quando è disponibile una nuova versione di SuperCam"
                }
            )
        }

        val openApp = PendingIntent.getActivity(
            context,
            0,
            (context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?: Intent(context, MainActivity::class.java)).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(com.example.R.mipmap.ic_launcher)
            .setContentTitle("Aggiornamento disponibile")
            .setContentText("È uscita la versione ${release.versionTag}. Tocca per installarla.")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            prefs.edit().putString(KEY_LAST_TAG, release.versionTag).apply()
        } catch (_: SecurityException) {
            // permesso negato: nessun avviso, il dialog compare comunque all'apertura
        }
    }
}
