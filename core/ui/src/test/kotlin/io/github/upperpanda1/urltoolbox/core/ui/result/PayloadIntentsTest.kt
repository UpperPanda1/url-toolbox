package io.github.upperpanda1.urltoolbox.core.ui.result

import android.app.Activity
import android.app.SearchManager
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.provider.CalendarContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.Website
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.Intents.Insert
import android.provider.Settings
import io.github.upperpanda1.urltoolbox.core.payload.Payload
import io.github.upperpanda1.urltoolbox.core.payload.PayloadParser
import io.github.upperpanda1.urltoolbox.core.payload.WifiSecurity
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37])
class PayloadIntentsTest {
    private fun intent(text: String): Intent = PayloadParser.parse(text).mainAction()!!.toIntent(ZoneOffset.UTC)!!

    @Test
    fun wifi_asksAndroidToSaveTheNetwork() {
        val intent = intent("WIFI:S:Cafe;T:WPA;P:12345678;H:true;;")

        intent.action shouldBe Settings.ACTION_WIFI_ADD_NETWORKS
        val network =
            intent
                .getParcelableArrayListExtra(Settings.EXTRA_WIFI_NETWORK_LIST, WifiNetworkSuggestion::class.java)!!
                .single()
        network.ssid shouldBe "Cafe"
        network.passphrase shouldBe "12345678"
        network.isHiddenSsid shouldBe true
    }

    @Test
    @Config(sdk = [29])
    fun wifi_beforeAndroid11_opensWifiSettings() {
        intent("WIFI:S:Cafe;T:WPA;P:12345678;;").action shouldBe Settings.ACTION_WIFI_SETTINGS
    }

    /** The person's own search app or browser gets the words; we ask nobody. */
    @Test
    fun product_isHandedToTheSearchApp() {
        val intent = PayloadAction.SearchWeb("4006381333931").toIntent()!!

        intent.action shouldBe Intent.ACTION_WEB_SEARCH
        intent.getStringExtra(SearchManager.QUERY) shouldBe "4006381333931"
        intent.data shouldBe null
    }

    /** `#` starts a fragment in a link; lost, the number would be another one. */
    @Test
    fun phone_onlyDials_andKeepsEveryCharacter() {
        val intent = intent("tel:*100#")

        intent.action shouldBe Intent.ACTION_DIAL
        intent.data!!.schemeSpecificPart shouldBe "*100#"
        intent.data.toString() shouldBe "tel:*100%23"
    }

    @Test
    fun sms_fillsInNumberAndText() {
        val intent = intent("smsto:+431234:Hello & bye")

        intent.action shouldBe Intent.ACTION_SENDTO
        intent.data!!.scheme shouldBe "smsto"
        intent.data!!.schemeSpecificPart shouldBe "+431234"
        intent.getStringExtra("sms_body") shouldBe "Hello & bye"
    }

    @Test
    fun email_goesToEmailAppsOnly() {
        val intent = intent("mailto:a@example.com?cc=b@example.com&subject=Hi&body=There")

        intent.action shouldBe Intent.ACTION_SENDTO
        intent.data shouldBe Uri.parse("mailto:")
        intent.getStringArrayExtra(Intent.EXTRA_EMAIL)!!.toList() shouldBe listOf("a@example.com")
        intent.getStringArrayExtra(Intent.EXTRA_CC)!!.toList() shouldBe listOf("b@example.com")
        intent.getStringExtra(Intent.EXTRA_SUBJECT) shouldBe "Hi"
        intent.getStringExtra(Intent.EXTRA_TEXT) shouldBe "There"
    }

    @Test
    fun contact_losesNothing_evenWhatTheFormHasNoPlaceFor() {
        val contact =
            Payload.Contact(
                name = "Ada Lovelace",
                phones = listOf("1", "2", "3", "4"),
                emails = listOf("a@example.com"),
                urls = listOf("https://example.com"),
            )
        val intent = contact.mainAction()!!.toIntent()!!

        intent.action shouldBe Intent.ACTION_INSERT
        intent.getStringExtra(Insert.NAME) shouldBe "Ada Lovelace"
        intent.getStringExtra(Insert.TERTIARY_PHONE) shouldBe "3"
        intent.hasExtra(Insert.COMPANY) shouldBe false
        val rows = intent.getParcelableArrayListExtra(Insert.DATA, ContentValues::class.java)!!
        rows.map { it.getAsString(Data.MIMETYPE) } shouldBe listOf(Phone.CONTENT_ITEM_TYPE, Website.CONTENT_ITEM_TYPE)
        rows.first().getAsString(Phone.NUMBER) shouldBe "4"
        rows.last().getAsString(Website.URL) shouldBe "https://example.com"
    }

    @Test
    fun place_dropsAPin_withItsNameEncoded() {
        intent("geo:48.8584,2.2945").data.toString() shouldBe "geo:48.8584,2.2945?q=48.8584%2C2.2945"
        val named = Payload.Geo(48.8584, 2.2945, label = "Tower & Co").mainAction()!!.toIntent()!!
        named.data.toString() shouldBe "geo:48.8584,2.2945?q=48.8584%2C2.2945(Tower%20%26%20Co)"
    }

    /** Android's form for an address without coordinates. Sent on as 0,0 it would open the sea off Africa. */
    @Test
    fun placeThatIsAnAddress_isLookedUp() {
        intent("geo:0,0?q=1600+Amphitheatre+Parkway%2C+CA").data.toString() shouldBe
            "geo:0,0?q=1600%20Amphitheatre%20Parkway%2C%20CA"
    }

    @Test
    fun event_fillsInTheTimes() {
        val intent = intent("BEGIN:VEVENT\nSUMMARY:Party\nDTSTART:20270101T200000Z\nDTEND:20270101T230000Z\nEND:VEVENT")

        intent.action shouldBe Intent.ACTION_INSERT
        intent.data shouldBe CalendarContract.Events.CONTENT_URI
        intent.getStringExtra(CalendarContract.Events.TITLE) shouldBe "Party"
        intent.getBooleanExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true) shouldBe false
        Instant.ofEpochMilli(intent.getLongExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, 0)).toString() shouldBe
            "2027-01-01T20:00:00Z"
        Instant.ofEpochMilli(intent.getLongExtra(CalendarContract.EXTRA_EVENT_END_TIME, 0)).toString() shouldBe
            "2027-01-01T23:00:00Z"
    }

    @Test
    fun launch_withNoAppForIt_saysSoInsteadOfCrashing() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        PayloadAction.Dial("1").launch(activity::startActivity) shouldBe true

        shadowOf(activity.application).checkActivities(true)
        PayloadAction.Dial("1").launch(activity::startActivity) shouldBe false
    }

    @Test
    fun connect_networkAndroidRefuses_isNullInsteadOfACrash() {
        val bad = Payload.Wifi("Cafe", "p\u00E4ss", WifiSecurity.WPA, hidden = false)
        PayloadAction.Connect(bad).toIntent() shouldBe null
    }
}
