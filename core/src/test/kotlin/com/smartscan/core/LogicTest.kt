package com.smartscan.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun gtinCheck() {
        assertEquals(7, Checksums.gtinCheckDigit("590123412345"))
        assertEquals(4, Checksums.gtinCheckDigit("9638507"))
    }
    @Test fun luhn() = assertEquals(4, Checksums.luhnCheckDigit("1234567"))
    @Test fun code11Checks() {
        // Reference: 123-45 -> C = 5, no K (length < 10)
        assertEquals("123-455", Code11Encoder.withChecks("123-45"))
        assertEquals(12, Code11Encoder.withChecks("1234567890").length)
    }
    @Test fun msiPattern() {
        val c = MsiEncoder.encode("1234567")
        assertEquals("12345674", c.text)
        // start(3) + 8 digits * 12 + stop(4) units, 2 modules each
        assertEquals((3 + 8 * 12 + 4) * 2, c.modules.size)
    }
    @Test fun validationMessages() {
        assertEquals(Status.INVALID, Validator.validate(CodeFormat.EAN_13, "12ab").status)
        assertEquals(Issue.WRONG_LENGTH, Validator.validate(CodeFormat.EAN_13, "123").issues.first())
        assertEquals(Issue.CHECK_DIGIT_ADDED, Validator.validate(CodeFormat.EAN_13, "590123412345").issues.first())
        assertEquals(Status.VALID, Validator.validate(CodeFormat.EAN_13, "5901234123457").status)
        assertEquals("A40156B", Validator.validate(CodeFormat.CODABAR, "a40156b").normalized)
        assertEquals("A40156A", Validator.validate(CodeFormat.CODABAR, "40156").normalized)
        assertEquals(Status.INVALID, Validator.validate(CodeFormat.GS1_128, "0109501101530003").status)
        assertEquals("(01)09501101530003", Validator.validate(CodeFormat.GS1_128, "(01)09501101530009").normalized)
        assertEquals(Status.INVALID, Validator.validate(CodeFormat.MSI, "12A").status)
    }
    @Test fun safety() {
        assertEquals(RiskLevel.SAFE, LinkSafety.analyze("https://www.wikipedia.org/wiki/QR_code").level)
        assertEquals(RiskLevel.SAFE, LinkSafety.analyze("https://www.google.com/maps").level)
        assertEquals(RiskLevel.DANGEROUS, LinkSafety.analyze("http://paypal-login-verify.xyz/account").level)
        assertEquals(RiskLevel.DANGEROUS, LinkSafety.analyze("https://user@evil.com").level)
        assertEquals(RiskLevel.DANGEROUS, LinkSafety.analyze("javascript:alert(1)").level)
        assertEquals(RiskLevel.SUSPICIOUS, LinkSafety.analyze("https://bit.ly/abc").level)
        assertEquals(RiskLevel.SUSPICIOUS, LinkSafety.analyze("http://example.com").level)
        assertEquals(RiskLevel.DANGEROUS, LinkSafety.analyze("https://example.com/app.apk").level)
        assertTrue(LinkSafety.analyze("http://192.168.1.1/admin").reasons.contains(RiskReason.IP_ADDRESS))
    }
    @Test fun parserWifi() {
        val p = ContentParser.parse(QrPayload.wifi("My;Net", "p@ss:1", "WPA", true)) as ParsedContent.Wifi
        assertEquals("My;Net", p.ssid); assertEquals("p@ss:1", p.password); assertTrue(p.hidden)
    }
    @Test fun parserVcard() {
        val p = ContentParser.parse(QrPayload.vcard("Ali", "Ben Salah", "+21612345678", "a@b.tn", "ACME", "CEO", "acme.tn", "Rue 1", "Tunis", "1000", "TN", "")) as ParsedContent.Contact
        assertEquals("Ali Ben Salah", p.name); assertEquals("+21612345678", p.phones.first()); assertEquals("https://acme.tn", p.website)
    }
    @Test fun parserOthers() {
        assertTrue(ContentParser.parse(QrPayload.email("a@b.com", "Hi there", "Body")) is ParsedContent.Email)
        assertEquals("Hi there", (ContentParser.parse(QrPayload.email("a@b.com", "Hi there", "Body")) as ParsedContent.Email).subject)
        val sms = ContentParser.parse(QrPayload.sms("+33600000000", "Salut")) as ParsedContent.Sms
        assertEquals("Salut", sms.message)
        val geo = ContentParser.parse(QrPayload.location("36.8", "10.18", "Tunis")) as ParsedContent.Geo
        assertEquals(36.8, geo.latitude, 0.0001)
        val ev = ContentParser.parse(QrPayload.event("Meeting", 0L, 3600_000L, "Office", "", false)) as ParsedContent.Event
        assertEquals("Meeting", ev.summary)
        assertTrue(ContentParser.parse("5901234123457") is ParsedContent.Product)
        assertTrue(ContentParser.parse("https://wa.me/21612345678") is ParsedContent.Url)
        assertFalse(ContentParser.parse("hello world") is ParsedContent.Url)
        assertEquals("tel:+21612345678", QrPayload.phone("+216 12 345 678"))
    }
    @Test fun csv() {
        val s = Csv.build(listOf("a", "b"), listOf(listOf("x,y", "q\"z")))
        assertTrue(s.contains("\"x,y\",\"q\"\"z\""))
    }
}
