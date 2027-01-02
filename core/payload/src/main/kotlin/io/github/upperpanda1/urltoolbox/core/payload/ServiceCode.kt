package io.github.upperpanda1.urltoolbox.core.payload

/** What a "number" of `*` and `#` is: an order to the phone or its network (3GPP TS 22.030 §6.5.2). */
sealed interface ServiceCode {
    /** Sends the person's calls to [to], or those they don't take: login codes that come by call, too. */
    data class ForwardsCalls(
        val to: String,
    ) : ServiceCode

    data object Other : ServiceCode
}

/** Null for an ordinary number. */
fun Payload.Phone.serviceCode(): ServiceCode? {
    val dialled = number.filterNot { it in SEPARATORS }
    return when {
        order.matches(dialled) -> forwarding.to(dialled) ?: ServiceCode.Other
        else -> americanForwarding.to(dialled)
    }
}

private fun Regex.to(dialled: String) = matchEntire(dialled)?.let { ServiceCode.ForwardsCalls(it.groupValues[1]) }

/** What people put into numbers to read them; a dialler leaves it out. */
private const val SEPARATORS = " -.()/"
private val order = Regex("[*#][*#0-9+]*#")

/**
 * `*` switches on and `**` registers, which for these is the same when a number follows. All calls 21; when busy 67,
 * not answered 61, not reachable 62; all of them 002, the last three 004 (annex B). Behind the number: for which kind
 * of calls, and after how many seconds.
 */
private val forwarding = Regex("\\*\\*?(?:21|61|62|67|002|004)\\*(\\+?\\d+)(?:\\*\\d{0,4}){0,2}#")

/**
 * Networks in North America that know another way: all calls 72, when busy 90, not answered 92, both 71. A comma is a
 * pause. At least seven digits, because shorter ones are numbers of their own there.
 */
private val americanForwarding = Regex("\\*(?:71|72|90|92),{0,9}(\\+?\\d{7,15})")
