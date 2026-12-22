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
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sessionmanager.app.data.Session
import java.util.Calendar
import kotlinx.coroutines.delay

/** La hora solo informa: la disponibilidad nunca cambia sola. */
@Composable
fun ResetSection(session: Session, onChange: (Session) -> Unit) {
    val context = LocalContext.current
    val resetAt = session.resetAt
    val now = rememberNow(resetAt)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        when {
            resetAt == null ->
                Text("Sin hora de restablecimiento", style = MaterialTheme.typography.bodySmall)
            resetAt <= now -> {
                Text("Hora alcanzada: ${date(resetAt)}. Comprueba en Claude si ya puedes usar la sesión.")
                Button({ onChange(session.copy(available = true, resetAt = null)) }) {
                    Text("Confirmar disponible")
                }
            }
            else -> {
                Text("Faltan ${remaining(resetAt - now)}", style = MaterialTheme.typography.titleMedium)
                Text("Restablecimiento: ${date(resetAt)}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Row(Modifier.padding(horizontal = 8.dp)) {
        TextButton({ pickDateTime(context, resetAt) { onChange(session.copy(resetAt = it)) } }) {
            Text(if (resetAt == null) "Definir hora" else "Cambiar hora")
        }
        if (resetAt != null)
            TextButton({ onChange(session.copy(resetAt = null)) }) { Text("Quitar hora") }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) onChange(session.copy(notificationsEnabled = true))
        else Toast.makeText(context, "Activa las notificaciones en Ajustes.", Toast.LENGTH_LONG).show()
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Avisarme a esa hora", Modifier.weight(1f))
        Switch(session.notificationsEnabled, { on ->
            if (on && Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(
                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else onChange(session.copy(notificationsEnabled = on))
        })
    }
    if (session.notificationsEnabled &&
        !context.getSystemService(NotificationManager::class.java).areNotificationsEnabled())
        Text("Las notificaciones de la app están desactivadas en Ajustes.",
            Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.error)
}

/** Reloj por segundo, solo con la app visible y mientras falte tiempo. */
@Composable
private fun rememberNow(until: Long?): Long {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now by produceState(System.currentTimeMillis(), until, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = System.currentTimeMillis()
                if (until == null || value >= until) break
                delay(1000 - value % 1000)
            }
        }
    }
    return now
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
