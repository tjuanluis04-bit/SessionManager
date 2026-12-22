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
private const val EXTRA_ID = "sessionId"

class ResetAlarms(private val context: Context) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val shown = context.getSharedPreferences("shown", Context.MODE_PRIVATE)

    // El id de sesión es el requestCode: reprogramar sustituye la alarma anterior.
    private fun alarmIntent(id: Long) = PendingIntent.getBroadcast(
        context, id.toInt(),
        Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun schedule(session: Session, notifyMissed: Boolean = false) {
        val at = session.resetAt
        if (!session.notificationsEnabled || at == null) return cancel(session.id)
        if (at > System.currentTimeMillis()) {
            notifications.cancel(session.id.toInt())
            val pending = alarmIntent(session.id)
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms())
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
        } else if (notifyMissed) show(session)
    }

    fun cancel(id: Long) {
        alarms.cancel(alarmIntent(id))
        notifications.cancel(id.toInt())
    }

    /** Avisa una sola vez por cada hora definida. */
    fun show(session: Session) {
        val at = session.resetAt ?: return
        if (!session.notificationsEnabled || shown.getLong("${session.id}", 0) == at) return
        notifications.createNotificationChannel(NotificationChannel(
            CHANNEL, "Horas de restablecimiento", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Hora alcanzada: ${session.name}")
            .setContentText("Comprueba en Claude si ya puedes usarla.")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        notifications.notify(session.id.toInt(), notification)
        if (notifications.areNotificationsEnabled())
            shown.edit().putLong("${session.id}", at).apply()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = inBackground(context) { app ->
        // Se relee la base: la sesión pudo cambiar o borrarse.
        app.repository.find(intent.getLongExtra(EXTRA_ID, 0))
            ?.takeIf { (it.resetAt ?: Long.MAX_VALUE) <= System.currentTimeMillis() + 60_000 }
            ?.let(app.alarms::show)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = inBackground(context) {
        it.repository.restoreAlarms(notifyMissed = true)
    }
}

private fun BroadcastReceiver.inBackground(context: Context, block: suspend (SessionApp) -> Unit) {
    val result = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        runCatching { block(context.applicationContext as SessionApp) }
            .onFailure { Log.e("ResetAlarms", "Fallo al gestionar avisos", it) }
        result.finish()
    }
}
