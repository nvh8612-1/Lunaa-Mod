package com.example.tabletframe

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager

class FloatBoxService : Service() {

    private var windowManager: WindowManager? = null
    private var box: View? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            300,
            300,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 100
            y = 300
        }

        val view = View(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            var downX = 0f
            var downY = 0f
            var startX = 0
            var startY = 0

            setOnTouchListener { _, ev ->
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downX = ev.rawX
                        downY = ev.rawY
                        startX = params.x
                        startY = params.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = (startX + (ev.rawX - downX)).toInt()
                        params.y = (startY + (ev.rawY - downY)).toInt()
                        windowManager?.updateViewLayout(this, params)
                        true
                    }
                    else -> false
                }
            }
        }

        box = view
        windowManager?.addView(view, params)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        val view = box
        if (view != null && view.windowToken != null) {
            windowManager?.removeView(view)
        }
        box = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
