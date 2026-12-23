package com.example.powerkey

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class WakeActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        // Button wake: only light the screen, then get out of the way
        if (intent.getBooleanExtra("blank", false)) {
            Handler(Looper.getMainLooper()).postDelayed({ finish() }, 500)
            return
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(TextView(this).apply {
            text = getSharedPreferences("powerkey", MODE_PRIVATE).getString("text", "Hello")
            textSize = 36f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
            setOnClickListener { finish() }
        })
        Handler(Looper.getMainLooper()).postDelayed({ finish() }, 10000)
    }
}
