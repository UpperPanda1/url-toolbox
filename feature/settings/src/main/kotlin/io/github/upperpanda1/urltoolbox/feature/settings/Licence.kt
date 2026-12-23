package io.github.upperpanda1.urltoolbox.feature.settings

import android.content.Context
import androidx.annotation.StringRes
import java.io.InputStream

/**
 * A licence and what in the app is under it.
 *
 * @property open its text, which ships with the app: reading it needs no network.
 */
internal enum class Licence(
    val title: String,
    @param:StringRes val covers: Int,
    val open: (Context) -> InputStream,
) {
    APP("GPL-3.0", R.string.licence_app, asset("licences/gpl-3.0.txt")),
    APACHE("Apache-2.0", R.string.licence_apache, asset("licences/apache-2.0.txt")),
    PIXELIFY("OFL-1.1, Pixelify Sans", R.string.licence_pixelify, asset("licenses/OFL-pixelify-sans.txt")),
    JETBRAINS("OFL-1.1, JetBrains Mono", R.string.licence_jetbrains, asset("licenses/OFL-jetbrains-mono.txt")),
    CLEAR_URLS("LGPL-3.0", R.string.licence_clearurls, resource("/rules/LICENSE-clearurls.txt")),
    UNICODE("Unicode License v3", R.string.licence_unicode, resource("/unicode/LICENSE-unicode.txt")),
    SUFFIXES("MPL-2.0", R.string.licence_suffixes, asset("licences/mpl-2.0.txt")),
}

private fun asset(path: String): (Context) -> InputStream = { it.assets.open(path) }

private fun resource(path: String): (Context) -> InputStream =
    { requireNotNull(Licence::class.java.getResourceAsStream(path)) { "$path is missing" } }
