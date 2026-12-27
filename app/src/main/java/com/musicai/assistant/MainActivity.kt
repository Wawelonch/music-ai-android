package com.musicai.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val YandexBlack = Color(0xFF090909)
private val YandexSurface = Color(0xFF191919)
private val YandexSurface2 = Color(0xFF242424)
private val YandexYellow = Color(0xFFFFD400)
private val MainText = Color(0xFFF7F7F7)
private val SecondaryText = Color(0xFFA6A6A6)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        val overlayAllowed = Settings.canDrawOverlays(this)
        val mediaAllowed = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        val microphoneAllowed = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = YandexYellow, onPrimary = Color.Black, background = YandexBlack, surface = YandexSurface, onSurface = MainText)) {
                MusicAssistantScreen(
                    overlayAllowed, mediaAllowed, microphoneAllowed,
                    onRequestMicrophone = { ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 701) },
                    onRequestOverlay = { startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) },
                    onRequestMediaAccess = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    onStartOverlay = { if (Settings.canDrawOverlays(this)) startForegroundService(Intent(this, OverlayService::class.java)) }
                )
            }
        }
    }
}

@Composable
private fun MusicAssistantScreen(
    overlayAllowed: Boolean,
    mediaAllowed: Boolean,
    microphoneAllowed: Boolean,
    onRequestMicrophone: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestMediaAccess: () -> Unit,
    onStartOverlay: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "yandex-glow")
    val phase by transition.animateFloat(initialValue = 0f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(3200), RepeatMode.Reverse), label = "gradient-phase")
    val heroBrush = Brush.linearGradient(
        colors = listOf(Color(0xFFFFE66D), Color(0xFFFFD400), Color(0xFFFFA800), Color(0xFFFFE66D)),
        start = androidx.compose.ui.geometry.Offset(phase * 900f, 0f),
        end = androidx.compose.ui.geometry.Offset(900f - phase * 450f, 700f)
    )
    Column(
        Modifier.fillMaxSize().background(YandexBlack).verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(YandexYellow), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.MusicNote, null, tint = Color.Black, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Music AI", color = MainText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Твой музыкальный помощник", color = SecondaryText, style = MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.clip(CircleShape).background(YandexSurface2).padding(horizontal = 12.dp, vertical = 7.dp)) {
                Text("BETA", color = YandexYellow, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(heroBrush).padding(22.dp)) {
            Text("МУЗЫКА — В ТВОЁМ РИТМЕ", color = Color(0xFF302500), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black)
            Spacer(Modifier.height(12.dp))
            Text("Управляй\nмузыкой голосом", color = Color(0xFF171300), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, lineHeight = MaterialTheme.typography.headlineLarge.lineHeight)
            Spacer(Modifier.height(8.dp))
            Text("Команды, быстрые действия и помощник поверх Яндекс Музыки.", color = Color(0xFF403600), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onStartOverlay, enabled = overlayAllowed && mediaAllowed,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF171717), contentColor = Color.White, disabledContainerColor = Color(0xFF5C552F), disabledContentColor = Color(0xFFBDB69B))
            ) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(23.dp))
                Spacer(Modifier.width(8.dp))
                Text("Запустить помощника", fontWeight = FontWeight.Bold)
            }
            if (!overlayAllowed || !mediaAllowed) {
                Spacer(Modifier.height(9.dp))
                Text("Сначала включи необходимые разрешения ниже", color = Color(0xFF51451A), style = MaterialTheme.typography.labelSmall)
            }
        }

        SectionTitle("Подключение", "Разрешения для работы помощника")
        AccessCard("Плавающее окно", "Показывать панель поверх Яндекс Музыки", overlayAllowed, "Настроить", onRequestOverlay, Icons.Default.Tune)
        AccessCard("Управление плеером", "Обнаружение активного медиасеанса", mediaAllowed, "Настроить", onRequestMediaAccess, Icons.Default.MusicNote)
        AccessCard("Голосовые команды", "Распознавание русской речи", microphoneAllowed, "Настроить", onRequestMicrophone, Icons.Default.Mic)

        SectionTitle("Аккаунт", "Подключение Яндекс ID")
        YandexAccountCard()

        SectionTitle("Возможности", "Команды и управление")
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(YandexSurface).padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureLine("Пауза, продолжение, следующий и предыдущий трек")
            FeatureLine("Перемотка на 30 секунд, если доступна в плеере")
            FeatureLine("Название текущего трека и исполнителя")
            FeatureLine("Голосовые команды и передача поискового запроса")
            Text("Доступ к лайкам, истории и плейлистам требует отдельной интеграции с музыкальным каталогом.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Text("Music AI · Неофициальное приложение-компаньон", color = Color(0xFF707070), style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = MainText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun AccessCard(title: String, description: String, granted: Boolean, buttonText: String, action: () -> Unit, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(YandexSurface).padding(start = 15.dp, end = 10.dp, top = 13.dp, bottom = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(YandexSurface2), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = YandexYellow, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MainText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.width(8.dp))
        Button(onClick = action, modifier = Modifier.height(44.dp), contentPadding = PaddingValues(horizontal = 13.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = if (granted) YandexSurface2 else YandexYellow, contentColor = if (granted) YandexYellow else Color.Black)) {
            Text(if (granted) "Готово" else buttonText, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FeatureLine(text: String) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Default.CheckCircle, null, tint = YandexYellow, modifier = Modifier.size(18.dp))
        Text(text, color = MainText, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun YandexAccountCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { YandexAccountStore(context) }
    val scope = rememberCoroutineScope()
    var tokenInput by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(store.token() != null) }
    var status by remember { mutableStateOf(if (connected) "Токен сохранён · проверь подключение" else "Аккаунт не подключён") }
    var profile by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    val clientId = YandexAuthConfig.CLIENT_ID
    val configured = clientId.isNotBlank() && clientId != "SET_YANDEX_OAUTH_CLIENT_ID"
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(YandexSurface).padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(YandexSurface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Lock, null, tint = YandexYellow)
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Яндекс ID", color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(status, color = if (connected) YandexYellow else SecondaryText, style = MaterialTheme.typography.bodySmall)
            }
        }
        profile?.let { Text(it, color = MainText, style = MaterialTheme.typography.bodyMedium) }
        if (connected) {
            OutlinedButton(onClick = {
                store.clear(); connected = false; profile = null; status = "Аккаунт отключён"
            }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(15.dp)) { Text("Выйти из аккаунта", color = YandexYellow) }
            Button(onClick = {
                checking = true
                scope.launch {
                    store.validateToken().onSuccess { profile = "Аккаунт: ${it.displayName} (@${it.login})"; status = "Аккаунт подтверждён" }
                        .onFailure { status = it.message ?: "Не удалось проверить токен"; profile = null }
                    checking = false
                }
            }, enabled = !checking, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = YandexYellow, contentColor = Color.Black)) {
                Text(if (checking) "Проверка…" else "Проверить подключение", fontWeight = FontWeight.Bold)
            }
        } else {
            Text("Вход открывается на стороне Яндекса. Не вводи пароль в Music AI.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(
                enabled = configured,
                onClick = {
                    val uri = Uri.parse("https://oauth.yandex.ru/authorize?response_type=token&client_id=" + Uri.encode(clientId))
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                },
                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp)
            ) { Text(if (configured) "Войти через Яндекс ID" else "Нужен OAuth Client ID", color = YandexYellow, fontWeight = FontWeight.Bold) }
            OutlinedTextField(
                value = tokenInput, onValueChange = { tokenInput = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("OAuth access_token") },
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(15.dp)
            )
            Button(
                onClick = {
                    runCatching { store.saveToken(tokenInput) }.onSuccess {
                        connected = true; status = "Проверяю токен…"; tokenInput = ""; checking = true
                        scope.launch {
                            store.validateToken().onSuccess { profile = "Аккаунт: ${it.displayName} (@${it.login})"; status = "Аккаунт подтверждён" }
                                .onFailure { connected = false; status = it.message ?: "Ошибка проверки"; profile = null; store.clear() }
                            checking = false
                        }
                    }.onFailure { status = "Не удалось сохранить токен" }
                },
                enabled = tokenInput.isNotBlank() && !checking,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = YandexYellow, contentColor = Color.Black)
            ) { Text(if (checking) "Проверка…" else "Сохранить и проверить", fontWeight = FontWeight.Bold) }
            if (!configured) Text("Для активации OAuth нужен Client ID, зарегистрированный для Music AI.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
    }
}
