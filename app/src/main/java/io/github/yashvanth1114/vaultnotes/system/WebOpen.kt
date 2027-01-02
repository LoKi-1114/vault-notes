package io.github.yashvanth1114.vaultnotes.system

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import kotlinx.coroutines.delay

/**
 * Opens web pages in the browser chosen in the settings, if wanted in a private window.
 *
 * Browsers decide themselves what other apps may ask for. Chrome, Brave and their relatives ignore a wish for an
 * incognito tab, but open a one-time private page ("ephemeral custom tab": nothing kept, no cookies of the browser) on
 * top of this app. Firefox opens a real private tab. Browsers that can do neither are never used for private pages.
 *
 * Brave has a switch of its own, "Open external links in Brave". While it is off, Brave treats every page from another app
 * as a normal one, private or not (BraveLaunchIntentDispatcher.isCustomTabIntent), and no app can see how it is set.
 * So [cameAsAsked] looks afterwards whether the page really came up on top of this app.
 */
object WebOpen {

    enum class Private { TAB, ONE_TIME_PAGE, NO }

    class Browser(val id: String, val name: String, val icon: Drawable?, val private: Private)

    enum class Result { OPENED, NO_APP, NO_PRIVATE }

    private const val TABS_SERVICE = "android.support.customtabs.action.CustomTabsService"
    private const val EPHEMERAL = "androidx.browser.customtabs.category.EphemeralBrowsing"
    private const val EXTRA_SESSION = "android.support.customtabs.extra.SESSION"
    private const val EXTRA_TITLE = "android.support.customtabs.extra.TITLE_VISIBILITY"
    private const val EXTRA_EPHEMERAL = "androidx.browser.customtabs.extra.ENABLE_EPHEMERAL_BROWSING"
    private const val EXTRA_FIREFOX_PRIVATE = "private_browsing_mode"
    private val firefox = setOf("org.mozilla.firefox", "org.mozilla.firefox_beta", "org.mozilla.fenix")
    /** Browsers whose every page is private. */
    private val alwaysPrivate = setOf("org.mozilla.focus", "org.mozilla.klar")

    private val brave = setOf("com.brave.browser", "com.brave.browser_beta", "com.brave.browser_nightly")

    fun isBrave(id: String?) = id in brave

    private fun view(address: String) = Intent(Intent.ACTION_VIEW, Uri.parse(address))

    private fun privateOf(pm: PackageManager, id: String): Private = when {
        id in firefox || id in alwaysPrivate -> Private.TAB
        pm.queryIntentServices(Intent(TABS_SERVICE).addCategory(EPHEMERAL).setPackage(id), 0).isNotEmpty() -> Private.ONE_TIME_PAGE
        else -> Private.NO
    }

    /** The browsers on this phone (apps that open any web address, not only those of one site). */
    fun browsers(ctx: Context): List<Browser> {
        val pm = ctx.packageManager
        val any = view("https://").addCategory(Intent.CATEGORY_BROWSABLE)
        return pm.queryIntentActivities(any, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map {
                val app = it.activityInfo.applicationInfo
                Browser(app.packageName, pm.getApplicationLabel(app).toString(), runCatching { pm.getApplicationIcon(app) }.getOrNull(), privateOf(pm, app.packageName))
            }
            .sortedBy { it.name.lowercase() }
    }

    /**
     * Right after [open] with private = true: false if [browser] opened the page in a normal window instead. A one-time
     * page lies in this app's own task, a normal window doesn't. Unclear cases count as fine.
     */
    suspend fun cameAsAsked(ctx: Context, browser: String): Boolean {
        if (privateOf(ctx.packageManager, browser) != Private.ONE_TIME_PAGE) return true
        val am = ctx.getSystemService(ActivityManager::class.java)
        var other = false
        repeat(25) {
            delay(200)
            val top = runCatching { am.appTasks.firstOrNull()?.taskInfo?.topActivity }.getOrNull()
            if (top != null && top.packageName == browser && "customtabs" in top.className) return true
            other = top == null || top.packageName != ctx.packageName // e.g. the browser's welcome page
        }
        return other
    }

    /**
     * Opens [address] in [browser] (null = the phone's default). A page that was to be [private] is never opened in a
     * normal window instead: then the answer is NO_PRIVATE and nothing is opened.
     */
    fun open(ctx: Context, address: String, browser: String?, private: Boolean): Result {
        val intent = view(address)
        val web = address.startsWith("http://", true) || address.startsWith("https://", true)
        if (web && browser != null) {
            intent.setPackage(browser)
            if (private) when (privateOf(ctx.packageManager, browser)) {
                Private.TAB -> intent.putExtra(EXTRA_FIREFOX_PRIVATE, true)
                Private.ONE_TIME_PAGE -> intent.putExtras(Bundle().apply {
                    putBinder(EXTRA_SESSION, null) // makes it a custom tab
                    putBoolean(EXTRA_EPHEMERAL, true)
                    putInt(EXTRA_TITLE, 1)
                })
                Private.NO -> return Result.NO_PRIVATE
            }
        }
        return try {
            ctx.startActivity(intent)
            Result.OPENED
        } catch (e: ActivityNotFoundException) {
            Result.NO_APP
        } catch (e: SecurityException) {
            Result.NO_APP
        }
    }
}
