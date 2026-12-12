package com.smartscan.pro.ui

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.smartscan.core.CodeFormat
import com.smartscan.core.Issue
import com.smartscan.core.QrType
import com.smartscan.core.RiskReason
import com.smartscan.core.ValidationResult
import com.smartscan.pro.R
import com.smartscan.pro.data.HomeTile

/** Maps engine enums to translated strings. */
object Texts {

    @StringRes
    fun hint(format: CodeFormat): Int = when (format) {
        CodeFormat.EAN_13 -> R.string.hint_ean13
        CodeFormat.EAN_8 -> R.string.hint_ean8
        CodeFormat.UPC_A -> R.string.hint_upca
        CodeFormat.UPC_E -> R.string.hint_upce
        CodeFormat.CODE_128 -> R.string.hint_code128
        CodeFormat.CODE_39 -> R.string.hint_code39
        CodeFormat.CODE_93 -> R.string.hint_code93
        CodeFormat.CODABAR -> R.string.hint_codabar
        CodeFormat.CODE_11 -> R.string.hint_code11
        CodeFormat.ITF_14 -> R.string.hint_itf14
        CodeFormat.ITF -> R.string.hint_itf
        CodeFormat.MSI -> R.string.hint_msi
        CodeFormat.GS1_128 -> R.string.hint_gs1
        CodeFormat.QR_CODE, CodeFormat.AZTEC, CodeFormat.DATA_MATRIX, CodeFormat.PDF_417 -> R.string.hint_2d
    }

    @StringRes
    fun issue(issue: Issue): Int = when (issue) {
        Issue.EMPTY -> R.string.issue_empty
        Issue.DIGITS_ONLY -> R.string.issue_digits_only
        Issue.WRONG_LENGTH -> R.string.issue_wrong_length
        Issue.CHECK_DIGIT_ADDED -> R.string.issue_check_added
        Issue.CHECK_DIGIT_FIXED -> R.string.issue_check_fixed
        Issue.UPPERCASED -> R.string.issue_uppercased
        Issue.CHARS_REMOVED -> R.string.issue_chars_removed
        Issue.ACCENTS_REMOVED -> R.string.issue_accents_removed
        Issue.PADDED_ZERO -> R.string.issue_padded_zero
        Issue.UPCE_SYSTEM -> R.string.issue_upce_system
        Issue.GS1_INVALID -> R.string.issue_gs1_invalid
        Issue.TOO_LONG -> R.string.issue_too_long
        Issue.SEPARATORS_REMOVED -> R.string.issue_separators_removed
        Issue.GUARDS_ADDED -> R.string.issue_guards_added
    }

    @Composable
    fun validationMessage(v: ValidationResult): String {
        val lines = mutableListOf<String>()
        for (i in v.issues) {
            val needsDetail = i == Issue.WRONG_LENGTH || i == Issue.CHECK_DIGIT_ADDED || i == Issue.CHECK_DIGIT_FIXED || i == Issue.TOO_LONG
            lines += if (needsDetail) stringResource(issue(i), v.detail) else stringResource(issue(i))
        }
        return lines.joinToString("\n")
    }

    @StringRes
    fun risk(r: RiskReason): Int = when (r) {
        RiskReason.NOT_HTTPS -> R.string.risk_not_https
        RiskReason.IP_ADDRESS -> R.string.risk_ip
        RiskReason.PUNYCODE -> R.string.risk_punycode
        RiskReason.SHORTENER -> R.string.risk_shortener
        RiskReason.RISKY_TLD -> R.string.risk_tld
        RiskReason.USER_INFO -> R.string.risk_userinfo
        RiskReason.MANY_SUBDOMAINS -> R.string.risk_subdomains
        RiskReason.PHISHING_WORDS -> R.string.risk_phishing
        RiskReason.APK_DOWNLOAD -> R.string.risk_apk
        RiskReason.SCRIPT_SCHEME -> R.string.risk_script
        RiskReason.VERY_LONG -> R.string.risk_long
        RiskReason.BRAND_LOOKALIKE -> R.string.risk_brand
        RiskReason.NON_STANDARD_PORT -> R.string.risk_port
        RiskReason.MALFORMED -> R.string.risk_malformed
    }

    @StringRes
    fun qrType(t: QrType): Int = when (t) {
        QrType.URL -> R.string.qr_url
        QrType.TEXT -> R.string.qr_text
        QrType.WIFI -> R.string.qr_wifi
        QrType.CONTACT -> R.string.qr_contact
        QrType.PHONE -> R.string.qr_phone
        QrType.SMS -> R.string.qr_sms
        QrType.EMAIL -> R.string.qr_email
        QrType.WHATSAPP -> R.string.qr_whatsapp
        QrType.LOCATION -> R.string.qr_location
        QrType.EVENT -> R.string.qr_event
        QrType.SOCIAL -> R.string.qr_social
    }

    @StringRes
    fun tile(t: HomeTile): Int = when (t) {
        HomeTile.SCAN -> R.string.menu_scan
        HomeTile.CREATE_BARCODE -> R.string.menu_create_barcode
        HomeTile.CREATE_QR -> R.string.menu_create_qr
        HomeTile.HISTORY -> R.string.menu_history
        HomeTile.QUICK -> R.string.menu_quick
        HomeTile.MORE_FORMATS -> R.string.menu_more_formats
        HomeTile.BATCH -> R.string.menu_batch
        HomeTile.SETTINGS -> R.string.menu_settings
    }

    @StringRes
    fun contentType(key: String): Int = when (key) {
        "URL" -> R.string.type_url
        "WIFI" -> R.string.type_wifi
        "CONTACT" -> R.string.type_contact
        "PHONE" -> R.string.type_phone
        "SMS" -> R.string.type_sms
        "EMAIL" -> R.string.type_email
        "GEO" -> R.string.type_geo
        "EVENT" -> R.string.type_event
        "PRODUCT" -> R.string.type_product
        else -> R.string.type_text
    }
}
