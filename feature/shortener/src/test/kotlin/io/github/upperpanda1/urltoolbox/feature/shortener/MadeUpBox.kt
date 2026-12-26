package io.github.upperpanda1.urltoolbox.feature.shortener

import io.github.upperpanda1.urltoolbox.core.datastore.SecretBox

/** Android's key store for tests. As with the real one, the same key never looks the same twice. */
internal class MadeUpBox : SecretBox {
    var lost = false
    private var times: Byte = 0

    override suspend fun seal(
        plain: ByteArray,
        owner: String,
    ) = plain + ++times

    override suspend fun open(
        sealed: ByteArray,
        owner: String,
    ) = if (lost) null else sealed.dropLast(1).toByteArray()
}
