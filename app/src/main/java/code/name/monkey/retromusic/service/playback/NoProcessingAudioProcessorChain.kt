package code.name.monkey.retromusic.service.playback

import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.audio.AudioProcessor
import com.google.android.exoplayer2.audio.AudioProcessorChain

object NoProcessingAudioProcessorChain : AudioProcessorChain {
    override fun getAudioProcessors(): Array<AudioProcessor> = emptyArray()
    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters = PlaybackParameters.DEFAULT
    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean = false
    override fun getMediaDuration(playoutDuration: Long): Long = playoutDuration
    override fun getSkippedOutputFrameCount(): Long = 0
}
