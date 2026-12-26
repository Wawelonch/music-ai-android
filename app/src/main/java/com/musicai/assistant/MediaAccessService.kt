package com.musicai.assistant

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaAccessService : NotificationListenerService() {
    private lateinit var sessionManager: MediaSessionManager
    private lateinit var sessionListener: MediaSessionManager.OnActiveSessionsChangedListener

    override fun onListenerConnected() {
        super.onListenerConnected()
        sessionManager = getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { sessions ->
            PlayerCommands.attachYandexSession(sessions)
        }
        try {
            sessionManager.addOnActiveSessionsChangedListener(
                sessionListener,
                ComponentName(this, MediaAccessService::class.java),
                Handler(Looper.getMainLooper())
            )
        } catch (_: SecurityException) {
            // Access can be revoked while the service is running.
        }
        PlayerCommands.refresh(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        PlayerCommands.refresh(this)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        PlayerCommands.refresh(this)
    }

    override fun onListenerDisconnected() {
        try {
            if (::sessionManager.isInitialized && ::sessionListener.isInitialized) {
                sessionManager.removeOnActiveSessionsChangedListener(sessionListener)
            }
        } catch (_: RuntimeException) {
        }
        PlayerCommands.clear()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        try {
            if (::sessionManager.isInitialized && ::sessionListener.isInitialized) {
                sessionManager.removeOnActiveSessionsChangedListener(sessionListener)
            }
        } catch (_: RuntimeException) {
        }
        PlayerCommands.clear()
        super.onDestroy()
    }
}

object PlayerCommands {
    @Volatile private var activeController: MediaController? = null

    private fun isYandexMusic(controller: MediaController): Boolean =
        controller.packageName == "ru.yandex.music" || controller.packageName == "com.yandex.music"

    fun attachYandexSession(sessions: List<MediaController>?) {
        activeController = sessions?.firstOrNull(::isYandexMusic)
    }

    fun clear() {
        activeController = null
    }

    fun refresh(context: Context) {
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(context, MediaAccessService::class.java))
            attachYandexSession(sessions)
        } catch (_: SecurityException) {
            activeController = null
        } catch (_: RuntimeException) {
            activeController = null
        }
    }

    fun isConnected(context: Context): Boolean {
        refresh(context)
        return activeController != null
    }

    fun play(context: Context): Boolean = send(context) { it.transportControls.play() }
    fun pause(context: Context): Boolean = send(context) { it.transportControls.pause() }
    fun next(context: Context): Boolean = send(context) { it.transportControls.skipToNext() }
    fun previous(context: Context): Boolean = send(context) { it.transportControls.skipToPrevious() }

    fun currentTrack(context: Context): String {
        refresh(context)
        val metadata = activeController?.metadata ?: return "Открой Яндекс Музыку — подключение произойдёт автоматически"
        val title = metadata.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        return listOf(title, artist).filter { it.isNotBlank() }.joinToString(" — ")
            .ifBlank { "Яндекс Музыка подключена, название трека недоступно" }
    }

    private inline fun send(context: Context, action: (MediaController) -> Unit): Boolean {
        refresh(context)
        val controller = activeController ?: return false
        return try {
            action(controller)
            true
        } catch (_: RuntimeException) {
            false
        }
    }
}
