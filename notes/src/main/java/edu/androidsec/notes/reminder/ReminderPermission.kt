package edu.androidsec.notes.reminder

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * TODO(ipc-2): разрешение на уведомления.
 *
 * Лекция 5, блок «Runtime-разрешения: rationale, отказ, повторный отказ»;
 * проверяется шагом 3 чек-листа.
 *
 * Функция должна возвращать лямбду «запросить разрешение и, если оно есть, выполнить [onGranted]».
 * Правила:
 * - разрешение запрашивается только в момент, когда оно понадобилось (нажата кнопка «Напомнить»),
 *   а не при запуске приложения;
 * - до Android 13 (API 33) разрешения `POST_NOTIFICATIONS` не существует: сразу [onGranted];
 * - если система советует объяснить (`shouldShowRequestPermissionRationale`), сначала показать
 *   объяснение (например, `AlertDialog`), затем системный диалог;
 * - после отказа приложение продолжает работать (сообщение, без падения);
 * - после повторного отказа система больше не спрашивает: предложить открыть настройки
 *   (`Settings.ACTION_APP_NOTIFICATION_SETTINGS`).
 *
 * Пригодятся `rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission())`
 * и строки `permission_*` из `res/values/strings.xml`.
 * Не забудьте `<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>` (ipc-1).
 *
 */
@Composable
fun rememberNotificationPermission(onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    var showRationaleDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    // Лаунчер для системного диалога
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onGranted()
        } else {
            // Если отказали, проверяем, не заблокировал ли пользователь навсегда
            val activity = context as? android.app.Activity
            if (activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                showSettingsDialog = true
            } else {
                Toast.makeText(context, "Без разрешения напоминания не будут показаны", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val requestPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (context.hasNotificationPermission()) {
                onGranted()
            } else {
                val activity = context as? android.app.Activity
                if (activity != null && activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    showRationaleDialog = true
                } else {
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            onGranted()
        }
    }

    // Диалог с объяснением (Rationale)
    if (showRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showRationaleDialog = false },
            title = { Text("Зачем нужно разрешение?") },
            text = { Text("Разрешение на уведомления нужно для того, чтобы напоминать вам о заметках.") },
            confirmButton = {
                TextButton(onClick = {
                    showRationaleDialog = false
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) {
                    Text("Понятно")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRationaleDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    // Диалог с предложением зайти в настройки
    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text("Уведомления отключены") },
            text = { Text("Вы отклонили разрешение. Включите уведомления в настройках приложения, чтобы получать напоминания.") },
            confirmButton = {
                TextButton(onClick = {
                    showSettingsDialog = false
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }) {
                    Text("Настройки")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSettingsDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    return requestPermission
}

/** Есть ли у приложения право показывать уведомления (до API 33 — всегда). */
fun Context.hasNotificationPermission(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
