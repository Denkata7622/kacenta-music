package code.name.monkey.retromusic.audio

import android.content.Context
import android.content.Intent
import android.provider.Settings

object UsbAudioRouting {
    private const val USB_AUDIO_AUTOMATIC_ROUTING_DISABLED =
        "usb_audio_automatic_routing_disabled"

    fun isAutomaticRoutingDisabled(context: Context): Boolean =
        runCatching {
            Settings.Secure.getInt(
                context.contentResolver,
                USB_AUDIO_AUTOMATIC_ROUTING_DISABLED,
                0,
            ) != 0
        }.getOrDefault(false)

    fun developerOptionsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
