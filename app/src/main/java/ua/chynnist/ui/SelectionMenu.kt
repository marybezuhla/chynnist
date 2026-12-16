package ua.chynnist.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import ua.chynnist.R
import ua.chynnist.text.Citation

/**
 * The menu over text selected in a document: "Copy", "Share" and "Select all". Copied or sent, the text goes
 * as a quote with where it is from: the article and its parts, the document, the edition and a link to the
 * same place on the Rada's site. [quote] makes that text from what was selected.
 */
class SelectionMenu(
    private val view: View,
    private val quote: (String) -> String?,
) : TextToolbar {
    private var mode: ActionMode? = null
    private var rect = Rect.Zero
    private var copy: (() -> Unit)? = null
    private var selectAll: (() -> Unit)? = null

    override var status: TextToolbarStatus = TextToolbarStatus.Hidden
        private set

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?,
    ) {
        this.rect = rect
        copy = onCopyRequested
        selectAll = onSelectAllRequested
        val shown = mode
        if (shown == null) {
            mode = view.startActionMode(callback, ActionMode.TYPE_FLOATING)
            status = TextToolbarStatus.Shown
        } else {
            shown.invalidate()
            shown.invalidateContentRect()
        }
    }

    override fun hide() {
        status = TextToolbarStatus.Hidden
        mode?.finish()
        mode = null
    }

    private val callback = object : ActionMode.Callback2() {
        override fun onCreateActionMode(m: ActionMode, menu: Menu): Boolean = fill(menu)

        override fun onPrepareActionMode(m: ActionMode, menu: Menu): Boolean {
            menu.clear()
            return fill(menu)
        }

        private fun fill(menu: Menu): Boolean {
            if (copy != null) {
                menu.add(0, COPY, 0, android.R.string.copy).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                menu.add(0, SHARE, 1, view.context.getString(R.string.share_send)).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            }
            if (selectAll != null) menu.add(0, SELECT_ALL, 2, android.R.string.selectAll).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            return true
        }

        override fun onActionItemClicked(m: ActionMode, item: MenuItem): Boolean {
            when (item.itemId) {
                COPY -> take(send = false)
                SHARE -> take(send = true)
                SELECT_ALL -> selectAll?.invoke()
                else -> return false
            }
            if (item.itemId != SELECT_ALL) m.finish()
            return true
        }

        override fun onDestroyActionMode(m: ActionMode) {
            mode = null
            status = TextToolbarStatus.Hidden
        }

        override fun onGetContentRect(m: ActionMode, v: View, out: android.graphics.Rect) {
            out.set(rect.left.toInt(), rect.top.toInt(), rect.right.toInt(), rect.bottom.toInt())
        }
    }

    /**
     * The selection is taken the only way the text gives it, through the clipboard. Copied, the quote with its
     * source takes the selection's place there; sent, the clipboard gets back what it had before.
     */
    private fun take(send: Boolean) {
        val context = view.context
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val before = try { clipboard.primaryClip } catch (_: Exception) { null }
        copy?.invoke() ?: return
        val selection = try { clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() } catch (_: Exception) { null }
        // Nothing found to cite: the selection as it is (copy never loses what was selected)
        val text = selection?.let { quote(it) } ?: selection ?: return
        if (send) {
            try {
                if (before != null) clipboard.setPrimaryClip(before) else clipboard.clearPrimaryClip()
            } catch (_: Exception) { /* the quote still goes */ }
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            // A phone without any app to share to: nothing happens rather than a crash
            runCatching { context.startActivity(Intent.createChooser(intent, null)) }
        } else {
            // A quote from a public text: nothing private in the clipboard
            runCatching { clipboard.setPrimaryClip(ClipData.newPlainText(Citation.CLIP_LABEL, text)) }
        }
    }

    private companion object {
        const val COPY = 1
        const val SHARE = 2
        const val SELECT_ALL = 3
    }
}
