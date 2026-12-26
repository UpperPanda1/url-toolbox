package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.LinkReport
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict

/**
 * What a scanners' report adds to a check (url-safety-engine.md §5). Two scanners that call the link harmful make it a
 * danger; one, or some that are only unsure, a caution, because a single one is sometimes wrong. Null when nobody
 * flags it: that proves nothing, since new phishing pages are often not known yet.
 */
fun LinkReport.finding(): Finding? {
    val severity =
        when {
            harmful >= ENOUGH_FOR_DANGER -> Severity.DANGER
            flagged > 0 -> Severity.CAUTION
            else -> return null
        }
    return Finding(FindingKind.SCANNERS_FLAG_IT, severity, "$flagged/$scanners")
}

/**
 * This verdict, or a worse one when [finding] calls for it. A report never improves a verdict. It counts by itself
 * and not together with the engine's own cautions, so one scanner's false alarm can't make a plain-HTTP page a danger.
 */
fun Verdict.with(finding: Finding?): Verdict =
    when (finding?.severity) {
        Severity.DANGER -> Verdict.DANGER
        Severity.CAUTION -> maxOf(this, Verdict.CAUTION)
        Severity.INFO, null -> this
    }

private const val ENOUGH_FOR_DANGER = 2
