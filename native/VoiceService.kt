package com.example.powerkey

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

class VoiceService : Service(), RecognitionListener {
    private var speech: SpeechService? = null
    private var lock: PowerManager.WakeLock? = null
    private var started = false
    private var stopped = false

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (started) return START_NOT_STICKY
        started = true
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("voice", "Voice", NotificationManager.IMPORTANCE_LOW))
        show("Loading voice model")
        // Keeps the processor listening while the screen is off
        lock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "powerkey:listen").also { it.acquire() }
        StorageService.unpack(this, "model", "model", { model: Model ->
            if (!stopped) {
                val recognizer = Recognizer(model, 16000f, "[\"screen on\", \"[unk]\"]")
                speech = SpeechService(recognizer, 16000f).also { it.startListening(this) }
                show("Say \"screen on\"")
            }
        }, { error -> show("Voice failed: ${error.message}") })
        return START_NOT_STICKY
    }

    private fun show(message: String) {
        val note = Notification.Builder(this, "voice")
            .setContentTitle("PowerKey")
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        if (Build.VERSION.SDK_INT >= 30) startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        else startForeground(1, note)
    }

    override fun onResult(hypothesis: String) {
        if (JSONObject(hypothesis).optString("text") != "screen on") return
        // Allowed from the background while the accessibility service is enabled
        startActivity(Intent(this, WakeActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun onPartialResult(hypothesis: String) {}
    override fun onFinalResult(hypothesis: String) {}
    override fun onError(exception: Exception) { show("Voice stopped: ${exception.message}") }
    override fun onTimeout() {}

    override fun onDestroy() {
        stopped = true
        speech?.stop()
        speech?.shutdown()
        lock?.release()
        super.onDestroy()
    }
}
