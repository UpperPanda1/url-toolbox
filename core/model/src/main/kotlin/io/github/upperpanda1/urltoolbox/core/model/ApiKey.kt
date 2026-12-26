package io.github.upperpanda1.urltoolbox.core.model

/** A person's own key for a service. It prints as "ApiKey", so it can't end up in a log or an error's text. */
class ApiKey private constructor(
    val secret: String,
) {
    override fun equals(other: Any?) = other is ApiKey && other.secret == secret

    override fun hashCode() = secret.hashCode()

    override fun toString() = "ApiKey"

    companion object {
        private val LENGTH = 8..512
        private val VISIBLE_ASCII = '!'..'~'
        private val scheme = Regex("^bearer\\s+", RegexOption.IGNORE_CASE)

        /**
         * What was [typed] as a key, or null when it can't be one. Spaces and line breaks around it go, and so does the
         * "Bearer" that documentation writes in front. Whatever is accepted can be sent in a header.
         */
        fun of(typed: String): ApiKey? {
            val key = typed.trim().replace(scheme, "")
            return ApiKey(key).takeIf { key.length in LENGTH && key.all { it in VISIBLE_ASCII } }
        }
    }
}

/** Whose key it is. Stored by name: never rename an entry. */
enum class KeyOwner { T_LY, TINYURL, SPOO_ME, VIRUSTOTAL }
