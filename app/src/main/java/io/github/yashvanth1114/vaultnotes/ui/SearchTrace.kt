package io.github.yashvanth1114.vaultnotes.ui

import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView

/**
 * Measures search typing speed: time from a key press to the search field showing the letter, and to the results
 * for it showing. OFF unless turned on from a PC: `adb shell setprop log.tag.VNSearchTime DEBUG` (then restart the
 * app); read with `adb logcat -s VNSearchTime`. Logs only times and lengths, never the words searched.
 */
object SearchTrace {
    private const val TAG = "VNSearchTime"
    private val on: Boolean by lazy { Log.isLoggable(TAG, Log.DEBUG) }

    private var lastKeyNanos = 0L
    private var typed: String? = null
    private var typedKeyNanos = 0L
    private var fieldLogged = true
    private var resultsLogged = true

    /** From the activity: when the key was pressed (its event time, so waiting in the input queue is counted). */
    fun key(event: KeyEvent) {
        if (!on || event.action != KeyEvent.ACTION_DOWN) return
        lastKeyNanos = event.eventTime * 1_000_000 // uptime ms, same clock as SystemClock.uptimeNanos
    }

    /** The search text changed to [q] (field's onValueChange). */
    fun typed(q: String) {
        if (!on) return
        val now = SystemClock.uptimeNanos()
        // A key from the last 2 s is what caused this change; otherwise (IME, paste) count from now.
        typedKeyNanos = if (lastKeyNanos > 0 && now - lastKeyNanos < 2_000_000_000L) lastKeyNanos else now
        lastKeyNanos = 0
        typed = q
        fieldLogged = false
        resultsLogged = false
        Log.d(TAG, "key→change ${ms(now - typedKeyNanos)} ms (length ${q.length})")
    }

    private fun ms(n: Long) = "%.1f".format(n / 1e6)

    /** In the search field: logs when the frame showing [value] has been drawn. */
    @Composable
    fun Field(value: String) {
        if (!on) return
        val view = LocalView.current
        SideEffect {
            if (fieldLogged || value != typed) return@SideEffect
            fieldLogged = true
            val start = typedKeyNanos
            view.viewTreeObserver.registerFrameCommitCallback {
                Log.d(TAG, "key→field ${ms(SystemClock.uptimeNanos() - start)} ms (length ${value.length})")
            }
        }
    }

    /** In the list: logs when the frame showing the results worked out for [forQuery] ([count] notes) is drawn. */
    @Composable
    fun Results(forQuery: String, count: Int) {
        if (!on) return
        val view = LocalView.current
        SideEffect {
            if (resultsLogged || forQuery != typed) return@SideEffect
            resultsLogged = true
            val start = typedKeyNanos
            view.viewTreeObserver.registerFrameCommitCallback {
                Log.d(TAG, "key→results ${ms(SystemClock.uptimeNanos() - start)} ms (length ${forQuery.length}, $count notes)")
            }
        }
    }
}
