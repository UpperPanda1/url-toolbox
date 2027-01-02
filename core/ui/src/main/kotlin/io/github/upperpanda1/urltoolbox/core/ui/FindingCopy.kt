package io.github.upperpanda1.urltoolbox.core.ui

import androidx.annotation.StringRes
import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity

/**
 * One reason as the reader sees it (ui-build-plan.md §4.5): a title, a sentence, and the evidence in
 * mono where it is a piece of the link. Evidence the engine words in English (such as "12 parts")
 * isn't shown, so the screen's language stays in string resources.
 */
data class FindingCopy(
    @param:StringRes val title: Int,
    val titleArgs: List<String>,
    @param:StringRes val text: Int,
    val textArgs: List<String>,
    val evidence: String?,
)

/** [host] and [registrableDomain] come from the inspection the finding belongs to. */
fun Finding.copy(
    host: String?,
    registrableDomain: String?,
): FindingCopy =
    when (kind) {
        FindingKind.USERINFO_DECEPTION ->
            FindingCopy(
                R.string.finding_userinfo_title,
                emptyList(),
                R.string.finding_userinfo_text,
                listOfNotNull(host),
                evidence,
            )
        FindingKind.NON_STANDARD_PORT ->
            FindingCopy(
                R.string.finding_port_title,
                emptyList(),
                R.string.finding_port_text,
                listOf(evidence.removePrefix(":")),
                null,
            )
        FindingKind.PUNYCODE_HOST -> {
            val unicode = evidence.substringBefore(" (")
            val ascii = evidence.substringAfter(" (", "").removeSuffix(")")
            FindingCopy(
                R.string.finding_punycode_title,
                emptyList(),
                if (severity == Severity.INFO) R.string.finding_international_text else R.string.finding_punycode_text,
                listOf(unicode, ascii),
                null,
            )
        }
        FindingKind.CONFUSABLE_LOOKALIKE, FindingKind.TYPOSQUAT, FindingKind.BRAND_IN_SUBDOMAIN,
        FindingKind.BRAND_NAME,
        ->
            brandCopy(
                registrableDomain,
            )
        FindingKind.FAKE_ENDING ->
            FindingCopy(
                R.string.finding_fake_ending_title,
                listOf(evidence),
                R.string.finding_fake_ending_text,
                listOfNotNull(registrableDomain),
                null,
            )
        FindingKind.VERY_LONG_URL ->
            FindingCopy(
                R.string.finding_long_title,
                emptyList(),
                R.string.finding_long_text,
                listOf(evidence.substringBefore(' ')),
                null,
            )
        FindingKind.SCANNERS_FLAG_IT -> scannersCopy(host)
        // Named, because after a trace it can be another site than the one on the card.
        FindingKind.NEW_SITE ->
            FindingCopy(
                R.string.finding_new_site_title,
                emptyList(),
                R.string.finding_new_site_text,
                listOf(evidence),
                null,
            )
        else -> {
            // Every other kind is a fixed title and sentence; FindingCopyTest checks that all kinds have copy.
            val fixed = fixedCopy.getValue(kind)
            FindingCopy(fixed.title, emptyList(), fixed.text, emptyList(), evidence.takeIf { fixed.showEvidence })
        }
    }

/** The same numbers as on the card VirusTotal, and why few of them are only a warning. */
private fun Finding.scannersCopy(foundHost: String?): FindingCopy {
    val numbers = listOf(evidence.substringBefore('/'), evidence.substringAfter('/'))
    val (title, text) =
        when {
            // Of the link as found, while the card shows the page a trace led to.
            foundHost != null && numbers.first() == "1" ->
                R.string.finding_scanner_found_title to R.string.finding_scanner_found_text
            foundHost != null -> R.string.finding_scanners_found_title to R.string.finding_scanners_found_text
            severity == Severity.DANGER -> R.string.finding_scanners_title to R.string.finding_scanners_text
            numbers.first() == "1" -> R.string.finding_scanner_title to R.string.finding_scanner_text
            else -> R.string.finding_scanners_unsure_title to R.string.finding_scanners_unsure_text
        }
    return FindingCopy(title, emptyList(), text, numbers + listOfNotNull(foundHost), null)
}

/** A lookalike's copy names the brand by its own address, which reads better than the engine's key. */
private fun Finding.brandCopy(registrableDomain: String?): FindingCopy {
    val brand = listOfNotNull(relatedDomain ?: relatedBrand)
    return when (kind) {
        FindingKind.CONFUSABLE_LOOKALIKE ->
            FindingCopy(R.string.finding_confusable_title, brand, R.string.finding_confusable_text, brand, evidence)
        FindingKind.TYPOSQUAT ->
            FindingCopy(
                R.string.finding_typosquat_title,
                brand,
                R.string.finding_typosquat_text,
                brand,
                evidence,
            )
        FindingKind.BRAND_NAME ->
            FindingCopy(R.string.finding_brand_name_title, brand, R.string.finding_brand_name_text, brand, evidence)
        else ->
            FindingCopy(
                R.string.finding_brand_subdomain_title,
                brand,
                R.string.finding_brand_subdomain_text,
                listOfNotNull(registrableDomain),
                evidence,
            )
    }
}

/** @property showEvidence true when the evidence is a piece of the link worth showing under the reason. */
private class FixedCopy(
    @param:StringRes val title: Int,
    @param:StringRes val text: Int,
    val showEvidence: Boolean,
)

private val fixedCopy: Map<FindingKind, FixedCopy> =
    mapOf(
        FindingKind.PLAIN_HTTP to FixedCopy(R.string.finding_plain_http_title, R.string.finding_plain_http_text, false),
        FindingKind.IP_LITERAL_HOST to FixedCopy(R.string.finding_ip_title, R.string.finding_ip_text, true),
        FindingKind.PRIVATE_ADDRESS to FixedCopy(R.string.finding_private_title, R.string.finding_private_text, true),
        FindingKind.MIXED_SCRIPT_LABEL to
            FixedCopy(R.string.finding_mixed_script_title, R.string.finding_mixed_script_text, true),
        FindingKind.INVISIBLE_OR_BIDI_CHARS to
            FixedCopy(R.string.finding_hidden_title, R.string.finding_hidden_text, true),
        FindingKind.ENCODED_HOST_OR_PATH_TRICKS to
            FixedCopy(R.string.finding_encoded_title, R.string.finding_encoded_text, false),
        FindingKind.EXCESSIVE_SUBDOMAINS to
            FixedCopy(R.string.finding_subdomains_title, R.string.finding_subdomains_text, false),
        FindingKind.KNOWN_SHORTENER to
            FixedCopy(R.string.finding_shortener_title, R.string.finding_shortener_text, false),
        FindingKind.DEVICE_LOGIN to
            FixedCopy(R.string.finding_device_login_title, R.string.finding_device_login_text, false),
        FindingKind.UNREADABLE_REDIRECT to
            FixedCopy(R.string.finding_unreadable_title, R.string.finding_unreadable_text, true),
        FindingKind.CHECK_INCOMPLETE to
            FixedCopy(R.string.finding_incomplete_title, R.string.finding_incomplete_text, false),
        FindingKind.NON_HTTP_SCHEME to FixedCopy(R.string.finding_non_web_title, R.string.finding_non_web_text, true),
        FindingKind.SCRIPT_REDIRECT to FixedCopy(R.string.finding_script_title, R.string.finding_script_text, false),
        FindingKind.HTTPS_DOWNGRADE to
            FixedCopy(R.string.finding_downgrade_title, R.string.finding_downgrade_text, true),
        FindingKind.TLS_PROBLEM to FixedCopy(R.string.finding_tls_title, R.string.finding_tls_text, true),
        FindingKind.TOO_MANY_REDIRECTS to
            FixedCopy(R.string.finding_too_many_title, R.string.finding_too_many_text, false),
        FindingKind.REDIRECT_LOOP to FixedCopy(R.string.finding_loop_title, R.string.finding_loop_text, true),
    )
