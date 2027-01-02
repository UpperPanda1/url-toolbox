package io.github.upperpanda1.urltoolbox.core.ui.result

import android.os.Build
import io.github.upperpanda1.urltoolbox.core.model.UrlInspection
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.ServiceCode
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.payload.serviceCode

/** What another app does with a code: the first button under its card (ui-build-plan.md §5.4). */
sealed interface PayloadAction {
    data class Connect(
        val network: Payload.Wifi,
    ) : PayloadAction

    data object WifiSettings : PayloadAction

    data class AddContact(
        val contact: Payload.Contact,
    ) : PayloadAction

    data class WriteEmail(
        val email: Payload.Email,
    ) : PayloadAction

    /** @property anyway dialled, it does something a person should think twice about. */
    data class Dial(
        val number: String,
        val anyway: Boolean = false,
    ) : PayloadAction

    /** [uri] is `otpauth:` or its export, which only authenticators take. */
    data class OpenAuthenticator(
        val uri: String,
    ) : PayloadAction

    /** Android's own page for eSIMs, where the code is pasted: there is no way to hand it over that isn't Google's. */
    data object EsimSettings : PayloadAction

    /** Every payment app shows what it read and asks before it pays. */
    data class OpenPayment(
        val uri: String,
    ) : PayloadAction

    data class WriteMessage(
        val message: Payload.Sms,
    ) : PayloadAction

    data class OpenMap(
        val place: Payload.Geo,
    ) : PayloadAction

    data class AddEvent(
        val event: Payload.Event,
    ) : PayloadAction

    /** By the person's own search app or browser. */
    data class SearchWeb(
        val words: String,
    ) : PayloadAction
}

/** Null when there is nothing for another app to do. [sdk] is the phone's Android version. */
fun Payload.mainAction(sdk: Int = Build.VERSION.SDK_INT): PayloadAction? =
    when (this) {
        is Payload.Wifi -> if (canConnect(sdk)) PayloadAction.Connect(this) else PayloadAction.WifiSettings
        is Payload.Contact -> PayloadAction.AddContact(this)
        is Payload.Email -> PayloadAction.WriteEmail(this)
        is Payload.Phone -> PayloadAction.Dial(number, anyway = serviceCode() is ServiceCode.ForwardsCalls)
        is Payload.Sms -> PayloadAction.WriteMessage(this)
        is Payload.Geo -> PayloadAction.OpenMap(this)
        // A calendar needs to know when.
        is Payload.Event -> PayloadAction.AddEvent(this).takeIf { start != null }
        is Payload.Product -> PayloadAction.SearchWeb(code).takeIf { checkDigitValid }
        is Payload.LoginKey -> PayloadAction.OpenAuthenticator(uri)
        is Payload.Esim -> PayloadAction.EsimSettings
        is Payload.Payment -> uri?.takeIf { isSound }?.let { PayloadAction.OpenPayment(it) }
        is Payload.Link, is Payload.Text, is Payload.BoardingPass -> null
    }

/**
 * A search for a text, a quiet word because Copy is what most texts are for. Only for what somebody would type into a
 * search field, and not when [inspection] found a link in it: that has offers of its own.
 */
internal fun Payload.search(inspection: UrlInspection?): PayloadAction? {
    val words = (this as? Payload.Text)?.text?.trim().orEmpty()
    val typeable = words.length in 1..MAX_SEARCH_CHARS && '\n' !in words && '\r' !in words
    return if (typeable && inspection?.url == null) PayloadAction.SearchWeb(words) else null
}

/**
 * Whether Android's own "Save this network?" can take it: from Android 11, and only what its form of a network
 * can hold (M2b plan, F9), so no WEP, no enterprise login and no password outside the Wi-Fi rules.
 */
private fun Payload.Wifi.canConnect(sdk: Int): Boolean {
    val fits =
        when (security) {
            WifiSecurity.OPEN -> true
            WifiSecurity.WPA -> password.orEmpty().let { it.length in WPA_PASSWORD && it.isPlainAscii() }
            WifiSecurity.WPA3 -> !password.isNullOrEmpty() && password.orEmpty().isPlainAscii()
            WifiSecurity.WEP, WifiSecurity.ENTERPRISE -> false
        }
    return sdk >= Build.VERSION_CODES.R && fits && ssid.toByteArray().size <= MAX_SSID_BYTES
}

private fun String.isPlainAscii() = all { it in ' '..'~' }

private val WPA_PASSWORD = 8..63
private const val MAX_SSID_BYTES = 32
private const val MAX_SEARCH_CHARS = 200
