package code.name.monkey.retromusic.audio

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.preference.PreferenceManager
import code.name.monkey.retromusic.R

object SamsungAudioGuide {
    private const val CHANNEL_ID = "samsung_audio_quality_guide"
    private const val NOTIFICATION_ID = 2_034
    private const val PREF_SHOWN = "samsung_audio_quality_guide_shown"

    fun isSamsungManufacturer(manufacturer: String): Boolean =
        manufacturer.equals("samsung", ignoreCase = true)

    @SuppressLint("MissingPermission")
    fun showOnce(context: Context) {
        if (!isSamsungManufacturer(Build.MANUFACTURER)) return

        val preferences = PreferenceManager.getDefaultSharedPreferences(context)
        if (preferences.getBoolean(PREF_SHOWN, false)) return

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return
        createChannel(context)

        val routingDisabled = UsbAudioRouting.isAutomaticRoutingDisabled(context)
        val message = buildString {
            append(context.getString(R.string.samsung_audio_quality_guide_message))
            if (routingDisabled) {
                append("\n\n")
                append(context.getString(R.string.usb_audio_routing_disabled_message))
            }
        }
        val soundSettings = PendingIntent.getActivity(
            context,
            0,
            Intent(Settings.ACTION_SOUND_SETTINGS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.samsung_audio_quality_guide_title))
            .setContentText(context.getString(R.string.samsung_audio_quality_guide_message))
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(soundSettings)
            .setAutoCancel(true)
            .addAction(
                R.drawable.ic_settings,
                context.getString(R.string.open_sound_settings),
                soundSettings,
            )
            .apply {
                if (routingDisabled) {
                    addAction(
                        R.drawable.ic_settings,
                        context.getString(R.string.open_developer_options),
                        PendingIntent.getActivity(
                            context,
                            1,
                            UsbAudioRouting.developerOptionsIntent(),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        ),
                    )
                }
            }
            .build()

        if (runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }.isSuccess) {
            preferences.edit().putBoolean(PREF_SHOWN, true).apply()
        }
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.samsung_audio_quality_guide_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
        )
    }
}
