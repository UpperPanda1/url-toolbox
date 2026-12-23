package io.github.upperpanda1.urltoolbox.core.ui

import io.github.upperpanda1.urltoolbox.core.url.text.HiddenCharacters

/**
 * [text] with every invisible or direction-changing character shown as `U+XXXX`, as links show them. For addresses and
 * numbers, where such a character can make `moc.knab@eno` read as another address than the one a tap uses.
 */
fun revealHidden(text: String): String {
    if (text.codePoints().noneMatch(HiddenCharacters::isHidden)) return text
    return buildString {
        text.codePoints().forEach {
            if (HiddenCharacters.isHidden(it)) append(HiddenCharacters.token(it)) else appendCodePoint(it)
        }
    }
}
