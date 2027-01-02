package io.github.yashvanth1114.vaultnotes.ui

import android.text.TextUtils
import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import io.github.yashvanth1114.vaultnotes.data.ListOps

/** Tells the keyboard that a new list item starts with a capital letter, also after "• " and in checklists. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun CapitalsInLists(content: @Composable () -> Unit) = InterceptPlatformTextInput(capitals, content)

/**
 * For a text block: Enter on the keyboard puts in the next "2. " (or ends the list) together with the line break.
 *
 * Adding it afterwards, when the changed text arrives, is too late for somebody who types fast: a letter that comes before
 * the next frame is still applied to the text without "2. ", which then loses it, and since the text is not what the
 * keyboard typed, Compose restarts the keyboard, which can swallow a letter. (A real Enter key still goes that way.)
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ListsGoOn(content: @Composable () -> Unit) = InterceptPlatformTextInput(lists, content)

@OptIn(ExperimentalComposeUiApi::class)
private val capitals = interceptor { CapitalsConnection(it) }

@OptIn(ExperimentalComposeUiApi::class)
private val lists = interceptor { ListConnection(it) }

@OptIn(ExperimentalComposeUiApi::class)
private fun interceptor(wrap: (InputConnection) -> InputConnection) = PlatformTextInputInterceptor { request, next ->
    next.startInputMethod(
        PlatformTextInputMethodRequest { info ->
            // Compose leaves initialCapsMode at 0 ("no capital now"), unlike Android's own text fields.
            wrap(request.createInputConnection(info)).also { info.initialCapsMode = it.getCursorCapsMode(info.inputType) }
        },
    )
}

/** Android's rule for sentences knows nothing of "• " and of the invisible character in front of a checklist item. */
private class CapitalsConnection(target: InputConnection) : InputConnectionWrapper(target, false) {
    override fun getCursorCapsMode(reqModes: Int): Int {
        val caps = super.getCursorCapsMode(reqModes)
        if (reqModes and TextUtils.CAP_MODE_SENTENCES == 0 || caps and TextUtils.CAP_MODE_SENTENCES != 0) return caps
        val before = getTextBeforeCursor(40, 0) ?: return caps
        return if (ListOps.startsItem(before, cut = before.length >= 40)) caps or TextUtils.CAP_MODE_SENTENCES else caps
    }
}

private class ListConnection(target: InputConnection) : InputConnectionWrapper(target, false) {
    private var batch = 0
    /** Text was written in the open batch: the field doesn't show it yet. */
    private var written = false
    private var enterTaken = false

    override fun beginBatchEdit(): Boolean { batch++; return super.beginBatchEdit() }

    override fun endBatchEdit(): Boolean {
        if (batch > 0) batch--
        if (batch == 0) written = false
        return super.endBatchEdit()
    }

    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
        if (batch > 0) written = true
        return super.setComposingText(text, newCursorPosition)
    }

    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
        if (text?.length == 1 && text[0] == '\n' && enter()) return true
        if (batch > 0) written = true
        return super.commitText(text, newCursorPosition)
    }

    /** Some keyboards send Enter as a key. */
    override fun sendKeyEvent(event: KeyEvent?): Boolean {
        if (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.hasNoModifiers()) {
            if (event.action == KeyEvent.ACTION_DOWN) {
                enterTaken = enter()
                if (enterTaken) return true
            } else if (enterTaken) {
                enterTaken = false
                return true
            }
        }
        return super.sendKeyEvent(event)
    }

    /** False = this line is no list item: a plain line break. */
    private fun enter(): Boolean {
        if (!getSelectedText(0).isNullOrEmpty()) return false
        val before = getTextBeforeCursor(LINE, 0) ?: return false
        val step = ListOps.enterStep(before, cut = before.length >= LINE, more = written) ?: return false
        beginBatchEdit()
        finishComposingText()
        if (step.delete > 0) super.deleteSurroundingText(step.delete, 0) else super.commitText(step.insert, 1)
        endBatchEdit()
        return true
    }

    private companion object { const val LINE = 2000 }
}
