package io.github.yashvanth1114.vaultnotes.ui

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yashvanth1114.vaultnotes.NotesApp
import io.github.yashvanth1114.vaultnotes.data.Block
import io.github.yashvanth1114.vaultnotes.data.Note
import io.github.yashvanth1114.vaultnotes.data.NoteCodec
import io.github.yashvanth1114.vaultnotes.data.Prefs
import io.github.yashvanth1114.vaultnotes.data.matches
import io.github.yashvanth1114.vaultnotes.data.sortedFor
import io.github.yashvanth1114.vaultnotes.security.AuthResult
import io.github.yashvanth1114.vaultnotes.security.Authenticator
import io.github.yashvanth1114.vaultnotes.security.Crypto
import io.github.yashvanth1114.vaultnotes.security.KeyLostException
import io.github.yashvanth1114.vaultnotes.security.Space
import io.github.yashvanth1114.vaultnotes.share.Exporter
import io.github.yashvanth1114.vaultnotes.share.ShareFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import javax.crypto.SecretKey

sealed interface Screen {
    data object Home : Screen
    data object Vault : Screen
    data class Trash(val vault: Boolean) : Screen
    data object Editor : Screen
    data object Settings : Screen
}

data class UiMessage(val text: String, val action: String? = null, val onAction: (() -> Unit)? = null)

/** The note open in the editor. [note] is the live draft; it is saved shortly after each change. */
class EditorSession(val vault: Boolean, initial: Note, var lockKey: SecretKey?) {
    var note by mutableStateOf(initial)
    internal var lastSaved: Note? = if (initial.id != 0L) initial else null
    val isNew = initial.id == 0L
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NotesApp
    private val publicStore = app.publicStore
    private val vaultStore = app.vaultStore
    private val settings = app.settings
    val prefs: StateFlow<Prefs> = settings.prefs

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
    private var vaultAll by mutableStateOf<List<Note>>(emptyList())

    val vaultNotes: List<Note>
        get() = vaultAll.filter { it.deleted == null && it.matches(vaultQuery) }.sortedFor(prefs.value.sort)
    val vaultTrash: List<Note>
        get() = vaultAll.filter { it.deleted != null }.sortedByDescending { it.deleted }

    // ---- editor
    var editor by mutableStateOf<EditorSession?>(null)
        private set
    private var saveJob: Job? = null
    private val saveMutex = Mutex()

    /** A key that can no longer be used (screen lock removed): offer to erase what it protected. */
    var keyLost by mutableStateOf<Space?>(null)

    /** Hide the screen from screenshots and the recent-apps preview while anything secret is showing. */
    val secure: Boolean
        get() = vaultOpen || editor?.let { it.vault || it.note.locked } == true

    private var activity = WeakReference<FragmentActivity>(null)
    private var authInProgress = false
    private var sharing = false
    private var lockJob: Job? = null
    private var refreshJob: Job? = null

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
            Screen.Editor -> closeEditor()
            Screen.Vault -> lockVault()
            null, Screen.Home -> Unit
            else -> stack.removeAt(stack.lastIndex).also { if (top is Screen.Trash) refresh() }
        }
    }

    // ================================================================ lists

    fun refresh() {
        refreshJob?.cancel()
        val q = query
        val f = folder
        val sort = prefs.value.sort
        refreshJob = viewModelScope.launch {
            val (n, fs) = withContext(Dispatchers.IO) { publicStore.list(false, q, f).sortedFor(sort) to publicStore.folders() }
            notes = n
            folders = fs
            loaded = true
            if (stack.any { it is Screen.Trash && !it.vault }) refreshTrash()
        }
    }

    private fun refreshTrash() {
        viewModelScope.launch {
            trash = withContext(Dispatchers.IO) { publicStore.list(true) }.sortedByDescending { it.deleted }
        }
    }

    fun search(q: String) {
        query = q
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            delay(150)
            refresh()
        }
    }

    fun searchPrivate(q: String) {
        vaultQuery = q
    }

    fun selectFolder(f: String?) {
        folder = f
        refresh()
    }

    fun updatePrefs(change: (Prefs) -> Prefs) {
        val sortBefore = prefs.value.sort
        settings.update(change)
        if (prefs.value.sort != sortBefore) refresh()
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
        val act = activity.get() ?: return null
        val auth = Authenticator(act)
        auth.unavailableReason()?.let { say(it); return null }
        val pending = try {
            withContext(Dispatchers.IO) { Crypto.prepare(app, space) }
        } catch (e: KeyLostException) {
            keyLost = space
            return null
        } catch (e: Exception) {
            say("Couldn't prepare the key: ${e.message}")
            return null
        }
        authInProgress = true
        val result = try {
            auth.authenticate(title, subtitle, pending.cipher)
        } finally {
            authInProgress = false
        }
        return when (result) {
            is AuthResult.Success -> try {
                withContext(Dispatchers.IO) { Crypto.complete(app, pending) }
            } catch (e: Exception) {
                say("Couldn't open the key: ${e.message}")
                null
            }
            AuthResult.Cancelled -> null
            is AuthResult.Error -> {
                say(result.message); null
            }
        }
    }

    /** Erase what a lost key protected, so that space can be used again. */
    fun resetSpace(space: Space) {
        keyLost = null
        io {
            when (space) {
                Space.LOCKED_NOTES -> publicStore.deleteLocked()
                Space.PRIVATE -> vaultStore.deleteAll()
            }
            Crypto.reset(app, space)
            say(if (space == Space.PRIVATE) "Private notes were reset" else "Locked notes were removed")
        }
    }

    private fun decryptLocked(stored: io.github.yashvanth1114.vaultnotes.data.PublicStore.Stored, key: SecretKey): Note =
        stored.note.copy(blocks = NoteCodec.blocksFromJson(Crypto.openText(key, stored.cipher!!)))

    private fun lockedCipher(note: Note, key: SecretKey): ByteArray =
        Crypto.sealText(key, NoteCodec.blocksToJson(note.blocks))

    // ================================================================ private notes

    fun openVault() {
        if (vaultOpen) {
            if (stack.lastOrNull() != Screen.Vault) push(Screen.Vault)
            return
        }
        viewModelScope.launch {
            val key = unlock(Space.PRIVATE, "Private notes", "Confirm it's you to open your private notes") ?: return@launch
            vaultKey = key
            vaultAll = withContext(Dispatchers.IO) {
                val all = vaultStore.all(key)
                // Private trash also empties itself after 30 days.
                val cutoff = System.currentTimeMillis() - NotesApp.TRASH_DAYS * 86_400_000L
                val old = all.filter { (it.deleted ?: Long.MAX_VALUE) < cutoff }
                if (old.isNotEmpty()) vaultStore.delete(old.map { it.id })
                all - old.toSet()
            }
            vaultQuery = ""
            vaultOpen = true
            push(Screen.Vault)
        }
    }

    /** Close private notes: the key and every decrypted note leave memory. */
    fun lockVault() {
        val s = editor
        if (s != null && s.vault) {
            saveJob?.cancel()
            val key = vaultKey
            viewModelScope.launch { saveSession(s, vaultKeyOverride = key) }
            editor = null
        }
        vaultKey = null
        vaultOpen = false
        vaultAll = emptyList()
        vaultQuery = ""
        stack.removeAll { it == Screen.Vault || (it is Screen.Trash && it.vault) || (it == Screen.Editor && editor == null) }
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
                vaultAll.filter { it.id in ids }.forEach { vaultStore.save(change(it), key) }
            }
            reloadVault()
        }
    }

    // ================================================================ selection actions

    fun setPinned(vault: Boolean, ids: Set<Long>, pinned: Boolean) {
        if (vault) vaultChange(ids) { it.copy(pinned = pinned) } else io { publicStore.setPinned(ids, pinned) }
    }

    fun setColor(vault: Boolean, ids: Set<Long>, color: Int) {
        if (vault) vaultChange(ids) { it.copy(color = color) } else io { publicStore.setColor(ids, color) }
    }

    fun moveToFolder(ids: Set<Long>, folder: String?) = io {
        if (folder != null) publicStore.addFolder(folder)
        publicStore.setFolder(ids, folder)
        say(if (folder == null) "Removed from folder" else "Moved to “$folder”")
    }

    fun moveToTrash(vault: Boolean, ids: Set<Long>) {
        val now = System.currentTimeMillis()
        if (vault) vaultChange(ids) { it.copy(deleted = now) } else io { publicStore.trash(ids) }
        val n = ids.size
        say(if (n == 1) "Note moved to trash" else "$n notes moved to trash", "Undo") { restore(vault, ids) }
    }

    fun restore(vault: Boolean, ids: Set<Long>) {
        if (vault) vaultChange(ids) { it.copy(deleted = null) } else io { publicStore.restore(ids) }
    }

    fun deleteForever(vault: Boolean, ids: Set<Long>) {
        if (vault) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) { vaultStore.delete(ids) }
                reloadVault()
            }
        } else io { publicStore.delete(ids) }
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
                        if (locked) publicStore.save(stored.note.copy(locked = true), lockedCipher(stored.note, key))
                        else publicStore.save(decryptLocked(stored, key).copy(locked = false))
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
            val key = vaultKey ?: unlock(Space.PRIVATE, "Move to private notes", "Confirm it's you") ?: return@launch
            try {
                withContext(Dispatchers.IO) {
                    for (id in ids) {
                        val stored = publicStore.get(id) ?: continue
                        val full = if (stored.note.locked) decryptLocked(stored, lockKey!!) else stored.note
                        vaultStore.save(full.copy(id = 0, locked = false, folder = null, deleted = null), key)
                        publicStore.delete(listOf(id))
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
                    publicStore.save(n.copy(id = 0, locked = false, deleted = null))
                    vaultStore.delete(listOf(n.id))
                }
            }
            reloadVault()
            refresh()
            say(if (ids.size == 1) "Moved to notes" else "${ids.size} notes moved to notes")
        }
    }

    // ---- folders
    fun addFolder(name: String) = io { publicStore.addFolder(name.trim()) }

    fun renameFolder(old: String, new: String) = io {
        publicStore.renameFolder(old, new.trim())
        if (folder == old) folder = new.trim()
    }

    fun deleteFolder(name: String) = io {
        publicStore.deleteFolder(name)
        if (folder == name) folder = null
    }

    // ================================================================ editor

    fun newNote(vault: Boolean, checklist: Boolean) {
        val blocks = if (checklist) listOf<Block>(Block.Check("")) else listOf(Block.Text(""))
        editor = EditorSession(vault, Note(blocks = blocks, folder = if (vault) null else folder), null)
        push(Screen.Editor)
    }

    fun openNote(vault: Boolean, listed: Note) {
        if (vault) {
            editor = EditorSession(true, vaultAll.firstOrNull { it.id == listed.id } ?: return, null)
            push(Screen.Editor)
            return
        }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { publicStore.get(listed.id) } ?: return@launch
            if (!stored.note.locked) {
                editor = EditorSession(false, stored.note, null)
                push(Screen.Editor)
                return@launch
            }
            val key = unlock(Space.LOCKED_NOTES, "Open locked note", stored.note.title.ifBlank { "Confirm it's you" })
                ?: return@launch
            val full = try {
                withContext(Dispatchers.IO) { decryptLocked(stored, key) }
            } catch (e: Exception) {
                say("This note couldn't be decrypted"); return@launch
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
            saveSession(s)
        }
    }

    private suspend fun saveSession(s: EditorSession, vaultKeyOverride: SecretKey? = null) = saveMutex.withLock {
        val n = s.note
        val last = s.lastSaved
        if (last != null && sameContent(n, last)) return@withLock
        if (n.id == 0L && n.isBlank) return@withLock
        val toSave = n.copy(updated = if (last == null || n.title != last.title || n.blocks != last.blocks) System.currentTimeMillis() else n.updated)
        try {
            val id = withContext(Dispatchers.IO) {
                if (s.vault) {
                    val key = vaultKeyOverride ?: vaultKey ?: error("Private notes are locked")
                    vaultStore.save(toSave, key)
                } else if (toSave.locked) {
                    val key = s.lockKey ?: error("Locked note without key")
                    publicStore.save(toSave, lockedCipher(toSave, key))
                } else publicStore.save(toSave)
            }
            val saved = toSave.copy(id = id)
            s.lastSaved = saved
            if (s.note.id != id || s.note.updated != saved.updated) s.note = s.note.copy(id = id, updated = saved.updated)
            if (s.vault && vaultOpen) vaultAll = vaultAll.filter { it.id != id } + saved
        } catch (e: Exception) {
            say("Couldn't save: ${e.message}")
        }
    }

    private fun sameContent(a: Note, b: Note) =
        a.title == b.title && a.blocks == b.blocks && a.color == b.color && a.pinned == b.pinned &&
            a.folder == b.folder && a.locked == b.locked

    fun closeEditor() {
        val s = editor ?: run { stack.remove(Screen.Editor); return }
        saveJob?.cancel()
        editor = null
        stack.remove(Screen.Editor)
        viewModelScope.launch {
            if (s.note.isBlank && s.note.id != 0L) {
                // Everything was erased: drop the empty note instead of keeping a blank card.
                withContext(Dispatchers.IO) {
                    if (s.vault) vaultKey?.let { vaultStore.delete(listOf(s.note.id)) } else publicStore.delete(listOf(s.note.id))
                }
                if (s.vault) reloadVault()
            } else {
                saveSession(s)
            }
            s.lockKey = null
            refresh()
        }
    }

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
            if (s.vault) {
                val key = vaultKey ?: return@launch
                editor = null
                stack.remove(Screen.Editor)
                withContext(Dispatchers.IO) {
                    publicStore.save(s.note.copy(id = 0, locked = false, deleted = null, updated = System.currentTimeMillis()))
                    if (s.note.id != 0L) vaultStore.delete(listOf(s.note.id))
                }
                reloadVault()
                refresh()
                say("Moved to notes")
            } else {
                val key = vaultKey ?: unlock(Space.PRIVATE, "Move to private notes", "Confirm it's you") ?: return@launch
                editor = null
                stack.remove(Screen.Editor)
                withContext(Dispatchers.IO) {
                    vaultStore.save(s.note.copy(id = 0, locked = false, folder = null, deleted = null, updated = System.currentTimeMillis()), key)
                    if (s.note.id != 0L) publicStore.delete(listOf(s.note.id))
                }
                if (vaultOpen) reloadVault()
                refresh()
                say("Moved to private notes")
            }
        }
    }

    // ================================================================ share

    fun share(note: Note, format: ShareFormat) {
        val act = activity.get() ?: return
        viewModelScope.launch {
            try {
                val intent: Intent = withContext(Dispatchers.IO) { Exporter.shareIntent(app, note, format) }
                sharing = true
                act.startActivity(intent)
            } catch (e: Exception) {
                say("Couldn't share: ${e.message}")
            }
        }
    }

    /** For "share" from a list selection: the full note (decrypted if needed). */
    fun noteForShare(vault: Boolean, id: Long, then: (Note) -> Unit) {
        if (vault) {
            vaultAll.firstOrNull { it.id == id }?.let(then); return
        }
        viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) { publicStore.get(id) } ?: return@launch
            if (!stored.note.locked) { then(stored.note); return@launch }
            val key = unlock(Space.LOCKED_NOTES, "Share locked note", "Confirm it's you") ?: return@launch
            then(withContext(Dispatchers.IO) { decryptLocked(stored, key) })
        }
    }

    // ================================================================ app in background

    fun onBackground() {
        if (authInProgress) return
        // Save right away (the app may be closed, and the key may be gone when the timer fires).
        editor?.let { s -> saveJob?.cancel(); viewModelScope.launch { saveSession(s) } }
        if (!vaultOpen && editor?.note?.locked != true) return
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

    private fun lockSensitive() {
        val s = editor
        if (s != null && !s.vault && s.note.locked) {
            saveJob?.cancel()
            editor = null
            stack.remove(Screen.Editor)
            viewModelScope.launch { saveSession(s); s.lockKey = null; refresh() }
        }
        if (vaultOpen) lockVault()
    }
}
