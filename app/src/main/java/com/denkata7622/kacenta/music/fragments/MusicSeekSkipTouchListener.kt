package com.denkata7622.kacenta.music.fragments

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.fragment.app.FragmentActivity
import com.denkata7622.kacenta.music.helper.MusicPlayerRemote
import android.util.Log
import kotlin.math.abs

/**
 * @param activity, Activity
 * @param next, if the button is next, if false then it's considered previous
 */
class MusicSeekSkipTouchListener(val activity: FragmentActivity, val next: Boolean) :
    View.OnTouchListener {

    private var counter = 0
    private var wasSeeking = false
    private var isPressed = false
    private var lastSeekAt = 0L
    private val handler = Handler(Looper.getMainLooper())

    private var startX = 0f
    private var startY = 0f

    private val scaledTouchSlop = ViewConfiguration.get(activity).scaledTouchSlop
    private val seekRunnable = object : Runnable {
        override fun run() {
            if (!isPressed) return
            performDebouncedSeek()
            handler.postDelayed(this, LONG_CLICK_DEBOUNCE_MILLIS)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View?, event: MotionEvent?): Boolean {
        when (event?.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = event.x
                startY = event.y
                counter = 0
                wasSeeking = false
                isPressed = true
                lastSeekAt = 0L
                handler.removeCallbacks(seekRunnable)
                handler.postDelayed(seekRunnable, LONG_CLICK_DEBOUNCE_MILLIS)
            }
            MotionEvent.ACTION_UP -> {
                cancelLongPress()
                val endX = event.x
                val endY = event.y
                if (!wasSeeking && isAClick(startX, endX, startY, endY)) {
                    v?.performClick()
                    if (next) {
                        MusicPlayerRemote.playNextSong()
                    } else {
                        MusicPlayerRemote.back()
                    }
                }
                wasSeeking = false
            }
            MotionEvent.ACTION_CANCEL -> {
                cancelLongPress()
                wasSeeking = false
            }
        }
        return true
    }

    private fun cancelLongPress() {
        isPressed = false
        handler.removeCallbacks(seekRunnable)
    }

    private fun performDebouncedSeek() {
        val now = System.currentTimeMillis()
        if (now - lastSeekAt < LONG_CLICK_DEBOUNCE_MILLIS) return
        lastSeekAt = now

        if (!MusicPlayerRemote.isServiceConnected || !MusicPlayerRemote.isPlaying) return
        val progress = MusicPlayerRemote.songProgressMillis
        val duration = MusicPlayerRemote.songDurationMillis
        if (progress < 0 || duration <= 0) return

        val step = SEEK_STEP_MILLIS * (counter.floorDiv(2) + 1)
        val seekingDuration = if (next) {
            (progress + step).coerceAtMost(duration)
        } else {
            (progress - step).coerceAtLeast(0)
        }
        wasSeeking = true
        try {
            MusicPlayerRemote.seekTo(seekingDuration)
        } catch (error: Throwable) {
            Log.e("MusicSeekSkip", "Skipping long-press seek after player error", error)
            cancelLongPress()
        }
        counter += 1
    }

    private fun isAClick(startX: Float, endX: Float, startY: Float, endY: Float): Boolean {
        val differenceX = abs(startX - endX)
        val differenceY = abs(startY - endY)
        return !(differenceX > scaledTouchSlop || differenceY > scaledTouchSlop)
    }

    private companion object {
        const val LONG_CLICK_DEBOUNCE_MILLIS = 500L
        const val SEEK_STEP_MILLIS = 5000
    }
}
