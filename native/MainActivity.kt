package com.example.powerkey

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

private const val MIC = 2

class MainActivity : FlutterActivity() {
    private var waiting: MethodChannel.Result? = null

    private fun startVoice() {
        getSharedPreferences("powerkey", MODE_PRIVATE).edit().putBoolean("voice", true).apply()
        startForegroundService(Intent(this, VoiceService::class.java))
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != MIC) return
        val ok = grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED
        if (ok) startVoice()
        waiting?.success(ok)
        waiting = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val prefs = getSharedPreferences("powerkey", MODE_PRIVATE)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "powerkey").setMethodCallHandler { call, result ->
            when (call.method) {
                "getText" -> result.success(prefs.getString("text", "Hello"))
                "save" -> { prefs.edit().putString("text", call.arguments as String).apply(); result.success(true) }
                "access" -> { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); result.success(true) }
                "getVoice" -> result.success(prefs.getBoolean("voice", false))
                "start" -> {
                    if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        startVoice()
                        result.success(true)
                    } else if (waiting == null) {
                        waiting = result
                        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), MIC)
                    } else result.success(false)
                }
                "stop" -> {
                    prefs.edit().putBoolean("voice", false).apply()
                    stopService(Intent(this, VoiceService::class.java))
                    result.success(true)
                }
                else -> result.notImplemented()
            }
        }
    }
}
