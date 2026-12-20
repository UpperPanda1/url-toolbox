package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.Finding
import io.github.upperpanda1.urltoolbox.core.url.ParsedHttpUrl

/** One offline check on a web link (url-safety-engine.md §3). */
fun interface Analyzer {
    fun analyze(url: ParsedHttpUrl): List<Finding>
}
