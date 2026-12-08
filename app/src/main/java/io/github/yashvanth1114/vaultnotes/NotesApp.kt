package io.github.yashvanth1114.vaultnotes

import android.app.Application
import io.github.yashvanth1114.vaultnotes.data.ImageStore
import io.github.yashvanth1114.vaultnotes.data.PublicStore
import io.github.yashvanth1114.vaultnotes.data.Settings
import io.github.yashvanth1114.vaultnotes.data.VaultStore
import io.github.yashvanth1114.vaultnotes.share.Exporter
import java.io.File
import kotlin.concurrent.thread

class NotesApp : Application() {
    val publicStore by lazy { PublicStore(this) }
    val vaultStore by lazy { VaultStore(this) }
    val settings by lazy { Settings(this) }
    /** Pictures of normal notes (plain) and of locked notes (encrypted). */
    val publicImages by lazy { ImageStore(File(filesDir, "images")) }
    /** Pictures of private notes (encrypted), next to the private database. */
    val vaultImages by lazy { ImageStore(File(noBackupFilesDir, "vault/images")) }

    override fun onCreate() {
        super.onCreate()
        thread(name = "startup-cleanup") {
            Exporter.clearOld(this)
            File(cacheDir, "camera").deleteRecursively() // older versions kept photos here
            File(cacheDir, "share").deleteRecursively()
            File(filesDir, "tmp/camera").deleteRecursively()
            runCatching {
                // The trash keeps notes for 30 days.
                publicStore.emptyTrash(System.currentTimeMillis() - TRASH_DAYS * 86_400_000L).forEach { publicImages.delete(it) }
                // Pictures no note refers to any more (removed from a note, or the note was deleted).
                publicImages.sweep(publicStore.allImageIds())
                vaultImages.sweep(vaultStore.allImageIds())
            }
        }
    }

    companion object {
        const val TRASH_DAYS = 30
    }
}
