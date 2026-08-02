package com.denkata7622.kacenta.music.service

import android.content.Context
import com.denkata7622.kacenta.music.extensions.uri
import com.denkata7622.kacenta.music.model.Song
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import java.util.concurrent.atomic.AtomicBoolean

@UnstableApi
class ExoPlayerPlayback(context: Context) : LocalPlayback(context) {

    private var player: ExoPlayer? = null
    private var nextMediaItem: MediaItem? = null
    private val initializedFlag = AtomicBoolean(false)
    private var currentSong: Song? = null
    private var pendingCompletion: ((Boolean) -> Unit)? = null

    override var callbacks: com.denkata7622.kacenta.music.service.playback.Playback.PlaybackCallbacks? = null

    override fun setDataSource(song: Song, force: Boolean, completion: (success: Boolean) -> Unit) {
        currentSong = song
        pendingCompletion = completion
        if (player == null) {
            player = ExoPlayer.Builder(context)
                .setAudioAttributes(AudioAttributes.DEFAULT, true)
                .setWakeMode(C.WAKE_MODE_LOCAL)
                .setSeekParameters(androidx.media3.exoplayer.SeekParameters.CLOSEST_SYNC)
                .build()
            player?.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_READY -> {
                            initializedFlag.set(true)
                            pendingCompletion?.invoke(true)
                            pendingCompletion = null
                        }
                        Player.STATE_ENDED -> {
                            callbacks?.onTrackEnded()
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    initializedFlag.set(false)
                    pendingCompletion?.invoke(false)
                    pendingCompletion = null
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int
                ) {
                    if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                        callbacks?.onTrackWentToNext()
                    }
                }
            })
        }

        val mediaItem = MediaItem.fromUri(song.uri.toString())
        player?.setMediaItem(mediaItem)
        player?.prepare()
    }

    override fun setNextDataSource(path: String?) {
        nextMediaItem = if (path != null) MediaItem.fromUri(path) else null
        player?.let { p ->
            val currentIndex = p.currentMediaItemIndex
            if (currentIndex != C.INDEX_UNSET) {
                val count = p.mediaItemCount
                if (count > currentIndex + 1) {
                    p.removeMediaItem(currentIndex + 1)
                }
                if (nextMediaItem != null) {
                    p.addMediaItem(currentIndex + 1, nextMediaItem!!)
                }
            }
        }
    }

    override fun start(): Boolean {
        super.start() // requests audio focus + registers becoming-noisy receiver
        player?.play()
        return true
    }

    override fun stop() {
        super.stop() // abandons audio focus + unregisters receiver
        player?.stop()
        player?.clearMediaItems()
        initializedFlag.set(false)
    }

    override fun pause(): Boolean {
        super.pause()
        player?.pause()
        return true
    }

    override fun release() {
        player?.release()
        player = null
        initializedFlag.set(false)
    }

    override val isPlaying: Boolean
        get() = player?.isPlaying ?: false

    override val isInitialized: Boolean
        get() = initializedFlag.get() && player != null

    override fun duration(): Int {
        return (player?.duration ?: -1).toInt()
    }

    override fun position(): Int {
        return (player?.currentPosition ?: -1).toInt()
    }

    override fun seek(whereto: Int, force: Boolean): Int {
        player?.seekTo(whereto.toLong())
        return whereto
    }

    override fun setVolume(vol: Float): Boolean {
        player?.volume = vol
        return true
    }

    override fun setAudioSessionId(sessionId: Int): Boolean = false

    override val audioSessionId: Int
        get() = 0

    override fun setCrossFadeDuration(duration: Int) {}

    override fun setPlaybackSpeedPitch(speed: Float, pitch: Float) {
        player?.playbackParameters = PlaybackParameters(speed, pitch)
    }

    // LocalPlayback implements these for its MediaPlayer-based subclasses.
    // ExoPlayer never calls into them (it uses Player.Listener instead), so no-op.
    override fun onError(mp: android.media.MediaPlayer?, what: Int, extra: Int): Boolean = false

    override fun onCompletion(mp: android.media.MediaPlayer?) {}
}