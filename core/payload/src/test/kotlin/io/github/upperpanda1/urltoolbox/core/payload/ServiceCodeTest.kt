package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.Test

/** What a phone or its network does with `*` and `#` codes (3GPP TS 22.030 §6.5.2 and annex B). */
class ServiceCodeTest {
    private fun codeIn(text: String) = PayloadParser.parse(text).shouldBeInstanceOf<Payload.Phone>().serviceCode()

    @Test
    fun everyWayToForwardCalls_isSeen_withTheNumberTheyGoTo() {
        mapOf(
            "tel:*21*15551234567#" to "15551234567",
            "tel:*21*15551234567%23" to "15551234567",
            "tel:**21*+15551234567%23" to "+15551234567",
            "tel:*%2A21*15551234567*11%23" to "15551234567",
            "tel:**61*15551234567**20%23" to "15551234567",
            "tel:**62*15551234567%23" to "15551234567",
            "tel:**67*15551234567%23" to "15551234567",
            "tel:**002*15551234567%23" to "15551234567",
            "tel:**004*15551234567*11*25%23" to "15551234567",
            "tel:* 21 * 1555-123 4567 %23" to "15551234567",
        ).forEach { (text, to) -> withClue(text) { codeIn(text) shouldBe ServiceCode.ForwardsCalls(to) } }
    }

    /** The older way of some networks in North America, without a # at the end. */
    @Test
    fun northAmericasWayToForwardCalls_isSeen() {
        mapOf(
            "tel:*7215551234567" to "15551234567",
            "tel:*72 (555) 123-4567" to "5551234567",
            "tel:*72,5551234567" to "5551234567",
            "tel:*71%2B15551234567" to "+15551234567",
            "tel:*905551234567" to "5551234567",
            "tel:*925551234567" to "5551234567",
        ).forEach { (text, to) -> withClue(text) { codeIn(text) shouldBe ServiceCode.ForwardsCalls(to) } }
        // Hides the caller's number, or has none to send the calls to.
        for (text in listOf("tel:*675551234567", "tel:*72", "tel:*73", "tel:*72112")) {
            withClue(text) { codeIn(text).shouldBeNull() }
        }
    }

    @Test
    fun codesThatForwardNothing_areOnlyServiceCodes() {
        for (text in listOf(
            "tel:*%2306%23",
            "tel:%23%2321%23",
            "tel:*%2321%23",
            "tel:%2321%23",
            "tel:*21%23",
            "tel:*100%23",
            "tel:*43%23",
            "tel:*33*0000%23",
            "tel:**04*1234*0000*0000%23",
        )) {
            withClue(text) { codeIn(text) shouldBe ServiceCode.Other }
        }
    }

    @Test
    fun numbers_areNone() {
        for (text in listOf(
            "tel:+15551234567",
            "tel:(555) 123-4567",
            "tel:112",
            "tel:555,,1%23",
            "tel:+1555*9",
            "tel:*21*1555",
        )) {
            withClue(text) { codeIn(text).shouldBeNull() }
        }
    }
}
