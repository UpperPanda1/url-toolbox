package io.github.upperpanda1.urltoolbox.core.url.analyze

import io.github.upperpanda1.urltoolbox.core.model.FindingKind
import io.github.upperpanda1.urltoolbox.core.model.Severity
import io.github.upperpanda1.urltoolbox.core.model.Verdict
import io.github.upperpanda1.urltoolbox.core.url.UrlEngineFactory
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.Test

class DeviceLoginTest {
    @Test
    fun webLink_thatAddsADevice_isCaution() =
        DeviceLogin.check(
            FindingKind.DEVICE_LOGIN,
            Severity.CAUTION,
            positives =
                listOf(
                    "https://wa.me/settings/linked_devices#2@AbCdEf,GhIj",
                    "https://wa.me/settings/linked_devices/?x=1",
                    "https://discord.com/ra/abcDEF-123_x",
                    "https://discordapp.com/ra/abcDEF",
                    "https://canary.discord.com/ra/abcDEF",
                    "https://s.team/q/1/8037143460412323909",
                ),
            negatives =
                listOf(
                    "https://wa.me/15551234567?text=Hi",
                    "https://wa.me/settings",
                    "https://discord.com/invite/abc",
                    "https://discord.com/ra/",
                    "https://discord.com/ranking/1",
                    "https://s.team/a/730",
                    "https://s.team/quests",
                    "https://discord.com.example.org/ra/abc",
                    "https://notdiscord.com/ra/abc",
                    "https://example.org/settings/linked_devices",
                    "https://example.me/settings/linked_devices",
                ),
        )

    @Test
    fun appLink_thatAddsADevice_isCaution() {
        val inspector = UrlEngineFactory.create()
        for (link in listOf(
            "tg://login?token=AQIDBA",
            "TG://login?token=AQIDBA",
            "tg:login?token=AQIDBA",
            "tg://login?lang=en&token=AQIDBA",
            "sgnl://linkdevice?uuid=abc&pub_key=def",
            "sgnl://linkdevice/?uuid=abc",
        )) {
            withClue(link) {
                val result = inspector.inspectUrl(link)
                result.findings.map { it.kind to it.severity } shouldBe
                    listOf(
                        FindingKind.DEVICE_LOGIN to Severity.CAUTION,
                        FindingKind.NON_HTTP_SCHEME to Severity.INFO,
                    )
                result.verdict shouldBe Verdict.CAUTION
            }
        }
    }

    /** `?code=` types a code you were sent into your own app: it adds nobody. */
    @Test
    fun appLink_thatOnlyOpensSomething_isInformation() {
        val inspector = UrlEngineFactory.create()
        for (link in listOf(
            "tg://resolve?domain=telegram",
            "tg://login?code=12345",
            "tg://login",
            "sgnl://signal.group/#abc",
            "mytg://login?token=x",
            "mailto:tg://login?token=x",
        )) {
            withClue(link) {
                val result = inspector.inspectUrl(link)
                result.findings.map { it.kind } shouldNotContain FindingKind.DEVICE_LOGIN
                result.findings.map { it.kind } shouldContain FindingKind.NON_HTTP_SCHEME
                result.verdict shouldBe Verdict.LOOKS_OKAY
            }
        }
    }
}
