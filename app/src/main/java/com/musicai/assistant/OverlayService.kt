package com.musicai.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
import android.view.ViewGroup
import android.widget.Toast
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.Manifest
import java.util.Locale

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var panel: View? = null
    private var expanded = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var commandInput: EditText? = null
    private var responseView: TextView? = null

    private val yellow = Color.rgb(255, 204, 0)
    private val panelBackground = Color.rgb(22, 22, 24)
    private val surface = Color.rgb(39, 39, 42)

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        val channel = "music_ai_overlay"
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(NotificationChannel(channel, "Music AI", NotificationManager.IMPORTANCE_LOW))
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channel) else Notification.Builder(this)
        val notification = builder.setContentTitle("Music AI работает").setContentText("Голосовой помощник и управление плеером активны").setSmallIcon(android.R.drawable.ic_media_play).build()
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

    private fun rounded(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun label(text: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        letterSpacing = 0.01f
    }

    private fun actionButton(text: String, onClick: () -> Unit) = Button(this).apply {
        this.text = text
        textSize = 13f
        isAllCaps = false
        minWidth = 0
        minimumHeight = dp(48)
        includeFontPadding = false
        setTextColor(Color.BLACK)
        background = rounded(yellow, 14)
        setPadding(dp(10), 0, dp(10), 0)
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    private fun showBubble() {
        val bubble = actionButton("♫  MUSIC AI") { showPanel() }.apply {
            textSize = 14f
            background = rounded(yellow, 22)
            elevation = dp(12).toFloat()
        }
        panel = bubble
        wm.addView(bubble, layoutParams(150, 58))
        draggable(bubble)
    }

    private fun showPanel() {
        if (expanded) return
        panel?.let { wm.removeView(it) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = rounded(this@OverlayService.panelBackground, 26)
            elevation = dp(18).toFloat()
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brand = label("MUSIC AI", 17f, yellow)
        top.addView(brand, LinearLayout.LayoutParams(0, dp(42), 1f))
        top.addView(actionButton("Свернуть") { collapse() })
        top.addView(actionButton("Убрать") { stopSelf() })
        val subtitle = label("Управление Яндекс Музыкой", 12f, Color.LTGRAY)
        val response = label(PlayerCommands.currentTrack(this), 14f).apply {
            setPadding(0, dp(14), 0, dp(14))
        }
        responseView = response

        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, dp(4), 0, dp(4)) }
        listOf("⏮" to { PlayerCommands.previous(this@OverlayService) },
            "▶" to { PlayerCommands.play(this@OverlayService) },
            "⏸" to { PlayerCommands.pause(this@OverlayService) },
            "⏭" to { PlayerCommands.next(this@OverlayService) }).forEach { (symbol, action) ->
            controls.addView(actionButton(symbol) { refreshTrack(action()) },
                LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(5) })
        }

        val input = EditText(this).apply {
            hint = "Скажи или напиши команду…"
            setSingleLine(true)
            textSize = 14f
            minimumHeight = dp(52)
            isSingleLine = true
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.LTGRAY)
            background = rounded(Color.rgb(39, 39, 42), 16)
        }
        commandInput = input
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(actionButton("🎙 Голос") { startVoiceInput() },
            LinearLayout.LayoutParams(0, dp(52), 1f).apply { marginEnd = dp(6) })
        row.addView(actionButton("Отправить") {
            response.text = MusicCommandProcessor.execute(this@OverlayService, input.text.toString())
            input.text.clear()
        }, LinearLayout.LayoutParams(0, dp(52), 1f))
        val help = label("⌄  Все доступные команды", 13f, yellow).apply {
            setPadding(dp(4), dp(12), dp(4), dp(8))
            setOnClickListener { response.text = MusicCommandProcessor.availableCommands() }
        }
        val suggestions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("Пауза", "Дальше", "Что играет").forEach { phrase ->
            val chip = TextView(this).apply {
                text = phrase
                textSize = 11f
                setTextColor(yellow)
                setPadding(dp(7), dp(8), dp(7), dp(8))
                background = rounded(surface, 12)
                setOnClickListener {
                    response.text = MusicCommandProcessor.execute(this@OverlayService, phrase)
                }
            }
            suggestions.addView(chip, LinearLayout.LayoutParams(0, dp(38), 1f))
        }

        root.addView(top)
        root.addView(subtitle)
        root.addView(response)
        root.addView(controls)
        root.addView(input)
        root.addView(row)
        root.addView(suggestions)
        root.addView(help)
        val scroller = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            addView(root, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        panel = scroller
        expanded = true
        val screenWidthDp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt()
        val screenHeightDp = (resources.displayMetrics.heightPixels / resources.displayMetrics.density).toInt()
        val panelWidth = minOf(350, screenWidthDp - 24).coerceAtLeast(260)
        val panelHeight = (screenHeightDp * 0.78f).toInt().coerceAtMost(screenHeightDp - 36).coerceAtLeast(300)
        wm.addView(scroller, layoutParams(panelWidth, panelHeight, focusable = true))
        draggable(scroller)
    }

    private fun refreshTrack(success: Boolean) {
        responseView?.text = if (success) PlayerCommands.currentTrack(this)
        else "Плеер не найден. Открой Яндекс Музыку и проверь доступ к уведомлениям."
    }

    private fun startVoiceInput() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Сначала разреши микрофон на главном экране Music AI.", Toast.LENGTH_LONG).show()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "На устройстве нет доступного сервиса распознавания речи.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { responseView?.text = "Слушаю… Говори команду." }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { responseView?.text = "Распознаю речь…" }
                    override fun onError(error: Int) {
                        responseView?.text = "Не удалось распознать речь. Попробуй ещё раз или введи команду."
                        releaseSpeechRecognizer()
                    }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        commandInput?.setText(spoken)
                        responseView?.text = if (spoken.isBlank()) "Не расслышал команду." else "Распознано: «$spoken»"
                        if (spoken.isNotBlank()) {
                            responseView?.postDelayed({
                                responseView?.text = MusicCommandProcessor.execute(this@OverlayService, spoken)
                            }, 650)
                        }
                        releaseSpeechRecognizer()
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            responseView?.text = "Голосовой ввод сейчас недоступен."
            releaseSpeechRecognizer()
        }
    }

    private fun releaseSpeechRecognizer() {
        speechRecognizer?.let { recognizer ->
            try { recognizer.cancel() } catch (_: RuntimeException) { }
            try { recognizer.destroy() } catch (_: RuntimeException) { }
        }
        speechRecognizer = null
    }

    private fun collapse() {
        releaseSpeechRecognizer()
        panel?.let { wm.removeView(it) }
        expanded = false
        commandInput = null
        responseView = null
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
                MotionEvent.ACTION_DOWN -> { sx = lp.x; sy = lp.y; tx = e.rawX; ty = e.rawY; false }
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
        releaseSpeechRecognizer()
        panel?.let { if (it.isAttachedToWindow) wm.removeView(it) }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
