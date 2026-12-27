package com.example.notifications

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
import com.example.R

object CinePulseNotificationManager {
    private const val CHANNEL_PREMIERES = "cinepulse_premieres"
    private const val CHANNEL_DOWNLOADS = "cinepulse_downloads"
    private const val CHANNEL_EPISODES = "cinepulse_episodes"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_PREMIERES,
                    "Live AI Premieres",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts when scheduled AI movie broadcasts and watch parties go live."
                },
                NotificationChannel(
                    CHANNEL_DOWNLOADS,
                    "Offline Downloads",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifies when downloaded audio stories and movies are ready offline."
                },
                NotificationChannel(
                    CHANNEL_EPISODES,
                    "New Audio Episodes",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Alerts when new KukuFM-style audio chapters and podcasts drop."
                }
            )
            manager.createNotificationChannels(channels)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showPremiereAlert(context: Context, title: String, message: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_PREMIERES,
            notificationId = title.hashCode(),
            title = title,
            body = message
        )
    }

    fun showDownloadComplete(context: Context, title: String, isVideo: Boolean) {
        val kind = if (isVideo) "Movie" else "Audio Episode"
        postNotification(
            context = context,
            channelId = CHANNEL_DOWNLOADS,
            notificationId = ("dl_$title").hashCode(),
            title = "$kind Ready Offline",
            body = "\"$title\" is cached on your device for offline playback."
        )
    }

    fun showEpisodeDropAlert(context: Context, seriesTitle: String, episodeTitle: String) {
        postNotification(
            context = context,
            channelId = CHANNEL_EPISODES,
            notificationId = ("ep_$episodeTitle").hashCode(),
            title = "New Chapter: $seriesTitle",
            body = episodeTitle
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked mid-flight
        }
    }
}
