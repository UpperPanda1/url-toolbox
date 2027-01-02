package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.core.net.toUri
import io.github.upperpanda1.urltoolbox.core.payload.EventTime
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.github.upperpanda1.urltoolbox.core.payload.coordinates
import io.github.upperpanda1.urltoolbox.core.payload.isSearch
import java.time.ZoneId

/**
 * Hands this to the app that can do it. Every one of them shows a form the person confirms: nothing is called,
 * sent, saved or connected by URL Toolbox. False when no app can.
 */
fun PayloadAction.launch(start: (Intent) -> Unit): Boolean =
    try {
        toIntent()?.let(start) != null
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        // An app that claims the action but keeps it for itself.
        false
    }

/** Null when Android refuses to describe it (a network its own builder won't take). */
internal fun PayloadAction.toIntent(here: ZoneId = ZoneId.systemDefault()): Intent? =
    when (this) {
        is PayloadAction.Connect ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) connectIntent(network) else null
        PayloadAction.WifiSettings -> Intent(Settings.ACTION_WIFI_SETTINGS)
        is PayloadAction.AddContact -> contactIntent(contact)
        is PayloadAction.WriteEmail -> emailIntent(email)
        is PayloadAction.Dial -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        is PayloadAction.WriteMessage ->
            Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", message.numbers.joinToString(";"), null))
                .putExtra("sms_body", message.body)
        is PayloadAction.OpenMap -> Intent(Intent.ACTION_VIEW, mapUri(place))
        is PayloadAction.AddEvent -> eventIntent(event, here)
        is PayloadAction.OpenAuthenticator -> Intent(Intent.ACTION_VIEW, uri.toUri().normalizeScheme())
        PayloadAction.EsimSettings -> Intent(MANAGE_ESIMS)
        is PayloadAction.OpenPayment -> Intent(Intent.ACTION_VIEW, uri.toUri().normalizeScheme())
        is PayloadAction.SearchWeb -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, words)
    }

@RequiresApi(Build.VERSION_CODES.R)
private fun connectIntent(wifi: Payload.Wifi): Intent? =
    try {
        val builder = WifiNetworkSuggestion.Builder().setSsid(wifi.ssid).setIsHiddenSsid(wifi.hidden)
        when (wifi.security) {
            WifiSecurity.WPA -> builder.setWpa2Passphrase(wifi.password.orEmpty())
            WifiSecurity.WPA3 -> builder.setWpa3Passphrase(wifi.password.orEmpty())
            else -> Unit
        }
        Intent(Settings.ACTION_WIFI_ADD_NETWORKS)
            .putParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(builder.build()))
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IllegalStateException) {
        null
    }

private fun contactIntent(contact: Payload.Contact): Intent {
    val insert = Intent(Intent.ACTION_INSERT).setType(ContactsContract.Contacts.CONTENT_TYPE)

    fun put(
        keys: List<String>,
        values: List<String?>,
    ) = keys.zip(values).forEach { (key, value) -> if (value != null) insert.putExtra(key, value) }
    put(
        listOf(
            ContactsContract.Intents.Insert.NAME,
            ContactsContract.Intents.Insert.COMPANY,
            ContactsContract.Intents.Insert.JOB_TITLE,
            ContactsContract.Intents.Insert.POSTAL,
            ContactsContract.Intents.Insert.NOTES,
        ),
        listOf(contact.name, contact.organization, contact.title, contact.address, contact.note),
    )
    put(PHONE_KEYS, contact.phones)
    put(EMAIL_KEYS, contact.emails)
    // The form has three named places for each; what doesn't fit there goes in as rows, so nothing is lost.
    val more =
        contact.phones.drop(PHONE_KEYS.size).map { row(Phone.CONTENT_ITEM_TYPE, Phone.NUMBER, it) } +
            contact.emails.drop(EMAIL_KEYS.size).map { row(Email.CONTENT_ITEM_TYPE, Email.ADDRESS, it) } +
            contact.urls.map { row(Website.CONTENT_ITEM_TYPE, Website.URL, it) }
    if (more.isNotEmpty()) insert.putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, ArrayList(more))
    return insert
}

private fun row(
    type: String,
    column: String,
    value: String,
) = ContentValues().apply {
    put(ContactsContract.Data.MIMETYPE, type)
    put(column, value)
}

private fun emailIntent(email: Payload.Email): Intent =
    Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
        .putExtra(Intent.EXTRA_EMAIL, email.to.toTypedArray())
        .putExtra(Intent.EXTRA_CC, email.cc.toTypedArray())
        .putExtra(Intent.EXTRA_BCC, email.bcc.toTypedArray())
        .putExtra(Intent.EXTRA_SUBJECT, email.subject)
        .putExtra(Intent.EXTRA_TEXT, email.body)

/** The `q` form puts a pin with the name on the map; without it most map apps only move there. */
private fun mapUri(place: Payload.Geo): Uri {
    val at = place.coordinates.replace(" ", "")
    val pin =
        when {
            place.isSearch -> place.label
            place.label == null -> at
            else -> "$at(${place.label})"
        }
    return "geo:$at?q=${Uri.encode(pin)}".toUri()
}

private fun eventIntent(
    event: Payload.Event,
    here: ZoneId,
): Intent {
    val intent =
        Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, event.summary)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, event.location)
            .putExtra(CalendarContract.Events.DESCRIPTION, event.description)
            .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, event.start is EventTime.Day)
    event.start?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it.toMillis(here)) }
    event.end?.let { intent.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it.toMillis(here)) }
    return intent
}

/** `EuiccManager.ACTION_MANAGE_EMBEDDED_SUBSCRIPTIONS`, which Android has since version 9. */
private const val MANAGE_ESIMS = "android.telephony.euicc.action.MANAGE_EMBEDDED_SUBSCRIPTIONS"

private val PHONE_KEYS =
    listOf(
        ContactsContract.Intents.Insert.PHONE,
        ContactsContract.Intents.Insert.SECONDARY_PHONE,
        ContactsContract.Intents.Insert.TERTIARY_PHONE,
    )

private val EMAIL_KEYS =
    listOf(
        ContactsContract.Intents.Insert.EMAIL,
        ContactsContract.Intents.Insert.SECONDARY_EMAIL,
        ContactsContract.Intents.Insert.TERTIARY_EMAIL,
    )
