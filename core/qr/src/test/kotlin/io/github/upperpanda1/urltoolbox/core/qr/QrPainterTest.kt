package io.github.upperpanda1.urltoolbox.core.qr

import io.github.upperpanda1.urltoolbox.core.model.QrLook
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

class QrPainterTest {
    private fun code(text: String) = QrEncoder.encode(text).shouldNotBeNull()

    private fun QrPicture.at(
        x: Int,
        y: Int,
    ) = argb[y * side + x]

    /** The picture itself, as a scanner app gets it when someone shares it. */
    @Test
    fun paint_everyLookAtEverySize_isRead() {
        for (text in TEXTS) {
            val code = code(text)
            for (look in QrLook.entries) {
                for (square in 1..25) {
                    val picture = QrPainter.paint(code, look, square)
                    withClue("$look, $square pixels a square, \"$text\"") {
                        readPicture(picture.side, picture.argb)?.text shouldBe text
                    }
                }
            }
        }
    }

    /** Readers look at the middle of a square. A light that touched it made perfect pictures unreadable (F7). */
    @Test
    fun paint_theMiddleOfEverySquare_isPlain() {
        val code = code(TEXTS[0])
        for (look in QrLook.entries) {
            for (square in 1..25) {
                withClue("$look, $square pixels a square") { firstUnplainMiddle(code, look, square) shouldBe null }
            }
        }
    }

    /** The first square whose middle isn't its own colour; an even size has two middle pixels each way. */
    private fun firstUnplainMiddle(
        code: QrCode,
        look: QrLook,
        square: Int,
    ): Pair<Int, Int>? {
        val picture = QrPainter.paint(code, look, square)
        val ink = if (look == QrLook.CLASSIC) BLACK else PLUM
        return (0 until code.size * code.size).map { it % code.size to it / code.size }.firstOrNull { (x, y) ->
            val expected = if (code.isDark(x, y)) ink else WHITE
            listOf((square - 1) / 2, square / 2).any {
                picture.at((x + QrPainter.RIM) * square + it, (y + QrPainter.RIM) * square + it) != expected
            }
        }
    }

    @Test
    fun paint_theRim_isFourWhiteSquaresWide() {
        val code = code("a")
        for (look in QrLook.entries) {
            val picture = QrPainter.paint(code, look, 10)
            picture.side shouldBe (21 + 8) * 10
            picture.argb.size shouldBe picture.side * picture.side
            for (i in picture.argb.indices) {
                val x = i % picture.side
                val y = i / picture.side
                if (minOf(x, y) < 40 || maxOf(x, y) >= picture.side - 40) picture.argb[i] shouldBe WHITE
            }
            // The corner square starts right after it, half a side down where no look cuts anything off.
            picture.at(39, 75) shouldBe WHITE
            picture.at(40, 75) shouldBe if (look == QrLook.CLASSIC) BLACK else PLUM
        }
    }

    /** One small square and one end of a corner square, pixel by pixel: `#` ink, `o` light, `.` white. */
    @Test
    fun paint_eachLook_pixelByPixel() {
        val code = code("a")
        val small =
            (0 until code.size).firstNotNullOf { y ->
                (0 until code.size)
                    .firstOrNull {
                        code.isDark(it, y) &&
                            !code.inCorner(it, y)
                    }?.to(y)
            }

        fun drawn(
            look: QrLook,
            square: Int,
            at: Pair<Int, Int>,
        ): String {
            val picture = QrPainter.paint(code, look, square)
            return (0 until square).joinToString("\n") { y ->
                (0 until square).joinToString("") { x ->
                    when (picture.at((at.first + 4) * square + x, (at.second + 4) * square + y)) {
                        WHITE -> "."
                        PINK -> "o"
                        BLACK, PLUM -> "#"
                        else -> "?"
                    }
                }
            }
        }
        drawn(QrLook.CLASSIC, 5, small) shouldBe "#####\n#####\n#####\n#####\n#####"
        drawn(QrLook.CANDY, 5, small) shouldBe "#####\n#o###\n#####\n#####\n#####"
        drawn(QrLook.TILES, 5, small) shouldBe ".....\n.###.\n.###.\n.###.\n....."
        // Too small for a 5 by 5 grid: plain squares.
        for (look in QrLook.entries) drawn(look, 4, small) shouldBe "####\n####\n####\n####"

        val end = 0 to 0
        drawn(QrLook.CLASSIC, 5, end) shouldBe "#####\n#####\n#####\n#####\n#####"
        for (look in listOf(QrLook.CANDY, QrLook.TILES)) {
            drawn(look, 5, end) shouldBe ".####\n#####\n#####\n#####\n#####"
            drawn(look, 5, 6 to 0) shouldBe "####.\n#####\n#####\n#####\n#####"
            drawn(look, 5, 0 to 6) shouldBe "#####\n#####\n#####\n#####\n.####"
            // The block in the middle of the corner square has its corners cut, too; its edges are whole.
            drawn(look, 5, 2 to 2) shouldBe ".####\n#####\n#####\n#####\n#####"
            drawn(look, 5, 3 to 2) shouldBe "#####\n#####\n#####\n#####\n#####"
        }
        drawn(QrLook.TILES, 16, small).lines().let {
            it.count { row -> row.all { pixel -> pixel == '.' } } shouldBe 4
            it[2] shouldBe "..############.."
        }
    }

    @Test
    fun squareToFit_isTheBiggestThatFits() {
        val code = code("a") // 29 squares with the rim
        QrPainter.squareToFit(code, 290) shouldBe 10
        QrPainter.squareToFit(code, 289) shouldBe 9
        QrPainter.squareToFit(code, 5) shouldBe 1
        QrPainter.squareToFit(code, 0) shouldBe 1
    }

    @Test
    fun squareToFill_isTheSmallestThatReaches() {
        val code = code("a")
        QrPainter.squareToFill(code, 290) shouldBe 10
        QrPainter.squareToFill(code, 291) shouldBe 11
        QrPainter.squareToFill(code, 1) shouldBe 1
    }

    private companion object {
        const val WHITE = -1
        const val BLACK = 0xFF000000.toInt()
        const val PLUM = 0xFF3B2A4F.toInt()
        const val PINK = 0xFFFF8FB8.toInt()
        val TEXTS =
            listOf(
                "https://www.example.org/spring-recipes/lemon",
                "https://spoo.me/x7Kq2a",
                "WIFI:S:Cafe Pixel;T:WPA;P:lemon-tart-42;;",
                "বাংলা লেখা 🐛",
                "x".repeat(300),
            )
    }
}
