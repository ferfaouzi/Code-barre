@file:OptIn(ExperimentalLayoutApi::class)

package com.smartscan.pro.ui.qr

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.core.QrEcc
import com.smartscan.core.QrType
import com.smartscan.core.SocialNetwork
import com.smartscan.pro.R
import com.smartscan.pro.render.EyeShape
import com.smartscan.pro.render.ModuleShape
import com.smartscan.pro.ui.Texts
import com.smartscan.pro.ui.components.AdaptivePanes
import com.smartscan.pro.ui.components.AppScaffold
import com.smartscan.pro.ui.components.ChoiceChips
import com.smartscan.pro.ui.components.CodePreview
import com.smartscan.pro.ui.components.Collapsible
import com.smartscan.pro.ui.components.ColorChooser
import com.smartscan.pro.ui.components.ExportPanel
import com.smartscan.pro.ui.components.LabeledSlider
import com.smartscan.pro.ui.components.MessageBanner
import com.smartscan.pro.ui.components.SectionCard
import com.smartscan.pro.ui.components.SwitchRow
import com.smartscan.pro.ui.generator.ExportSizes
import java.util.Calendar
import java.util.Date

fun qrIcon(t: QrType) = when (t) {
    QrType.URL -> Icons.Rounded.Link
    QrType.TEXT -> Icons.Rounded.TextFields
    QrType.WIFI -> Icons.Rounded.Wifi
    QrType.CONTACT -> Icons.Rounded.Person
    QrType.PHONE -> Icons.Rounded.Call
    QrType.SMS -> Icons.Rounded.Sms
    QrType.EMAIL -> Icons.Rounded.Email
    QrType.WHATSAPP -> Icons.AutoMirrored.Rounded.Chat
    QrType.LOCATION -> Icons.Rounded.Place
    QrType.EVENT -> Icons.Rounded.CalendarMonth
    QrType.SOCIAL -> Icons.Rounded.Public
}

@Composable
fun QrGeneratorScreen(initialType: QrType?, onBack: () -> Unit) {
    val vm: QrViewModel = viewModel()
    LaunchedEffect(initialType) { if (initialType != null) vm.type = initialType }
    AppScaffold(title = stringResource(R.string.menu_create_qr), onBack = onBack) { padding ->
        AdaptivePanes(
            padding = padding,
            preview = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QrType.entries) { t ->
                        FilterChip(
                            selected = vm.type == t,
                            onClick = { vm.type = t },
                            label = { Text(stringResource(Texts.qrType(t))) },
                            leadingIcon = { Icon(qrIcon(t), null, Modifier.size(18.dp)) },
                        )
                    }
                }
                CodePreview(
                    bitmap = vm.preview,
                    error = when {
                        vm.tooLong -> stringResource(R.string.error_too_long_qr)
                        vm.preview == null -> stringResource(R.string.qr_fill_fields)
                        else -> null
                    },
                    square = true,
                )
                if (!vm.readable) MessageBanner(stringResource(R.string.qr_not_readable), warning = true)
            },
            form = {
                SectionCard(title = stringResource(Texts.qrType(vm.type))) { QrForm(vm) }
                QrStyleSection(vm)
                ExportPanel(
                    enabled = vm.preview != null,
                    namePrefix = "QR_" + vm.type.name,
                    shareFormat = vm.settings.exportFormat,
                    shareText = null,
                    render = { vm.renderHd() },
                    onUsed = { vm.recordUse() },
                )
            },
        )
    }
}

@Composable
private fun Field(
    vm: QrViewModel, key: String, label: Int, keyboard: KeyboardType = KeyboardType.Text,
    lines: Int = 1, password: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = vm.f(key),
        onValueChange = { vm.set(key, it) },
        label = { Text(stringResource(label)) },
        singleLine = lines == 1,
        minLines = lines,
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = modifier,
    )
}

@Composable
private fun QrForm(vm: QrViewModel) {
    when (vm.type) {
        QrType.URL -> Field(vm, "url", R.string.field_url, KeyboardType.Uri)
        QrType.TEXT -> Field(vm, "text", R.string.field_text, lines = 4)
        QrType.WIFI -> {
            Field(vm, "ssid", R.string.field_ssid)
            ChoiceChips(listOf("WPA/WPA2/WPA3", "WEP", stringResource(R.string.wifi_open)), listOf("WPA", "WEP", "nopass").indexOf(vm.wifiSecurity)) {
                vm.wifiSecurity = listOf("WPA", "WEP", "nopass")[it]
            }
            if (vm.wifiSecurity != "nopass") Field(vm, "wifiPass", R.string.field_password, KeyboardType.Password)
            SwitchRow(stringResource(R.string.wifi_hidden), vm.wifiHidden, { vm.wifiHidden = it })
        }
        QrType.CONTACT -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(vm, "first", R.string.field_first_name, modifier = Modifier.weight(1f))
                Field(vm, "last", R.string.field_last_name, modifier = Modifier.weight(1f))
            }
            Field(vm, "cPhone", R.string.field_phone, KeyboardType.Phone)
            Field(vm, "cEmail", R.string.field_email, KeyboardType.Email)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(vm, "org", R.string.field_company, modifier = Modifier.weight(1f))
                Field(vm, "title", R.string.field_job, modifier = Modifier.weight(1f))
            }
            Field(vm, "web", R.string.field_website, KeyboardType.Uri)
            Field(vm, "street", R.string.field_street)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(vm, "zip", R.string.field_zip, modifier = Modifier.weight(1f))
                Field(vm, "city", R.string.field_city, modifier = Modifier.weight(1.4f))
            }
            Field(vm, "country", R.string.field_country)
            Field(vm, "note", R.string.field_note, lines = 2)
        }
        QrType.PHONE -> Field(vm, "phone", R.string.field_phone, KeyboardType.Phone)
        QrType.SMS -> {
            Field(vm, "smsNumber", R.string.field_phone, KeyboardType.Phone)
            Field(vm, "smsText", R.string.field_message, lines = 3)
        }
        QrType.EMAIL -> {
            Field(vm, "mailTo", R.string.field_email, KeyboardType.Email)
            Field(vm, "mailSubject", R.string.field_subject)
            Field(vm, "mailBody", R.string.field_message, lines = 3)
        }
        QrType.WHATSAPP -> {
            Field(vm, "waNumber", R.string.field_whatsapp_number, KeyboardType.Phone)
            Field(vm, "waText", R.string.field_message, lines = 3)
        }
        QrType.LOCATION -> {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = vm.f("lat"),
                    onValueChange = { if (!vm.pasteCoordinates(it)) vm.set("lat", it) },
                    label = { Text(stringResource(R.string.field_latitude)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f),
                )
                Field(vm, "lng", R.string.field_longitude, KeyboardType.Decimal, modifier = Modifier.weight(1f))
            }
            Text(stringResource(R.string.location_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Field(vm, "place", R.string.field_place_name)
        }
        QrType.EVENT -> {
            Field(vm, "evTitle", R.string.field_event_title)
            SwitchRow(stringResource(R.string.all_day), vm.allDay, { vm.allDay = it })
            DateTimeRow(stringResource(R.string.start), vm.eventStart, vm.allDay) { vm.eventStart = it; if (vm.eventEnd < it) vm.eventEnd = it + 3_600_000 }
            DateTimeRow(stringResource(R.string.end), vm.eventEnd, vm.allDay) { vm.eventEnd = it }
            Field(vm, "evPlace", R.string.field_place_name)
            Field(vm, "evDesc", R.string.field_description, lines = 2)
        }
        QrType.SOCIAL -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SocialNetwork.entries.forEach { n ->
                    FilterChip(selected = vm.social == n, onClick = { vm.social = n }, label = { Text(n.label) }, leadingIcon = { Icon(Icons.Rounded.Language, null, Modifier.size(16.dp)) })
                }
            }
            Field(vm, "user", R.string.field_username)
        }
    }
    if (vm.payload.isNotBlank() && vm.type != QrType.TEXT) {
        Text(vm.payload.take(160), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
    }
}

@Composable
private fun DateTimeRow(label: String, millis: Long, allDay: Boolean, onChange: (Long) -> Unit) {
    val context = LocalContext.current
    val date = DateFormat.getMediumDateFormat(context).format(Date(millis))
    val time = DateFormat.getTimeFormat(context).format(Date(millis))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, modifier = Modifier.weight(0.6f).align(androidx.compose.ui.Alignment.CenterVertically), style = MaterialTheme.typography.bodyLarge)
        OutlinedButton(onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            DatePickerDialog(context, { _, y, m, d ->
                c.set(y, m, d); onChange(c.timeInMillis)
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }) { Text(date) }
        if (!allDay) OutlinedButton(onClick = {
            val c = Calendar.getInstance().apply { timeInMillis = millis }
            TimePickerDialog(context, { _, h, min ->
                c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, min); onChange(c.timeInMillis)
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(context)).show()
        }) { Text(time) }
    }
}

@Composable
private fun QrStyleSection(vm: QrViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.loadLogo(it) } }
    val s = vm.style
    Collapsible(title = stringResource(R.string.customize)) {
        ColorChooser(stringResource(R.string.qr_color), s.foreground, { vm.style = s.copy(foreground = it) }, against = s.background)
        SwitchRow(stringResource(R.string.gradient), s.gradient, { vm.style = s.copy(gradient = it) })
        if (s.gradient) ColorChooser(stringResource(R.string.gradient_color), s.foreground2, { vm.style = s.copy(foreground2 = it) }, against = s.background)
        ColorChooser(stringResource(R.string.background_color), s.background, { vm.style = s.copy(background = it) })
        SwitchRow(stringResource(R.string.custom_eye_color), s.eyeColor != null, { vm.style = s.copy(eyeColor = if (it) 0xFF1E6BFF.toInt() else null) })
        s.eyeColor?.let { ec -> ColorChooser(stringResource(R.string.eye_color), ec, { vm.style = s.copy(eyeColor = it) }, against = s.background) }

        Text(stringResource(R.string.module_shape), style = MaterialTheme.typography.bodyLarge)
        ChoiceChips(
            listOf(stringResource(R.string.shape_square), stringResource(R.string.shape_rounded), stringResource(R.string.shape_dots), stringResource(R.string.shape_diamond)),
            s.moduleShape.ordinal,
        ) { vm.style = s.copy(moduleShape = ModuleShape.entries[it]) }
        Text(stringResource(R.string.eye_shape), style = MaterialTheme.typography.bodyLarge)
        ChoiceChips(
            listOf(stringResource(R.string.shape_square), stringResource(R.string.shape_rounded), stringResource(R.string.shape_circle)),
            s.eyeShape.ordinal,
        ) { vm.style = s.copy(eyeShape = EyeShape.entries[it]) }

        Text(stringResource(R.string.logo), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                Icon(Icons.Rounded.AddPhotoAlternate, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.choose_logo))
            }
            if (s.logo != null) TextButton(onClick = { vm.style = s.copy(logo = null) }) {
                Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.remove))
            }
        }
        if (s.logo != null) {
            LabeledSlider(stringResource(R.string.logo_size), s.logoScale, 0.12f..0.28f, "${(s.logoScale * 100).toInt()}%", { vm.style = s.copy(logoScale = it) })
        }

        Text(stringResource(R.string.error_correction), style = MaterialTheme.typography.bodyLarge)
        if (s.logo != null) Text(stringResource(R.string.ecc_logo_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        else ChoiceChips(listOf("L 7%", "M 15%", "Q 25%", "H 30%"), s.ecc.ordinal) { vm.style = s.copy(ecc = QrEcc.entries[it]) }

        LabeledSlider(stringResource(R.string.margin), s.margin.toFloat(), 0f..8f, "${s.margin}", { vm.style = s.copy(margin = it.toInt()) }, steps = 7)
        Text(stringResource(R.string.export_resolution), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportSizes.forEach { size ->
                FilterChip(selected = vm.exportSize == size, onClick = { vm.exportSize = size }, label = { Text(if (size >= 2048) "$size px HD" else "$size px") })
            }
        }
    }
}
