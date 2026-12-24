package io.github.upperpanda1.urltoolbox.core.ui.code

import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.qr.QrCode

/**
 * A finished QR code and what it holds.
 *
 * @property text exactly what [code] says.
 * @property payload the same, read as a scanner reads it.
 * @property registrableDomain for a link, the part of it that counts.
 */
class MadeCode(
    val text: String,
    val code: QrCode,
    val payload: Payload,
    val registrableDomain: String?,
)
