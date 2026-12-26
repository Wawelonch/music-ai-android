package com.musicai.assistant

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService

class MediaAccessService : NotificationListenerService() {
    override fun onListenerConnected() {
        super.onListenerConnected()
        PlayerCommands.refresh(this)
    }

    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?) {
        PlayerCommands.refresh(this)
    }

    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification?) {
        PlayerCommands.refresh(this)
    }
}

object PlayerCommands {
    @Volatile private var activeController: MediaController? = null

    fun refresh(context: Context) {
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            val sessions = manager.getActiveSessions(ComponentName(context, MediaAccessService::class.java))
            val preferred = sessions.firstOrNull {
                it.packageName == "ru.yandex.music" || it.packageName == "com.yandex.music"
            }
            activeController = preferred ?: sessions.firstOrNull()
        } catch (_: SecurityException) {
            activeController = null
        } catch (_: RuntimeException) {
            activeController = null
        }
    }

    fun play(context: Context): Boolean = send(context) { it.transportControls.play() }
    fun pause(context: Context): Boolean = send(context) { it.transportControls.pause() }
    fun next(context: Context): Boolean = send(context) { it.transportControls.skipToNext() }
    fun previous(context: Context): Boolean = send(context) { it.transportControls.skipToPrevious() }

    fun currentTrack(context: Context): String {
        refresh(context)
        val metadata = activeController?.metadata ?: return "Плеер не найден"
        val title = metadata.getString(android.media.MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        return listOf(title, artist).filter { it.isNotBlank() }.joinToString(" — ")
            .ifBlank { "Название трека недоступно" }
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
