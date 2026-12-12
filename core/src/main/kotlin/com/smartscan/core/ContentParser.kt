package com.smartscan.core

/** Structured view of a scanned or generated payload, used to offer the right actions. */
sealed class ParsedContent {
    abstract val raw: String

    data class Url(override val raw: String, val url: String) : ParsedContent()
    data class Wifi(override val raw: String, val ssid: String, val password: String, val security: String, val hidden: Boolean) : ParsedContent()
    data class Contact(
        override val raw: String,
        val name: String,
        val phones: List<String>,
        val emails: List<String>,
        val organization: String,
        val title: String,
        val address: String,
        val website: String,
        val note: String,
    ) : ParsedContent()
    data class Phone(override val raw: String, val number: String) : ParsedContent()
    data class Sms(override val raw: String, val number: String, val message: String) : ParsedContent()
    data class Email(override val raw: String, val to: String, val subject: String, val body: String) : ParsedContent()
    data class Geo(override val raw: String, val latitude: Double, val longitude: Double, val query: String) : ParsedContent()
    data class Event(override val raw: String, val summary: String, val start: String, val end: String, val location: String, val description: String) : ParsedContent()
    data class Product(override val raw: String, val code: String) : ParsedContent()
    data class Text(override val raw: String) : ParsedContent()

    val typeKey: String
        get() = when (this) {
            is Url -> "URL"; is Wifi -> "WIFI"; is Contact -> "CONTACT"; is Phone -> "PHONE"; is Sms -> "SMS"
            is Email -> "EMAIL"; is Geo -> "GEO"; is Event -> "EVENT"; is Product -> "PRODUCT"; is Text -> "TEXT"
        }
}

object ContentParser {

    fun parse(raw: String): ParsedContent {
        val t = raw.trim()
        val lower = t.lowercase()
        return when {
            lower.startsWith("wifi:") -> parseWifi(t)
            lower.startsWith("begin:vcard") -> parseVCard(t)
            lower.startsWith("mecard:") -> parseMeCard(t)
            lower.startsWith("tel:") -> ParsedContent.Phone(raw, t.substring(4))
            lower.startsWith("smsto:") || lower.startsWith("sms:") -> parseSms(t)
            lower.startsWith("mailto:") -> parseMailto(t)
            lower.startsWith("matmsg:") -> parseMatmsg(t)
            lower.startsWith("geo:") -> parseGeo(t)
            lower.contains("begin:vevent") -> parseEvent(t)
            lower.startsWith("http://") || lower.startsWith("https://") -> ParsedContent.Url(raw, t)
            lower.startsWith("www.") && !t.contains(' ') -> ParsedContent.Url(raw, "https://$t")
            t.length in 8..14 && t.all(Char::isDigit) -> ParsedContent.Product(raw, t)
            else -> ParsedContent.Text(raw)
        }
    }

    /** Splits "K:V;K:V;" honoring backslash escapes. */
    private fun fields(body: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val sb = StringBuilder()
        val parts = mutableListOf<String>()
        var i = 0
        while (i < body.length) {
            val c = body[i]
            if (c == '\\' && i + 1 < body.length) {
                sb.append(body[i + 1]); i += 2; continue
            }
            if (c == ';') {
                parts += sb.toString(); sb.clear()
            } else sb.append(c)
            i++
        }
        if (sb.isNotEmpty()) parts += sb.toString()
        for (p in parts) {
            val idx = p.indexOf(':')
            if (idx > 0) {
                val k = p.substring(0, idx).uppercase()
                if (k !in map) map[k] = p.substring(idx + 1)
                else map[k] = map[k] + "\n" + p.substring(idx + 1)
            }
        }
        return map
    }

    private fun parseWifi(t: String): ParsedContent {
        val f = fields(t.substring(5))
        return ParsedContent.Wifi(
            raw = t,
            ssid = f["S"] ?: "",
            password = f["P"] ?: "",
            security = (f["T"] ?: "nopass").ifBlank { "nopass" },
            hidden = f["H"].equals("true", ignoreCase = true),
        )
    }

    private fun unfold(t: String): List<String> = t.replace("\r\n ", "").replace("\n ", "").lines().map { it.trimEnd('\r') }

    private fun parseVCard(t: String): ParsedContent {
        var name = ""; var fn = ""; var org = ""; var title = ""; var adr = ""; var url = ""; var note = ""
        val phones = mutableListOf<String>(); val emails = mutableListOf<String>()
        for (line in unfold(t)) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).substringBefore(';').uppercase()
            val value = line.substring(idx + 1).replace("\\,", ",").replace("\\;", ";").replace("\\n", "\n")
            when (key) {
                "FN" -> fn = value
                "N" -> name = value.split(';').let { p -> listOfNotNull(p.getOrNull(1), p.getOrNull(0)).filter { it.isNotBlank() }.joinToString(" ") }
                "TEL" -> phones += value
                "EMAIL" -> emails += value
                "ORG" -> org = value.replace(';', ' ').trim()
                "TITLE" -> title = value
                "ADR" -> adr = value.split(';').filter { it.isNotBlank() }.joinToString(", ")
                "URL" -> url = value
                "NOTE" -> note = value
            }
        }
        return ParsedContent.Contact(t, fn.ifBlank { name }, phones, emails, org, title, adr, url, note)
    }

    private fun parseMeCard(t: String): ParsedContent {
        val f = fields(t.substring(7))
        val n = f["N"]?.split(',')?.reversed()?.joinToString(" ")?.trim() ?: ""
        return ParsedContent.Contact(
            t, n, f["TEL"]?.lines() ?: emptyList(), f["EMAIL"]?.lines() ?: emptyList(),
            f["ORG"] ?: "", "", f["ADR"] ?: "", f["URL"] ?: "", f["NOTE"] ?: "",
        )
    }

    private fun parseSms(t: String): ParsedContent {
        val body = t.substringAfter(':')
        val number = body.substringBefore(':').substringBefore('?')
        val message = when {
            body.contains(':') -> body.substringAfter(':')
            body.contains("?body=") -> decode(body.substringAfter("?body="))
            else -> ""
        }
        return ParsedContent.Sms(t, number, message)
    }

    private fun decode(s: String): String = try {
        java.net.URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
    } catch (e: Exception) { s }

    private fun parseMailto(t: String): ParsedContent {
        val body = t.substring(7)
        val to = decode(body.substringBefore('?'))
        val query = if (body.contains('?')) body.substringAfter('?') else ""
        val params = query.split('&').filter { it.contains('=') }.associate { it.substringBefore('=').lowercase() to decode(it.substringAfter('=')) }
        return ParsedContent.Email(t, to, params["subject"] ?: "", params["body"] ?: "")
    }

    private fun parseMatmsg(t: String): ParsedContent {
        val f = fields(t.substring(7))
        return ParsedContent.Email(t, f["TO"] ?: "", f["SUB"] ?: "", f["BODY"] ?: "")
    }

    private fun parseGeo(t: String): ParsedContent {
        val body = t.substring(4)
        val coords = body.substringBefore('?').split(',')
        val lat = coords.getOrNull(0)?.toDoubleOrNull()
        val lng = coords.getOrNull(1)?.toDoubleOrNull()
        if (lat == null || lng == null) return ParsedContent.Text(t)
        val q = if (body.contains("q=")) decode(body.substringAfter("q=")) else ""
        return ParsedContent.Geo(t, lat, lng, q)
    }

    private fun parseEvent(t: String): ParsedContent {
        var summary = ""; var start = ""; var end = ""; var location = ""; var desc = ""
        for (line in unfold(t)) {
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val key = line.substring(0, idx).substringBefore(';').uppercase()
            val value = line.substring(idx + 1).replace("\\,", ",").replace("\\;", ";").replace("\\n", "\n")
            when (key) {
                "SUMMARY" -> summary = value
                "DTSTART" -> start = value
                "DTEND" -> end = value
                "LOCATION" -> location = value
                "DESCRIPTION" -> desc = value
            }
        }
        return ParsedContent.Event(t, summary, start, end, location, desc)
    }

    /** Parses an iCalendar date (yyyyMMdd or yyyyMMdd'T'HHmmss[Z]) to epoch millis, or null. */
    fun parseICalDate(value: String): Long? = try {
        val v = value.trim()
        val utc = v.endsWith("Z")
        val clean = v.removeSuffix("Z")
        val fmt = if (clean.contains('T')) "yyyyMMdd'T'HHmmss" else "yyyyMMdd"
        val sdf = java.text.SimpleDateFormat(fmt, java.util.Locale.US)
        if (utc) sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
        sdf.parse(clean)?.time
    } catch (e: Exception) { null }
}
