package io.github.upperpanda1.urltoolbox.core.datastore

import java.io.IOException

/** Seals small secrets with a key that never leaves the phone. */
interface SecretBox {
    /**
     * [plain] sealed for [owner]; it can't be opened as another owner's.
     *
     * @throws IOException when the phone can't.
     */
    suspend fun seal(
        plain: ByteArray,
        owner: String,
    ): ByteArray

    /** What was sealed for [owner], or null when it can't be read any more. */
    suspend fun open(
        sealed: ByteArray,
        owner: String,
    ): ByteArray?
}
