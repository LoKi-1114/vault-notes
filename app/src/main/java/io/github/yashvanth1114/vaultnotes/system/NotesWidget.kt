package io.github.yashvanth1114.vaultnotes.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import io.github.yashvanth1114.vaultnotes.MainActivity
import io.github.yashvanth1114.vaultnotes.NotesApp
import io.github.yashvanth1114.vaultnotes.R
import kotlin.concurrent.thread

/**
 * Home-screen widget: buttons for a new note / checklist and the latest normal notes (pinned first).
 * Private notes never appear; locked notes show only a visible title.
 */
class NotesWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        thread {
            try { update(context, manager, ids) } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_NEW = "io.github.yashvanth1114.vaultnotes.NEW"
        const val ACTION_NEW_CHECKLIST = "io.github.yashvanth1114.vaultnotes.NEW_CHECKLIST"
        private val ROWS = listOf(
            Triple(R.id.row0, R.id.title0, R.id.text0),
            Triple(R.id.row1, R.id.title1, R.id.text1),
            Triple(R.id.row2, R.id.title2, R.id.text2),
            Triple(R.id.row3, R.id.title3, R.id.text3),
        )

        /** Redraw every widget (call off the main thread after notes change). */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, NotesWidget::class.java))
            if (ids.isNotEmpty()) update(context, manager, ids)
        }

        private fun activity(context: Context, action: String, code: Int, id: Long = -1): PendingIntent =
            PendingIntent.getActivity(
                context, code,
                Intent(context, MainActivity::class.java).setAction(action)
                    .setData(Uri.parse("vaultnotes://widget/$action/$id"))
                    .putExtra(Reminders.EXTRA_ID, id).putExtra(Reminders.EXTRA_VAULT, false)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as NotesApp
            val hideTitles = app.settings.prefs.value.hideLockedTitles
            val notes = runCatching { app.publicStore.recentBriefs(ROWS.size) }.getOrDefault(emptyList())
            val views = RemoteViews(context.packageName, R.layout.widget_notes)
            views.setOnClickPendingIntent(R.id.widget_header, activity(context, Intent.ACTION_MAIN, 1))
            views.setOnClickPendingIntent(R.id.widget_new, activity(context, ACTION_NEW, 2))
            views.setOnClickPendingIntent(R.id.widget_checklist, activity(context, ACTION_NEW_CHECKLIST, 3))
            views.setViewVisibility(R.id.widget_empty, if (notes.isEmpty()) View.VISIBLE else View.GONE)
            ROWS.forEachIndexed { i, (row, title, text) ->
                val n = notes.getOrNull(i)
                if (n == null) {
                    views.setViewVisibility(row, View.GONE)
                    return@forEachIndexed
                }
                views.setViewVisibility(row, View.VISIBLE)
                val t = when {
                    n.locked -> "🔒 " + (if (hideTitles || n.title.isBlank()) "Locked note" else n.title)
                    n.title.isNotBlank() -> n.title
                    else -> n.preview.lineSequence().firstOrNull { it.isNotBlank() } ?: "Empty note"
                }
                views.setTextViewText(title, t)
                val words = if (n.locked) "" else if (n.title.isNotBlank()) n.preview else n.preview.lines().drop(1).joinToString(" ").trim()
                // A note that is only pictures would otherwise show a bare title.
                val preview = if (words.isBlank() && !n.locked && n.hasPictures) "🖼 Picture" else words
                views.setTextViewText(text, preview)
                views.setViewVisibility(text, if (preview.isBlank()) View.GONE else View.VISIBLE)
                views.setOnClickPendingIntent(row, activity(context, Reminders.ACTION_OPEN, 100 + i, n.id))
            }
            manager.updateAppWidget(ids, views)
        }
    }
}
