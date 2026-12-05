package com.cnc.calculator.ui.screens.workshop

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cnc.calculator.timers.WorkshopTimers
import kotlinx.coroutines.delay

@Composable
internal fun WorkshopTimersScreen(isDarkTheme: Boolean) {
    val palette = workshopPalette(isDarkTheme)
    val context = LocalContext.current
    val manager = remember(context) { WorkshopTimers.get(context) }
    val timers by manager.timers.collectAsState()
    var title by rememberSaveable { mutableStateOf("") }
    var hours by rememberSaveable { mutableStateOf("0") }
    var minutes by rememberSaveable { mutableStateOf("5") }
    var seconds by rememberSaveable { mutableStateOf("0") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notificationEnabled by remember { mutableStateOf(manager.notificationsEnabled()) }
    var exactEnabled by remember { mutableStateOf(manager.exactAlarmsEnabled()) }
    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationEnabled = manager.notificationsEnabled()
    }

    LaunchedEffect(manager) {
        manager.ensureChannel()
        manager.restoreAlarms()
        while (true) {
            now = System.currentTimeMillis()
            manager.reconcile()
            notificationEnabled = manager.notificationsEnabled()
            exactEnabled = manager.exactAlarmsEnabled()
            delay(1000 - now % 1000)
        }
    }

    val hh = hours.timerField(99)
    val mm = minutes.timerField(59)
    val ss = seconds.timerField(59)
    val duration = if (hh == null || mm == null || ss == null) 0L else (hh * 3600L + mm * 60L + ss) * 1000L

    EverydayScreen(palette) {
        WsCard(palette) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(50) },
                    label = { Text("Название таймера") },
                    placeholder = { Text("Например, духовка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().clearFocusOnKeyboardDismiss()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WsNumberField("Часы", hours, { hours = it.take(2) }, "ч", palette, Modifier.weight(1f), wholeNumbersOnly = true)
                    WsNumberField("Минуты", minutes, { minutes = it.take(2) }, "мин", palette, Modifier.weight(1f), wholeNumbersOnly = true)
                    WsNumberField("Секунды", seconds, { seconds = it.take(2) }, "с", palette, Modifier.weight(1f), wholeNumbersOnly = true)
                }
                if (hh == null || mm == null || ss == null) EverydayNote("Минуты и секунды должны быть от 0 до 59.", palette)
                Button(
                    onClick = {
                        manager.add(title.trim().ifBlank { "Таймер" }, duration)
                        title = ""
                    },
                    enabled = duration > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Запустить таймер") }
            }
        }

        if (!notificationEnabled || !exactEnabled) {
            WsCard(palette) {
                if (!notificationEnabled) {
                    EverydayNote("Включите уведомления, чтобы узнать об окончании таймера вне приложения.", palette)
                    TextButton(onClick = {
                        if (Build.VERSION.SDK_INT >= 33 &&
                            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .putExtra(Settings.EXTRA_CHANNEL_ID, WorkshopTimers.CHANNEL_ID))
                        }
                    }) { Text("Включить уведомления") }
                }
                if (!exactEnabled) {
                    EverydayNote("Разрешите точные сигналы, чтобы уведомления о таймерах не задерживались в фоне.", palette)
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null))
                        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
                    }) { Text("Разрешить точные сигналы") }
                }
            }
        }

        if (timers.isEmpty()) {
            EverydayNote("Запущенные таймеры появятся здесь.", palette)
        }
        timers.forEach { timer ->
            key(timer.id) {
                WsCard(palette) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(timer.name, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            if (timer.finished) EverydayNote("Время вышло", palette)
                            if (timer.pausedMs > 0) EverydayNote("На паузе", palette)
                        }
                        Text(timer.remaining(now).timerText(), color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { manager.remove(timer) }) { Text("Убрать") }
                        if (timer.endsAt > 0) {
                            TextButton(onClick = { manager.pause(timer) }) { Text("Пауза") }
                        } else {
                            TextButton(onClick = { manager.resumeOrRestart(timer) }) {
                                Text(if (timer.finished) "Повторить" else "Продолжить")
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun String.timerField(maximum: Int): Int? =
    if (isEmpty()) 0 else toIntOrNull()?.takeIf { it in 0..maximum }

private fun Long.timerText(): String {
    val total = (this + 999) / 1000
    val hours = total / 3600
    val minutes = (total / 60 % 60).toString().padStart(2, '0')
    val seconds = (total % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:$minutes:$seconds" else "$minutes:$seconds"
}
