package com.sf2.autoclicker

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import kotlin.random.Random

class OverlayService : Service() {

    companion object {
        const val CHANNEL_ID = "sf2_autoclicker_channel"
        const val NOTIF_ID = 101
        @Volatile
        var isRunningService = false
            private set
    }

    private lateinit var windowManager: WindowManager
    private lateinit var prefs: PrefsManager
    private var panelView: View? = null
    private lateinit var panelParams: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private var isClicking = false
    private var isEditingTargets = false
    private var stepIndex = 0

    private var markerStart: View? = null
    private var markerFinish: View? = null
    private var markerAttack: View? = null
    private var paramsStart: WindowManager.LayoutParams? = null
    private var paramsFinish: WindowManager.LayoutParams? = null
    private var paramsAttack: WindowManager.LayoutParams? = null

    private val clickRunnable = object : Runnable {
        override fun run() {
            if (!isClicking) return
            val accService = AutoClickAccessibilityService.instance
            if (accService == null) {
                Toast.makeText(
                    this@OverlayService,
                    "Включите Accessibility Service в настройках!",
                    Toast.LENGTH_SHORT
                ).show()
                stopClicking()
                return
            }

            when (stepIndex) {
                0 -> {
                    accService.performTap(prefs.startX.toFloat(), prefs.startY.toFloat())
                    stepIndex = 1
                }
                1 -> {
                    accService.performTap(prefs.finishX.toFloat(), prefs.finishY.toFloat())
                    stepIndex = if (prefs.enableAttack) 2 else 0
                }
                2 -> {
                    accService.performTap(prefs.attackX.toFloat(), prefs.attackY.toFloat())
                    stepIndex = 0
                }
            }

            val jitter = if (prefs.randomJitterMs > 0) {
                Random.nextLong(-prefs.randomJitterMs, prefs.randomJitterMs + 1)
            } else {
                0L
            }
            val nextDelay = (prefs.cycleDelayMs + jitter).coerceAtLeast(150L)
            handler.postDelayed(this, nextDelay)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunningService = true
        prefs = PrefsManager(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForeground(NOTIF_ID, createNotification())
        showFloatingPanel()
    }

    private fun createNotification(): Notification {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SF2 Eclipse AutoClicker",
                NotificationManager.IMPORTANCE_LOW
            )
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SF2 Eclipse AutoClicker")
            .setContentText("Плавающая панель активна")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .build()
    }

    private fun overlayType(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
    }

    private fun showFloatingPanel() {
        val inflater = LayoutInflater.from(this)
        panelView = inflater.inflate(R.layout.layout_floating_panel, null)

        panelParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 120
        }

        val tvDrag = panelView!!.findViewById<TextView>(R.id.tvDragHandle)
        val btnPlayPause = panelView!!.findViewById<Button>(R.id.btnFloatPlayPause)
        val btnTargets = panelView!!.findViewById<Button>(R.id.btnFloatTargets)
        val btnClose = panelView!!.findViewById<Button>(R.id.btnFloatClose)

        setupDrag(tvDrag, panelView!!, panelParams)

        btnPlayPause.setOnClickListener {
            if (isEditingTargets) {
                toggleTargetsMode(btnTargets)
            }
            if (isClicking) {
                stopClicking()
            } else {
                startClicking()
            }
        }

        btnTargets.setOnClickListener {
            if (isClicking) stopClicking()
            toggleTargetsMode(btnTargets)
        }

        btnClose.setOnClickListener {
            stopSelf()
        }

        windowManager.addView(panelView, panelParams)
    }

    private fun startClicking() {
        isClicking = true
        stepIndex = 0
        panelView?.findViewById<Button>(R.id.btnFloatPlayPause)?.text = "⏸"
        handler.post(clickRunnable)
    }

    private fun stopClicking() {
        isClicking = false
        handler.removeCallbacks(clickRunnable)
        panelView?.findViewById<Button>(R.id.btnFloatPlayPause)?.text = "▶"
    }

    private fun toggleTargetsMode(btnTargets: Button) {
        if (!isEditingTargets) {
            isEditingTargets = true
            btnTargets.text = "💾"
            showTargetMarkers()
            Toast.makeText(
                this,
                "Перетащите маркеры (1:Старт, 2:Финиш) и нажмите 💾",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            isEditingTargets = false
            btnTargets.text = "🎯"
            saveAndRemoveTargetMarkers()
            Toast.makeText(this, "Координаты сохранены!", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showTargetMarkers() {
        val inflater = LayoutInflater.from(this)

        paramsStart = createMarkerParams(prefs.startX, prefs.startY)
        markerStart = inflater.inflate(R.layout.layout_target_marker, null).apply {
            findViewById<TextView>(R.id.tvMarkerLabel).text = "1:Старт"
            setBackgroundColor(0xAA43A047.toInt())
        }
        setupDrag(markerStart!!, markerStart!!, paramsStart!!)
        windowManager.addView(markerStart, paramsStart)

        paramsFinish = createMarkerParams(prefs.finishX, prefs.finishY)
        markerFinish = inflater.inflate(R.layout.layout_target_marker, null).apply {
            findViewById<TextView>(R.id.tvMarkerLabel).text = "2:Финиш"
            setBackgroundColor(0xAAE53935.toInt())
        }
        setupDrag(markerFinish!!, markerFinish!!, paramsFinish!!)
        windowManager.addView(markerFinish, paramsFinish)

        if (prefs.enableAttack) {
            paramsAttack = createMarkerParams(prefs.attackX, prefs.attackY)
            markerAttack = inflater.inflate(R.layout.layout_target_marker, null).apply {
                findViewById<TextView>(R.id.tvMarkerLabel).text = "3:Удар"
                setBackgroundColor(0xAAFB8C00.toInt())
            }
            setupDrag(markerAttack!!, markerAttack!!, paramsAttack!!)
            windowManager.addView(markerAttack, paramsAttack)
        }
    }

    private fun saveAndRemoveTargetMarkers() {
        paramsStart?.let {
            prefs.startX = it.x + 26
            prefs.startY = it.y + 26
        }
        paramsFinish?.let {
            prefs.finishX = it.x + 26
            prefs.finishY = it.y + 26
        }
        paramsAttack?.let {
            prefs.attackX = it.x + 26
            prefs.attackY = it.y + 26
        }
        removeTargetMarkers()
    }

    private fun removeTargetMarkers() {
        markerStart?.let { windowManager.removeView(it) }
        markerFinish?.let { windowManager.removeView(it) }
        markerAttack?.let { windowManager.removeView(it) }
        markerStart = null
        markerFinish = null
        markerAttack = null
    }

    private fun createMarkerParams(centerX: Int, centerY: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (centerX - 26).coerceAtLeast(0)
            y = (centerY - 26).coerceAtLeast(0)
        }
    }

    private fun setupDrag(touchView: View, targetView: View, params: WindowManager.LayoutParams) {
        touchView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f

            override fun onTouch(v: View?, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - initialTouchX).toInt()
                        params.y = initialY + (event.rawY - initialTouchY).toInt()
                        windowManager.updateViewLayout(targetView, params)
                        return true
                    }
                }
                return false
            }
        })
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunningService = false
        stopClicking()
        removeTargetMarkers()
        panelView?.let { windowManager.removeView(it) }
        panelView = null
    }
}
