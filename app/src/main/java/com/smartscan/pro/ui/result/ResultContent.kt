@file:OptIn(ExperimentalLayoutApi::class)

package com.smartscan.pro.ui.result

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smartscan.core.ContentParser
import com.smartscan.core.LinkSafety
import com.smartscan.core.ParsedContent
import com.smartscan.core.RiskLevel
import com.smartscan.core.SafetyReport
import com.smartscan.pro.R
import com.smartscan.pro.ui.Texts
import com.smartscan.pro.ui.theme.DangerRed
import com.smartscan.pro.ui.theme.SafeGreen
import com.smartscan.pro.ui.theme.WarnOrange
import com.smartscan.pro.util.Actions
import com.smartscan.pro.util.Exporter
import com.smartscan.pro.util.ScanFormats

/** Shows a scanned/created payload with the right actions (open, call, add contact, Wi-Fi...). */
@Composable
fun ResultContent(raw: String, format: String, safeLinkCheck: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val parsed = remember(raw) { ContentParser.parse(raw) }
    var pendingUrl by remember { mutableStateOf<Pair<String, SafetyReport>?>(null) }

    fun open(url: String) {
        if (!safeLinkCheck) return Actions.openUrl(context, url)
        val report = LinkSafety.analyze(url)
        if (report.level == RiskLevel.SAFE) Actions.openUrl(context, url) else pendingUrl = url to report
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(Texts.contentType(parsed.typeKey)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(ScanFormats.label(format), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Details(parsed)
        if (parsed is ParsedContent.Url && safeLinkCheck) SafetyBadge(LinkSafety.analyze(parsed.url))

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (parsed) {
                is ParsedContent.Url -> Primary(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.action_open)) { open(parsed.url) }
                is ParsedContent.Wifi -> Primary(Icons.Rounded.Wifi, stringResource(R.string.action_connect)) { Actions.connectWifi(context, parsed) }
                is ParsedContent.Contact -> Primary(Icons.Rounded.PersonAdd, stringResource(R.string.action_add_contact)) { Actions.addContact(context, parsed) }
                is ParsedContent.Phone -> Primary(Icons.Rounded.Call, stringResource(R.string.action_call)) { Actions.dial(context, parsed.number) }
                is ParsedContent.Sms -> Primary(Icons.Rounded.Sms, stringResource(R.string.action_send_sms)) { Actions.sms(context, parsed.number, parsed.message) }
                is ParsedContent.Email -> Primary(Icons.Rounded.Email, stringResource(R.string.action_send_email)) { Actions.email(context, parsed.to, parsed.subject, parsed.body) }
                is ParsedContent.Geo -> Primary(Icons.Rounded.Map, stringResource(R.string.action_map)) { Actions.map(context, parsed.latitude, parsed.longitude, parsed.query) }
                is ParsedContent.Event -> Primary(Icons.Rounded.CalendarMonth, stringResource(R.string.action_add_event)) { Actions.addEvent(context, parsed) }
                is ParsedContent.Product -> Primary(Icons.Rounded.Search, stringResource(R.string.action_search)) { Actions.webSearch(context, parsed.code) }
                is ParsedContent.Text -> if (LinkSafety.looksLikeUrl(parsed.raw)) Primary(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.action_open)) { open(parsed.raw) }
                else Primary(Icons.Rounded.Search, stringResource(R.string.action_search)) { Actions.webSearch(context, parsed.raw.take(200)) }
            }
            if (parsed is ParsedContent.Wifi && parsed.password.isNotEmpty()) {
                Secondary(Icons.Rounded.ContentCopy, stringResource(R.string.copy_password)) { Actions.copy(context, parsed.password) }
            }
            if (parsed is ParsedContent.Contact && parsed.phones.isNotEmpty()) {
                Secondary(Icons.Rounded.Call, stringResource(R.string.action_call)) { Actions.dial(context, parsed.phones.first()) }
            }
            Secondary(Icons.Rounded.ContentCopy, stringResource(R.string.copy)) { Actions.copy(context, raw) }
            Secondary(Icons.Rounded.Share, stringResource(R.string.share)) { Exporter.shareText(context, raw) }
        }
    }

    pendingUrl?.let { (url, report) ->
        AlertDialog(
            onDismissRequest = { pendingUrl = null },
            icon = { Icon(if (report.level == RiskLevel.DANGEROUS) Icons.Rounded.GppBad else Icons.Rounded.GppMaybe, null, tint = if (report.level == RiskLevel.DANGEROUS) DangerRed else WarnOrange) },
            title = { Text(stringResource(if (report.level == RiskLevel.DANGEROUS) R.string.link_dangerous_title else R.string.link_suspicious_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(url, fontWeight = FontWeight.SemiBold, maxLines = 4)
                    report.reasons.forEach { Text("• " + stringResource(Texts.risk(it)), style = MaterialTheme.typography.bodyMedium) }
                    Text(stringResource(R.string.link_warning_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { pendingUrl = null }) { Text(stringResource(R.string.cancel)) } },
            dismissButton = {
                TextButton(onClick = { pendingUrl = null; Actions.openUrl(context, url) }) {
                    Text(stringResource(R.string.open_anyway), color = DangerRed)
                }
            },
        )
    }
}

@Composable
private fun Primary(icon: ImageVector, label: String, onClick: () -> Unit) {
    Button(onClick = onClick) { Icon(icon, null, Modifier.size(18.dp)); Text("  $label") }
}

@Composable
private fun Secondary(icon: ImageVector, label: String, onClick: () -> Unit) {
    FilledTonalButton(onClick = onClick, colors = ButtonDefaults.filledTonalButtonColors()) { Icon(icon, null, Modifier.size(18.dp)); Text("  $label") }
}

@Composable
fun SafetyBadge(report: SafetyReport) {
    val (color, icon, text) = when (report.level) {
        RiskLevel.SAFE -> Triple(SafeGreen, Icons.Rounded.GppGood, stringResource(R.string.link_safe))
        RiskLevel.SUSPICIOUS -> Triple(WarnOrange, Icons.Rounded.GppMaybe, stringResource(R.string.link_suspicious_title))
        RiskLevel.DANGEROUS -> Triple(DangerRed, Icons.Rounded.GppBad, stringResource(R.string.link_dangerous_title))
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color)
        Spacer(Modifier.width(8.dp))
        Column {
            Text(text, color = color, fontWeight = FontWeight.SemiBold)
            if (report.level != RiskLevel.SAFE) report.reasons.take(3).forEach {
                Text(stringResource(Texts.risk(it)), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Line(label: Int, value: String) {
    if (value.isBlank()) return
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun Details(p: ParsedContent) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (p) {
            is ParsedContent.Url -> Line(R.string.field_url, p.url)
            is ParsedContent.Wifi -> {
                Line(R.string.field_ssid, p.ssid)
                Line(R.string.field_password, p.password)
                Line(R.string.security, p.security)
            }
            is ParsedContent.Contact -> {
                Line(R.string.field_name, p.name)
                Line(R.string.field_phone, p.phones.joinToString("\n"))
                Line(R.string.field_email, p.emails.joinToString("\n"))
                Line(R.string.field_company, listOf(p.organization, p.title).filter { it.isNotBlank() }.joinToString(" · "))
                Line(R.string.field_street, p.address)
                Line(R.string.field_website, p.website)
                Line(R.string.field_note, p.note)
            }
            is ParsedContent.Phone -> Line(R.string.field_phone, p.number)
            is ParsedContent.Sms -> { Line(R.string.field_phone, p.number); Line(R.string.field_message, p.message) }
            is ParsedContent.Email -> { Line(R.string.field_email, p.to); Line(R.string.field_subject, p.subject); Line(R.string.field_message, p.body) }
            is ParsedContent.Geo -> { Line(R.string.field_place_name, p.query); Line(R.string.coordinates, "${p.latitude}, ${p.longitude}") }
            is ParsedContent.Event -> {
                Line(R.string.field_event_title, p.summary)
                Line(R.string.start, formatIcal(p.start)); Line(R.string.end, formatIcal(p.end))
                Line(R.string.field_place_name, p.location); Line(R.string.field_description, p.description)
            }
            is ParsedContent.Product -> Line(R.string.type_product, p.code)
            is ParsedContent.Text -> SelectionContainer { Text(p.raw, style = MaterialTheme.typography.bodyLarge) }
        }
    }
}

@Composable
private fun formatIcal(v: String): String {
    val ms = ContentParser.parseICalDate(v) ?: return v
    val ctx = LocalContext.current
    val d = java.util.Date(ms)
    return android.text.format.DateFormat.getMediumDateFormat(ctx).format(d) + " " + android.text.format.DateFormat.getTimeFormat(ctx).format(d)
}
