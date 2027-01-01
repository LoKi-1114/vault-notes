package io.github.yashvanth1114.vaultnotes.system

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle

/**
 * Opens web pages in the browser chosen in the settings, if wanted in a private window.
 *
 * Browsers decide themselves what other apps may ask for. Chrome, Brave and their relatives ignore a wish for an
 * incognito tab, but open a one-time private page ("ephemeral custom tab": nothing kept, no cookies of the browser) on
 * top of this app. Firefox opens a real private tab. Browsers that can do neither are never used for private pages.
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
