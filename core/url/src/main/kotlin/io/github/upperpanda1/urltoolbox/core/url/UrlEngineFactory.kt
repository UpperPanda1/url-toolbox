package io.github.upperpanda1.urltoolbox.core.url

import io.github.upperpanda1.urltoolbox.core.url.analyze.DeviceLogin
import io.github.upperpanda1.urltoolbox.core.url.analyze.HostAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.SchemeAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.analyze.ShortenerAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.clean.BundledRules
import io.github.upperpanda1.urltoolbox.core.url.clean.UrlCleaner
import io.github.upperpanda1.urltoolbox.core.url.lookalike.BrandAnalyzer
import io.github.upperpanda1.urltoolbox.core.url.lookalike.BrandIndex

/**
 * Builds the offline engine from the bundled rules and lists. Load once and reuse; it is thread-safe.
 * The character checks are not in the list: [UrlInspector] runs them on the original text itself.
 */
object UrlEngineFactory {
    fun create(removeReferralMarketing: Boolean = true): UrlInspector =
        UrlInspector(
            cleaner = UrlCleaner(BundledRules.load(), removeReferralMarketing),
            analyzers =
                listOf(
                    SchemeAnalyzer,
                    HostAnalyzer(),
                    ShortenerAnalyzer.bundled(),
                    DeviceLogin,
                    BrandAnalyzer(BrandIndex.bundled()),
                ),
        )
}
