package io.github.upperpanda1.urltoolbox.core.payload

/** Account numbers with two check digits behind the country (ISO 13616). */
object Iban {
    private val form = Regex("[A-Z]{2}\\d{2}[A-Z0-9]{11,30}")
    private const val CHECK = 97
    private const val HEAD = 4
    private const val LETTERS_FROM = 10
    private const val ONE_DIGIT = 10
    private const val TWO_DIGITS = 100

    fun hasTheForm(account: String): Boolean = form.matches(account)

    /** Country and check digits go to the end, letters count from 10: what is left after dividing by 97 is 1. */
    fun isSound(account: String): Boolean {
        val rest =
            (account.drop(HEAD) + account.take(HEAD)).fold(0) { rest, c ->
                if (c in
                    '0'..'9'
                ) {
                    (rest * ONE_DIGIT + (c - '0')) % CHECK
                } else {
                    (rest * TWO_DIGITS + (c - 'A') + LETTERS_FROM) %
                        CHECK
                }
            }
        return hasTheForm(account) && rest == 1
    }
}
