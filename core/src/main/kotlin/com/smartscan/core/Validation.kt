package com.smartscan.core

import java.text.Normalizer

/** Why an input was changed or rejected. The app maps each value to a translated message. */
enum class Issue {
    EMPTY,
    DIGITS_ONLY,
    WRONG_LENGTH,
    CHECK_DIGIT_ADDED,
    CHECK_DIGIT_FIXED,
    UPPERCASED,
    CHARS_REMOVED,
    ACCENTS_REMOVED,
    PADDED_ZERO,
    UPCE_SYSTEM,
    GS1_INVALID,
    TOO_LONG,
    SEPARATORS_REMOVED,
    GUARDS_ADDED,
}

enum class Status { VALID, CORRECTED, INVALID }

/**
 * @param normalized the value that will really be encoded (after automatic corrections)
 * @param issues what was corrected (CORRECTED) or what is wrong (INVALID)
 * @param detail extra info for the message, e.g. the expected lengths or the added check digit
 */
data class ValidationResult(
    val status: Status,
    val normalized: String,
    val issues: List<Issue> = emptyList(),
    val detail: String = "",
) {
    val isUsable get() = status != Status.INVALID
}

object Validator {

    private const val MAX_LINEAR = 80

    fun validate(format: CodeFormat, raw: String): ValidationResult {
        if (raw.isBlank()) return ValidationResult(Status.INVALID, "", listOf(Issue.EMPTY))
        return when (format) {
            CodeFormat.EAN_13 -> gtin(raw, 13)
            CodeFormat.EAN_8 -> gtin(raw, 8)
            CodeFormat.UPC_A -> gtin(raw, 12)
            CodeFormat.ITF_14 -> gtin(raw, 14)
            CodeFormat.UPC_E -> upcE(raw)
            CodeFormat.CODE_128 -> ascii(raw, MAX_LINEAR, printableOnly = true)
            CodeFormat.CODE_93 -> ascii(raw, MAX_LINEAR, printableOnly = true)
            CodeFormat.CODE_39 -> code39(raw)
            CodeFormat.CODABAR -> codabar(raw)
            CodeFormat.CODE_11 -> filtered(raw, "0123456789-", 60)
            CodeFormat.ITF -> itf(raw)
            CodeFormat.MSI -> filtered(raw, "0123456789", 60)
            CodeFormat.GS1_128 -> gs1(raw)
            CodeFormat.QR_CODE, CodeFormat.AZTEC, CodeFormat.DATA_MATRIX, CodeFormat.PDF_417 -> twoD(format, raw)
        }
    }

    // ---------- GTIN family (EAN-13, EAN-8, UPC-A, ITF-14) ----------

    private fun gtin(raw: String, length: Int): ValidationResult {
        val issues = mutableListOf<Issue>()
        var s = raw.trim()
        val noSep = s.replace(" ", "").replace("-", "").replace(".", "")
        if (noSep != s) issues += Issue.SEPARATORS_REMOVED
        s = noSep
        if (!s.all { it in '0'..'9' }) return ValidationResult(Status.INVALID, s, listOf(Issue.DIGITS_ONLY))
        return when (s.length) {
            length - 1 -> {
                val check = Checksums.gtinCheckDigit(s)
                issues += Issue.CHECK_DIGIT_ADDED
                ValidationResult(Status.CORRECTED, s + check, issues, check.toString())
            }
            length -> {
                val body = s.dropLast(1)
                val check = Checksums.gtinCheckDigit(body)
                if (s.last().digitToInt() == check) {
                    ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, s, issues)
                } else {
                    issues += Issue.CHECK_DIGIT_FIXED
                    ValidationResult(Status.CORRECTED, body + check, issues, check.toString())
                }
            }
            else -> ValidationResult(Status.INVALID, s, listOf(Issue.WRONG_LENGTH), "${length - 1} / $length")
        }
    }

    private fun upcE(raw: String): ValidationResult {
        val issues = mutableListOf<Issue>()
        var s = raw.trim().replace(" ", "").replace("-", "")
        if (s != raw.trim()) issues += Issue.SEPARATORS_REMOVED
        if (!s.all { it in '0'..'9' }) return ValidationResult(Status.INVALID, s, listOf(Issue.DIGITS_ONLY))
        if (s.length == 6) {
            s = "0$s"
            issues += Issue.PADDED_ZERO
        }
        if (s.length != 7 && s.length != 8) {
            return ValidationResult(Status.INVALID, s, listOf(Issue.WRONG_LENGTH), "6 / 7 / 8")
        }
        if (s[0] != '0' && s[0] != '1') return ValidationResult(Status.INVALID, s, listOf(Issue.UPCE_SYSTEM))
        val body = s.substring(0, 7)
        val check = Checksums.gtinCheckDigit(Checksums.upcEToUpcA(body))
        return if (s.length == 7) {
            issues += Issue.CHECK_DIGIT_ADDED
            ValidationResult(Status.CORRECTED, body + check, issues, check.toString())
        } else if (s[7].digitToInt() != check) {
            issues += Issue.CHECK_DIGIT_FIXED
            ValidationResult(Status.CORRECTED, body + check, issues, check.toString())
        } else {
            ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, s, issues)
        }
    }

    // ---------- Alphanumeric formats ----------

    /** Replace accented letters by their base letter (é -> e) so they fit in ASCII-only symbologies. */
    fun stripAccents(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    private fun ascii(raw: String, max: Int, printableOnly: Boolean): ValidationResult {
        val issues = mutableListOf<Issue>()
        var s = raw
        if (s.any { it.code > 127 }) {
            val stripped = stripAccents(s)
            if (stripped != s) issues += Issue.ACCENTS_REMOVED
            s = stripped
        }
        val allowed = s.filter { if (printableOnly) it.code in 32..126 else it.code in 0..127 }
        if (allowed != s) issues += Issue.CHARS_REMOVED
        s = allowed
        if (s.isEmpty()) return ValidationResult(Status.INVALID, s, listOf(Issue.EMPTY))
        if (s.length > max) return ValidationResult(Status.INVALID, s, listOf(Issue.TOO_LONG), max.toString())
        return ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, s, issues)
    }

    private const val CODE39_CHARS = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%"

    private fun code39(raw: String): ValidationResult {
        val issues = mutableListOf<Issue>()
        var s = stripAccents(raw)
        if (s != raw) issues += Issue.ACCENTS_REMOVED
        val upper = s.uppercase()
        if (upper != s) issues += Issue.UPPERCASED
        s = upper.removePrefix("*").removeSuffix("*")
        val kept = s.filter { it in CODE39_CHARS }
        if (kept != s) issues += Issue.CHARS_REMOVED
        if (kept.isEmpty()) return ValidationResult(Status.INVALID, kept, listOf(Issue.EMPTY))
        if (kept.length > MAX_LINEAR) return ValidationResult(Status.INVALID, kept, listOf(Issue.TOO_LONG), MAX_LINEAR.toString())
        return ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, kept, issues)
    }

    private fun codabar(raw: String): ValidationResult {
        val issues = mutableListOf<Issue>()
        val trimmed = raw.trim()
        val upper = trimmed.uppercase()
        if (upper != trimmed) issues += Issue.UPPERCASED
        val bodyChars = "0123456789-\$:/.+"
        var start: Char? = null
        var stop: Char? = null
        var body = upper
        if (body.isNotEmpty() && body.first() in GUARDS) {
            start = normalizeCodabarGuard(body.first()); body = body.drop(1)
        }
        if (body.isNotEmpty() && body.last() in GUARDS) {
            stop = normalizeCodabarGuard(body.last()); body = body.dropLast(1)
        }
        val kept = body.filter { it in bodyChars }
        if (kept != body) issues += Issue.CHARS_REMOVED
        if (kept.isEmpty()) return ValidationResult(Status.INVALID, kept, listOf(Issue.EMPTY))
        if (kept.length > 60) return ValidationResult(Status.INVALID, kept, listOf(Issue.TOO_LONG), "60")
        if (start == null || stop == null) issues += Issue.GUARDS_ADDED
        val normalized = "${start ?: stop ?: 'A'}$kept${stop ?: start ?: 'A'}"
        return ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, normalized, issues)
    }

    private const val GUARDS = "ABCDTN*E"

    private fun normalizeCodabarGuard(c: Char): Char = when (c) {
        'T' -> 'A'; 'N' -> 'B'; '*' -> 'C'; 'E' -> 'D'; else -> c
    }

    private fun itf(raw: String): ValidationResult {
        val issues = mutableListOf<Issue>()
        var s = raw.trim().replace(" ", "").replace("-", "")
        if (s != raw.trim()) issues += Issue.SEPARATORS_REMOVED
        if (!s.all { it in '0'..'9' }) return ValidationResult(Status.INVALID, s, listOf(Issue.DIGITS_ONLY))
        if (s.length % 2 == 1) {
            s = "0$s"; issues += Issue.PADDED_ZERO
        }
        if (s.length > MAX_LINEAR) return ValidationResult(Status.INVALID, s, listOf(Issue.TOO_LONG), MAX_LINEAR.toString())
        return ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, s, issues)
    }

    private fun filtered(raw: String, allowed: String, max: Int): ValidationResult {
        val issues = mutableListOf<Issue>()
        val trimmed = raw.trim()
        val s = trimmed.filter { it in allowed }
        if (s != trimmed) {
            if (trimmed.any { it.isLetter() }) return ValidationResult(Status.INVALID, s, listOf(Issue.DIGITS_ONLY))
            issues += Issue.CHARS_REMOVED
        }
        if (s.isEmpty()) return ValidationResult(Status.INVALID, s, listOf(Issue.EMPTY))
        if (s.length > max) return ValidationResult(Status.INVALID, s, listOf(Issue.TOO_LONG), max.toString())
        return ValidationResult(if (issues.isEmpty()) Status.VALID else Status.CORRECTED, s, issues)
    }

    private fun gs1(raw: String): ValidationResult {
        val parsed = Gs1.parse(raw.trim()) ?: return ValidationResult(Status.INVALID, raw.trim(), listOf(Issue.GS1_INVALID))
        val fixed = parsed.map { (ai, value) ->
            if (ai in Gs1.GTIN_AIS && value.length == 14 && value.all(Char::isDigit)) {
                val check = Checksums.gtinCheckDigit(value.dropLast(1))
                ai to (value.dropLast(1) + check)
            } else ai to value
        }
        val normalized = Gs1.toHumanReadable(fixed)
        val issues = if (fixed != parsed) listOf(Issue.CHECK_DIGIT_FIXED) else emptyList()
        if (Gs1.toBarcodeData(fixed).length > MAX_LINEAR) {
            return ValidationResult(Status.INVALID, normalized, listOf(Issue.TOO_LONG), MAX_LINEAR.toString())
        }
        val status = if (issues.isNotEmpty() || normalized != raw.trim()) Status.CORRECTED else Status.VALID
        return ValidationResult(status, normalized, issues)
    }

    private fun twoD(format: CodeFormat, raw: String): ValidationResult {
        val max = when (format) {
            CodeFormat.QR_CODE -> 2900
            CodeFormat.AZTEC -> 1900
            CodeFormat.DATA_MATRIX -> 1500
            else -> 1000
        }
        if (raw.length > max) return ValidationResult(Status.INVALID, raw, listOf(Issue.TOO_LONG), max.toString())
        return ValidationResult(Status.VALID, raw)
    }
}
