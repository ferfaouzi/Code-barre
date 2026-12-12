package com.smartscan.core

import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class QrType { URL, TEXT, WIFI, CONTACT, PHONE, SMS, EMAIL, WHATSAPP, LOCATION, EVENT, SOCIAL }

enum class SocialNetwork(val label: String, val base: String) {
    FACEBOOK("Facebook", "https://facebook.com/"),
    INSTAGRAM("Instagram", "https://instagram.com/"),
    X("X (Twitter)", "https://x.com/"),
    TIKTOK("TikTok", "https://www.tiktok.com/@"),
    YOUTUBE("YouTube", "https://youtube.com/@"),
    LINKEDIN("LinkedIn", "https://www.linkedin.com/in/"),
    TELEGRAM("Telegram", "https://t.me/"),
    SNAPCHAT("Snapchat", "https://www.snapchat.com/add/"),
    PINTEREST("Pinterest", "https://pinterest.com/"),
    GITHUB("GitHub", "https://github.com/"),
}

/** Builds standard QR payload strings understood by every major scanner app. */
object QrPayload {

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun escWifi(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")

    private fun escV(s: String) = s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")

    fun url(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return ""
        return if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t)) t else "https://$t"
    }

    /** security: WPA, WEP or nopass */
    fun wifi(ssid: String, password: String, security: String, hidden: Boolean): String {
        if (ssid.isBlank()) return ""
        val sb = StringBuilder("WIFI:T:").append(security).append(";S:").append(escWifi(ssid)).append(';')
        if (security != "nopass") sb.append("P:").append(escWifi(password)).append(';')
        if (hidden) sb.append("H:true;")
        return sb.append(';').toString()
    }

    fun vcard(
        firstName: String, lastName: String, phone: String, email: String, organization: String,
        title: String, website: String, street: String, city: String, zip: String, country: String, note: String,
    ): String {
        if (listOf(firstName, lastName, phone, email, organization).all { it.isBlank() }) return ""
        val sb = StringBuilder("BEGIN:VCARD\nVERSION:3.0\n")
        sb.append("N:").append(escV(lastName)).append(';').append(escV(firstName)).append(";;;\n")
        sb.append("FN:").append(escV(listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ").ifBlank { organization })).append('\n')
        if (organization.isNotBlank()) sb.append("ORG:").append(escV(organization)).append('\n')
        if (title.isNotBlank()) sb.append("TITLE:").append(escV(title)).append('\n')
        if (phone.isNotBlank()) sb.append("TEL;TYPE=CELL:").append(phone.trim()).append('\n')
        if (email.isNotBlank()) sb.append("EMAIL:").append(email.trim()).append('\n')
        if (website.isNotBlank()) sb.append("URL:").append(url(website)).append('\n')
        if (listOf(street, city, zip, country).any { it.isNotBlank() }) {
            sb.append("ADR:;;").append(escV(street)).append(';').append(escV(city)).append(";;")
                .append(escV(zip)).append(';').append(escV(country)).append('\n')
        }
        if (note.isNotBlank()) sb.append("NOTE:").append(escV(note)).append('\n')
        return sb.append("END:VCARD").toString()
    }

    fun phone(number: String) = if (number.isBlank()) "" else "tel:" + number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }

    fun sms(number: String, message: String) = if (number.isBlank()) "" else "SMSTO:${number.trim()}:$message"

    fun email(to: String, subject: String, body: String): String {
        if (to.isBlank()) return ""
        val params = listOfNotNull(
            subject.takeIf { it.isNotBlank() }?.let { "subject=" + enc(it) },
            body.takeIf { it.isNotBlank() }?.let { "body=" + enc(it) },
        )
        return "mailto:" + to.trim() + if (params.isEmpty()) "" else "?" + params.joinToString("&")
    }

    fun whatsapp(number: String, message: String): String {
        val digits = number.filter(Char::isDigit)
        if (digits.isEmpty()) return ""
        return "https://wa.me/$digits" + if (message.isBlank()) "" else "?text=" + enc(message)
    }

    fun location(lat: String, lng: String, label: String): String {
        val la = lat.replace(',', '.').trim().toDoubleOrNull() ?: return ""
        val lo = lng.replace(',', '.').trim().toDoubleOrNull() ?: return ""
        if (la !in -90.0..90.0 || lo !in -180.0..180.0) return ""
        return "geo:$la,$lo" + if (label.isBlank()) "" else "?q=$la,$lo(${enc(label)})"
    }

    fun event(title: String, startMillis: Long, endMillis: Long, location: String, description: String, allDay: Boolean): String {
        if (title.isBlank()) return ""
        val fmt = if (allDay) SimpleDateFormat("yyyyMMdd", Locale.US) else SimpleDateFormat("yyyyMMdd'T'HHmmss'Z'", Locale.US)
        if (!allDay) fmt.timeZone = TimeZone.getTimeZone("UTC")
        val sb = StringBuilder("BEGIN:VCALENDAR\nVERSION:2.0\nBEGIN:VEVENT\n")
        sb.append("SUMMARY:").append(escV(title)).append('\n')
        sb.append(if (allDay) "DTSTART;VALUE=DATE:" else "DTSTART:").append(fmt.format(Date(startMillis))).append('\n')
        sb.append(if (allDay) "DTEND;VALUE=DATE:" else "DTEND:").append(fmt.format(Date(maxOf(endMillis, startMillis)))).append('\n')
        if (location.isNotBlank()) sb.append("LOCATION:").append(escV(location)).append('\n')
        if (description.isNotBlank()) sb.append("DESCRIPTION:").append(escV(description)).append('\n')
        return sb.append("END:VEVENT\nEND:VCALENDAR").toString()
    }

    fun social(network: SocialNetwork, username: String): String {
        val u = username.trim().removePrefix("@")
        if (u.isEmpty()) return ""
        if (u.startsWith("http://") || u.startsWith("https://")) return u
        return network.base + u
    }
}
