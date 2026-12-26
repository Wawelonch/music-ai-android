package com.musicai.assistant

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }
    private fun render() {
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB7A6FF), background = Color(0xFF101018), surface = Color(0xFF1B1B27))) {
                MusicAssistantScreen(
                    overlayAllowed = Settings.canDrawOverlays(this),
                    onRequestOverlay = { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) },
                    onStartOverlay = { if (Settings.canDrawOverlays(this)) startForegroundService(Intent(this, OverlayService::class.java)) },\n                    onRequestMediaAccess = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
            }
        }
    }
}

@Composable
private fun MusicAssistantScreen(overlayAllowed: Boolean, onRequestOverlay: () -> Unit, onStartOverlay: () -> Unit, onRequestMediaAccess: () -> Unit) {
    var message by remember { mutableStateOf("") }
    var messages by remember { mutableStateOf(listOf("Привет! Я Music AI. Управление плеером требует отдельного разрешения на доступ к уведомлениям.")) }
    Column(Modifier.fillMaxSize().background(Color(0xFF101018)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.MusicNote, null, tint = Color(0xFFB7A6FF), modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(10.dp))
            Column {
                Text("Music AI", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text("Твой музыкальный помощник", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(18.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20202D))) {
            Column(Modifier.padding(14.dp)) {
                Text("Плавающая панель", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(if (overlayAllowed) "Разрешение выдано. Можно запустить окно поверх других приложений." else "Сначала разреши отображение поверх других приложений.", color = Color.LightGray)
                Spacer(Modifier.height(10.dp))
                if (!overlayAllowed) Button(onClick = onRequestOverlay) { Text("Разрешить отображение поверх приложений") }
                else Button(onClick = onStartOverlay) { Text("Запустить плавающую панель") }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(messages) { item -> Surface(color = Color(0xFF29283A), shape = RoundedCornerShape(16.dp)) { Text(item, color = Color.White, modifier = Modifier.padding(14.dp)) } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = message, onValueChange = { message = it }, modifier = Modifier.weight(1f), placeholder = { Text("Например: включи спокойный рэп") }, singleLine = true)
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = {
                val text = message.trim()
                if (text.isNotEmpty()) { messages = messages + listOf("Ты: $text", "Music AI: текстовые команды ещё не подключены. Используй кнопки управления в плавающей панели."); message = "" }
            }) { Icon(Icons.Default.Send, contentDescription = "Отправить", tint = Color(0xFFB7A6FF)) }
        }
    }
}
