package io.github.upperpanda1.urltoolbox.core.ui.code

import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.qr.QrCode
import io.github.upperpanda1.urltoolbox.core.qr.QrEncoder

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
) {
    companion object {
        /**
         * The code for [text], or null when it is too long for one. Takes a few milliseconds: not for the main thread.
         *
         * @param inspection the offline check, when the text is one link.
         */
        fun of(
            text: String,
            payload: Payload,
            inspection: UrlInspection?,
        ): MadeCode? = QrEncoder.encode(text)?.let { MadeCode(text, it, payload, inspection?.registrableDomain) }
    }
}
