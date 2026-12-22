package com.sessionmanager.app.ui

import android.Manifest
import android.app.DatePickerDialog
import android.app.NotificationManager
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sessionmanager.app.data.Session
import java.util.Calendar
import kotlinx.coroutines.delay

@Composable
fun ResetSection(
    session: Session, clock: State<Long>, blocked: Boolean,
    onChange: (Session) -> Unit, onAskPermission: () -> Unit, onDue: () -> Unit,
) {
    val context = LocalContext.current
    val resetAt = session.resetAt
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        if (resetAt == null) {
            Text("Sin hora de restablecimiento", style = MaterialTheme.typography.bodySmall)
        } else {
            val day = remember(resetAt) { date(resetAt) }
            Countdown(resetAt, clock, onDue)
            Text("Disponible el $day", style = MaterialTheme.typography.bodySmall)
        }
    }
    Row(Modifier.padding(horizontal = 8.dp)) {
        TextButton({
            pickDateTime(context, resetAt) {
                onAskPermission()
                onChange(session.copy(resetAt = it, available = false, notificationsEnabled = true))
            }
        }) { Text(if (resetAt == null) "Definir hora" else "Cambiar hora") }
        if (resetAt != null)
            TextButton({ onChange(session.copy(resetAt = null)) }) { Text("Quitar hora") }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Avisarme a esa hora", Modifier.weight(1f))
        Switch(session.notificationsEnabled, {
            if (it) onAskPermission()
            onChange(session.copy(notificationsEnabled = it))
        })
    }
    if (session.notificationsEnabled && blocked)
        Text("Las notificaciones de la app están desactivadas en Ajustes.",
            Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
}

/** Único lugar que lee el reloj: cada segundo solo se redibuja este texto. */
@Composable
private fun Countdown(resetAt: Long, clock: State<Long>, onDue: () -> Unit) {
    val left = resetAt - clock.value
    if (left <= 0) LaunchedEffect(resetAt) { onDue() }
    Text("Faltan ${remaining(left.coerceAtLeast(0))}", style = MaterialTheme.typography.titleMedium)
}

/** Un solo reloj para toda la pantalla, detenido si la app no está visible. */
@Composable
fun rememberClock(): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(System.currentTimeMillis(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                delay(1000 - value % 1000)
            }
        }
    }
}

@Composable
fun rememberNotificationAsker(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) Toast.makeText(context, "Activa las notificaciones en Ajustes.", Toast.LENGTH_LONG).show()
    }
    return {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
fun rememberNotificationsBlocked(): Boolean {
    val context = LocalContext.current
    var blocked by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        blocked = !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    return blocked
}

private fun pickDateTime(context: Context, current: Long?, onPicked: (Long) -> Unit) {
    val calendar = Calendar.getInstance().apply {
        timeInMillis = maxOf(current ?: 0L, System.currentTimeMillis())
    }
    DatePickerDialog(context, { _, year, month, day ->
        TimePickerDialog(context, { _, hour, minute ->
            calendar.set(year, month, day, hour, minute, 0)
            if (calendar.timeInMillis > System.currentTimeMillis()) onPicked(calendar.timeInMillis)
            else Toast.makeText(context, "Elige una fecha y hora futuras.", Toast.LENGTH_LONG).show()
        }, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE),
            DateFormat.is24HourFormat(context)).show()
    }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
        .apply { datePicker.minDate = System.currentTimeMillis() - 1000 }
        .show()
}

private fun remaining(millis: Long): String {
    val s = (millis + 999) / 1000
    val days = s / 86_400
    val hours = s % 86_400 / 3600
    val minutes = s % 3600 / 60
    return if (days > 0) "$days d $hours h $minutes min" else "$hours h $minutes min ${s % 60} s"
}
