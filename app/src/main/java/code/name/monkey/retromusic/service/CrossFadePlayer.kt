package code.name.monkey.retromusic.service

import android.animation.Animator
import android.content.Context
import android.media.AudioDeviceInfo
import android.os.Build
import code.name.monkey.retromusic.R
import code.name.monkey.retromusic.extensions.showToast
import code.name.monkey.retromusic.extensions.uri
import code.name.monkey.retromusic.model.Song
import code.name.monkey.retromusic.replaygain.ReplayGainAudioProcessor
import code.name.monkey.retromusic.service.AudioFader.Companion.createFadeAnimator
import code.name.monkey.retromusic.service.playback.DecoderFallbackPolicy
import code.name.monkey.retromusic.service.playback.ExoPlayerFactory
import code.name.monkey.retromusic.service.playback.Playback.PlaybackCallbacks
import code.name.monkey.retromusic.service.playback.PlaybackAudioFormat
import code.name.monkey.retromusic.service.playback.PlaybackTrackConfiguration
import code.name.monkey.retromusic.service.playback.inspectAudioMime
import code.name.monkey.retromusic.service.playback.selectedAudioFormat
import code.name.monkey.retromusic.util.PreferenceUtil
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.PlaybackParameters
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.SeekParameters
import com.google.android.exoplayer2.Tracks
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber

class CrossFadePlayer(context: Context) : LocalPlayback(context) {
    private val playerFactory = ExoPlayerFactory(context)
    private var currentProcessor = ReplayGainAudioProcessor()
    private var nextProcessor = ReplayGainAudioProcessor()
    private var useSoftwareDecoderFallback = playerFactory.shouldUseSoftwareDecoderFallback
    private var decoderRecoveryAttempted = false
    private var preferredAudioDevice: AudioDeviceInfo? = null
    private var currentTrackSeekable = true
    private var currentPlayer = createPlayer(currentProcessor)
    private var nextPlayer = createPlayer(nextProcessor)
    private val scope = CoroutineScope(Job() + Dispatchers.Main)
    private var durationJob: Job? = null
    private var nextDataSource: String? = null
    private var nextPrepared = false
    private var prepareCompletion: ((Boolean) -> Unit)? = null
    private var crossFadeAnimator: Animator? = null
    private var currentConfiguration = PlaybackTrackConfiguration.Default
    private var nextConfiguration: PlaybackTrackConfiguration? = null
    private var crossFadeDuration = PreferenceUtil.crossFadeDuration

    override var callbacks: PlaybackCallbacks? = null
    override var isInitialized = false
        private set
    override var currentAudioFormat: PlaybackAudioFormat? = null
        private set
    override val isCurrentTrackSeekable: Boolean
        get() = currentTrackSeekable
    var isCrossFading = false
        private set

    private fun createPlayer(processor: ReplayGainAudioProcessor): ExoPlayer = playerFactory.create(
        processor,
        forceSoftwareDecoderFallback = useSoftwareDecoderFallback,
    ).apply {
        playbackParameters = PlaybackParameters(PreferenceUtil.playbackSpeed, PreferenceUtil.playbackPitch)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            setPreferredAudioDevice(preferredAudioDevice)
        }
        setSeekParameters(currentSeekParameters())
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (this@apply == currentPlayer) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            isInitialized = true
                            updateAudioFormat()
                            prepareCompletion?.invoke(true)
                            prepareCompletion = null
                        }
                        Player.STATE_ENDED -> if (!isCrossFading) callbacks?.onTrackEnded()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                handlePlayerError(this@apply, error)
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (this@apply == currentPlayer) updateAudioFormat()
            }
        })
    }

    override fun start(): Boolean {
        super.start()
        startDurationListener()
        currentPlayer.play()
        if (isCrossFading) nextPlayer.play()
        crossFadeAnimator?.resume()
        return true
    }

    override fun release() {
        super.stop()
        crossFadeAnimator?.cancel()
        durationJob?.cancel()
        scope.cancel()
        currentPlayer.release()
        nextPlayer.release()
    }

    override fun stop() {
        super.stop()
        crossFadeAnimator?.cancel()
        durationJob?.cancel()
        currentPlayer.stop()
        currentPlayer.clearMediaItems()
        nextPlayer.stop()
        nextPlayer.clearMediaItems()
        nextPrepared = false
        isInitialized = false
        currentTrackSeekable = true
        updateAudioFormat(null)
    }

    override fun pause(): Boolean {
        super.pause()
        durationJob?.cancel()
        crossFadeAnimator?.pause()
        currentPlayer.pause()
        nextPlayer.pause()
        return true
    }

    override fun seek(whereto: Int, force: Boolean): Int {
        if (!currentTrackSeekable) {
            Timber.w("Ignoring seek on non-seekable mislabeled FLAC track")
            return position().coerceAtLeast(0)
        }
        if (force) crossFadeAnimator?.end()
        nextPlayer.stop()
        nextPrepared = false
        currentPlayer.seekTo(whereto.toLong())
        return whereto
    }

    override fun setVolume(vol: Float): Boolean {
        crossFadeAnimator?.cancel()
        currentPlayer.volume = vol
        return true
    }

    override val isPlaying: Boolean
        get() = isInitialized && currentPlayer.isPlaying

    override fun setDataSource(song: Song, force: Boolean, completion: (success: Boolean) -> Unit) {
        if (!force && isInitialized) {
            completion(true)
            return
        }
        if (force) {
            crossFadeAnimator?.cancel()
            crossFadeAnimator = null
            durationJob?.cancel()
            nextPlayer.stop()
            nextPlayer.clearMediaItems()
            nextPlayer.volume = 1f
            nextDataSource = null
            nextPrepared = false
            isCrossFading = false
            currentPlayer.volume = 1f
        }
        isInitialized = false
        decoderRecoveryAttempted = false
        prepareCompletion = completion
        updateAudioFormat(null)
        val mimeInspection = inspectAudioMime(song)
        currentTrackSeekable = mimeInspection.isSeekable
        currentPlayer.setSeekParameters(currentSeekParameters())
        nextPlayer.setSeekParameters(currentSeekParameters())
        if (!currentTrackSeekable) {
            context.showToast(R.string.mislabeled_audio_file_seeking_disabled)
        }
        currentPlayer.setMediaItem(MediaItem.fromUri(song.uri))
        currentPlayer.prepare()
    }

    override fun setNextDataSource(path: String?) {
        nextDataSource = path
        nextPrepared = false
    }

    override fun configureCurrentTrack(configuration: PlaybackTrackConfiguration) {
        currentConfiguration = configuration
        allowDucking = !configuration.bitPerfect
        currentProcessor.setGain(
            enabled = configuration.replayGainEnabled,
            bitPerfect = configuration.bitPerfect,
            gainDb = configuration.replayGainDb,
            truePeakDb = configuration.truePeakDb,
        )
    }

    override fun configureNextTrack(configuration: PlaybackTrackConfiguration?) {
        nextConfiguration = configuration
        if (!isCrossFading) applyNextConfiguration()
    }

    private fun applyNextConfiguration() {
        val value = nextConfiguration ?: PlaybackTrackConfiguration.Default
        nextProcessor.setGain(
            enabled = value.replayGainEnabled,
            bitPerfect = value.bitPerfect,
            gainDb = value.replayGainDb,
            truePeakDb = value.truePeakDb,
        )
    }

    override fun setPreferredAudioDevice(device: AudioDeviceInfo?) {
        preferredAudioDevice = device
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            currentPlayer.setPreferredAudioDevice(device)
            nextPlayer.setPreferredAudioDevice(device)
        }
    }

    override fun setAudioSessionId(sessionId: Int): Boolean {
        currentPlayer.audioSessionId = sessionId
        nextPlayer.audioSessionId = sessionId
        return true
    }

    override val audioSessionId: Int
        get() = currentPlayer.audioSessionId

    override fun duration(): Int = currentPlayer.duration.toPlaybackInt()

    override fun position(): Int = currentPlayer.currentPosition.toPlaybackInt()

    override fun setCrossFadeDuration(duration: Int) {
        crossFadeDuration = duration
    }

    override fun setPlaybackSpeedPitch(speed: Float, pitch: Float) {
        currentPlayer.playbackParameters = PlaybackParameters(speed, pitch)
        nextPlayer.playbackParameters = PlaybackParameters(speed, pitch)
    }

    private fun startDurationListener() {
        durationJob?.cancel()
        durationJob = scope.launch {
            while (isActive) {
                delay(200)
                val remaining = duration() - position()
                if (!nextPrepared && crossFadeDuration > 0 && remaining in 1..(crossFadeDuration * 1000)) {
                    prepareAndCrossFade()
                }
            }
        }
    }

    private fun prepareAndCrossFade() {
        val path = nextDataSource ?: return
        nextPrepared = true
        nextPlayer.setMediaItem(MediaItem.fromUri(path))
        nextPlayer.volume = 0f
        nextPlayer.prepare()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    nextPlayer.removeListener(this)
                    switchPlayers()
                }
            }
        }
        nextPlayer.addListener(listener)
    }

    private fun switchPlayers() {
        isCrossFading = true
        val fadingOutPlayer = currentPlayer
        currentPlayer = nextPlayer
        nextPlayer = fadingOutPlayer
        val oldProcessor = currentProcessor
        currentProcessor = nextProcessor
        nextProcessor = oldProcessor
        currentConfiguration = nextConfiguration ?: PlaybackTrackConfiguration.Default
        nextConfiguration = null
        nextDataSource = null
        nextPrepared = false

        currentPlayer.play()
        updateAudioFormat()
        crossFadeAnimator = createFadeAnimator(context, currentPlayer, nextPlayer, crossFadeDuration) {
            nextPlayer.stop()
            nextPlayer.clearMediaItems()
            nextPlayer.volume = 1f
            isCrossFading = false
            crossFadeAnimator = null
            applyNextConfiguration()
            startDurationListener()
        }
        crossFadeAnimator?.start()
        callbacks?.onTrackEndedWithCrossfade()
    }

    private fun handlePlayerError(failedPlayer: ExoPlayer, error: PlaybackException) {
        Timber.e(error, "Crossfade ExoPlayer failure: %s", error.errorCodeName)
        if (DecoderFallbackPolicy.isDecoderError(error) && recoverWithSoftwareDecoderFallback()) {
            return
        }
        if (failedPlayer == currentPlayer) {
            isInitialized = false
            prepareCompletion?.invoke(false)
            prepareCompletion = null
            context.showToast(R.string.unplayable_file)
        } else {
            failedPlayer.stop()
            failedPlayer.clearMediaItems()
            nextPrepared = false
        }
    }

    private fun recoverWithSoftwareDecoderFallback(): Boolean {
        val mediaItem = currentPlayer.currentMediaItem ?: return false
        if (decoderRecoveryAttempted) return false
        decoderRecoveryAttempted = true
        useSoftwareDecoderFallback = true

        val position = currentPlayer.currentPosition.coerceAtLeast(0L)
        val playWhenReady = currentPlayer.playWhenReady
        val volume = currentPlayer.volume
        val parameters = currentPlayer.playbackParameters

        crossFadeAnimator?.cancel()
        crossFadeAnimator = null
        durationJob?.cancel()
        currentPlayer.release()
        nextPlayer.release()
        currentPlayer = createPlayer(currentProcessor)
        nextPlayer = createPlayer(nextProcessor)
        nextPrepared = false
        isCrossFading = false
        isInitialized = false

        currentPlayer.apply {
            setMediaItem(mediaItem)
            this.volume = volume
            playbackParameters = parameters
            setSeekParameters(currentSeekParameters())
            prepare()
            seekTo(position)
            this.playWhenReady = playWhenReady
        }
        Timber.w("Recreated crossfade players with software FLAC decoder fallback")
        return true
    }

    private fun currentSeekParameters(): SeekParameters {
        return if (currentTrackSeekable) SeekParameters.DEFAULT else SeekParameters.CLOSEST_SYNC
    }

    private fun updateAudioFormat(audioFormat: PlaybackAudioFormat? = currentPlayer.selectedAudioFormat()) {
        if (currentAudioFormat == audioFormat) return
        currentAudioFormat = audioFormat
        callbacks?.onAudioFormatChanged()
    }

    private fun Long.toPlaybackInt(): Int =
        if (!isInitialized || this < 0) -1 else coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
}
