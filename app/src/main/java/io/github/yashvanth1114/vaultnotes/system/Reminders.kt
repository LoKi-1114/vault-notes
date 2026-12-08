package io.github.yashvanth1114.vaultnotes.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import io.github.yashvanth1114.vaultnotes.MainActivity
import io.github.yashvanth1114.vaultnotes.NotesApp
import io.github.yashvanth1114.vaultnotes.R
import kotlin.concurrent.thread

/**
 * Note reminders: an alarm per note, a notification when it fires. Notifications never show private
 * content: a private note's says only "Private note", a locked note's shows its title only if titles are visible.
 */
object Reminders {
    private const val CHANNEL = "reminders"
    const val ACTION_OPEN = "io.github.yashvanth1114.vaultnotes.OPEN"
    const val EXTRA_ID = "note_id"
    const val EXTRA_VAULT = "vault"

    private fun data(vault: Boolean, id: Long) = Uri.parse("vaultnotes://reminder/${if (vault) "p" else "n"}/$id")

    private fun alarmIntent(ctx: Context, vault: Boolean, id: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, 0,
            Intent(ctx, ReminderReceiver::class.java).setData(data(vault, id))
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_VAULT, vault),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Exact alarms need a special permission from Android 12 on (always allowed before). */
    fun canBeExact(ctx: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun schedule(ctx: Context, vault: Boolean, id: Long, time: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = alarmIntent(ctx, vault, id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        if (canBeExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        else am.setWindow(AlarmManager.RTC_WAKEUP, time, 5 * 60_000L, pi)
    }

    fun cancel(ctx: Context, vault: Boolean, id: Long) {
        alarmIntent(ctx, vault, id, PendingIntent.FLAG_NO_CREATE)?.let {
            ctx.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }

    /** Schedule (or cancel) after a note was saved. */
    fun sync(ctx: Context, vault: Boolean, id: Long, time: Long?, deleted: Boolean) {
        if (time != null && !deleted && time > System.currentTimeMillis()) schedule(ctx, vault, id, time)
        else cancel(ctx, vault, id)
    }

    /** After a reboot or an app update alarms are gone: set them again. */
    fun rescheduleAll(ctx: Context) {
        val app = ctx.applicationContext as NotesApp
        val now = System.currentTimeMillis()
        runCatching { app.publicStore.pendingReminders(now).forEach { schedule(ctx, false, it.id, it.reminder!!) } }
        runCatching { app.vaultStore.pendingReminders(now).forEach { (id, t) -> schedule(ctx, true, id, t) } }
    }

    fun openIntent(ctx: Context, vault: Boolean, id: Long): PendingIntent =
        PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).setAction(ACTION_OPEN).setData(data(vault, id))
                .putExtra(EXTRA_ID, id).putExtra(EXTRA_VAULT, vault)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    internal fun notify(ctx: Context, vault: Boolean, id: Long) {
        val app = ctx.applicationContext as NotesApp
        val (title, text) = if (vault) {
            runCatching { app.vaultStore.setReminder(id, null) }
            "Private note" to "Reminder · tap to open (fingerprint needed)"
        } else {
            val b = app.publicStore.brief(id) ?: return
            app.publicStore.setReminder(id, null)
            when {
                b.locked -> b.title.ifBlank { "Locked note" } to "Reminder · tap to open (fingerprint needed)"
                else -> b.title.ifBlank { b.preview.lineSequence().firstOrNull() ?: "Note" } to
                    (if (b.title.isBlank()) "Reminder" else b.preview.ifBlank { "Reminder" })
            }
        }
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_HIGH))
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(if (vault) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openIntent(ctx, vault, id))
            .build()
        if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
            try {
                nm.notify(data(vault, id).toString().hashCode(), n)
            } catch (e: SecurityException) {
                // notification permission withdrawn
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1)
        if (id < 0) return
        val vault = intent.getBooleanExtra(Reminders.EXTRA_VAULT, false)
        val pending = goAsync()
        thread {
            try {
                Reminders.notify(context, vault, id)
                NotesWidget.refresh(context)
            } finally {
                pending.finish()
            }
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        thread {
            try {
                Reminders.rescheduleAll(context)
            } finally {
                pending.finish()
            }
        }
    }
}
