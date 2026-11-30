package com.momken.health.auth

object PhoneNumber {
    fun digitsOnly(value: String): String = value.mapNotNull { char ->
        char.digitToIntOrNull()?.let { ('0'.code + it).toChar() }
    }.joinToString("")

    fun toE164(raw: String, defaultCountryCode: String = "+967"): String? {
        val compact = raw.trim()
            .filterNot { it.isWhitespace() || it == '-' || it == '(' || it == ')' }
            .map { char -> char.digitToIntOrNull()?.let { ('0'.code + it).toChar() } ?: char }
            .joinToString("")
        val countryDigits = defaultCountryCode.removePrefix("+")
        val normalized = when {
            compact.startsWith("+") -> compact
            compact.startsWith(countryDigits) -> "+$compact"
            else -> defaultCountryCode + compact.removePrefix("0")
        }
        return normalized.takeIf { Regex("^\\+[1-9][0-9]{7,14}$").matches(it) }
    }

    fun isValidOtp(value: String): Boolean =
        value.length == 6 && value.all(Char::isDigit) && digitsOnly(value).length == 6
}
