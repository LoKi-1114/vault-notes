package io.github.yashvanth1114.vaultnotes.ui

import android.content.Context
import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import io.github.yashvanth1114.vaultnotes.share.RichText
import io.github.yashvanth1114.vaultnotes.share.TextImport
import android.provider.OpenableColumns
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yashvanth1114.vaultnotes.NotesApp
import io.github.yashvanth1114.vaultnotes.data.Search
import io.github.yashvanth1114.vaultnotes.data.SearchCache
import io.github.yashvanth1114.vaultnotes.data.searchFor
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.ImageStore
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.ListFilter
import io.github.yashvanth1114.vaultnotes.data.NoteLinks
import io.github.yashvanth1114.vaultnotes.data.Sections
import io.github.yashvanth1114.vaultnotes.data.TextWipe
import io.github.yashvanth1114.vaultnotes.data.WebNames
import io.github.yashvanth1114.vaultnotes.data.NoteRef
import io.github.yashvanth1114.vaultnotes.data.Prefs
import io.github.yashvanth1114.vaultnotes.data.PublicStore
import io.github.yashvanth1114.vaultnotes.data.matches
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import io.github.yashvanth1114.vaultnotes.data.SortOrder
import io.github.yashvanth1114.vaultnotes.security.AuthResult
import io.github.yashvanth1114.vaultnotes.security.Authenticator
import io.github.yashvanth1114.vaultnotes.security.Crypto
import io.github.yashvanth1114.vaultnotes.security.KeyLostException
import io.github.yashvanth1114.vaultnotes.security.Recovery
import io.github.yashvanth1114.vaultnotes.security.Space
import io.github.yashvanth1114.vaultnotes.security.WrongPasswordException
import io.github.yashvanth1114.vaultnotes.share.BackupFile
import io.github.yashvanth1114.vaultnotes.share.Exporter
import io.github.yashvanth1114.vaultnotes.share.ShareFormat
import io.github.yashvanth1114.vaultnotes.system.NotesWidget
import io.github.yashvanth1114.vaultnotes.system.Reminders
import io.github.yashvanth1114.vaultnotes.system.WebOpen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import javax.crypto.SecretKey

sealed interface Screen {
    data object Home : Screen
    data object Vault : Screen
    data class Trash(val vault: Boolean) : Screen
    data class Wipe(val vault: Boolean) : Screen
    data object Editor : Screen
    data object Settings : Screen
}

/** Where a notes list is scrolled to, kept while a note is open so Back returns to the same place. */
class ListPosition {
    val grid = androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState()
    /** The same for search results, so a search never moves the whole list. */
    val searchGrid = androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState()
    /** The search the list was last shown with (null = not shown yet). */
    var query: String? = null
}

data class UiMessage(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

/** The note open in the editor. [note] is the live draft; it is saved shortly after each change. */
class EditorSession(val vault: Boolean, initial: Note, var lockKey: SecretKey?) {
    var note by mutableStateOf(initial)
    internal var lastSaved: Note? = if (initial.id != 0L) initial else null
    val isNew = initial.id == 0L
    /** Opened from the search results with this query: the editor scrolls to the match and flashes it once. */
    var jumpTo: String? = null
    /** Opened by tapping a linked name: go to that place and mark it for a moment (the link, the name). */
    var linkedFrom: Pair<NoteRef, String>? = null
    /** Where to scroll to: coming back from a linked note, or (set when leaving) for coming back later. */
    var scroll: Int? = null
    /** The filter by lists that is on, kept for coming back from a linked note. */
    var filter: ListFilter.Choice? = null
}

/** What was found for a name: [match] null = it is linked already. [note] = the note it leads (or may lead) to. */
class NameMatch(val match: NoteLinks.Match?, val note: Note?)

/** A note to link to, with what its row shows for the search. */
class LinkCandidate(val note: Note, val match: Search.CardMatch?)

/** How long a search waits for the next letter. */
private const val SEARCH_WAIT = 80L

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NotesApp
    private val publicStore = app.publicStore
    private val vaultStore = app.vaultStore
    private val settings = app.settings
    val prefs: StateFlow<Prefs> = settings.prefs
    private val keysDir = Crypto.keysDir(app)
    val listPosition = ListPosition()
    val vaultListPosition = ListPosition()

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    val stack = mutableStateListOf<Screen>(Screen.Home)

    // ---- normal notes
    var query by mutableStateOf("")
        private set
    var folder by mutableStateOf<String?>(null)
        private set
    var notes by mutableStateOf<List<Note>>(emptyList())
        private set
    /** For each listed note while searching: what its card highlights (worked out in the background). */
    var noteMatches by mutableStateOf<Map<Long, Search.CardMatch>>(emptyMap())
        private set
    /** The search [notes] were worked out for. */
    var notesQuery by mutableStateOf("")
        private set
    var folders by mutableStateOf<List<String>>(emptyList())
        private set
    var trash by mutableStateOf<List<Note>>(emptyList())
        private set
    var loaded by mutableStateOf(false)
        private set

    // ---- private notes (only in memory while unlocked)
    private var vaultKey: SecretKey? = null
    var vaultOpen by mutableStateOf(false)
        private set
    var vaultQuery by mutableStateOf("")
        private set
    private var vaultFolderState by mutableStateOf<String?>(null)
    var vaultFolder: String?
        get() = vaultFolderState
        private set(v) { vaultFolderState = v; if (vaultOpen) refreshVault() }
    private var vaultAllState by mutableStateOf<List<Note>>(emptyList())
    /** Every private note (decrypted, in memory only while unlocked). Setting it re-works the list in the background. */
    private var vaultAll: List<Note>
        get() = vaultAllState
        set(v) { vaultAllState = v; if (vaultOpen) refreshVault() }
    private var vaultFolderList by mutableStateOf<List<String>>(emptyList())

    /** Private notes on screen (sort, folder, search) and what their cards highlight: worked out by [refreshVault]. */
    var vaultList by mutableStateOf(ListView(emptyList(), emptyMap(), ""))
        private set
    private var vaultJob: Job? = null

    /**
     * Works out [vaultList] in the background, like [refresh] does for normal notes (sorting and searching long notes
     * on the screen's thread made typing in the search bar lag). [wait]: a letter was typed, wait [SEARCH_WAIT] for the next.
     */
    private fun refreshVault(wait: Boolean = false) {
        vaultJob?.cancel()
        val all = vaultAll
        val sort = prefs.value.vaultSort
        val f = vaultFolder
        val q = vaultQuery
        vaultJob = viewModelScope.launch {
            if (wait) delay(SEARCH_WAIT)
            val view = withContext(Dispatchers.Default) { vaultView(all, sort, f, q) { ensureActive() } }
            if (vaultOpen) vaultList = view
        }
    }

    /** Private notes to show for [sort], [folder] and [query], with what each card highlights. Not on the screen's thread. */
    private fun vaultView(all: List<Note>, sort: SortOrder, folder: String?, query: String, check: () -> Unit = {}): ListView {
        try {
            val shown = all.filter { it.deleted == null && (folder == null || it.folder == folder) }
                .sortedFor(sort).searchFor(query, vaultSearchCache, check)
            return ListView(shown, cardMatches(shown, query, vaultSearchCache, check), query)
        } finally {
            // Private notes were locked while this ran (also when [check] stopped it): don't leave their text in the search cache.
            if (!vaultOpen) vaultSearchCache.clear()
        }
    }

    class ListView(val notes: List<Note>, val matches: Map<Long, Search.CardMatch>, val query: String)

    private fun cardMatches(list: List<Note>, query: String, cache: SearchCache, check: () -> Unit = {}): Map<Long, Search.CardMatch> {
        val q = Search.parse(query)
        if (q.isEmpty) return emptyMap()
        return list.associate { check(); it.id to Search.cardMatch(q, cache.get(it), it.locked) }
    }
    private val vaultSearchCache = SearchCache()
    private val publicSearchCache = SearchCache()
    val vaultTrash: List<Note>
        get() = vaultAll.filter { it.deleted != null }.sortedByDescending { it.deleted }
    val vaultFolders: List<String>
        get() = (vaultFolderList + vaultAll.mapNotNull { it.folder }).distinct()

    // ---- editor
    var editor by mutableStateOf<EditorSession?>(null)
        private set
    private var saveJob: Job? = null
    private val saveMutex = Mutex()

    // ---- keys, recovery, long tasks
    /** A key is gone and there is no recovery record: offer to erase what it protected. */
    var keyLost by mutableStateOf<Space?>(null)
    /** A key is gone but a recovery record exists: ask for the recovery password. */
    var recoveryFor by mutableStateOf<Space?>(null)
    /** Error shown inside the recover dialog. */
    var recoverError by mutableStateOf<String?>(null)
    /** Shown inside the restore password dialog. */
    var restoreError by mutableStateOf<String?>(null)
    /** Suggest setting a recovery password (shown after a protected space is first used). */
    var suggestRecovery by mutableStateOf(false)
    var recoverySet by mutableStateOf(Recovery.isSet(keysDir))
        private set
    /** A long task is running (text to show), or null. */
    var busy by mutableStateOf<String?>(null)
        private set

    /** Hide the screen from screenshots and the recent-apps preview while anything secret is showing. */
    val secure: Boolean
        get() = vaultOpen || wipe?.lockKey != null || editor?.let { it.vault || it.note.locked } == true

    private var activity = WeakReference<FragmentActivity>(null)
    private var authInProgress = false
    private var sharing = false
    private var lockJob: Job? = null
    private var refreshJob: Job? = null

    /** Decoded pictures (also decrypted ones): dropped whenever something locks. */
    private val images = object : LruCache<String, ImageBitmap>(48 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    init {
        refresh()
    }

    fun attach(a: FragmentActivity) {
        activity = WeakReference(a)
    }

    private fun say(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
        _messages.trySend(UiMessage(text, action, onAction))
    }

    // ================================================================ navigation

    fun push(screen: Screen) {
        stack += screen
        if (screen is Screen.Trash && !screen.vault) refreshTrash()
    }

    fun back() {
        when (val top = stack.lastOrNull()) {
            Screen.Editor -> if (trail.isEmpty()) closeEditor() else backFromLink()
            Screen.Vault -> lockVault()
            null, Screen.Home -> Unit
            else -> stack.removeAt(stack.lastIndex).also {
                if (top is Screen.Trash) refresh()
                if (top is Screen.Wipe) { wipe = null; refresh() }
            }
        }
    }

    /** Intents from reminders and the widget. */
    fun handleIntent(intent: Intent?) {
        val action = intent?.action ?: return
        val id = intent.getLongExtra(Reminders.EXTRA_ID, -1)
        val vault = intent.getBooleanExtra(Reminders.EXTRA_VAULT, false)
        if (action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE) {
            receiveShare(intent)
            intent.action = null
            return
        }
        if (action != NotesWidget.ACTION_NEW && action != NotesWidget.ACTION_NEW_CHECKLIST && action != Reminders.ACTION_OPEN) return
        if (editor != null) closeEditor()
        when (action) {
            NotesWidget.ACTION_NEW, NotesWidget.ACTION_NEW_CHECKLIST -> {
                if (vaultOpen) lockVault()
                stack.removeAll { it != Screen.Home }
                newNote(false, action == NotesWidget.ACTION_NEW_CHECKLIST)
            }
            Reminders.ACTION_OPEN -> if (id >= 0) {
                if (vault) openVault { openById(true, id) }
                else {
                    if (vaultOpen) lockVault()
                    stack.removeAll { it != Screen.Home }
                    openById(false, id)
                }
            }
        }
        intent.action = null
    }

    // ================================================================ import (share to Vault Notes, .txt files)

    private class Incoming(val note: Note?, val failed: Boolean = false)

    /**
     * What the last shared or pasted text carried (formatting only, never its words), shown in Settings →
     * "Formatting check" so the owner can see whether another app sends bold / underline / highlight at all.
     * Kept in a small private file (it holds no note text), so it is still there after leaving the app.
     */
    private val formatReportFile get() = java.io.File(app.filesDir, "format-report.txt")
    var formatReport by mutableStateOf<String?>(runCatching { formatReportFile.takeIf { it.exists() }?.readText() }.getOrNull())
        private set

    fun noteFormatReport(report: String) {
        formatReport = report
        runCatching { formatReportFile.writeText(report) }
    }

    /** Something shared to the app (text, .txt files, pictures): each becomes a normal note. */
    private fun receiveShare(intent: Intent) {
        // Keep bold / italic / underline / highlight… when the other app sends styled text or HTML
        // (as extras, or only in the share's ClipData).
        val extraText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)
        val extraHtml = intent.getStringExtra(Intent.EXTRA_HTML_TEXT)
        val clipItem = intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)
        val styled = try {
            RichText.incoming(extraText, extraHtml, clipItem?.text, clipItem?.htmlText)
        } catch (e: Exception) { RichText.incoming(extraText, null) }
        val text = styled?.text
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)
        val uris: List<Uri> = if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
        } else listOfNotNull(intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java))
        runCatching { shareReport(intent, extraText, extraHtml, uris, styled) }.getOrNull()?.let { noteFormatReport(it) }
        if (editor != null) closeEditor()
        if (vaultOpen) lockVault()
        stack.removeAll { it != Screen.Home }
        if (uris.isEmpty()) {
            if (text.isNullOrBlank()) { say("Nothing to import"); return }
            // One shared note: open it so it can be checked; it is saved like any new note.
            val note = TextImport.toNote(text, subject, spans = styled?.spans.orEmpty()).copy(folder = folder)
            editor = EditorSession(false, note, null)
            push(Screen.Editor)
            return
        }
        importUris(uris, subject, sharedText = text, openSingle = true)
    }

    private fun shareReport(intent: Intent, text: CharSequence?, html: String?, uris: List<Uri>, styled: RichText.Styled?): String = buildString {
        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date())
        appendLine("Shared to Vault Notes at $time")
        appendLine("From: ${referrer?.host ?: "unknown app"}")
        appendLine("Action: ${intent.action?.substringAfterLast('.')}, type: ${intent.type}")
        appendLine("Extras: ${intent.extras?.keySet()?.sorted()?.joinToString { it.substringAfterLast('.') } ?: "none"}")
        appendLine("Text: ${RichText.spanSummary(text)}")
        appendLine("HTML: ${io.github.yashvanth1114.vaultnotes.share.HtmlStyles.summary(html)}")
        intent.clipData?.let { c ->
            appendLine("ClipData: ${c.itemCount} item(s), types: ${(0 until c.description.mimeTypeCount).joinToString { c.description.getMimeType(it) }}")
            if (c.itemCount > 0) {
                val it0 = c.getItemAt(0)
                appendLine("  item 1 text: ${RichText.spanSummary(it0.text)}")
                appendLine("  item 1 HTML: ${io.github.yashvanth1114.vaultnotes.share.HtmlStyles.summary(it0.htmlText)}")
            }
        }
        if (uris.isNotEmpty()) appendLine(
            "Files: " + uris.joinToString { u ->
                val type = runCatching { app.contentResolver.getType(u) }.getOrNull() ?: "?"
                val ext = u.lastPathSegment?.substringAfterLast('.', "")?.takeIf { it.length in 1..5 }?.let { ".$it" } ?: ""
                "$type $ext".trim()
            } + " (files carry no formatting unless they are HTML/Word)",
        )
        append("Result: ")
        append(
            when {
                styled == null -> "no text"
                styled.spans.isEmpty() -> "no formatting found, saved as plain text"
                else -> "kept ${styled.spans.size} formatted part(s): " + styled.spans.map { it.style.name.lowercase() }.distinct().joinToString()
            },
        )
    }

    /** Package of the app that started us (set by MainActivity from Activity.referrer). */
    var referrer: Uri? = null

    /** Settings → import .txt files (or pictures) picked in the file chooser. */
    fun importFiles(uris: List<Uri>) {
        if (uris.isNotEmpty()) importUris(uris, null, null, openSingle = false)
    }

    private fun importUris(uris: List<Uri>, subject: String?, sharedText: String?, openSingle: Boolean) {
        viewModelScope.launch {
            busy = if (uris.size > 1) "Importing ${uris.size} notes…" else "Importing…"
            val results = withContext(Dispatchers.IO) { uris.map { readIncoming(it, if (uris.size == 1) subject else null, sharedText) } }
            busy = null
            val notes = results.mapNotNull { it.note }
            val failed = results.count { it.failed }
            if (notes.size == 1 && openSingle && failed == 0) {
                editor = EditorSession(false, notes[0].copy(folder = folder), null)
                push(Screen.Editor)
                return@launch
            }
            withContext(Dispatchers.IO) { notes.forEach { publicStore.save(it.copy(folder = folder)) } }
            refresh()
            say(
                when {
                    notes.isEmpty() -> "Couldn't read ${if (failed == 1) "that file" else "those files"}"
                    failed > 0 -> "Imported ${notes.size} notes, $failed couldn't be read"
                    else -> if (notes.size == 1) "Imported 1 note" else "Imported ${notes.size} notes"
                },
            )
        }
    }

    private fun readIncoming(uri: Uri, subject: String?, sharedText: String?): Incoming = try {
        val cr = app.contentResolver
        val name = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        val type = cr.getType(uri).orEmpty()
        val isImage = type.startsWith("image/") ||
            name?.substringAfterLast('.', "")?.lowercase() in setOf("jpg", "jpeg", "png", "webp", "heic", "gif", "bmp")
        if (isImage) {
            val src = ImageDecoder.createSource(cr, uri)
            val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val w = info.size.width; val h = info.size.height
                val scale = minOf(1f, 2000f / maxOf(w, h))
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val bytes = ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.JPEG, 90, out); out.toByteArray() }
            val id = app.publicImages.save(bytes, null)
            val img = Block.Image(id, bmp.width, bmp.height)
            bmp.recycle()
            val caption = sharedText?.takeIf { it.isNotBlank() }
            val base = if (caption != null) TextImport.toNote(caption, subject) else Note(title = subject.orEmpty())
            Incoming(base.copy(blocks = listOf(img) + base.blocks, imageIds = listOf(id)))
        } else {
            val bytes = cr.openInputStream(uri)?.use { s ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = s.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > 5 * 1024 * 1024) error("too big")
                }
                out.toByteArray()
            } ?: error("can't open")
            val text = TextImport.decode(bytes)
            if (text.any { it == Char(0) }) error("not a text file")
            Incoming(TextImport.toNote(text, subject, TextImport.titleFromFileName(name)))
        }
    } catch (e: Exception) {
        Incoming(null, failed = true)
    }

    // ================================================================ lists

    /** Reloads the normal-notes list. [widget]: notes may have changed, so redraw the home-screen widget too. */
    fun refresh(widget: Boolean = true) {
        refreshJob?.cancel()
        // Only the search changed: the sorted notes of last time will do, no need to read them all again.
        if (widget) sortedNotes = null
        val q = query
        val f = folder
        val sort = prefs.value.sort
        refreshJob = viewModelScope.launch {
            val (n, all, m) = withContext(Dispatchers.IO) {
                val kept = sortedNotes?.takeIf { it.folder == f && it.sort == sort }
                val all = kept ?: SortedNotes(f, sort, publicStore.list(false, "", f).sortedFor(sort), publicStore.folders())
                ensureActive() // cancelled by a newer refresh: don't keep a list that may be out of date
                val shown = all.notes.searchFor(q, publicSearchCache) { ensureActive() }
                Triple(shown, all, cardMatches(shown, q, publicSearchCache) { ensureActive() })
            }
            notes = n
            noteMatches = m
            notesQuery = q
            folders = all.folders
            sortedNotes = all
            loaded = true
            if (stack.any { it is Screen.Trash && !it.vault }) refreshTrash()
            if (widget) withContext(Dispatchers.IO) { runCatching { NotesWidget.refresh(app) } }
        }
    }

    /** The normal notes as last read, for the next letter of a search. Null when they may have changed. */
    private class SortedNotes(val folder: String?, val sort: SortOrder, val notes: List<Note>, val folders: List<String>)
    @Volatile private var sortedNotes: SortedNotes? = null

    private fun refreshTrash() {
        viewModelScope.launch {
            trash = withContext(Dispatchers.IO) { publicStore.list(true) }.sortedByDescending { it.deleted }
        }
    }

    fun search(q: String) {
        query = q
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(SEARCH_WAIT)
            refresh(widget = false)
        }
    }

    fun searchPrivate(q: String) {
        vaultQuery = q
        refreshVault(wait = true)
    }

    fun selectFolder(vault: Boolean, f: String?) {
        if (vault) vaultFolder = f else {
            folder = f
            refresh(widget = false)
        }
    }

    fun updatePrefs(change: (Prefs) -> Prefs) {
        val sortBefore = prefs.value.sort
        val vaultSortBefore = prefs.value.vaultSort
        settings.update(change)
        if (prefs.value.sort != sortBefore) refresh()
        if (prefs.value.vaultSort != vaultSortBefore && vaultOpen) refreshVault()
    }

    private fun io(block: suspend () -> Unit) = viewModelScope.launch {
        try {
            withContext(Dispatchers.IO) { block() }
        } catch (e: Exception) {
            say("Something went wrong: ${e.message ?: e.javaClass.simpleName}")
        }
        refresh()
    }

    // ================================================================ keys

    /** Shows the fingerprint / screen-lock prompt and returns [space]'s data key, or null. */
    private suspend fun unlock(space: Space, title: String, subtitle: String): SecretKey? {
        if (space == Space.PRIVATE) vaultKey?.let { return it }
        val act = activity.get() ?: return null
        val auth = Authenticator(act)
        auth.unavailableReason()?.let { reason ->
            // No screen lock at all: if a key was set up before, Android erased it. Recovery needs a new screen lock first.
            if (Crypto.hasKey(app, space)) {
                say(
                    "Your phone has no screen lock now. Set one in the phone's Settings, then try again" +
                        if (Recovery.hasRecord(keysDir, space)) ": your recovery password will unlock your ${space.label}." else ".",
                )
            } else say(reason)
            return null
        }
        val pending = try {
            withContext(Dispatchers.IO) { Crypto.prepare(app, space) }
        } catch (e: KeyLostException) {
            if (Recovery.hasRecord(keysDir, space)) recoveryFor = space else keyLost = space
            return null
        } catch (e: Exception) {
            say("Couldn't prepare the key: ${e.message}")
            return null
        }
        val result = authenticate(auth, title, subtitle, pending)
        if (result !is AuthResult.Success) return null
        return try {
            val key = withContext(Dispatchers.IO) { Crypto.complete(app, pending) }
            if (pending.creating && !Recovery.isSet(keysDir)) suggestRecovery = true
            key
        } catch (e: Exception) {
            say("Couldn't open the key: ${e.message}")
            null
        }
    }

    private suspend fun authenticate(auth: Authenticator, title: String, subtitle: String, pending: Crypto.Pending): AuthResult {
        authInProgress = true
        val result = try {
            auth.authenticate(title, subtitle, pending.cipher)
        } finally {
            authInProgress = false
        }
        if (result is AuthResult.Error) say(result.message)
        return result
    }

    /** Erase what a lost key protected, so that space can be used again (only when there's no recovery). */
    fun resetSpace(space: Space) {
        keyLost = null
        recoveryFor = null
        io {
            when (space) {
                Space.LOCKED_NOTES -> {
                    val ids = publicStore.lockedIds()
                    ids.forEach { id -> publicStore.get(id)?.note?.imageIds?.forEach { app.publicImages.delete(it) } }
                    publicStore.deleteLocked()
                }
                Space.PRIVATE -> {
                    vaultStore.allImageIds().forEach { app.vaultImages.delete(it) }
                    vaultStore.deleteAll()
                }
            }
            Crypto.reset(app, space)
            say(if (space == Space.PRIVATE) "Private notes were reset" else "Locked notes were removed")
        }
    }

    // ================================================================ recovery password

    /** Set (or set again) the recovery password: every existing key is protected with it. */
    fun setupRecovery(password: String) {
        viewModelScope.launch {
            val deks = HashMap<Space, SecretKey>()
            for (space in Space.entries) {
                if (!Crypto.hasKey(app, space)) continue
                val key = unlock(space, "Protect your ${space.label}", "Confirm it's you to add them to the recovery password")
                if (key == null) {
                    if (recoveryFor == space || keyLost == space) continue // already lost: nothing to protect here
                    say("Recovery password not set (cancelled)")
                    return@launch
                }
                deks[space] = key
            }
            busy = "Setting up the recovery password…"
            try {
                withContext(Dispatchers.IO) { Recovery.setup(keysDir, password.toCharArray(), deks) }
                recoverySet = true
                suggestRecovery = false
                say("Recovery password set. Keep it somewhere safe.")
            } catch (e: Exception) {
                say("Couldn't set the recovery password: ${e.message}")
            } finally {
                busy = null
            }
        }
    }

    fun changeRecovery(old: String, new: String) {
        viewModelScope.launch {
            busy = "Changing the recovery password…"
            try {
                withContext(Dispatchers.IO) { Recovery.changePassword(keysDir, old.toCharArray(), new.toCharArray()) }
                say("Recovery password changed")
            } catch (e: WrongPasswordException) {
                say("The current recovery password is wrong")
            } catch (e: Exception) {
                say("Couldn't change it: ${e.message}")
            } finally {
                busy = null
            }
        }
    }

    /** Get a lost key back with the recovery password and protect it with the current screen lock. */
    fun recover(space: Space, password: String) {
        viewModelScope.launch {
            val act = activity.get() ?: return@launch
            val auth = Authenticator(act)
            auth.unavailableReason()?.let {
                say("Set a screen lock on your phone first, then try again. Your notes are safe.")
                return@launch
            }
            busy = "Checking the recovery password…"
            val dek = try {
                withContext(Dispatchers.IO) { Recovery.recover(keysDir, space, password.toCharArray()) }
            } catch (e: WrongPasswordException) {
                busy = null
                recoverError = "Wrong recovery password. Check it and try again."
                return@launch
            } catch (e: Exception) {
                busy = null
                recoverError = "Couldn't recover: ${e.message}"
                return@launch
            }
            busy = null
            val pending = withContext(Dispatchers.IO) { Crypto.prepareNew(space) }
            val result = authenticate(auth, "Protect your ${space.label}", "Confirm with your current screen lock", pending)
            if (result !is AuthResult.Success) return@launch
            try {
                val key = withContext(Dispatchers.IO) { Crypto.complete(app, pending, existing = dek) }
                recoveryFor = null
                say("Recovered. Your ${space.label} are safe and use your current screen lock now.")
                if (space == Space.PRIVATE) enterVault(key, null)
                if (space == Space.LOCKED_NOTES) openAfterRecovery?.let { openLocked(it, key) }
                openAfterRecovery = null
            } catch (e: Exception) {
                say("Couldn't save the key: ${e.message}")
            }
        }
    }

    // ================================================================ locked-note helpers

    private fun decryptLocked(stored: PublicStore.Stored, key: SecretKey): Note {
        val (title, blocks, site, sections) = NoteCodec.fromLockedPayload(Crypto.openText(key, stored.cipher!!))
        return stored.note.copy(title = title ?: stored.note.title, blocks = blocks, site = site, sections = sections)
    }

    private fun saveLocked(note: Note, key: SecretKey): Long =
        publicStore.save(note, Crypto.sealText(key, NoteCodec.lockedPayload(note)), prefs.value.hideLockedTitles)

    /** Encrypt or decrypt titles of all locked notes after the setting changed. */
    fun setHideLockedTitles(hide: Boolean) {
        viewModelScope.launch {
            val ids = withContext(Dispatchers.IO) { publicStore.lockedIds() }
            if (ids.isNotEmpty()) {
                val key = unlock(Space.LOCKED_NOTES, if (hide) "Hide titles" else "Show titles", "Confirm it's you") ?: return@launch
                updatePrefs { it.copy(hideLockedTitles = hide) }
                withContext(Dispatchers.IO) {
                    ids.forEach { id -> publicStore.get(id)?.let { saveLocked(decryptLocked(it, key), key) } }
                }
                refresh()
            } else updatePrefs { it.copy(hideLockedTitles = hide) }
        }
    }

    // ================================================================ pictures

    private fun storeFor(vault: Boolean): ImageStore = if (vault) app.vaultImages else app.publicImages

    /** Key that opens pictures of the editor's note (null = plain). */
    private fun EditorSession.imageKey(): SecretKey? = if (vault) vaultKey else lockKey

    /** Key new pictures of the editor's note are encrypted with. */
    private fun EditorSession.newImageKey(): SecretKey? = if (vault) vaultKey else if (note.locked) lockKey else null

    private fun decode(bytes: ByteArray, maxSide: Int): ImageBitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        var sample = 1
        while (maxOf(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?.asImageBitmap()
    }

    /** A picture of the open note, for the editor ([maxSide] px). */
    suspend fun editorImage(b: Block.Image, maxSide: Int = 1600): ImageBitmap? {
        val s = editor ?: return null
        val cacheKey = "${if (s.vault) "v" else "p"}:${b.id}:$maxSide"
        images.get(cacheKey)?.let { return it }
        val key = s.imageKey()
        return withContext(Dispatchers.IO) {
            storeFor(s.vault).load(b.id, key)?.let { decode(it, maxSide) }
        }?.also { images.put(cacheKey, it) }
    }

    /** The first picture of a note in a list (not for locked notes). */
    suspend fun thumbnail(vault: Boolean, note: Note): ImageBitmap? {
        if (note.locked) return null
        val b = note.blocks.firstOrNull { it is Block.Image } as? Block.Image ?: return null
        val cacheKey = "${if (vault) "v" else "p"}:${b.id}:400"
        images.get(cacheKey)?.let { return it }
        val key = if (vault) vaultKey ?: return null else null
        return withContext(Dispatchers.IO) { storeFor(vault).load(b.id, key)?.let { decode(it, 400) } }
            ?.also { images.put(cacheKey, it) }
    }

    /** Store a picture from the gallery/camera in the open note's space. Returns the block to insert. */
    suspend fun importImage(uri: Uri): Block.Image? {
        val s = editor ?: return null
        return try {
            withContext(Dispatchers.IO) {
                val src = ImageDecoder.createSource(app.contentResolver, uri)
                val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                    val w = info.size.width; val h = info.size.height
                    val scale = minOf(1f, 1600f / maxOf(w, h))
                    decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val bytes = ByteArrayOutputStream().use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, out); out.toByteArray()
                }
                val id = storeFor(s.vault).save(bytes, s.newImageKey())
                Block.Image(id, bmp.width, bmp.height).also { bmp.recycle() }
            }
        } catch (e: Exception) {
            say("Couldn't add the picture: ${e.message}")
            null
        }
    }

    /** Store a drawing (PNG) in the open note's space. */
    suspend fun saveDrawing(png: ByteArray, width: Int, height: Int, sketch: String): Block.Image? {
        val s = editor ?: return null
        return withContext(Dispatchers.IO) {
            val id = storeFor(s.vault).save(png, s.newImageKey())
            Block.Image(id, width, height, sketch)
        }
    }

    /** Re-store pictures when a note changes space or lock state. */
    private fun moveImages(ids: List<String>, from: ImageStore, fromKey: SecretKey?, to: ImageStore, toKey: SecretKey?) {
        ids.forEach { from.moveTo(it, fromKey, to, toKey) }
    }

    // ================================================================ private notes

    fun openVault(then: (() -> Unit)? = null) {
        if (vaultOpen) {
            if (stack.lastOrNull() != Screen.Vault) {
                stack.removeAll { it != Screen.Home && it != Screen.Vault }
                if (Screen.Vault !in stack) push(Screen.Vault)
            }
            then?.invoke()
            return
        }
        viewModelScope.launch {
            val key = unlock(Space.PRIVATE, "Private notes", "Confirm it's you to open your private notes") ?: return@launch
            enterVault(key, then)
        }
    }

    private suspend fun enterVault(key: SecretKey, then: (() -> Unit)?) {
        vaultKey = key
        val (all, fl) = withContext(Dispatchers.IO) {
            val all = vaultStore.all(key)
            // Private trash also empties itself after 30 days.
            val cutoff = System.currentTimeMillis() - NotesApp.TRASH_DAYS * 86_400_000L
            val old = all.filter { (it.deleted ?: Long.MAX_VALUE) < cutoff }
            if (old.isNotEmpty()) {
                vaultStore.delete(old.map { it.id })
                old.flatMap { it.imageIds }.forEach { app.vaultImages.delete(it) }
            }
            (all - old.toSet()) to vaultStore.folders(key)
        }
        vaultQuery = ""
        vaultFolder = null
        // First view worked out here (no search, so quick), so the screen never flashes "No notes".
        vaultList = withContext(Dispatchers.Default) { vaultView(all, prefs.value.vaultSort, null, "") }
        vaultAll = all
        vaultFolderList = fl
        vaultOpen = true
        stack.removeAll { it != Screen.Home }
        push(Screen.Vault)
        then?.invoke()
    }

    /** Close private notes: the key and every decrypted note leave memory. */
    fun lockVault() {
        val s = editor
        if (s != null && s.vault) {
            saveJob?.cancel()
            val key = vaultKey
            viewModelScope.launch { saveSession(s, vaultKeyOverride = key) }
            editor = null
            dropTrail()
        }
        if (wipe?.vault == true) wipe = null
        vaultKey = null
        vaultOpen = false
        WebNames.forget()
        vaultJob?.cancel()
        vaultList = ListView(emptyList(), emptyMap(), "")
        vaultAll = emptyList()
        vaultSearchCache.clear()
        vaultFolderList = emptyList()
        vaultQuery = ""
        vaultFolder = null
        images.evictAll()
        stack.removeAll { it == Screen.Vault || (it is Screen.Trash && it.vault) || (it is Screen.Wipe && it.vault) || (it == Screen.Editor && editor == null) }
        if (stack.isEmpty()) stack += Screen.Home
    }

    private suspend fun reloadVault() {
        val key = vaultKey ?: return
        vaultAll = withContext(Dispatchers.IO) { vaultStore.all(key) }
    }

    private fun vaultChange(ids: Collection<Long>, change: (Note) -> Note) {
        val key = vaultKey ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                vaultAll.filter { it.id in ids }.forEach {
                    val n = change(it)
                    vaultStore.save(n, key)
                    Reminders.sync(app, true, n.id, n.reminder, n.deleted != null)
                }
            }
            reloadVault()
        }
    }

    // ================================================================ deleting a text in all notes

    /** The screen "Delete text in all notes". Each note as it was read; [lockKey] once locked notes are included. */
    class WipeSession(val vault: Boolean) {
        var notes by mutableStateOf<List<Note>?>(null)
        var lockedLeft by mutableStateOf(0)
        var lockKey by mutableStateOf<SecretKey?>(null)
        var working by mutableStateOf(false)
        var done by mutableStateOf<WipeDone?>(null)
    }

    /** What the last deletion did; [before] = the notes as they were and as they became, for Undo. */
    class WipeDone(val text: String, val before: List<Pair<Note, Note>>)

    var wipe by mutableStateOf<WipeSession?>(null)
        private set

    fun openWipe(vault: Boolean) {
        val w = WipeSession(vault)
        wipe = w
        push(Screen.Wipe(vault))
        viewModelScope.launch { readForWipe(w) }
    }

    private suspend fun readForWipe(w: WipeSession) {
        val sort = if (w.vault) prefs.value.vaultSort else prefs.value.sort
        if (w.vault) { w.notes = vaultAll.filter { it.deleted == null }.sortedFor(sort); return }
        try {
            val key = w.lockKey
            val (notes, left) = withContext(Dispatchers.IO) {
                val all = publicStore.list(false).sortedFor(sort)
                all.mapNotNull { n -> if (!n.locked) n else key?.let { k -> publicStore.get(n.id)?.let { runCatching { decryptLocked(it, k) }.getOrNull() } } } to
                    if (key == null) all.count { it.locked } else 0
            }
            w.notes = notes
            w.lockedLeft = left
        } catch (e: CancellationException) { throw e } catch (e: Exception) { say("Couldn't read the notes: ${e.message}") }
    }

    fun wipeLockedToo() {
        val w = wipe ?: return
        viewModelScope.launch {
            val key = unlock(Space.LOCKED_NOTES, "Include locked notes", "Confirm it's you") ?: return@launch
            if (wipe !== w) return@launch
            w.lockKey = key
            readForWipe(w)
        }
    }

    /** Deletes the ticked places of each note. A note that was changed since it was read is left alone. */
    fun wipeText(picked: List<Pair<Note, List<TextWipe.Hit>>>) {
        val w = wipe?.takeIf { !it.working } ?: return
        val places = picked.associate { (n, h) -> n.id to h.size }
        changeNotes(w, picked.map { (n, h) -> n to TextWipe.remove(n, h) }) { done, missed ->
            val n = done.sumOf { places[it.first.id] ?: 0 }
            WipeDone("Deleted in ${places(n)}, ${notesCount(done.size)}." + if (missed > 0) " ${notesCount(missed)} couldn't be changed." else "", done)
        }
    }

    fun undoWipe() {
        val w = wipe?.takeIf { !it.working } ?: return
        val d = w.done ?: return
        changeNotes(w, d.before.map { (before, after) -> after to before }) { done, missed ->
            WipeDone("Put back in ${notesCount(done.size)}." + if (missed > 0) " ${notesCount(missed)} couldn't be changed." else "", emptyList())
        }
    }

    /** Saves each note's second form where the stored note still is the first. The edit date stays, so the list keeps its order. */
    private fun changeNotes(w: WipeSession, change: List<Pair<Note, Note>>, result: (List<Pair<Note, Note>>, Int) -> WipeDone) {
        w.working = true
        val vKey = vaultKey
        viewModelScope.launch {
            val done = ArrayList<Pair<Note, Note>>()
            // Once started it runs to the end, also when the screen is left.
            withContext(NonCancellable + Dispatchers.IO) {
                saveMutex.withLock {
                    val privateNow = if (w.vault && vKey != null) vaultStore.all(vKey).associateBy { it.id } else emptyMap()
                    for ((from, to) in change) try {
                        val key = w.lockKey
                        val now = if (w.vault) privateNow[from.id] else publicStore.get(from.id)?.let { if (!it.note.locked) it.note else if (key != null) decryptLocked(it, key) else null }
                        if (now == null || now.deleted != null || now.title != from.title || now.blocks != from.blocks) continue
                        val new = now.copy(title = to.title, blocks = to.blocks)
                        if (w.vault) vaultStore.save(new, vKey!!) else if (new.locked) saveLocked(new, key!!) else publicStore.save(new)
                        done += from to to
                    } catch (e: Exception) { /* counted as not changed */ }
                }
            }
            if (w.vault && vaultOpen) reloadVault() else if (!w.vault) refresh()
            if (wipe === w) readForWipe(w)
            w.done = result(done, change.size - done.size)
            w.working = false
        }
    }

    // ================================================================ selection actions

    fun setPinned(vault: Boolean, ids: Set<Long>, pinned: Boolean) {
        if (vault) vaultChange(ids) { it.copy(pinned = pinned) } else io { publicStore.setPinned(ids, pinned) }
    }

    fun setColor(vault: Boolean, ids: Set<Long>, color: Int) {
        if (vault) vaultChange(ids) { it.copy(color = color) } else io { publicStore.setColor(ids, color) }
    }

    fun moveToFolder(vault: Boolean, ids: Set<Long>, folder: String?) {
        if (vault) {
            if (folder != null) addFolder(true, folder)
            vaultChange(ids) { it.copy(folder = folder) }
        } else io {
            if (folder != null) publicStore.addFolder(folder)
            publicStore.setFolder(ids, folder)
        }
        say(if (folder == null) "Removed from folder" else "Moved to “$folder”")
    }

    fun moveToTrash(vault: Boolean, ids: Set<Long>) {
        val now = System.currentTimeMillis()
        if (vault) vaultChange(ids) { it.copy(deleted = now) } else io {
            publicStore.trash(ids)
            ids.forEach { Reminders.cancel(app, false, it) }
        }
        val n = ids.size
        say(if (n == 1) "Note moved to trash" else "$n notes moved to trash", "Undo") { restore(vault, ids) }
    }

    fun restore(vault: Boolean, ids: Set<Long>) {
        if (vault) vaultChange(ids) { it.copy(deleted = null) } else io {
            publicStore.restore(ids)
            ids.forEach { id -> publicStore.get(id)?.note?.let { Reminders.sync(app, false, id, it.reminder, false) } }
        }
    }

    fun deleteForever(vault: Boolean, ids: Set<Long>) {
        if (vault) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    vaultAll.filter { it.id in ids }.forEach { n -> n.imageIds.forEach { app.vaultImages.delete(it) } }
                    vaultStore.delete(ids)
                    ids.forEach { Reminders.cancel(app, true, it) }
                }
                reloadVault()
            }
        } else io {
            ids.forEach { id -> publicStore.get(id)?.note?.imageIds?.forEach { app.publicImages.delete(it) } }
            publicStore.delete(ids)
            ids.forEach { Reminders.cancel(app, false, it) }
        }
    }

    fun emptyTrash(vault: Boolean) {
        deleteForever(vault, (if (vault) vaultTrash else trash).map { it.id }.toSet())
    }

    /** Encrypt (lock) or decrypt (unlock) normal notes. Needs a fingerprint. */
    fun setLocked(ids: Set<Long>, locked: Boolean) {
        viewModelScope.launch {
            val key = unlock(
                Space.LOCKED_NOTES,
                if (locked) "Lock notes" else "Unlock notes",
                "Confirm it's you",
            ) ?: return@launch
            try {
                withContext(Dispatchers.IO) {
                    for (id in ids) {
                        val stored = publicStore.get(id) ?: continue
                        if (stored.note.locked == locked) continue
                        val imgs = stored.note.imageIds
                        if (locked) {
                            moveImages(imgs, app.publicImages, null, app.publicImages, key)
                            saveLocked(stored.note.copy(locked = true), key)
                        } else {
                            publicStore.save(decryptLocked(stored, key).copy(locked = false))
                            moveImages(imgs, app.publicImages, key, app.publicImages, null)
                        }
                    }
                }
                say(
                    if (locked) "Locked. Opening ${if (ids.size == 1) "it" else "them"} needs your fingerprint."
                    else "Lock removed",
                )
            } catch (e: Exception) {
                say("Couldn't change the lock: ${e.message}")
            }
            refresh()
        }
    }

    /** Normal notes → private notes (the originals are erased from the normal database). */
    fun moveToVault(ids: Set<Long>) {
        viewModelScope.launch {
            val anyLocked = notes.any { it.id in ids && it.locked }
            val lockKey = if (anyLocked) {
                unlock(Space.LOCKED_NOTES, "Move locked notes", "Confirm it's you to open the locked notes") ?: return@launch
            } else null
            val key = unlock(Space.PRIVATE, "Move to private notes", "Confirm it's you") ?: return@launch
            try {
                withContext(Dispatchers.IO) {
                    for (id in ids) {
                        val stored = publicStore.get(id) ?: continue
                        val full = if (stored.note.locked) decryptLocked(stored, lockKey!!) else stored.note
                        moveImages(full.imageIds, app.publicImages, lockKey, app.vaultImages, key)
                        val newId = vaultStore.save(full.copy(id = 0, locked = false, folder = null, deleted = null), key)
                        publicStore.delete(listOf(id))
                        Reminders.cancel(app, false, id)
                        Reminders.sync(app, true, newId, full.reminder, false)
                    }
                }
                if (vaultOpen) reloadVault()
                say(if (ids.size == 1) "Moved to private notes" else "${ids.size} notes moved to private notes")
            } catch (e: Exception) {
                say("Couldn't move: ${e.message}")
            }
            refresh()
        }
    }

    /** Private notes → normal notes. */
    fun moveToPublic(ids: Set<Long>) {
        val key = vaultKey ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                vaultAll.filter { it.id in ids }.forEach { n ->
                    moveImages(n.imageIds, app.vaultImages, key, app.publicImages, null)
                    val newId = publicStore.save(n.copy(id = 0, locked = false, deleted = null, folder = null))
                    vaultStore.delete(listOf(n.id))
                    Reminders.cancel(app, true, n.id)
                    Reminders.sync(app, false, newId, n.reminder, false)
                }
            }
            reloadVault()
            refresh()
            say(if (ids.size == 1) "Moved to notes" else "${ids.size} notes moved to notes")
        }
    }

    // ---- folders
    fun addFolder(vault: Boolean, name: String) {
        val n = name.trim()
        if (n.isEmpty()) return
        if (vault) {
            val key = vaultKey ?: return
            if (n in vaultFolderList) return
            vaultFolderList = vaultFolderList + n
            val list = vaultFolderList
            viewModelScope.launch(Dispatchers.IO) { vaultStore.saveFolders(key, list) }
        } else io { publicStore.addFolder(n) }
    }

    fun renameFolder(vault: Boolean, old: String, new: String) {
        val n = new.trim()
        if (vault) {
            val key = vaultKey ?: return
            vaultFolderList = vaultFolders.map { if (it == old) n else it }.distinct()
            val list = vaultFolderList
            viewModelScope.launch(Dispatchers.IO) { vaultStore.saveFolders(key, list) }
            vaultChange(vaultAll.filter { it.folder == old }.map { it.id }) { it.copy(folder = n) }
            if (vaultFolder == old) vaultFolder = n
        } else io {
            publicStore.renameFolder(old, n)
            if (folder == old) folder = n
        }
    }

    fun deleteFolder(vault: Boolean, name: String) {
        if (vault) {
            val key = vaultKey ?: return
            vaultFolderList = vaultFolderList - name
            val list = vaultFolderList
            viewModelScope.launch(Dispatchers.IO) { vaultStore.saveFolders(key, list) }
            vaultChange(vaultAll.filter { it.folder == name }.map { it.id }) { it.copy(folder = null) }
            if (vaultFolder == name) vaultFolder = null
        } else io {
            publicStore.deleteFolder(name)
            if (folder == name) folder = null
        }
    }

    // ================================================================ editor

    fun newNote(vault: Boolean, checklist: Boolean) {
        val blocks = if (checklist) listOf<Block>(Block.Check("")) else listOf(Block.Text(""))
        val f = if (vault) vaultFolder else folder
        editor = EditorSession(vault, Note(blocks = blocks, folder = f), null)
        push(Screen.Editor)
    }

    fun openNote(vault: Boolean, listed: Note) =
        openById(vault, listed.id, (if (vault) vaultQuery else query).takeIf { it.isNotBlank() })

    private fun openById(vault: Boolean, id: Long, jumpTo: String? = null) {
        if (vault) {
            editor = EditorSession(true, vaultAll.firstOrNull { it.id == id } ?: return, null).also { it.jumpTo = jumpTo }
            push(Screen.Editor)
            return
        }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { publicStore.get(id) } ?: run { say("That note no longer exists"); return@launch }
            if (!stored.note.locked) {
                editor = EditorSession(false, stored.note, null).also { it.jumpTo = jumpTo }
                push(Screen.Editor)
                return@launch
            }
            val key = unlock(Space.LOCKED_NOTES, "Open locked note", stored.note.title.ifBlank { "Confirm it's you" })
                ?: run {
                    // Key lost: open this note straight after the recovery password brings the key back.
                    if (recoveryFor == Space.LOCKED_NOTES) openAfterRecovery = stored
                    return@launch
                }
            openLocked(stored, key)
            editor?.takeIf { it.note.id == id }?.jumpTo = jumpTo
        }
    }

    /** A locked note to open as soon as its key is recovered. */
    private var openAfterRecovery: PublicStore.Stored? = null

    private suspend fun openLocked(stored: PublicStore.Stored, key: SecretKey) {
        run {
            val full = try {
                withContext(Dispatchers.IO) { decryptLocked(stored, key) }
            } catch (e: Exception) {
                say("This note couldn't be decrypted"); return
            }
            editor = EditorSession(false, full, key)
            push(Screen.Editor)
        }
    }

    /** Every edit in the editor goes through here. */
    fun editDraft(change: (Note) -> Note) {
        val s = editor ?: return
        s.note = change(s.note)
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            // Only the wait may be cancelled by the next keystroke. A save that has started must finish,
            // or the note is written but never marked saved (and a new note gets inserted twice).
            withContext(NonCancellable) { saveSession(s) }
        }
    }

    private suspend fun saveSession(s: EditorSession, vaultKeyOverride: SecretKey? = null) = saveMutex.withLock {
        val n = s.note.copy(imageIds = s.note.blockImageIds)
        val last = s.lastSaved
        if (last != null && sameContent(n, last)) return@withLock
        if (n.id == 0L && n.isBlank) return@withLock
        val contentChanged = last == null || n.title != last.title || n.blocks != last.blocks
        val toSave = n.copy(updated = if (contentChanged) System.currentTimeMillis() else n.updated)
        try {
            val id = withContext(Dispatchers.IO) {
                val id = if (s.vault) {
                    val key = vaultKeyOverride ?: vaultKey ?: error("Private notes are locked")
                    vaultStore.save(toSave, key)
                } else {
                    val wasLocked = last?.locked ?: false
                    if (toSave.locked != wasLocked) {
                        // Lock state changed: pictures follow (encrypted ↔ plain).
                        val key = s.lockKey
                        moveImages(toSave.imageIds, app.publicImages, key, app.publicImages, if (toSave.locked) key else null)
                    }
                    if (toSave.locked) saveLocked(toSave, s.lockKey ?: error("Locked note without key"))
                    else publicStore.save(toSave)
                }
                if (last?.reminder != toSave.reminder || last == null) Reminders.sync(app, s.vault, id, toSave.reminder, false)
                id
            }
            val saved = toSave.copy(id = id)
            s.lastSaved = saved
            if (s.note.id != id || s.note.updated != saved.updated) s.note = s.note.copy(id = id, updated = saved.updated)
            if (s.vault && vaultOpen) vaultAll = vaultAll.filter { it.id != id } + saved
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            say("Couldn't save: ${e.message}")
        }
    }

    private fun sameContent(a: Note, b: Note) =
        a.title == b.title && a.blocks == b.blocks && a.color == b.color && a.pinned == b.pinned &&
            a.folder == b.folder && a.locked == b.locked && a.reminder == b.reminder && a.site == b.site && a.sections == b.sections

    fun closeEditor() {
        val s = editor ?: run { stack.remove(Screen.Editor); return }
        saveJob?.cancel()
        editor = null
        dropTrail()
        stack.remove(Screen.Editor)
        viewModelScope.launch { finish(s) }
    }

    /** Saves a note that is being closed. */
    private suspend fun finish(s: EditorSession) {
        if (s.note.isBlank && s.note.id != 0L) {
            // Everything was erased: drop the empty note instead of keeping a blank card.
            withContext(Dispatchers.IO) {
                if (s.vault) vaultKey?.let { vaultStore.delete(listOf(s.note.id)) } else publicStore.delete(listOf(s.note.id))
                Reminders.cancel(app, s.vault, s.note.id)
            }
            if (s.vault) reloadVault()
        } else {
            saveSession(s)
        }
        if (!s.vault && s.lockKey != null) { images.evictAll(); WebNames.forget() }
        s.lockKey = null
        refresh()
    }

    // ================================================================ links between notes

    /** Notes left by tapping a linked name, the last one at the end: Back returns to them. Same space as [editor]. */
    private val trail = ArrayList<EditorSession>()
    /** A linked note is being opened or left (a second tap or Back meanwhile does nothing). */
    private var linking = false

    private fun dropTrail() {
        trail.forEach { it.lockKey = null }
        trail.clear()
    }

    /** Notes the open note can link to: the others in the same space (normal or private). */
    private suspend fun linkable(s: EditorSession): List<Note> {
        val all = if (s.vault) vaultAll.filter { it.deleted == null } else withContext(Dispatchers.IO) { publicStore.list(false) }
        return all.filter { it.id != s.note.id }
    }

    /** The notes search, for choosing the note to link to. */
    /** The titled lists of the other notes in this space (locked notes stay closed), for the filter by lists. */
    suspend fun listsOfOtherNotes(): List<ListFilter.Category> {
        val all = linkable(editor ?: return emptyList())
        return withContext(Dispatchers.Default) { all.flatMap { ensureActive(); ListFilter.categories(it.title, it.blocks) } }
    }

    /** What the other notes in this space are about, for names that open their part of a note. */
    suspend fun sectionsOfOtherNotes(): Sections.Index {
        val all = editor?.let { linkable(it) }.orEmpty()
        return withContext(Dispatchers.Default) { Sections.Index(all) }
    }

    suspend fun linkCandidates(query: String): List<LinkCandidate> {
        val s = editor ?: return emptyList()
        val all = linkable(s)
        val cache = if (s.vault) vaultSearchCache else publicSearchCache
        val sort = if (s.vault) prefs.value.vaultSort else prefs.value.sort
        return withContext(Dispatchers.Default) {
            // First the notes called like that, also when the search wouldn't find that spelling.
            val near = if (query.isBlank()) emptyList() else NoteLinks.Matcher(all, cache::get).near(query)
            val shown = (near + all.sortedFor(sort).searchFor(query, cache)).distinctBy { it.id }.take(60)
            val marks = cardMatches(shown, query, cache)
            shown.map { LinkCandidate(it, marks[it.id]) }
        }.also { if (s.vault && !vaultOpen) vaultSearchCache.clear() }
    }

    /** What to link each of [names] to. Null for one whose link ([NoteRef]) still works. */
    suspend fun matchNames(names: List<Pair<String, NoteRef?>>): List<NameMatch> {
        val s = editor ?: return names.map { NameMatch(NoteLinks.Match.None, null) }
        val all = linkable(s)
        val cache = if (s.vault) vaultSearchCache else publicSearchCache
        return withContext(Dispatchers.Default) {
            val matcher = NoteLinks.Matcher(all, cache::get)
            names.map { (name, ref) ->
                val now = ref?.let { NoteLinks.resolve(it, name, all) }
                if (now != null) return@map NameMatch(null, now)
                when (val m = matcher.match(name)) {
                    is NoteLinks.Match.One -> NameMatch(m, all.firstOrNull { it.id == m.ref.id })
                    NoteLinks.Match.None -> NameMatch(m, null)
                    else -> NameMatch(m, matcher.near(name).singleOrNull()) // one likely note: name it
                }
            }
        }.also { if (s.vault && !vaultOpen) vaultSearchCache.clear() }
    }

    /**
     * Opens the note [name] is linked to, at the linked place. [scroll] is where the note with the link is scrolled to,
     * for Back. [onMissing] is called when the linked note isn't here any more.
     */
    fun openLink(ref: NoteRef, name: String, scroll: Int, onMissing: () -> Unit) {
        val s = editor ?: return
        if (linking) return
        linking = true
        viewModelScope.launch {
            try {
                val target = NoteLinks.resolve(ref, name, linkable(s))
                if (target == null) { onMissing(); return@launch }
                val next = if (s.vault) EditorSession(true, target, null) else {
                    val stored = withContext(Dispatchers.IO) { publicStore.get(target.id) } ?: run { onMissing(); return@launch }
                    if (!stored.note.locked) EditorSession(false, stored.note, null)
                    else {
                        val key = unlock(Space.LOCKED_NOTES, "Open locked note", stored.note.title.ifBlank { "Confirm it's you" }) ?: return@launch
                        val full = try {
                            withContext(Dispatchers.IO) { decryptLocked(stored, key) }
                        } catch (e: Exception) { say("This note couldn't be decrypted"); return@launch }
                        EditorSession(false, full, key)
                    }
                }
                saveJob?.cancel()
                withContext(NonCancellable) { saveSession(s) }
                // Left or locked meanwhile, or the note couldn't be saved (already said): stay.
                if (editor !== s || s.lastSaved?.let { sameContent(s.note, it) } != true) return@launch
                s.scroll = scroll
                trail += s
                next.linkedFrom = ref to name
                editor = next
            } finally {
                linking = false
            }
        }
    }

    /** Back from a linked note to the note with the link, where it was scrolled to. */
    private fun backFromLink() {
        val s = editor ?: return
        if (linking) return
        linking = true
        saveJob?.cancel()
        viewModelScope.launch {
            try {
                finish(s)
                while (editor === s) {
                    val prev = trail.removeLastOrNull()
                    if (prev == null) { // every note on the way back is gone
                        editor = null
                        stack.remove(Screen.Editor)
                        break
                    }
                    // Read again: it may have been changed from the linked note.
                    val note = try {
                        if (prev.vault) vaultAll.firstOrNull { it.id == prev.note.id && it.deleted == null }
                        else withContext(Dispatchers.IO) {
                            publicStore.get(prev.note.id)?.takeIf { it.note.deleted == null }?.let { stored ->
                                if (stored.note.locked) prev.lockKey?.let { decryptLocked(stored, it) } else stored.note
                            }
                        }
                    } catch (e: Exception) { null }
                    if (note != null && editor === s) editor = EditorSession(prev.vault, note, prev.lockKey).also { it.scroll = prev.scroll; it.filter = prev.filter }
                }
            } finally {
                linking = false
            }
        }
    }

    fun tell(text: String) = say(text)

    fun toggleEditorLock() {
        val s = editor ?: return
        if (s.vault) return
        if (s.note.locked) {
            editDraft { it.copy(locked = false) }
            say("Lock removed")
            return
        }
        viewModelScope.launch {
            val key = s.lockKey ?: unlock(Space.LOCKED_NOTES, "Lock note", "Confirm it's you") ?: return@launch
            s.lockKey = key
            editDraft { it.copy(locked = true) }
            say("Note locked. Opening it will need your fingerprint.")
        }
    }

    fun deleteEditorNote() {
        val s = editor ?: return
        saveJob?.cancel()
        editor = null
        dropTrail()
        stack.remove(Screen.Editor)
        if (s.note.id == 0L) return
        viewModelScope.launch {
            saveSession(s) // keep the latest text in the trash copy
            moveToTrash(s.vault, setOf(s.note.id))
        }
    }

    fun moveEditorNote() {
        val s = editor ?: return
        saveJob?.cancel()
        viewModelScope.launch {
            val n = s.note.copy(imageIds = s.note.blockImageIds)
            if (s.vault) {
                val key = vaultKey ?: return@launch
                editor = null
                dropTrail()
                stack.remove(Screen.Editor)
                withContext(Dispatchers.IO) {
                    moveImages(n.imageIds, app.vaultImages, key, app.publicImages, null)
                    val newId = publicStore.save(n.copy(id = 0, locked = false, deleted = null, folder = null, updated = System.currentTimeMillis()))
                    if (n.id != 0L) vaultStore.delete(listOf(n.id))
                    Reminders.cancel(app, true, n.id)
                    Reminders.sync(app, false, newId, n.reminder, false)
                }
                reloadVault()
                refresh()
                say("Moved to notes")
            } else {
                val key = unlock(Space.PRIVATE, "Move to private notes", "Confirm it's you") ?: return@launch
                editor = null
                dropTrail()
                stack.remove(Screen.Editor)
                withContext(Dispatchers.IO) {
                    moveImages(n.imageIds, app.publicImages, s.lockKey, app.vaultImages, key)
                    val newId = vaultStore.save(n.copy(id = 0, locked = false, folder = null, deleted = null, updated = System.currentTimeMillis()), key)
                    if (n.id != 0L) publicStore.delete(listOf(n.id))
                    Reminders.cancel(app, false, n.id)
                    Reminders.sync(app, true, newId, n.reminder, false)
                }
                if (vaultOpen) reloadVault()
                refresh()
                say("Moved to private notes")
            }
        }
    }

    // ================================================================ share

    /** Share [note] ([vault] / [lockKey] say how its pictures are stored). */
    fun share(note: Note, format: ShareFormat, vault: Boolean, lockKey: SecretKey?) {
        val act = activity.get() ?: return
        val store = storeFor(vault)
        val key = if (vault) vaultKey else lockKey
        viewModelScope.launch {
            try {
                val intent: Intent = withContext(Dispatchers.IO) {
                    Exporter.shareIntent(app, note, format) { store.load(it.id, key) }
                }
                sharing = true
                act.startActivity(intent)
            } catch (e: Exception) {
                say("Couldn't share: ${e.message}")
            }
        }
    }

    fun shareEditor(note: Note, format: ShareFormat) {
        val s = editor ?: return
        share(note, format, s.vault, s.lockKey)
    }

    /** For "share" from a list selection: the full note (decrypted if needed) and its key. */
    fun noteForShare(vault: Boolean, id: Long, then: (Note, SecretKey?) -> Unit) {
        if (vault) {
            vaultAll.firstOrNull { it.id == id }?.let { then(it, null) }; return
        }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { publicStore.get(id) } ?: return@launch
            if (!stored.note.locked) { then(stored.note, null); return@launch }
            val key = unlock(Space.LOCKED_NOTES, "Share locked note", "Confirm it's you") ?: return@launch
            then(withContext(Dispatchers.IO) { decryptLocked(stored, key) }, key)
        }
    }

    // ================================================================ backup

    /** Write every note (normal, locked, private; pictures included) to [uri], encrypted with [password]. */
    fun exportBackup(uri: Uri, password: String) {
        viewModelScope.launch {
            val hasLocked = withContext(Dispatchers.IO) { publicStore.lockedIds().isNotEmpty() }
            val lockKey = if (hasLocked) unlock(Space.LOCKED_NOTES, "Back up locked notes", "Confirm it's you") ?: return@launch else null
            val hasPrivate = withContext(Dispatchers.IO) { Crypto.hasKey(app, Space.PRIVATE) && vaultStore.count() > 0 }
            val vKey = if (hasPrivate) unlock(Space.PRIVATE, "Back up private notes", "Confirm it's you") ?: return@launch else null
            busy = "Making the backup…"
            try {
                val count = withContext(Dispatchers.IO) {
                    val pics = HashMap<String, ByteArray>()
                    val normal = publicStore.list(false).mapNotNull { listed ->
                        val stored = publicStore.get(listed.id) ?: return@mapNotNull null
                        val n = if (stored.note.locked) decryptLocked(stored, lockKey!!) else stored.note
                        n.blockImageIds.forEach { id -> app.publicImages.load(id, lockKey)?.let { pics[id] = it } }
                        n
                    }
                    val private = if (vKey != null) vaultStore.all(vKey).filter { it.deleted == null } else emptyList()
                    private.forEach { n -> n.blockImageIds.forEach { id -> app.vaultImages.load(id, vKey)?.let { pics[id] = it } } }
                    val bytes = BackupFile.write(
                        BackupFile.Content(
                            normal, private, publicStore.folders(),
                            if (vKey != null) vaultStore.folders(vKey) else emptyList(), pics,
                        ),
                        password.toCharArray(),
                    )
                    app.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("Can't write there")
                    normal.size + private.size
                }
                say("Backup saved: $count notes")
            } catch (e: Exception) {
                say("Backup failed: ${e.message}")
            } finally {
                busy = null
            }
        }
    }

    /** Add the notes of a backup file. Notes that are already here (same creation time and title) are skipped. */
    fun importBackup(uri: Uri, password: String, onOpened: () -> Unit) {
        viewModelScope.launch {
            busy = "Opening the backup…"
            val content = try {
                withContext(Dispatchers.IO) {
                    val bytes = app.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Can't read the file")
                    BackupFile.read(bytes, password.toCharArray())
                }
            } catch (e: WrongPasswordException) {
                busy = null; restoreError = "Wrong password. Check it and try again."; return@launch
            } catch (e: Exception) {
                busy = null; onOpened(); say("Couldn't open the backup: ${e.message}"); return@launch
            }
            busy = null
            restoreError = null
            onOpened()
            val lockKey = if (content.notes.any { it.locked }) unlock(Space.LOCKED_NOTES, "Restore locked notes", "Confirm it's you") ?: return@launch else null
            val vKey = if (content.privateNotes.isNotEmpty()) unlock(Space.PRIVATE, "Restore private notes", "Confirm it's you") ?: return@launch else null
            busy = "Restoring…"
            try {
                val added = withContext(Dispatchers.IO) {
                    fun withNewImages(n: Note, store: ImageStore, key: SecretKey?): Note {
                        val blocks = n.blocks.map { b ->
                            if (b !is Block.Image) b
                            else content.images[b.id]?.let { bytes -> b.copy(id = store.save(bytes, key)) } ?: b
                        }
                        return n.copy(blocks = blocks, imageIds = blocks.filterIsInstance<Block.Image>().map { it.id })
                    }
                    var added = 0
                    val existing = (publicStore.list(false) + publicStore.list(true)).map { it.created to it.title }.toSet()
                    content.folders.forEach { publicStore.addFolder(it) }
                    for (n in content.notes) {
                        if ((n.created to n.title) in existing || (n.locked && (n.created to "") in existing)) continue
                        val key = if (n.locked) lockKey else null
                        val note = withNewImages(n, app.publicImages, key)
                        val id = if (n.locked) saveLocked(note, key!!) else publicStore.save(note)
                        Reminders.sync(app, false, id, note.reminder, false)
                        added++
                    }
                    if (vKey != null) {
                        val vExisting = vaultStore.all(vKey).map { it.created to it.title }.toSet()
                        vaultStore.saveFolders(vKey, (vaultStore.folders(vKey) + content.privateFolders).distinct())
                        for (n in content.privateNotes) {
                            if ((n.created to n.title) in vExisting) continue
                            val note = withNewImages(n.copy(locked = false), app.vaultImages, vKey)
                            val id = vaultStore.save(note, vKey)
                            Reminders.sync(app, true, id, note.reminder, false)
                            added++
                        }
                    }
                    added
                }
                if (vaultOpen) {
                    reloadVault()
                    vaultFolderList = withContext(Dispatchers.IO) { vaultStore.folders(vaultKey!!) }
                }
                say(if (added == 0) "Nothing new: those notes are already here" else "Restored $added notes")
            } catch (e: Exception) {
                say("Restore failed: ${e.message}")
            } finally {
                busy = null
            }
            refresh()
        }
    }

    // ================================================================ app in background

    fun onBackground() {
        if (authInProgress) return
        // Save right away (the app may be closed, and the key may be gone when the timer fires).
        editor?.let { s -> saveJob?.cancel(); viewModelScope.launch { saveSession(s) } }
        if (!vaultOpen && editor?.note?.locked != true && trail.none { it.note.locked }) return
        lockJob?.cancel()
        val seconds = prefs.value.autoLockSeconds.let { if (sharing) maxOf(it, 120) else it }
        lockJob = viewModelScope.launch {
            delay(seconds * 1000L)
            lockSensitive()
        }
    }

    fun onForeground() {
        lockJob?.cancel()
        sharing = false
    }

    /** A private page that the browser opened in a normal window, or would: the editor asks what to do. */
    var refusedPage by mutableStateOf<String?>(null)

    /**
     * Opens a web page (or e-mail address) as the settings say. After a private page came up in a normal window, the next
     * one waits until the user has read why ([sure]).
     */
    fun openWeb(ctx: Context, address: String, sure: Boolean = false): WebOpen.Result {
        val p = prefs.value
        val id = p.browser
        val private = id != null && p.privateTabs && address.startsWith("http", true)
        if (private && !sure && p.privateRefused == id) {
            refusedPage = address
            return WebOpen.Result.OPENED
        }
        externalActivity()
        val r = WebOpen.open(ctx, address, id, p.privateTabs)
        if (private && r == WebOpen.Result.OPENED) viewModelScope.launch {
            val fine = WebOpen.cameAsAsked(app, id)
            updatePrefs { it.copy(privateRefused = if (fine) null else id) }
            if (!fine) refusedPage = address
        }
        return r
    }

    /** The system picker / camera is about to cover the app: don't lock for that. */
    fun externalActivity() {
        sharing = true
    }

    private fun lockSensitive() {
        if (wipe?.lockKey != null) { wipe = null; stack.removeAll { it is Screen.Wipe } } // it shows locked notes
        val s = editor
        if (s != null && !s.vault && s.note.locked) {
            saveJob?.cancel()
            editor = null
            dropTrail()
            stack.remove(Screen.Editor)
            viewModelScope.launch { saveSession(s); s.lockKey = null; refresh() }
            images.evictAll()
            WebNames.forget()
        }
        // Locked notes waiting behind the open one (it was opened from a link in them).
        trail.filter { it.note.locked }.forEach { it.lockKey = null }
        trail.removeAll { it.note.locked }
        if (vaultOpen) lockVault()
    }
}
