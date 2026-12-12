package com.smartscan.core

import java.net.URI

enum class RiskLevel { SAFE, SUSPICIOUS, DANGEROUS }

enum class RiskReason {
    NOT_HTTPS,
    IP_ADDRESS,
    PUNYCODE,
    SHORTENER,
    RISKY_TLD,
    USER_INFO,
    MANY_SUBDOMAINS,
    PHISHING_WORDS,
    APK_DOWNLOAD,
    SCRIPT_SCHEME,
    VERY_LONG,
    BRAND_LOOKALIKE,
    NON_STANDARD_PORT,
    MALFORMED,
}

data class SafetyReport(val level: RiskLevel, val reasons: List<RiskReason>, val host: String?)

/**
 * Offline heuristic link checker. No network request is made: the URL is only analysed locally.
 */
object LinkSafety {

    private val SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "goo.gl", "t.co", "ow.ly", "is.gd", "buff.ly", "cutt.ly", "rb.gy",
        "shorturl.at", "tiny.cc", "rebrand.ly", "s.id", "v.gd", "qrco.de", "bitly.com", "t.ly", "lnkd.in",
    )
    private val RISKY_TLDS = setOf(
        "zip", "mov", "xyz", "top", "tk", "ml", "ga", "cf", "gq", "click", "country", "kim", "work",
        "loan", "men", "date", "faith", "review", "rest", "cam", "monster", "lol", "su", "icu", "bar",
    )
    private val PHISHING_WORDS = listOf(
        "login", "log-in", "signin", "sign-in", "verify", "verification", "account-update", "update-account",
        "secure-", "banking", "wallet", "password", "confirm", "suspend", "unlock", "free-gift", "giveaway",
        "prize", "winner", "bonus", "airdrop", "recover", "billing", "invoice-pay",
    )
    private val BRANDS = listOf(
        "paypal", "apple", "google", "microsoft", "amazon", "facebook", "instagram", "whatsapp", "netflix",
        "binance", "coinbase", "dhl", "fedex", "laposte", "ups", "outlook", "office365", "icloud", "samsung",
    )
    private val OFFICIAL_SUFFIX = Regex("""(^|\.)(paypal|apple|google|microsoft|amazon|facebook|instagram|whatsapp|netflix|binance|coinbase|dhl|fedex|laposte|ups|outlook|office365|icloud|samsung)\.(com|fr|de|net|org|co\.uk|es|it|com\.tr|cn|co\.jp|tn)$""")

    fun looksLikeUrl(text: String): Boolean {
        val t = text.trim().lowercase()
        return t.startsWith("http://") || t.startsWith("https://") || t.startsWith("www.") ||
            t.startsWith("javascript:") || t.startsWith("data:")
    }

    fun analyze(raw: String): SafetyReport {
        val text = raw.trim()
        val lower = text.lowercase()
        val reasons = mutableListOf<RiskReason>()
        if (lower.startsWith("javascript:") || lower.startsWith("data:") || lower.startsWith("file:") || lower.startsWith("intent:")) {
            return SafetyReport(RiskLevel.DANGEROUS, listOf(RiskReason.SCRIPT_SCHEME), null)
        }
        val withScheme = if (lower.startsWith("www.")) "http://$text" else text
        val uri = try {
            URI(withScheme.replace(" ", "%20"))
        } catch (e: Exception) {
            return SafetyReport(RiskLevel.SUSPICIOUS, listOf(RiskReason.MALFORMED), null)
        }
        val scheme = uri.scheme?.lowercase()
        val host = (uri.host ?: uri.rawAuthority?.substringAfter('@')?.substringBefore(':'))?.lowercase()
        if (host.isNullOrEmpty()) return SafetyReport(RiskLevel.SUSPICIOUS, listOf(RiskReason.MALFORMED), null)

        if (scheme == "http") reasons += RiskReason.NOT_HTTPS
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) reasons += RiskReason.USER_INFO
        if (Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(host) || host.startsWith("[")) reasons += RiskReason.IP_ADDRESS
        if (host.split('.').any { it.startsWith("xn--") } || host.any { it.code > 127 }) reasons += RiskReason.PUNYCODE
        if (host in SHORTENERS || SHORTENERS.any { host.endsWith(".$it") }) reasons += RiskReason.SHORTENER
        val tld = host.substringAfterLast('.')
        if (tld in RISKY_TLDS) reasons += RiskReason.RISKY_TLD
        if (host.count { it == '.' } >= 4) reasons += RiskReason.MANY_SUBDOMAINS
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) reasons += RiskReason.NON_STANDARD_PORT
        val path = (uri.rawPath ?: "").lowercase() + "?" + (uri.rawQuery ?: "").lowercase()
        if (PHISHING_WORDS.any { host.contains(it) || path.contains(it) }) reasons += RiskReason.PHISHING_WORDS
        if ((uri.rawPath ?: "").lowercase().endsWith(".apk") || (uri.rawPath ?: "").lowercase().endsWith(".exe")) reasons += RiskReason.APK_DOWNLOAD
        if (text.length > 200) reasons += RiskReason.VERY_LONG
        val brandInHost = BRANDS.firstOrNull { b -> host.replace('0', 'o').replace('1', 'l').contains(b) }
        if (brandInHost != null && !OFFICIAL_SUFFIX.containsMatchIn(host)) reasons += RiskReason.BRAND_LOOKALIKE

        val severe = setOf(RiskReason.USER_INFO, RiskReason.PUNYCODE, RiskReason.APK_DOWNLOAD, RiskReason.BRAND_LOOKALIKE)
        var score = 0
        for (r in reasons) {
            score += when {
                r in severe -> 3
                r == RiskReason.NOT_HTTPS || r == RiskReason.VERY_LONG -> 1
                else -> 2
            }
        }
        val level = when {
            reasons.any { it in severe } || score >= 4 -> RiskLevel.DANGEROUS
            score >= 1 -> RiskLevel.SUSPICIOUS
            else -> RiskLevel.SAFE
        }
        return SafetyReport(level, reasons, host)
    }
}
