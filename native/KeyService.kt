package com.example.powerkey

import android.accessibilityservice.AccessibilityService
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/** Both volume buttons: short press locks, 1 second hold opens the power menu. */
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

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        if (key != KeyEvent.KEYCODE_VOLUME_UP && key != KeyEvent.KEYCODE_VOLUME_DOWN) return false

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
        super.onDestroy()
    }
}
