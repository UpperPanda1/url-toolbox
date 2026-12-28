package io.github.upperpanda1.urltoolbox.core.url

/** Input beyond this many characters is ignored, so hostile text can't make analysis slow. */
const val MAX_INPUT_CHARS = 8_192

/** At most this many links are taken from one piece of text. */
const val MAX_CANDIDATES = 100

/** Schemes other than http(s) that the engine recognises, in lower case (url-safety-engine.md §3). */
internal val KNOWN_OTHER_SCHEMES =
    setOf(
        "javascript",
        "vbscript",
        "data",
        "file",
        "intent",
        "content",
        "blob",
        "mailto",
        "tel",
        "sms",
        "smsto",
        "mms",
        "geo",
        "wifi",
        "market",
        "ftp",
        "otpauth",
        "bitcoin",
        "matmsg",
        "tg",
    )
