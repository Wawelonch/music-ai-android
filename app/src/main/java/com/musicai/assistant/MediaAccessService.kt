package com.musicai.assistant

import android.content.Context
import android.content.Intent
import android.app.SearchManager
import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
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
        sessionListener = MediaSessionManager.OnActiveSessionsChangedListener { PlayerCommands.attachYandexSession(it) }
        try {
            sessionManager.addOnActiveSessionsChangedListener(sessionListener, ComponentName(this, MediaAccessService::class.java), Handler(Looper.getMainLooper()))
        } catch (_: SecurityException) { }
        PlayerCommands.refresh(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) { PlayerCommands.refresh(this) }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { PlayerCommands.refresh(this) }

    override fun onListenerDisconnected() {
        removeListener()
        PlayerCommands.clear()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        removeListener()
        PlayerCommands.clear()
        super.onDestroy()
    }

    private fun removeListener() {
        try {
            if (::sessionManager.isInitialized && ::sessionListener.isInitialized) sessionManager.removeOnActiveSessionsChangedListener(sessionListener)
        } catch (_: RuntimeException) { }
    }
}

object PlayerCommands {
    @Volatile private var activeController: MediaController? = null
    private fun isYandexMusic(c: MediaController) = c.packageName == "ru.yandex.music" || c.packageName == "com.yandex.music"
    fun attachYandexSession(sessions: List<MediaController>?) { activeController = sessions?.firstOrNull(::isYandexMusic) }
    fun clear() { activeController = null }

    fun refresh(context: Context) {
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            attachYandexSession(manager.getActiveSessions(ComponentName(context, MediaAccessService::class.java)))
        } catch (_: SecurityException) { activeController = null }
        catch (_: RuntimeException) { activeController = null }
    }

    fun isConnected(context: Context): Boolean { refresh(context); return activeController != null }
    fun play(context: Context) = send(context, PlaybackState.ACTION_PLAY) { it.transportControls.play() }
    fun pause(context: Context) = send(context, PlaybackState.ACTION_PAUSE) { it.transportControls.pause() }
    fun stop(context: Context) = send(context, PlaybackState.ACTION_STOP) { it.transportControls.stop() }
    fun next(context: Context) = send(context, PlaybackState.ACTION_SKIP_TO_NEXT) { it.transportControls.skipToNext() }
    fun previous(context: Context) = send(context, PlaybackState.ACTION_SKIP_TO_PREVIOUS) { it.transportControls.skipToPrevious() }

    fun seekBy(context: Context, deltaMs: Long): Boolean {
        refresh(context)
        val c = activeController ?: return false
        val state = c.playbackState ?: return false
        val duration = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: Long.MAX_VALUE
        if (state.position < 0 || state.actions and PlaybackState.ACTION_SEEK_TO == 0L) return false
        val target = (state.position + deltaMs).coerceAtLeast(0L).let { if (duration > 0) it.coerceAtMost(duration) else it }
        return try { c.transportControls.seekTo(target); true } catch (_: RuntimeException) { false }
    }

    fun toggleShuffle(context: Context): Boolean {
        refresh(context)
        val c = activeController ?: return false
        val state = c.playbackState ?: return false
        if (state.actions and PlaybackState.ACTION_SET_SHUFFLE_MODE == 0L) return false
        val enabled = state.shuffleMode == PlaybackState.SHUFFLE_MODE_NONE
        return try { c.transportControls.setShuffleMode(if (enabled) PlaybackState.SHUFFLE_MODE_ALL else PlaybackState.SHUFFLE_MODE_NONE); true } catch (_: RuntimeException) { false }
    }

    fun cycleRepeat(context: Context): Boolean {
        refresh(context)
        val c = activeController ?: return false
        val state = c.playbackState ?: return false
        if (state.actions and PlaybackState.ACTION_SET_REPEAT_MODE == 0L) return false
        val next = when (state.repeatMode) {
            PlaybackState.REPEAT_MODE_NONE -> PlaybackState.REPEAT_MODE_ALL
            PlaybackState.REPEAT_MODE_ALL -> PlaybackState.REPEAT_MODE_ONE
            else -> PlaybackState.REPEAT_MODE_NONE
        }
        return try { c.transportControls.setRepeatMode(next); true } catch (_: RuntimeException) { false }
    }

    fun searchAndPlay(context: Context, query: String): Boolean {
        val clean = query.trim()
        if (clean.isBlank()) return false
        return try {
            val packages = listOf("ru.yandex.music", "com.yandex.music")
            for (packageName in packages) {
                val intent = Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH").apply {
                    setPackage(packageName)
                    putExtra(SearchManager.QUERY, clean)
                    putExtra("android.intent.extra.focus", "vnd.android.cursor.item/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return true
                }
            }
            false
        } catch (_: RuntimeException) { false }
    }

    fun currentTrack(context: Context): String {
        refresh(context)
        val metadata = activeController?.metadata ?: return "Открой Яндекс Музыку — подключение произойдёт автоматически"
        val title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        return listOf(title, artist).filter { it.isNotBlank() }.joinToString(" — ").ifBlank { "Яндекс Музыка подключена, название трека недоступно" }
    }

    private inline fun send(context: Context, requiredAction: Long, action: (MediaController) -> Unit): Boolean {
        refresh(context)
        val c = activeController ?: return false
        val state = c.playbackState ?: return false
        if (state.actions and requiredAction == 0L) return false
        return try { action(c); true } catch (_: RuntimeException) { false }
    }
}
