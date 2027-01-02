package io.github.upperpanda1.urltoolbox.core.network.register

import io.github.upperpanda1.urltoolbox.core.model.AgeAnswer
import io.github.upperpanda1.urltoolbox.core.network.shorten.ServiceServer
import io.github.upperpanda1.urltoolbox.core.url.Registers
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.element
import io.kotest.property.arbitrary.string
import io.kotest.property.checkAll
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** The answers have the shapes of real registers, read 2027-01-02 (M7c plan, F3 to F8). */
class RdapTest {
    @get:Rule
    val service = ServiceServer()

    private fun registers(
        zone: ZoneId = ZoneOffset.UTC,
        client: OkHttpClient = service.client(),
    ) = Rdap({ client }, Registers(), Clock.fixed(NOW, ZoneOffset.UTC)) { zone }

    private fun ask(
        site: String = "example.com",
        zone: ZoneId = ZoneOffset.UTC,
    ) = runBlocking { registers(zone).ask(site) }

    private fun domain(registered: String) =
        """{"objectClassName":"domain","ldhName":"EXAMPLE.COM","entities":[{"roles":["registrar"],"entities":[]}],
        "events":[{"eventAction":"expiration","eventDate":"2027-08-13T04:00:00Z"},
        {"eventAction":"registration","eventDate":"$registered"},
        {"eventAction":"last changed","eventDate":"2026-12-30T07:01:38Z"},
        {"eventAction":"last update of RDAP database","eventDate":"2027-01-02T12:00:00Z"}]}"""

    private fun aged(
        on: String,
        daysAgo: Long,
    ) = AgeAnswer.Registered(LocalDate.parse(on), daysAgo)

    // Whom it asks

    @Test
    fun hostFor_namesTheServer_andContactsNobody() {
        runBlocking {
            registers().hostFor("example.com") shouldBe "rdap.verisign.com"
            registers().hostFor("bbc.co.uk") shouldBe "rdap.nominet.uk"
            registers().hostFor("example.de").shouldBeNull()
            registers().hostFor("").shouldBeNull()
        }
        service.contacted.shouldBeEmpty()
    }

    @Test
    fun ask_sendsTheSiteAndNothingElse() {
        service.answer(200, domain("1995-08-14T04:00:00Z"))

        ask()

        val sent = service.sent()
        sent.method shouldBe "GET"
        sent.url.toString() shouldBe "https://rdap.verisign.com/com/v1/domain/example.com"
        sent.headers["Accept"] shouldBe "application/rdap+json"
        sent.headers["User-Agent"] shouldBe "URL Toolbox (Android)"
        sent.headers["Cookie"].shouldBeNull()
        sent.headers["Referer"].shouldBeNull()
        service.contacted shouldContainExactly listOf("rdap.verisign.com")
        service.server.requestCount shouldBe 1
    }

    @Test
    fun ask_nobodyToAsk_contactsNobody() {
        for (site in listOf("example.de", "", "localhost")) ask(site) shouldBe AgeAnswer.NotFound
        service.contacted.shouldBeEmpty()
    }

    // What the answer means

    @Test
    fun ask_everyWayARegisterWritesTheDate_isRead() {
        mapOf(
            "1995-08-14T04:00:00Z" to aged("1995-08-14", 11_464),
            "2026-12-27T10:42:03.0Z" to aged("2026-12-27", 6),
            "2026-12-27T10:42:03.034Z" to aged("2026-12-27", 6),
            "2026-12-27T10:42:03.034551Z" to aged("2026-12-27", 6),
            "2026-12-27T10:42:03+00:00" to aged("2026-12-27", 6),
            "2026-12-27T00:30:00+03:00" to aged("2026-12-26", 7),
            "2026-12-27T10:42:03" to aged("2026-12-27", 6),
            "2026-12-27" to aged("2026-12-27", 6),
        ).forEach { (written, age) ->
            service.answer(200, domain(written))
            withClue(written) { ask() shouldBe age }
        }
    }

    /** Somebody let it go and somebody else took it: what was there before says nothing about who is there now. */
    @Test
    fun ask_registeredAgain_countsFromThen() {
        val events =
            """{"eventAction":"registration","eventDate":"2011-03-01T00:00:00Z"},
            {"eventAction":"reregistration","eventDate":"2026-12-27T00:00:00Z"},
            {"eventAction":"registrar expiration","eventDate":"2027-12-27T00:00:00Z"}"""
        service.answer(200, """{"objectClassName":"domain","events":[$events]}""")
        ask() shouldBe aged("2026-12-27", 6)
    }

    /** At 20:00 in London it is the next day in Dhaka, for the register's date and for today. */
    @Test
    fun ask_countsDaysOnThePhonesOwnCalendar() {
        service.answer(200, domain("2026-12-27T20:00:00Z"))
        ask(zone = ZoneId.of("Asia/Dhaka")) shouldBe aged("2026-12-28", 5)
    }

    @Test
    fun ask_aDateThatHasntComeYet_isNone_butADayAheadIsToday() {
        service.answer(200, domain("2027-01-03T09:00:00Z"))
        ask() shouldBe aged("2027-01-03", 0)
        service.answer(200, domain("2027-01-05T09:00:00Z"))
        ask() shouldBe AgeAnswer.NoDate
    }

    @Test
    fun ask_withoutAUsableDate_saysSo() {
        for (events in listOf(
            "",
            ""","events":[]""",
            ""","events":{}""",
            ""","events":[3,null,"x",{"eventAction":"last changed","eventDate":"2001-01-01T00:00:00Z"}]""",
            ""","events":[{"eventAction":"registration"}]""",
            ""","events":[{"eventAction":"registration","eventDate":"long ago"}]""",
            ""","events":[{"eventAction":"registration","eventDate":"+999999999-12-31T23:59:59Z"}]""",
            ""","events":[{"eventAction":"registration","eventDate":"-999999999-01-01"}]""",
        )) {
            service.answer(200, """{"objectClassName":"domain"$events}""")
            withClue(events) { ask() shouldBe AgeAnswer.NoDate }
        }
    }

    @Test
    fun ask_everyStatus_hasItsMeaning() {
        mapOf(
            404 to AgeAnswer.NotFound,
            403 to AgeAnswer.Refused,
            429 to AgeAnswer.Refused,
            // What Google's register says to `foo.pages.dev`: not a name that it gives out.
            400 to AgeAnswer.NotFound,
            500 to AgeAnswer.ServiceDown,
            503 to AgeAnswer.ServiceDown,
        ).forEach { (code, answer) ->
            service.answer(code, """{"errorCode":$code,"title":"x"}""", "Retry-After" to "0")
            withClue("$code") { ask() shouldBe answer }
        }
        service.server.requestCount shouldBe 6
    }

    @Test
    fun ask_redirect_isNotFollowed() {
        service.answer(302, "", "Location" to "https://rdap.nominet.uk/uk/domain/example.com")
        ask() shouldBe AgeAnswer.ServiceDown
        service.contacted shouldContainExactly listOf("rdap.verisign.com")
    }

    @Test
    fun ask_somethingThatIsNoAnswerOfARegister_isNotTakenForOne() {
        for (body in listOf(
            "<html>Please sign in to the hotel's network</html>",
            "",
            "[]",
            """{"objectClassName":"entity","events":[{"eventAction":"registration","eventDate":"2026-12-27"}]}""",
            """{"error":"x"}""",
            domain("2026-12-27T10:42:03Z").dropLast(5),
            """{"a":""" + "[".repeat(5_000) + "]".repeat(5_000) + "}",
            """{"objectClassName":"domain","padding":"${"x".repeat(300_000)}"}""",
        )) {
            service.answer(200, body)
            withClue(body.take(60)) { ask() shouldBe AgeAnswer.ServiceDown }
        }
    }

    @Test
    fun ask_hostileText_neverThrows() {
        val parts = Arb.element("""{"events":[""", """"eventDate":""", "]}", "{", "null", "\u0000", "1e999", "\"")
        runBlocking<Unit> {
            checkAll(60, parts, Arb.string(0, 40), parts) { a, b, c ->
                service.answer(200, a + b + c)
                registers().ask("example.com")
            }
        }
    }

    // When nobody answers

    @Test
    fun ask_noAnswerInTime_orNoWayThere_isSaid() {
        runBlocking {
            registers(client = service.client(partMillis = 200, callMillis = 400)).ask("example.com") shouldBe
                AgeAnswer.Unreachable(timedOut = true)
            service.addresses = listOf(ServiceServer.nowhere)
            registers().ask("example.com") shouldBe AgeAnswer.Unreachable(timedOut = false)
        }
    }

    @Test
    fun ask_someoneWhoCantProveToBeTheRegister_isntAsked() {
        runBlocking { registers(client = service.client(trusted = false)).ask("example.com") } shouldBe
            AgeAnswer.ServiceDown
        service.server.requestCount shouldBe 0
    }

    private companion object {
        val NOW: Instant = Instant.parse("2027-01-02T14:00:00Z")
    }
}
