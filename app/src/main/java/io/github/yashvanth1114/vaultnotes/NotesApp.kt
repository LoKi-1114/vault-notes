package io.github.yashvanth1114.vaultnotes

import android.app.Application
import io.github.yashvanth1114.vaultnotes.data.PublicStore
import io.github.yashvanth1114.vaultnotes.data.Settings
import io.github.yashvanth1114.vaultnotes.data.VaultStore
import io.github.yashvanth1114.vaultnotes.share.Exporter
import kotlin.concurrent.thread

class NotesApp : Application() {
    val publicStore by lazy { PublicStore(this) }
    val vaultStore by lazy { VaultStore(this) }
    val settings by lazy { Settings(this) }

    override fun onCreate() {
        super.onCreate()
        thread(name = "startup-cleanup") {
            Exporter.clearOld(this)
            // The trash keeps notes for 30 days.
            runCatching { publicStore.emptyTrash(System.currentTimeMillis() - TRASH_DAYS * 86_400_000L) }
        }
    }

    companion object {
        const val TRASH_DAYS = 30
    }
}
