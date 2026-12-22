package com.sessionmanager.app.notifications

import android.app.*
import android.content.*
import android.os.Build
import android.util.Log
import com.sessionmanager.app.MainActivity
import com.sessionmanager.app.SessionApp
import com.sessionmanager.app.data.Session
import kotlinx.coroutines.*

private const val CHANNEL = "reset"

class ResetAlarms(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    // El id de sesión es el requestCode: reprogramar sustituye la alarma anterior.
    private fun alarmIntent(id: Long) = PendingIntent.getBroadcast(
        context, id.toInt(), Intent(context, AlarmReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Se programa aunque el aviso esté apagado: la alarma también pone la sesión en verde. */
    fun schedule(session: Session) {
        val at = session.resetAt
        if (at == null || at <= System.currentTimeMillis()) return alarms.cancel(alarmIntent(session.id))
        notifications.cancel(session.id.toInt())
        val pending = alarmIntent(session.id)
        if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms())
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    fun cancel(id: Long) {
        alarms.cancel(alarmIntent(id))
        notifications.cancel(id.toInt())
    }

    fun show(session: Session) {
        notifications.createNotificationChannel(NotificationChannel(
            CHANNEL, "Horas de restablecimiento", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        notifications.notify(session.id.toInt(), Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Ya disponible: ${session.name}")
            .setContentText("Llegó la hora de restablecimiento que anotaste.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        inBackground(context) { it.repository.applyDueResets() }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        inBackground(context) { it.repository.restoreAlarms() }
}

private fun BroadcastReceiver.inBackground(context: Context, block: suspend (SessionApp) -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        runCatching { block(context.applicationContext as SessionApp) }
            .onFailure { Log.e("ResetAlarms", "Fallo al gestionar avisos", it) }
        result.finish()
    }
}
