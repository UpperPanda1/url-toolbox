package io.github.upperpanda1.urltoolbox.core.payload

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import org.junit.Test

class ContentLinesTest {
    @Test
    fun read_unfoldsLinesThatStartWithSpaceOrTab() {
        // RFC 5545 §3.1 / RFC 6350 §3.2: CRLF plus one space or tab is removed.
        val lines = ContentLines.read("NOTE:This is a lo\r\n ng note\r\n\tthat goes on\r\nFN:Sean\r\n")
        lines.map { it.name } shouldContainExactly listOf("NOTE", "FN")
        lines[0].text() shouldBe "This is a long notethat goes on"
    }

    @Test
    fun read_acceptsBareNewlinesAndCarriageReturns() {
        ContentLines.read("FN:A\nTEL:1\rEMAIL:a@b.c").map { it.name } shouldContainExactly
            listOf("FN", "TEL", "EMAIL")
    }

    @Test
    fun read_namesAreUpperCased_andGroupPrefixRemoved() {
        val line = ContentLines.read("item1.tel;type=cell:+1 212\n").single()
        line.name shouldBe "TEL"
        line.param("TYPE") shouldBe "cell"
    }

    @Test
    fun read_parameterValuesMayBeQuoted_andHoldColons() {
        val line = ContentLines.read("DTSTART;TZID=\"America/New_York\":20250101T090000\n").single()
        line.param("TZID") shouldBe "America/New_York"
        line.raw shouldBe "20250101T090000"
    }

    @Test
    fun read_bareVCard21Parameter_isKeptAsAFlag() {
        val line = ContentLines.read("NOTE;QUOTED-PRINTABLE:caf=C3=A9\n").single()
        line.hasFlag("QUOTED-PRINTABLE") shouldBe true
        line.text() shouldBe "café"
    }

    @Test
    fun text_unescapesBackslashSemicolonCommaAndNewline() {
        // RFC 5545 §3.3.11: \\ \; \, \n \N.
        ContentLines.read("DESCRIPTION:a\\\\b\\;c\\,d\\ne\\Nf\n").single().text() shouldBe "a\\b;c,d\ne\nf"
    }

    @Test
    fun text_keepsAnEscapedColonAsAColon() {
        ContentLines.read("NOTE:time\\: 9\n").single().text() shouldBe "time: 9"
    }

    @Test
    fun components_splitOnUnescapedSemicolonsOnly() {
        ContentLines.read("N:O\\;Brien;Sean;;;\n").single().components() shouldContainExactly
            listOf("O;Brien", "Sean", "", "", "")
    }

    @Test
    fun quotedPrintable_softLineBreaks_joinTheNextLine() {
        val text = "NOTE;ENCODING=QUOTED-PRINTABLE;CHARSET=UTF-8:first=\r\nsecond =C3=A9\r\nFN:x\r\n"
        val lines = ContentLines.read(text)
        lines.map { it.name } shouldContainExactly listOf("NOTE", "FN")
        lines[0].text() shouldBe "firstsecond é"
    }

    @Test
    fun quotedPrintable_emojiWrittenAsItIsBesideAnEscape_staysWhole() {
        ContentLines.read("NOTE;QUOTED-PRINTABLE:\uD83D\uDE00=20hi\n").single().text() shouldBe "\uD83D\uDE00 hi"
    }

    @Test
    fun quotedPrintable_badEscape_isKeptAsWritten() {
        ContentLines.read("NOTE;ENCODING=QUOTED-PRINTABLE:100=ZZ%\n").single().text() shouldBe "100=ZZ%"
    }

    @Test
    fun read_lineWithoutColon_isSkipped() {
        ContentLines.read("garbage\nFN:x\n").map { it.name } shouldContainExactly listOf("FN")
    }

    @Test
    fun read_capsTheNumberOfLines() {
        val text = (1..1000).joinToString("\n") { "TEL:$it" }
        ContentLines.read(text).size shouldBe ContentLines.MAX_LINES
    }
}
