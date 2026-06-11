package code.name.monkey.retromusic.service.playback

import android.content.Context
import com.google.android.exoplayer2.DefaultRenderersFactory
import com.google.android.exoplayer2.audio.AudioProcessor
import com.google.android.exoplayer2.audio.AudioSink
import com.google.android.exoplayer2.audio.DefaultAudioSink
import com.google.android.exoplayer2.audio.DefaultAudioTrackBufferSizeProvider

class ProcessingRenderersFactory(
    context: Context,
    private val audioProcessors: Array<AudioProcessor>,
    private val disableAudioProcessing: Boolean,
    private val useSoftwareDecoderFallback: Boolean,
) : DefaultRenderersFactory(context) {
    init {
        if (useSoftwareDecoderFallback) {
            setExtensionRendererMode(EXTENSION_RENDERER_MODE_OFF)
            setEnableDecoderFallback(true)
            setMediaCodecSelector(SoftwareFlacMediaCodecSelector)
        }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
        enableOffload: Boolean,
    ): AudioSink {
        val builder = DefaultAudioSink.Builder(context)
        if (useSoftwareDecoderFallback) {
            builder.setAudioTrackBufferSizeProvider(
                DefaultAudioTrackBufferSizeProvider.Builder()
                    .setMinPcmBufferDurationUs(100_000)
                    .setMaxPcmBufferDurationUs(250_000)
                    .setPcmBufferMultiplicationFactor(2)
                    .build()
            )
        }
        if (disableAudioProcessing) {
            builder
                .setAudioProcessorChain(NoProcessingAudioProcessorChain)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(false)
        } else {
            builder
                .setAudioProcessors(audioProcessors)
                .setEnableFloatOutput(enableFloatOutput && audioProcessors.isEmpty())
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        }
        return builder.build()
    }
}
