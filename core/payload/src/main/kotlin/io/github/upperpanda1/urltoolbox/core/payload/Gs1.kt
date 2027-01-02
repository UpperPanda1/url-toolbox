package io.github.upperpanda1.urltoolbox.core.payload

import io.github.upperpanda1.urltoolbox.core.model.BarcodeFormat
import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth

/** What a package says about itself beside its number, in GS1's own fields. Null where it doesn't. */
data class PackData(
    val made: LocalDate? = null,
    val packed: LocalDate? = null,
    val bestBefore: LocalDate? = null,
    val sellBy: LocalDate? = null,
    val useBy: LocalDate? = null,
    val batch: String? = null,
    val serial: String? = null,
)

/**
 * GS1's fields, each with a number in front: 01 the product, 17 the use-by date and so on. The scanner's reader writes
 * them as `(01)…(17)…`; on the web they are parts of a link (GS1 Digital Link).
 */
internal object Gs1 {
    private const val PRODUCT = "01"
    private const val BATCH = "10"
    private const val SERIAL = "21"
    private val DATES = setOf("11", "13", "15", "16", "17")

    /** Null unless the whole text is made of fields, the product's number is among them, and all dates are real. */
    fun parse(
        text: String,
        format: BarcodeFormat,
    ): Payload.Product? {
        val found = elements(text) ?: return null
        val fields = found.toMap()
        val twice = fields.size < found.size
        val readable = DATES.all { name -> fields[name]?.let { date(it) != null } ?: true }
        return if (twice || !readable) null else product(fields, format)
    }

    /** Each field's name and value, or null when something stands before the first or a field is empty. */
    private fun elements(text: String): List<Pair<String, String>>? {
        val names = name.findAll(text).toList()
        val fields =
            names.mapIndexed { i, found ->
                val end = names.getOrNull(i + 1)?.range?.first ?: text.length
                found.groupValues[1] to text.substring(found.range.last + 1, end)
            }
        return fields.takeIf { names.firstOrNull()?.range?.first == 0 && it.none { (_, value) -> value.isEmpty() } }
    }

    /** What the path and the query of a link say, or null when it names no product. */
    fun read(url: String): Payload.Product? {
        val afterHost = url.substringAfter("://", "").substringBefore('#').substringAfter('/', "")
        val path = afterHost.substringBefore('?').trimEnd('/').split('/')
        val at =
            path.indices.firstOrNull { path[it] == PRODUCT && path.getOrNull(it + 1)?.let(::isNumber) == true }
                ?: return null
        val inPath =
            path.drop(at).chunked(2).filter { it.size == 2 }.associate { (name, value) ->
                name to
                    Percent.decode(value)
            }
        return product(UriFields.of(url) + inPath, BarcodeFormat.QR_CODE)
    }

    private fun product(
        fields: Map<String, String>,
        format: BarcodeFormat,
    ): Payload.Product? {
        val number = fields[PRODUCT]?.takeIf(::isNumber) ?: return null

        fun day(name: String) = fields[name]?.let { date(it) }
        val pack =
            PackData(
                made = day("11"),
                packed = day("13"),
                bestBefore = day("15"),
                sellBy = day("16"),
                useBy = day("17"),
                batch = fields[BATCH],
                serial = fields[SERIAL],
            )
        return Payload.Product(asPrinted(number), format, checkDigitValid = true, pack = pack)
    }

    private fun isNumber(text: String) =
        text.length == NUMBER_LENGTH && text.all { it in '0'..'9' } && ProductCodes.checkDigitValid(text)

    /** Filled up with zeros to 14 digits; under the bars stand 13, 12 or 8. */
    private fun asPrinted(number: String): String =
        when {
            number.startsWith("000000") -> number.drop(NUMBER_LENGTH - EAN_8)
            number.startsWith("00") -> number.drop(NUMBER_LENGTH - UPC_A)
            number.startsWith("0") -> number.drop(1)
            else -> number
        }

    /** `YYMMDD`; day 00 is the end of the month. A year more than 50 ahead of this one is in the last century. */
    fun date(
        text: String,
        today: LocalDate = LocalDate.now(),
    ): LocalDate? {
        if (text.length != DATE_LENGTH || text.any { it !in '0'..'9' }) return null
        val (yy, month, day) = text.chunked(2).map { it.toInt() }
        val ahead = yy - today.year % CENTURY
        val century =
            today.year / CENTURY +
                when {
                    ahead > HALF_A_CENTURY -> -1
                    ahead <= -HALF_A_CENTURY -> 1
                    else -> 0
                }
        val year = century * CENTURY + yy
        return try {
            if (day == 0) YearMonth.of(year, month).atEndOfMonth() else LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }
    }

    private val name = Regex("\\((\\d{2,4})\\)")
    private const val NUMBER_LENGTH = 14
    private const val UPC_A = 12
    private const val EAN_8 = 8
    private const val DATE_LENGTH = 6
    private const val CENTURY = 100
    private const val HALF_A_CENTURY = 50
}

/** What the package this link is printed on says, when it is such a link: shops' tills read the same code. */
fun Payload.Link.onThePackage(): Payload.Product? = if (url.length > PayloadParser.MAX_CHARS) null else Gs1.read(url)
