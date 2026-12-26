package com.personal.tracker.timer

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.core.content.edit
import com.personal.tracker.MainActivity
import com.personal.tracker.R
import com.personal.tracker.TrackerApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Rest countdown between sets. Uses an alarm-clock alarm, the only kind Android fires
 * on time with the screen locked, and remembers the end time if the app is closed.
 */
class RestTimer(private val context: Context) {
    private val prefs = context.getSharedPreferences("rest_timer", Context.MODE_PRIVATE)
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val state = MutableStateFlow(prefs.getLong(KEY_END, 0).takeIf { it > System.currentTimeMillis() })

    /** Clock time in milliseconds when the current rest ends, or null when not resting. */
    val endsAt: StateFlow<Long?> = state

    init {
        notifications.createNotificationChannels(
            listOf(
                NotificationChannel(DONE, context.getString(R.string.channel_rest_done), NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 600)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
                // Low importance would hide the countdown on the lock screen, so it is made silent by hand.
                NotificationChannel(RUNNING, context.getString(R.string.channel_rest_running), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                },
            ),
        )
        notifications.deleteNotificationChannel("rest_running")
        // Stopping an app from the phone's settings also deletes its alarms. Setting the same one twice does no harm.
        state.value?.let { alarms.setAlarmClock(AlarmManager.AlarmClockInfo(it, openApp()), alarmIntent()) }
    }

    /** When the current rest began, so a screen can show how much of it is left. */
    val startedAt: Long get() = prefs.getLong(KEY_START, 0)

    fun start(seconds: Int) {
        val now = System.currentTimeMillis()
        prefs.edit { putLong(KEY_START, now) }
        schedule(now + seconds * 1000L)
    }

    fun extend(seconds: Int) {
        state.value?.let { schedule(it + seconds * 1000L) }
    }

    @Synchronized
    private fun schedule(end: Long) {
        prefs.edit(commit = true) { putLong(KEY_END, end) }
        state.value = end
        alarms.setAlarmClock(AlarmManager.AlarmClockInfo(end, openApp()), alarmIntent())
        notifications.cancel(DONE_ID)
        showRunning(end)
    }

    /**
     * Keeps what the notifications say in step with the workout. Remembered, because the alarm may have to start the app.
     * Synchronized with [schedule]: a set can start the countdown just before or just after its successor is known.
     */
    @Synchronized
    fun showNext(next: NextUp?) {
        prefs.edit(commit = true) { if (next == null) remove(KEY_NEXT) else putString(KEY_NEXT, next.toJson()) }
        val shown = notifications.activeNotifications.map { it.id }
        // Never brings back one that was swiped away. One posted this moment may not be listed yet.
        val justStarted = System.currentTimeMillis() - startedAt < 3_000
        state.value?.let { if (RUNNING_ID in shown || justStarted) showRunning(it) }
        if (DONE_ID in shown) if (next == null) notifications.cancel(DONE_ID) else showDone(next)
    }

    /** A set remembered by an older version of the app may not be readable. */
    private fun next() = prefs.getString(KEY_NEXT, null)?.let { runCatching { NextUp.fromJson(it) }.getOrNull() }

    /** Asks to be a live update, which puts the countdown in the status bar and on top of the lock screen. */
    private fun showRunning(end: Long) {
        val next = next()
        notifications.notify(
            RUNNING_ID,
            base(RUNNING).setContentTitle(next?.let { context.getString(R.string.next_up, it.name) } ?: context.getString(R.string.resting))
                .setContentText(next?.text ?: context.getString(R.string.last_set_done))
                .setWhen(end).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
                .addExtras(Bundle().apply { putBoolean(Notification.EXTRA_REQUEST_PROMOTED_ONGOING, true) })
                .logButton(next)
                .addAction(button(R.string.more_rest, RestActionReceiver.EXTEND))
                .addAction(button(R.string.skip_rest, RestActionReceiver.SKIP))
                .setOngoing(true).setTimeoutAfter(end - System.currentTimeMillis()).build(),
        )
    }

    private fun showDone(next: NextUp?) = notifications.notify(
        DONE_ID,
        base(DONE).setContentTitle(next?.let { context.getString(R.string.rest_over_next, it.name) } ?: context.getString(R.string.rest_over)).setContentText(next?.text)
            .logButton(next).setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).build(),
    )

    @Synchronized
    fun cancel() {
        alarms.cancel(alarmIntent())
        clear()
        notifications.cancel(DONE_ID)
    }

    private fun clear() {
        prefs.edit(commit = true) { remove(KEY_END) }
        state.value = null
        notifications.cancel(RUNNING_ID)
    }

    @Synchronized
    internal fun onAlarm() {
        val end = prefs.getLong(KEY_END, 0)
        if (end == 0L) return
        Log.i("RestTimer", "fired ${System.currentTimeMillis() - end} ms after target")
        clear()
        // Nothing to come back for after the last set, so no alarm either.
        if (prefs.contains(KEY_NEXT)) showDone(next())
    }

    private fun Notification.Builder.logButton(next: NextUp?) = apply {
        if (next?.canLog != true) return@apply
        val log = Intent(context, RestActionReceiver::class.java).setAction(RestActionReceiver.LOG).putExtra(RestActionReceiver.SET, next.toJson())
        addAction(Notification.Action.Builder(null, context.getString(R.string.log_set), PendingIntent.getBroadcast(context, 0, log, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
    }

    private fun button(label: Int, action: String) = Notification.Action.Builder(
        null, context.getString(label), PendingIntent.getBroadcast(context, 0, Intent(context, RestActionReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE),
    ).build()

    /** A refreshed notification stays quiet. A new one, after the old was cancelled, still alerts. */
    private fun base(channel: String) = Notification.Builder(context, channel).setOnlyAlertOnce(true)
        .setSmallIcon(R.drawable.ic_workout).setContentIntent(openApp()).setVisibility(Notification.VISIBILITY_PUBLIC)

    private fun openApp() =
        PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

    private fun alarmIntent() =
        PendingIntent.getBroadcast(context, 0, Intent(context, RestAlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)

    private companion object {
        const val KEY_END = "ends_at"
        const val KEY_START = "started_at"
        const val KEY_NEXT = "next"
        const val DONE = "rest_done"
        const val RUNNING = "rest_countdown"
        const val DONE_ID = 1
        const val RUNNING_ID = 2
    }
}

class RestAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) =
        (context.applicationContext as TrackerApplication).restTimer.onAlarm()
}

/** The buttons under the rest notifications. */
class RestActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TrackerApplication
        when (intent.action) {
            EXTEND -> app.restTimer.extend(30)
            SKIP -> app.restTimer.cancel()
            LOG -> {
                val next = NextUp.fromJson(intent.getStringExtra(SET) ?: return)
                val pending = goAsync()
                app.scope.launch { try { app.log(next) } finally { pending.finish() } }
            }
        }
    }

    companion object {
        const val EXTEND = "extend"
        const val SKIP = "skip"
        const val LOG = "log"
        const val SET = "set"
    }
}
