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

class MainActivity : FlutterActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wanted = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        requestPermissions(wanted.toTypedArray(), 1)
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        val prefs = getSharedPreferences("powerkey", MODE_PRIVATE)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "powerkey").setMethodCallHandler { call, result ->
            when (call.method) {
                "getText" -> result.success(prefs.getString("text", "Hello"))
                "save" -> { prefs.edit().putString("text", call.arguments as String).apply(); result.success(true) }
                "access" -> { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); result.success(true) }
                "start" -> {
                    val ok = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (ok) startForegroundService(Intent(this, VoiceService::class.java))
                    result.success(ok)
                }
                "stop" -> { stopService(Intent(this, VoiceService::class.java)); result.success(true) }
                else -> result.notImplemented()
            }
        }
    }
}
