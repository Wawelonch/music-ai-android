package com.musicai.assistant

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val YandexBlack = Color(0xFF111111)
private val YandexSurface = Color(0xFF202020)
private val YandexSurface2 = Color(0xFF2A2A2A)
private val YandexYellow = Color(0xFFFFCC00)
private val MainText = Color(0xFFF5F5F5)
private val SecondaryText = Color(0xFFAAAAAA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); render() }
    override fun onResume() { super.onResume(); render() }

    private fun render() {
        val overlayAllowed = Settings.canDrawOverlays(this)
        val mediaAllowed = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(packageName) == true
        val microphoneAllowed = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = YandexYellow,
                    onPrimary = Color.Black,
                    background = YandexBlack,
                    surface = YandexSurface,
                    onSurface = MainText
                )
            ) {
                MusicAssistantScreen(
                    overlayAllowed = overlayAllowed,
                    mediaAllowed = mediaAllowed,
                    microphoneAllowed = microphoneAllowed,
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
    Column(
        Modifier.fillMaxSize().background(YandexBlack)
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(13.dp), color = YandexYellow, modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.Black, modifier = Modifier.size(27.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Music AI", color = MainText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Помощник для Яндекс Музыки", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.weight(1f))
            Surface(color = YandexSurface2, shape = CircleShape) {
                Text("BETA", color = YandexYellow, style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
            }
        }

        Spacer(Modifier.height(30.dp))
        Text("ТВОЯ МУЗЫКА. ТВОИ ПРАВИЛА.", color = YandexYellow,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Управляй музыкой\nодним касанием", color = MainText,
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(10.dp))
        Text("Запусти компактную панель поверх Яндекс Музыки — основные кнопки будут всегда под рукой.",
            color = SecondaryText, style = MaterialTheme.typography.bodyLarge)

        Spacer(Modifier.height(24.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = YandexYellow),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Плавающий помощник", color = Color.Black, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(5.dp))
                    Text(if (overlayAllowed && mediaAllowed) "Всё готово к запуску" else "Настрой доступы и запускай", color = Color(0xFF333333))
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onStartOverlay,
                        enabled = overlayAllowed && mediaAllowed,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black, contentColor = Color.White, disabledContainerColor = Color(0xFF555555)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Запустить панель", fontWeight = FontWeight.Bold)
                    }
                }
                Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.Black, modifier = Modifier.size(58.dp))
            }
        }

        Spacer(Modifier.height(26.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = YandexYellow)
            Spacer(Modifier.width(9.dp))
            Text("Настройка доступа", color = MainText, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        AccessCard(
            title = "Отображение поверх приложений",
            description = if (overlayAllowed) "Разрешение включено" else "Нужно для плавающей панели",
            granted = overlayAllowed,
            action = onRequestOverlay,
            buttonText = if (overlayAllowed) "Изменить" else "Разрешить"
        )
        Spacer(Modifier.height(10.dp))
        AccessCard(
            title = "Голосовой ввод",
            description = if (microphoneAllowed) "Микрофон разрешён — можно диктовать команды" else "Нужен для голосовых команд без набора текста",
            granted = microphoneAllowed,
            action = onRequestMicrophone,
            buttonText = if (microphoneAllowed) "Готово" else "Разрешить"
        )
        Spacer(Modifier.height(10.dp))
        AccessCard(
            title = "Доступ к уведомлениям",
            description = if (mediaAllowed) "Доступ включён" else "Нужен для обнаружения плеера и управления треками",
            granted = mediaAllowed,
            action = onRequestMediaAccess,
            buttonText = if (mediaAllowed) "Изменить" else "Разрешить"
        )

        Spacer(Modifier.height(22.dp))
        YandexAccountCard()

        Spacer(Modifier.height(22.dp))
        Text("Что уже работает", color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text("• Пауза, продолжение, остановка, следующий и предыдущий трек\n• Перемотка ±30 секунд, если плеер поддерживает её\n• Перемешивание и повтор, если доступны в медиасеансе\n• Название трека и исполнителя\n• Голосовые команды на русском\n• Передача поиска и музыкальных настроений в Яндекс Музыку",
            color = SecondaryText, style = MaterialTheme.typography.bodyMedium, lineHeight = MaterialTheme.typography.bodyMedium.lineHeight)
        Spacer(Modifier.height(10.dp))
        Text("Доступ к лайкам, истории и содержимому плейлистов требует отдельной авторизованной интеграции с каталогом Яндекс Музыки. Поиск через системную команду зависит от поддержки со стороны самого плеера.",
            color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(20.dp))
        Text("Music AI • Неофициальное приложение-компаньон", color = Color(0xFF777777),
            style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun AccessCard(title: String, description: String, granted: Boolean, action: () -> Unit, buttonText: String) {
    Card(colors = CardDefaults.cardColors(containerColor = YandexSurface), shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = MainText, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text(description, color = SecondaryText, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = action) {
                Text(if (granted) "✓ $buttonText" else buttonText, color = YandexYellow, fontWeight = FontWeight.Bold)
            }
        }
    }
}


@Composable
private fun YandexAccountCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { YandexAccountStore(context) }
    var tokenInput by remember { mutableStateOf("") }
    var connected by remember { mutableStateOf(store.token() != null) }
    var status by remember { mutableStateOf(if (connected) "Токен сохранён на устройстве" else "Аккаунт не подключён") }
    val clientId = YandexAuthConfig.CLIENT_ID
    val configured = clientId.isNotBlank() && clientId != "SET_YANDEX_OAUTH_CLIENT_ID"

    Card(colors = CardDefaults.cardColors(containerColor = YandexSurface), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Аккаунт Яндекс ID", color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(status, color = if (connected) YandexYellow else SecondaryText, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(10.dp))
            if (connected) {
                Text("Токен хранится в зашифрованном хранилище Android Keystore.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    store.clear()
                    tokenInput = ""
                    connected = false
                    status = "Аккаунт отключён; локальный токен удалён"
                }) { Text("Выйти из аккаунта") }
            } else {
                Text("Авторизация выполняется на странице Яндекс OAuth. После подтверждения скопируй access_token со страницы и вставь его сюда. Пароль Яндекса приложение не запрашивает.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    enabled = configured,
                    onClick = {
                        val uri = Uri.parse("https://oauth.yandex.ru/authorize?response_type=token&client_id=" + Uri.encode(clientId))
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (configured) "Войти через Яндекс ID" else "OAuth Client ID ещё не настроен") }
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("OAuth access_token") },
                    placeholder = { Text("Вставь токен из Яндекс OAuth") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        runCatching { store.saveToken(tokenInput) }
                            .onSuccess {
                                connected = true
                                status = "Токен сохранён; проверяю аккаунт…"
                                tokenInput = ""
                                checking = true
                                scope.launch {
                                    store.validateToken().onSuccess { profile = "Аккаунт: " + it.displayName + " (@" + it.login + ")"; status = "Аккаунт подтверждён Яндекс ID" }.onFailure { status = it.message ?: "Ошибка проверки"; profile = null }
                                    checking = false
                                }
                            }
                            .onFailure { status = "Не удалось безопасно сохранить токен" }
                    },
                    enabled = tokenInput.trim().isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = YandexYellow, contentColor = Color.Black)
                ) { Text("Сохранить токен") }
                if (!configured) {
                    Spacer(Modifier.height(8.dp))
                    Text("Для активации входа нужен зарегистрированный OAuth Client ID приложения Music AI. Его нельзя безопасно заменить идентификатором официального приложения Яндекс Музыки.", color = SecondaryText, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
