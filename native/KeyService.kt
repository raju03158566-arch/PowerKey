package com.example.powerkey

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.PowerManager
import android.os.SystemClock
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Both volume buttons. Screen on: short press locks, 1 second hold opens the power menu.
 * Screen off: press turns the screen on.
 */
class KeyService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val down = mutableSetOf<Int>()
    private var combo = false
    private var menuShown = false
    private var pending: Runnable? = null

    private val powerMenu = Runnable {
        menuShown = true
        performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
    }

    // Screen-off presses don't reach onKeyEvent, so a remote-volume media session receives them
    private var session: MediaSession? = null
    private var lastUp = 0L
    private var lastDown = 0L
    private var offAt = 0L
    private var wokeAt = 0L

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            reset()
            if (intent.action == Intent.ACTION_SCREEN_OFF) {
                offAt = SystemClock.elapsedRealtime()
                listen()
            } else {
                release()
            }
        }
    }
    private var registered = false

    override fun onServiceConnected() {
        if (registered) return
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        })
        registered = true
    }

    private fun reset() {
        handler.removeCallbacksAndMessages(null)
        pending = null
        down.clear()
        combo = false
        lastUp = 0L
        lastDown = 0L
    }

    private fun listen() {
        release()
        session = MediaSession(this, "powerkey").apply {
            setCallback(object : MediaSession.Callback() {})
            setPlaybackToRemote(object : VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 10, 5) {
                override fun onAdjustVolume(direction: Int) = screenOffPress(direction)
            })
            setPlaybackState(PlaybackState.Builder().setState(PlaybackState.STATE_PLAYING, 0, 1f).build())
            isActive = true
        }
    }

    private fun release() {
        session?.release()
        session = null
    }

    private fun screenOffPress(direction: Int) {
        if (direction == 0) return
        val now = SystemClock.elapsedRealtime()
        if (direction > 0) lastUp = now else lastDown = now

        // Keep single presses working for music played with the screen off
        val audio = getSystemService(AudioManager::class.java)
        if (audio.isMusicActive) {
            val step = if (direction > 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
        }

        val both = lastUp > 0 && lastDown > 0 && Math.abs(lastUp - lastDown) <= 500
        if (both && now - offAt > 1000) {
            lastUp = 0L
            lastDown = 0L
            wokeAt = now
            wake()
        }
    }

    /** Lights the display directly; WakeActivity is the backup if the phone blocks that. */
    @Suppress("DEPRECATION")
    private fun wake() {
        val power = getSystemService(PowerManager::class.java)
        val flags = PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
            PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE
        power.newWakeLock(flags, "powerkey:button").acquire(1000)
        handler.postDelayed({
            if (!power.isInteractive) {
                startActivity(Intent(this, WakeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("blank", true))
            }
        }, 300)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        if (key != KeyEvent.KEYCODE_VOLUME_UP && key != KeyEvent.KEYCODE_VOLUME_DOWN) return false

        if (!getSystemService(PowerManager::class.java).isInteractive) return false
        // Stops the wake press from locking the screen again
        if (SystemClock.elapsedRealtime() - wokeAt < 1000) return true

        if (event.action == KeyEvent.ACTION_DOWN) {
            if (event.repeatCount > 0) return true
            down.add(key)
            if (down.size == 2) {
                combo = true
                menuShown = false
                pending?.let { handler.removeCallbacks(it) }
                pending = null
                handler.postDelayed(powerMenu, 1000)
            } else if (!combo) {
                // Wait briefly for the second button before changing the volume
                val step = object : Runnable {
                    override fun run() {
                        changeVolume(key)
                        handler.postDelayed(this, 100)
                    }
                }
                pending = step
                handler.postDelayed(step, 250)
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            down.remove(key)
            if (combo) {
                handler.removeCallbacks(powerMenu)
                if (down.isEmpty()) {
                    if (!menuShown) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                    combo = false
                }
            } else {
                pending?.let {
                    handler.removeCallbacks(it)
                    changeVolume(key)
                }
                pending = null
            }
        }
        return true
    }

    private fun changeVolume(key: Int) {
        val direction = if (key == KeyEvent.KEYCODE_VOLUME_UP) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        getSystemService(AudioManager::class.java)
            .adjustSuggestedStreamVolume(direction, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (registered) unregisterReceiver(screen)
        release()
        super.onDestroy()
    }
}
