package code.name.monkey.retromusic.service.playback

import android.content.Context
import android.os.Build
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.audio.AudioAttributes
import com.google.android.exoplayer2.audio.AudioProcessor
import code.name.monkey.retromusic.replaygain.ReplayGainAudioProcessor
import code.name.monkey.retromusic.util.PreferenceUtil

class ExoPlayerFactory(private val context: Context) {
    val shouldUseSoftwareDecoderFallback: Boolean
        get() = PreferenceUtil.isForceSoftwareDecoderEnabled ||
            DecoderFallbackPolicy.isEmulator(Build.FINGERPRINT)

    fun create(
        replayGainAudioProcessor: ReplayGainAudioProcessor,
        configuration: PlaybackTrackConfiguration = PlaybackTrackConfiguration.Default,
        forceSoftwareDecoderFallback: Boolean = shouldUseSoftwareDecoderFallback,
    ): ExoPlayer {
        val processors: Array<AudioProcessor> =
            if (configuration.bitPerfect) emptyArray() else arrayOf(replayGainAudioProcessor)
        val renderersFactory = ProcessingRenderersFactory(
            context,
            processors,
            disableAudioProcessing = configuration.bitPerfect,
            useSoftwareDecoderFallback = forceSoftwareDecoderFallback,
        )
        return ExoPlayer.Builder(context, renderersFactory)
            .build()
            .apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                        .build(),
                    false,
                )
                setWakeMode(C.WAKE_MODE_LOCAL)
            }
    }
}
