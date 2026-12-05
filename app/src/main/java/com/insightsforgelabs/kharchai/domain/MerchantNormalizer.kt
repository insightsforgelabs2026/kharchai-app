package com.insightsforgelabs.kharchai.domain

/**
 * Normalizes raw merchant strings before rule matching.
 * Strips gateway prefixes, UPI noise, trailing reference numbers,
 * website markers, and normalizes case.
 */
object MerchantNormalizer {

    private val gatewayPrefixes = listOf(
        "(?i)^PAYU\\s*",
        "(?i)^RZP\\s*",
        "(?i)^RAZORPAY\\s*",
        "(?i)^BILLDESK\\s*",
        "(?i)^PAYTM\\s*GATEWAY\\s*",
        "(?i)^UPI-\\s*",
        "(?i)^POS\\s+"
    ).map { it.toRegex() }

    private val trailingNoise = listOf(
        "(?i)\\s*Ref\\s*No\\.?\\s*\\d*",
        "(?i)\\s*UPI\\s*Ref\\.?\\s*\\d*",
        "(?i)\\s*UTR\\s*\\d*",
        "\\d+$",
        "(?i)\\.?(payu|paytm|ybl|okicici|okhdfc|okaxis|oksbi|mairtel)$"
    ).map { it.toRegex() }

    fun normalize(raw: String): String {
        var m = raw.trim()
        // Strip gateway prefixes
        for (pat in gatewayPrefixes) {
            m = m.replace(pat, "")
        }
        // Strip website markers
        m = m.replace("(?i)^www\\.".toRegex(), "")
        m = m.replace("(?i)\\.com$".toRegex(), "")
        // Strip asterisks
        m = m.replace("*", "")
        // Strip trailing noise (ref numbers, gateway suffixes)
        for (pat in trailingNoise) {
            m = m.replace(pat, "")
        }
        // Collapse whitespace and lowercase
        m = m.replace(Regex("\\s+"), " ").trim()
        return m.lowercase()
    }
}
