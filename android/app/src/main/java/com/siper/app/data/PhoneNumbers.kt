package com.siper.app.data

/** Phone number helpers; mirrors backend/siper/phone.py so the app can validate input early. */
object PhoneNumbers {

    /** Returns the number in E.164 form (+905321234567) or null if it cannot be read. */
    fun normalize(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val hasPlus = text.startsWith("+") || text.startsWith("00")
        var digits = text.filter { it.isDigit() }
        if (text.startsWith("00")) digits = digits.drop(2)
        return when {
            hasPlus -> if (digits.length in 8..15) "+$digits" else null
            digits.length == 12 && digits.startsWith("90") -> "+$digits"
            digits.length == 11 && digits.startsWith("0") -> "+90" + digits.drop(1)
            digits.length == 10 -> "+90$digits"
            else -> null
        }
    }

    /** True for a Turkish mobile number such as +905321234567. */
    fun isTurkishMobile(e164: String?): Boolean =
        e164 != null && Regex("""\+905\d{9}""").matches(e164)

    /** +905321234567 -> 0532 123 45 67 (other numbers are returned unchanged). */
    fun pretty(e164: String?): String {
        if (e164 == null || !e164.startsWith("+90") || e164.length != 13) return e164 ?: ""
        val d = "0" + e164.drop(3)
        return "${d.substring(0, 4)} ${d.substring(4, 7)} ${d.substring(7, 9)} ${d.substring(9)}"
    }
}
