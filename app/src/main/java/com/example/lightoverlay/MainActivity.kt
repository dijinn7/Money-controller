package com.example.lightoverlay

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {

    private lateinit var statusText: TextView
    private lateinit var targetTextInput: EditText
    private lateinit var targetPkgInput: EditText
    private lateinit var cooldownInput: EditText
    private lateinit var opacityBar: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        statusText = TextView(this).apply { textSize = 14f }
        root.addView(statusText)

        root.addView(Button(this).apply {
            text = "1. Grant Overlay Permission"
            setOnClickListener { requestOverlayPermission() }
        })

        root.addView(Button(this).apply {
            text = "2. Enable Accessibility Monitor"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(TextView(this).apply { text = "Target Button Text (case-insensitive):" })
        targetTextInput = EditText(this).apply {
            setText(Prefs.getTargetText(this@MainActivity))
            hint = "e.g. Skip, Continue, Claim"
        }
        root.addView(targetTextInput)

        root.addView(TextView(this).apply { text = "Target App Package (optional, blank = any):" })
        targetPkgInput = EditText(this).apply {
            setText(Prefs.getTargetPackage(this@MainActivity))
            hint = "e.g. com.example.app"
        }
        root.addView(targetPkgInput)

        root.addView(TextView(this).apply { text = "Tap Cooldown (ms, min 300):" })
        cooldownInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.getCooldownMs(this@MainActivity).toString())
        }
        root.addView(cooldownInput)

        root.addView(TextView(this).apply { text = "Overlay Opacity:" })
        opacityBar = SeekBar(this).apply {
            max = 75
            progress = ((Prefs.getOpacity(this@MainActivity) - 0.25f) * 100).toInt()
        }
        root.addView(opacityBar)

        root.addView(Button(this).apply {
            text = "Save & Start Overlay"
            setOnClickListener { saveAndStartOverlay() }
        })

        root.addView(Button(this).apply {
            text = "Stop Overlay"
            setOnClickListener {
                Prefs.setMonitoring(this@MainActivity, false)
                stopService(Intent(this@MainActivity, OverlayService::class.java))
                refreshStatus()
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })
        requestNotificationPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun refreshStatus() {
        val canOverlay = Settings.canDrawOverlays(this)
        val accEnabled = isAccessibilityEnabled()
        statusText.text = buildString {
            append("Overlay Permission: ").append(if (canOverlay) "GRANTED" else "MISSING").append("\n")
            append("Accessibility Monitor: ").append(if (accEnabled) "ENABLED" else "DISABLED").append("\n")
            append("Auto-Tap Count: ").append(Prefs.getTapCount(this@MainActivity))
        }
    }

    private fun requestOverlayPermission() {
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } else {
            Toast.makeText(this, "Overlay permission already granted", Toast.LENGTH_SHORT).show()
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }
    }

    private fun saveAndStartOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant overlay permission first", Toast.LENGTH_SHORT).show()
            requestOverlayPermission()
            return
        }
        Prefs.setTargetText(this, targetTextInput.text.toString())
        Prefs.setTargetPackage(this, targetPkgInput.text.toString())
        val cooldown = cooldownInput.text.toString().toLongOrNull() ?: 1500L
        Prefs.setCooldownMs(this, cooldown)
        Prefs.setOpacity(this, 0.25f + (opacityBar.progress / 100f))
        Prefs.setPassThrough(this, false)

        val intent = Intent(this, OverlayService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
        refreshStatus()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("$packageName/.ScreenMonitorService") ||
            enabled.contains("$packageName/com.example.lightoverlay.ScreenMonitorService")
    }
}
