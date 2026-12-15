package io.github.yashvanth1114.vaultnotes

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.snapshotFlow
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import io.github.yashvanth1114.vaultnotes.ui.AppRoot
import io.github.yashvanth1114.vaultnotes.ui.AppViewModel
import io.github.yashvanth1114.vaultnotes.ui.SearchTrace
import kotlinx.coroutines.launch

/** A FragmentActivity because the fingerprint prompt (androidx.biometric) needs one. */
class MainActivity : FragmentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        vm.attach(this)
        setContent { AppRoot(vm) }
        lifecycleScope.launch {
            snapshotFlow { vm.secure }.collect { secure ->
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        if (savedInstanceState == null) window.decorView.post { vm.referrer = referrer; vm.handleIntent(intent) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        SearchTrace.key(event) // no-op unless search timing is turned on (see SearchTrace)
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        window.decorView.post { vm.referrer = referrer; vm.handleIntent(intent) }
    }

    override fun onStart() {
        super.onStart()
        vm.onForeground()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) vm.onBackground()
    }
}
