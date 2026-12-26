package com.musicai.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var expanded = false

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        val channel = "music_ai_overlay"
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(channel, "Music AI", NotificationManager.IMPORTANCE_LOW))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        val notification = builder.setContentTitle("Music AI работает").setContentText("Плавающая панель активна").setSmallIcon(android.R.drawable.ic_media_play).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(41, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(41, notification)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun layoutParams(w: Int, h: Int, focusable: Boolean = false) = WindowManager.LayoutParams(
        dp(w), if (h == WindowManager.LayoutParams.WRAP_CONTENT) h else dp(h),
        if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
        (if (focusable) 0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.END; x = 18; y = 220 }

    private fun showBubble() {
        val button = Button(this).apply {
            text = "♫ AI"
            textSize = 14f
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.rgb(255, 204, 0))
            setOnClickListener { showPanel() }
        }
        panel = button
        wm.addView(button, layoutParams(145, 58))
        draggable(button)
    }

    private fun showPanel() {
        if (expanded) return
        panel?.let { wm.removeView(it) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 18, 22, 18)
            setBackgroundColor(Color.rgb(24, 24, 24))
        }
        val title = TextView(this).apply {
            text = "Music AI   ·   Свернуть"
            textSize = 18f
            setTextColor(Color.rgb(255, 204, 0))
            setPadding(0, 0, 0, 12)
            setOnClickListener { collapse() }
        }
        val response = TextView(this).apply {
            text = PlayerCommands.currentTrack(this@OverlayService)
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 18, 0, 18)
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun control(label: String, action: () -> Boolean) {
            controls.addView(Button(this).apply {
                text = label
                setTextColor(Color.BLACK)
                setBackgroundColor(Color.rgb(255, 204, 0))
                setOnClickListener {
                    response.text = if (action()) PlayerCommands.currentTrack(this@OverlayService)
                    else "Яндекс Музыка не найдена. Проверь доступ к уведомлениям."
                }
            }, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        control("⏮") { PlayerCommands.previous(this) }
        control("▶") { PlayerCommands.play(this) }
        control("⏸") { PlayerCommands.pause(this) }
        control("⏭") { PlayerCommands.next(this) }
        val input = EditText(this).apply {
            hint = "Например: поставь на паузу"
            setSingleLine(true)
            setPadding(12, 8, 12, 8)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
        }
        val send = Button(this).apply {
            text = "Выполнить команду"
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.rgb(255, 204, 0))
            setOnClickListener {
                response.text = MusicCommandProcessor.execute(this@OverlayService, input.text.toString())
                input.text.clear()
            }
        }
        root.addView(title)
        root.addView(response)
        root.addView(controls)
        root.addView(input)
        root.addView(send)
        panel = root
        expanded = true
        wm.addView(root, layoutParams(340, WindowManager.LayoutParams.WRAP_CONTENT, focusable = true))
        draggable(root)
    }

    private fun collapse() {
        panel?.let { wm.removeView(it) }
        expanded = false
        showBubble()
    }

    private fun draggable(view: View) {
        var sx = 0
        var sy = 0
        var tx = 0f
        var ty = 0f
        view.setOnTouchListener { _, e ->
            val lp = view.layoutParams as WindowManager.LayoutParams
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = lp.x
                    sy = lp.y
                    tx = e.rawX
                    ty = e.rawY
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.x = sx + (tx - e.rawX).toInt()
                    lp.y = sy + (e.rawY - ty).toInt()
                    wm.updateViewLayout(view, lp)
                    true
                }
                else -> false
            }
        }
    }

    override fun onDestroy() {
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
