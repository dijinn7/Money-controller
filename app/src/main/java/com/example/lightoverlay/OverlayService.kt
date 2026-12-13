package com.example.lightoverlay

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {

    companion object {
        const val ACTION_REFRESH = "com.example.lightoverlay.ACTION_REFRESH"
        const val ACTION_TOGGLE_PASSTHROUGH = "com.example.lightoverlay.ACTION_TOGGLE_PASSTHROUGH"
        private const val CHANNEL_ID = "light_overlay_channel"
        private const val NOTIF_ID = 101
    }

    private lateinit var windowManager: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private var rootView: LinearLayout? = null
    private lateinit var statusBtn: TextView
    private lateinit var controlsRow: LinearLayout
    private var expanded = false

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_TOGGLE_PASSTHROUGH -> {
                    Prefs.setPassThrough(this@OverlayService, !Prefs.isPassThrough(this@OverlayService))
                    applyWindowFlags()
                }
                else -> updateUi()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildOverlay()
        val filter = IntentFilter().apply {
            addAction(ACTION_REFRESH)
            addAction(ACTION_TOGGLE_PASSTHROUGH)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(refreshReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(refreshReceiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        updateUi()
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        try { unregisterReceiver(refreshReceiver) } catch (_: Exception) {}
        rootView?.let { windowManager.removeView(it) }
        rootView = null
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsForeground() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "LightOverlay Service",
                NotificationManager.IMPORTANCE_LOW
            )
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }

        val toggleIntent = PendingIntent.getBroadcast(
            this, 0,
            Intent(ACTION_TOGGLE_PASSTHROUGH).setPackage(packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val notification = builder
            .setContentTitle("LightOverlay Active")
            .setContentText("Tap notification action to toggle touch lock")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .addAction(android.R.drawable.ic_lock_lock, "Lock/Unlock", toggleIntent)
            .build()

        startForeground(NOTIF_ID, notification)
    }

    private fun buildOverlay() {
        val density = resources.displayMetrics.density
        val pad = (10 * density).toInt()
        val (savedX, savedY) = Prefs.getOverlayPos(this)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            computeFlags(),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad / 2)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC1E293B"))
                cornerRadius = 18 * density
                setStroke((1 * density).toInt(), Color.parseColor("#64748B"))
            }
            alpha = Prefs.getOpacity(this@OverlayService)
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        statusBtn = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 0, pad, 0)
            setOnClickListener {
                Prefs.setMonitoring(this@OverlayService, !Prefs.isMonitoring(this@OverlayService))
                updateUi()
            }
        }

        val expandBtn = TextView(this).apply {
            text = "⚙"
            setTextColor(Color.LTGRAY)
            textSize = 15f
            setPadding(pad / 2, 0, 0, 0)
            setOnClickListener {
                expanded = !expanded
                controlsRow.visibility = if (expanded) View.VISIBLE else View.GONE
            }
        }

        topRow.addView(statusBtn)
        topRow.addView(expandBtn)
        container.addView(topRow)

        controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(0, pad / 2, 0, 0)
        }

        controlsRow.addView(makeChip("−α") { adjustOpacity(-0.15f) })
        controlsRow.addView(makeChip("+α") { adjustOpacity(+0.15f) })
        controlsRow.addView(makeChip("Lock") {
            Prefs.setPassThrough(this, true)
            applyWindowFlags()
        })
        controlsRow.addView(makeChip("✕") {
            Prefs.setMonitoring(this, false)
            stopSelf()
        })

        container.addView(controlsRow)
        attachDragHandler(container)

        rootView = container
        windowManager.addView(container, params)
        updateUi()
    }

    private fun makeChip(label: String, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        val p = (6 * density).toInt()
        return TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(p, p / 2, p, p / 2)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#475569"))
                cornerRadius = 8 * density
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, (6 * density).toInt(), 0) }
            layoutParams = lp
            setOnClickListener { onClick() }
        }
    }

    private fun attachDragHandler(view: View) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 6 || kotlin.math.abs(dy) > 6) {
                        moved = true
                        params.x = initX + dx
                        params.y = initY + dy
                        windowManager.updateViewLayout(view, params)
                    }
                    moved
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        Prefs.setOverlayPos(this, params.x, params.y)
                    }
                    moved
                }
                else -> false
            }
        }
    }

    private fun adjustOpacity(delta: Float) {
        val next = Prefs.getOpacity(this) + delta
        Prefs.setOpacity(this, next)
        rootView?.alpha = Prefs.getOpacity(this)
    }

    private fun computeFlags(): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        if (Prefs.isPassThrough(this)) {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        return flags
    }

    private fun applyWindowFlags() {
        val view = rootView ?: return
        params.flags = computeFlags()
        windowManager.updateViewLayout(view, params)
        updateUi()
    }

    private fun updateUi() {
        val active = Prefs.isMonitoring(this)
        val taps = Prefs.getTapCount(this)
        val lock = if (Prefs.isPassThrough(this)) " [LOCK]" else ""
        statusBtn.text = if (active) "● ON ($taps)$lock" else "○ PAUSED ($taps)$lock"
        statusBtn.setTextColor(if (active) Color.parseColor("#4ADE80") else Color.parseColor("#F87171"))
    }
}
