package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl

/**
 * Links that let another device into the account of whoever opens them. They are meant for your own new device, with
 * the code on its screen; whoever gets you to open theirs is in (url-safety-engine.md §3.1).
 */
object DeviceLogin : Analyzer {
    /** Telegram's and Signal's own links, `tg://login?token=…` (or `tg:login?…`) and `sgnl://linkdevice?…`. */
    private val appLink = Regex("^(tg:(//)?login/?\\?(.*&)?token=|sgnl://linkdevice/?\\?)", RegexOption.IGNORE_CASE)

    override fun analyze(url: ParsedHttpUrl): List<Finding> {
        val host = url.asciiHost.removePrefix("www.")
        val path = url.path
        val found =
            when {
                host == "wa.me" -> path.startsWith("/settings/linked_devices")
                url.registrableDomain in DISCORD -> path.startsWith("/ra/") && path != "/ra/"
                host == "s.team" -> path.startsWith("/q/")
                else -> false
            }
        return if (found) listOf(finding(host)) else emptyList()
    }

    /** For a link that isn't a web link, as written. */
    fun analyzeAppLink(link: String): List<Finding> =
        if (appLink.containsMatchIn(link)) listOf(finding(link.substringBefore('?'))) else emptyList()

    private fun finding(evidence: String) = Finding(FindingKind.DEVICE_LOGIN, Severity.CAUTION, evidence)

    private val DISCORD = setOf("discord.com", "discordapp.com")
}
