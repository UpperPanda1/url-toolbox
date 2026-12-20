package io.github.upperpanda1.urltoolbox.entry

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import androidx.core.net.toUri
import io.github.upperpanda1.urltoolbox.MainActivity

/**
 * Opens a web link in a real browser, never in URL Toolbox itself (ui-build-plan.md §4.10). Returns
 * false when there is no browser to open it, so the screen can offer Copy instead.
 */
class BrowserLauncher(
    private val context: Context,
) {
    fun open(link: String): Boolean {
        val uri = link.toUri()
        // Only web links are ever opened (SE-1).
        if (uri.scheme?.lowercase() !in WEB_SCHEMES) return false
        return try {
            when (val choice = BrowserPicker.pick(candidates())) {
                is BrowserChoice.Launch -> {
                    launch(uri, choice)
                    true
                }
                is BrowserChoice.Chooser -> {
                    chooser(uri)
                    true
                }
                BrowserChoice.None -> false
            }
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    private fun candidates(): BrowserCandidates {
        val pm = context.packageManager
        val probe = viewIntent("https://example.com/".toUri())
        val browsers = pm.queryIntentActivities(probe, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }
        val default = pm.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        val customTabs =
            pm
                .queryIntentServices(Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION), 0)
                .map { it.serviceInfo.packageName }
                .toSet()
        return BrowserCandidates(browsers, default, customTabs, context.packageName)
    }

    private fun launch(
        uri: Uri,
        choice: BrowserChoice.Launch,
    ) {
        if (choice.customTab) {
            val tab = CustomTabsIntent.Builder().build()
            tab.intent.setPackage(choice.packageName)
            tab.launchUrl(context, uri)
        } else {
            context.startActivity(viewIntent(uri).setPackage(choice.packageName))
        }
    }

    private fun chooser(uri: Uri) {
        val chooser =
            Intent
                .createChooser(viewIntent(uri), null)
                .putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(context, MainActivity::class.java)))
        context.startActivity(chooser)
    }

    private fun viewIntent(uri: Uri) = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE)

    private companion object {
        val WEB_SCHEMES = setOf("http", "https")
    }
}
