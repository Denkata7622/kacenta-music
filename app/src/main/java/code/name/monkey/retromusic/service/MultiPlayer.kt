package code.name.monkey.retromusic.service

import android.content.Context
import android.media.AudioDeviceInfo
import android.os.Build
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.extensions.showToast
import code.name.monkey.retromusic.extensions.uri
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.replaygain.ReplayGainAudioProcessor
import code.name.monkey.retromusic.service.playback.DecoderFallbackPolicy
import code.name.monkey.retromusic.service.playback.ExoPlayerFactory
import code.name.monkey.retromusic.service.playback.Playback.PlaybackCallbacks
import code.name.monkey.retromusic.service.playback.PlaybackAudioFormat
import code.name.monkey.retromusic.service.playback.PlaybackTrackConfiguration
import code.name.monkey.retromusic.service.playback.inspectAudioMime
import code.name.monkey.retromusic.service.playback.selectedAudioFormat
import code.name.monkey.retromusic.util.PreferenceUtil.isGapLessPlayback
import code.name.monkey.retromusic.util.PreferenceUtil.playbackPitch
import code.name.monkey.retromusic.util.PreferenceUtil.playbackSpeed
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.SeekParameters
import com.google.android.exoplayer2.Tracks
import timber.log.Timber

class MultiPlayer(
    context: Context,
    initialConfiguration: PlaybackTrackConfiguration = PlaybackTrackConfiguration.Default,
) : LocalPlayback(context), Player.Listener {
    private val playerFactory = ExoPlayerFactory(context)
    private val replayGainAudioProcessor = ReplayGainAudioProcessor()
    private var currentConfiguration = initialConfiguration
    private var nextConfiguration: PlaybackTrackConfiguration? = null
    private var useSoftwareDecoderFallback = playerFactory.shouldUseSoftwareDecoderFallback
    private var decoderRecoveryAttempted = false
    private var preferredAudioDevice: AudioDeviceInfo? = null
    private var currentTrackSeekable = true
    private var player: ExoPlayer = createPlayer()
    private var prepareCompletion: ((Boolean) -> Unit)? = null

    override var callbacks: PlaybackCallbacks? = null
    override var isInitialized: Boolean = false
        private set
    override var currentAudioFormat: PlaybackAudioFormat? = null
        private set
    override val isCurrentTrackSeekable: Boolean
        get() = currentTrackSeekable

    private fun createPlayer(): ExoPlayer = playerFactory.create(
        replayGainAudioProcessor,
        currentConfiguration,
        forceSoftwareDecoderFallback = useSoftwareDecoderFallback,
    ).apply {
        addListener(this@MultiPlayer)
        playbackParameters = if (currentConfiguration.bitPerfect) {
            PlaybackParameters.DEFAULT
        } else {
            PlaybackParameters(playbackSpeed, playbackPitch)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            setPreferredAudioDevice(preferredAudioDevice)
        }
        setSeekParameters(currentSeekParameters())
    }

    override fun setDataSource(song: Song, force: Boolean, completion: (success: Boolean) -> Unit) {
        isInitialized = false
        decoderRecoveryAttempted = false
        prepareCompletion = completion
        updateAudioFormat(null)
        val mimeInspection = inspectAudioMime(song)
        currentTrackSeekable = mimeInspection.isSeekable
        player.setSeekParameters(currentSeekParameters())
        if (!currentTrackSeekable) {
            context.showToast(R.string.mislabeled_audio_file_seeking_disabled)
        }
        player.setMediaItem(MediaItem.fromUri(song.uri))
        player.prepare()
    }

    override fun setNextDataSource(path: String?) {
        while (player.mediaItemCount > 1) {
            player.removeMediaItem(1)
        }
        if (path != null && isGapLessPlayback) {
            player.addMediaItem(MediaItem.fromUri(path))
        }
    }

    override fun configureCurrentTrack(configuration: PlaybackTrackConfiguration) {
        currentConfiguration = configuration
        allowDucking = !configuration.bitPerfect
        replayGainAudioProcessor.setGain(
            enabled = configuration.replayGainEnabled,
            bitPerfect = configuration.bitPerfect,
            gainDb = configuration.replayGainDb,
            truePeakDb = configuration.truePeakDb,
        )
    }

    override fun configureNextTrack(configuration: PlaybackTrackConfiguration?) {
        nextConfiguration = configuration
    }

    override fun setPreferredAudioDevice(device: AudioDeviceInfo?) {
        preferredAudioDevice = device
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            player.setPreferredAudioDevice(device)
        }
    }

    override fun start(): Boolean {
        super.start()
        player.play()
        return true
    }

    override fun stop() {
        super.stop()
        player.stop()
        player.clearMediaItems()
        isInitialized = false
        currentTrackSeekable = true
        updateAudioFormat(null)
    }

    override fun release() {
        super.stop()
        player.release()
        isInitialized = false
    }

    override fun pause(): Boolean {
        super.pause()
        player.pause()
        return true
    }

    override val isPlaying: Boolean
        get() = isInitialized && player.isPlaying

    override fun duration(): Int = player.duration.toPlaybackInt()

    override fun position(): Int = player.currentPosition.toPlaybackInt()

    override fun seek(whereto: Int, force: Boolean): Int {
        if (!currentTrackSeekable) {
            Timber.w("Ignoring seek on non-seekable mislabeled FLAC track")
            return position().coerceAtLeast(0)
        }
        player.seekTo(whereto.toLong())
        return whereto
    }

    override fun setVolume(vol: Float): Boolean {
        player.volume = vol
        return true
    }

    override fun setAudioSessionId(sessionId: Int): Boolean {
        player.audioSessionId = sessionId
        return true
    }

    override val audioSessionId: Int
        get() = player.audioSessionId

    override fun setCrossFadeDuration(duration: Int) = Unit

    override fun setPlaybackSpeedPitch(speed: Float, pitch: Float) {
        player.playbackParameters = PlaybackParameters(speed, pitch)
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        when (playbackState) {
            Player.STATE_READY -> {
                isInitialized = true
                updateAudioFormatFromPlayer()
                prepareCompletion?.invoke(true)
                prepareCompletion = null
            }
            Player.STATE_ENDED -> callbacks?.onTrackEnded()
        }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            currentConfiguration = nextConfiguration ?: PlaybackTrackConfiguration.Default
            nextConfiguration = null
            replayGainAudioProcessor.setGain(
                enabled = currentConfiguration.replayGainEnabled,
                bitPerfect = currentConfiguration.bitPerfect,
                gainDb = currentConfiguration.replayGainDb,
                truePeakDb = currentConfiguration.truePeakDb,
            )
            callbacks?.onTrackWentToNext()
        }
        updateAudioFormatFromPlayer()
    }

    override fun onTracksChanged(tracks: Tracks) {
        updateAudioFormatFromPlayer()
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            updateAudioFormatFromPlayer()
        }
    }

    override fun onPlayerError(error: PlaybackException) {
        Timber.e(error, "ExoPlayer failure: %s", error.errorCodeName)
        if (DecoderFallbackPolicy.isDecoderError(error) && recoverWithSoftwareDecoderFallback()) {
            return
        }
        isInitialized = false
        prepareCompletion?.invoke(false)
        prepareCompletion = null
        context.showToast(R.string.unplayable_file)
    }

    private fun recoverWithSoftwareDecoderFallback(): Boolean {
        if (decoderRecoveryAttempted || player.mediaItemCount == 0) return false
        decoderRecoveryAttempted = true
        useSoftwareDecoderFallback = true

        val mediaItems = List(player.mediaItemCount, player::getMediaItemAt)
        val mediaItemIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val position = player.currentPosition.coerceAtLeast(0L)
        val playWhenReady = player.playWhenReady
        val volume = player.volume
        val parameters = player.playbackParameters

        player.release()
        isInitialized = false
        player = createPlayer().apply {
            addMediaItems(mediaItems)
            this.volume = volume
            playbackParameters = parameters
            setSeekParameters(currentSeekParameters())
            prepare()
            seekTo(mediaItemIndex, position)
            this.playWhenReady = playWhenReady
        }
        Timber.w("Recreated ExoPlayer with software FLAC decoder fallback")
        return true
    }

    private fun currentSeekParameters(): SeekParameters {
        return if (currentTrackSeekable) SeekParameters.DEFAULT else SeekParameters.CLOSEST_SYNC
    }

    private fun updateAudioFormatFromPlayer() {
        updateAudioFormat(player.selectedAudioFormat())
    }

    private fun updateAudioFormat(audioFormat: PlaybackAudioFormat?) {
        if (currentAudioFormat == audioFormat) return
        currentAudioFormat = audioFormat
        callbacks?.onAudioFormatChanged()
    }

    private fun Long.toPlaybackInt(): Int =
        if (!isInitialized || this < 0) -1 else coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
