package io.github.upperpanda1.urltoolbox.core.payload

/** What a Wi-Fi code says apart from its password, for looking through it. */
fun wifiCodeWithoutPassword(code: String): String = WifiParser.withoutPassword(code)

/**
 * `WIFI:T:WPA;S:name;P:password;H:true;;` (ZXing wiki; AOSP Settings writes `S`, `T`, `P`, `H` in that
 * order). Fields in any order; `S` is required; a value in unescaped double quotes is unquoted.
 */
internal object WifiParser {
    fun parse(rest: String): Payload.Wifi? {
        val fields = KeyedFields.read(rest)
        val ssid = fields.firstUnquoted("S")?.takeIf { it.isNotEmpty() } ?: return null
        val security = security(fields.first("T"))
        // A password is kept exactly as written: spaces at either end can be part of it.
        val password =
            if (security ==
                WifiSecurity.OPEN
            ) {
                null
            } else {
                fields.firstUnquoted("P")?.takeIf { it.isNotEmpty() }
            }
        // H was once also used for the EAP phase-2 method, so only a literal "true" means hidden.
        val hidden = fields.first("H").equals("true", ignoreCase = true)
        return Payload.Wifi(ssid, password, security, hidden)
    }

    fun withoutPassword(code: String): String = "WIFI:" + KeyedFields.read(code.substringAfter(':')).textWithout("P")

    private fun security(type: String?): WifiSecurity {
        val t = type?.trim()?.uppercase().orEmpty()
        return when {
            t.isEmpty() || t == "NOPASS" -> WifiSecurity.OPEN
            t.startsWith("WEP") -> WifiSecurity.WEP
            t.startsWith("SAE") || t.startsWith("WPA3") -> WifiSecurity.WPA3
            t.contains("EAP") -> WifiSecurity.ENTERPRISE
            else -> WifiSecurity.WPA
        }
    }
}
