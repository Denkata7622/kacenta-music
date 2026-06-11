package code.name.monkey.retromusic.audio.bitperfect

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import code.name.monkey.retromusic.audio.UsbAudioRouting
import code.name.monkey.retromusic.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed class BitPerfectStatus {
    object Disabled : BitPerfectStatus()
    data class Unavailable(val reason: String) : BitPerfectStatus()
    data class Active(
        val device: AudioDeviceInfo,
        val sampleRate: Int,
        val channelCount: Int,
    ) : BitPerfectStatus()
}

class BitPerfectManager(
    private val context: Context,
    private val formatResolver: NativeAudioFormatResolver,
) {
    private val audioManager = context.getSystemService<AudioManager>()!!
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val mutableStatus = MutableStateFlow<BitPerfectStatus>(BitPerfectStatus.Disabled)
    val status: StateFlow<BitPerfectStatus> = mutableStatus.asStateFlow()
    private var activeDevice: AudioDeviceInfo? = null
    private var activeDeviceDisconnectedListener: (() -> Unit)? = null

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            registerDeviceCallback()
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun registerDeviceCallback() {
        audioManager.registerAudioDeviceCallback(
            object : AudioDeviceCallback() {
                override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                    val activeId = activeDevice?.id ?: return
                    if (removedDevices.any { it.id == activeId }) {
                        disable()
                        activeDeviceDisconnectedListener?.invoke()
                    }
                }
            },
            Handler(Looper.getMainLooper()),
        )
    }

    fun setActiveDeviceDisconnectedListener(listener: (() -> Unit)?) {
        activeDeviceDisconnectedListener = listener
    }

    suspend fun activate(song: Song): BitPerfectStatus {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return unavailable("Android 14 or newer is required")
        }
        if (UsbAudioRouting.isAutomaticRoutingDisabled(context)) {
            return unavailable("USB audio routing is disabled in Developer options")
        }
        val format = formatResolver.resolve(song) ?: return unavailable("Unable to inspect the track format")
        return activateApi34(format)
    }

    fun disable() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            activeDevice?.let { device ->
                runCatching { audioManager.clearPreferredMixerAttributes(attributes, device) }
            }
        }
        activeDevice = null
        mutableStatus.value = BitPerfectStatus.Disabled
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun activateApi34(format: NativeAudioFormat): BitPerfectStatus {
        disable()
        val device = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        } ?: return unavailable("No USB audio device is connected")

        val mixer = runCatching {
            audioManager.getSupportedMixerAttributes(device).firstOrNull {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT &&
                    it.format.sampleRate == format.sampleRate &&
                    channelCount(it.format) == format.channelCount
            }
        }.getOrNull() ?: return unavailable("The USB device does not expose an exact bit-perfect format")

        return if (runCatching { audioManager.setPreferredMixerAttributes(attributes, device, mixer) }.getOrDefault(false)) {
            activeDevice = device
            BitPerfectStatus.Active(device, format.sampleRate, format.channelCount).also {
                mutableStatus.value = it
            }
        } else {
            unavailable("Android rejected the preferred mixer attributes")
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun channelCount(format: AudioFormat): Int = format.channelCount

    private fun unavailable(reason: String): BitPerfectStatus.Unavailable =
        BitPerfectStatus.Unavailable(reason).also { mutableStatus.value = it }
}
