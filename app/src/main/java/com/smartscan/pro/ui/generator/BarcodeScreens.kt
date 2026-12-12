@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.smartscan.pro.ui.generator

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.core.CodeFormat
import com.smartscan.core.Status
import com.smartscan.pro.R
import com.smartscan.pro.ui.Texts
import com.smartscan.pro.ui.components.AdaptivePanes
import com.smartscan.pro.ui.components.AppScaffold
import com.smartscan.pro.ui.components.CodePreview
import com.smartscan.pro.ui.components.Collapsible
import com.smartscan.pro.ui.components.ColorChooser
import com.smartscan.pro.ui.components.ExportPanel
import com.smartscan.pro.ui.components.IconBadge
import com.smartscan.pro.ui.components.LabeledSlider
import com.smartscan.pro.ui.components.MessageBanner
import com.smartscan.pro.ui.components.ScrollColumn
import com.smartscan.pro.ui.components.SectionCard
import com.smartscan.pro.ui.components.SwitchRow

/** Full barcode generator: every format, validation, colors, size, text, export. */
@Composable
fun BarcodeGeneratorScreen(initialFormat: CodeFormat?, onBack: () -> Unit, onBatch: (CodeFormat) -> Unit) {
    val vm: BarcodeViewModel = viewModel()
    LaunchedEffect(initialFormat) { if (initialFormat != null && vm.format != initialFormat) vm.selectFormat(initialFormat) }
    AppScaffold(title = stringResource(R.string.menu_create_barcode), onBack = onBack) { padding ->
        AdaptivePanes(
            padding = padding,
            preview = {
                CodePreview(
                    bitmap = vm.preview,
                    error = if (vm.preview == null) stringResource(if (vm.encodeError) R.string.error_encode else R.string.preview_placeholder) else null,
                    square = vm.format.is2D,
                )
                ValidationInfo(vm)
            },
            form = {
                SectionCard(title = stringResource(R.string.format)) {
                    FormatDropdown(vm.format, CodeFormat.entries.filter { it != CodeFormat.QR_CODE }) { vm.selectFormat(it) }
                    ContentField(vm)
                }
                StyleSection(vm)
                ExportPanel(
                    enabled = vm.validation?.isUsable == true,
                    namePrefix = vm.format.label,
                    shareFormat = vm.settings.exportFormat,
                    shareText = null,
                    render = { vm.renderHd() },
                    onUsed = { vm.recordUse() },
                )
                OutlinedButton(onClick = { onBatch(vm.format) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DynamicFeed, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.create_series))
                }
            },
        )
    }
}

@Composable
private fun ValidationInfo(vm: BarcodeViewModel) {
    val v = vm.validation ?: return
    when (v.status) {
        Status.CORRECTED -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MessageBanner(stringResource(R.string.auto_corrected) + "\n" + Texts.validationMessage(v), warning = false)
            if (v.normalized != vm.input) TextButton(onClick = { vm.applyCorrection() }) {
                Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.apply_correction, v.normalized))
            }
        }
        Status.INVALID -> MessageBanner(Texts.validationMessage(v), warning = true)
        Status.VALID -> Unit
    }
}

@Composable
fun FormatDropdown(selected: CodeFormat, options: List<CodeFormat>, onSelect: (CodeFormat) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.format)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { f ->
                DropdownMenuItem(
                    text = { Text(f.label) },
                    leadingIcon = { Icon(if (f.is2D) Icons.Rounded.QrCode2 else Icons.Rounded.ViewWeek, null) },
                    onClick = { onSelect(f); expanded = false },
                )
            }
        }
    }
}

@Composable
private fun ContentField(vm: BarcodeViewModel) {
    OutlinedTextField(
        value = vm.input,
        onValueChange = { vm.input = it },
        label = { Text(stringResource(R.string.content)) },
        supportingText = { Text(stringResource(Texts.hint(vm.format))) },
        isError = vm.validation?.status == Status.INVALID && vm.input.isNotEmpty(),
        singleLine = !vm.format.is2D,
        minLines = if (vm.format.is2D) 3 else 1,
        trailingIcon = {
            if (vm.input.isNotEmpty()) IconButton(onClick = { vm.input = "" }) { Icon(Icons.Rounded.Close, stringResource(R.string.clear)) }
        },
        keyboardOptions = KeyboardOptions(keyboardType = if (vm.format.numeric) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth(),
    )
}

val ExportSizes = listOf(512, 1024, 2048, 4096)

@Composable
private fun StyleSection(vm: BarcodeViewModel) {
    Collapsible(title = stringResource(R.string.customize)) {
        ColorChooser(stringResource(R.string.bar_color), vm.style.foreground, { vm.style = vm.style.copy(foreground = it) }, against = vm.style.background)
        ColorChooser(stringResource(R.string.background_color), vm.style.background, { vm.style = vm.style.copy(background = it) })
        SwitchRow(stringResource(R.string.show_text), vm.style.showText, { vm.style = vm.style.copy(showText = it) })
        if (!vm.format.is2D) {
            LabeledSlider(stringResource(R.string.bar_height), vm.style.heightRatio, 0.15f..0.8f, "${(vm.style.heightRatio * 100).toInt()}%", { vm.style = vm.style.copy(heightRatio = it) })
            LabeledSlider(stringResource(R.string.margin), vm.style.quietZone.toFloat(), 0f..20f, "${vm.style.quietZone}", { vm.style = vm.style.copy(quietZone = it.toInt()) }, steps = 19)
        }
        if (vm.style.showText) {
            LabeledSlider(stringResource(R.string.text_size), vm.style.textScale, 0.6f..1.6f, "${(vm.style.textScale * 100).toInt()}%", { vm.style = vm.style.copy(textScale = it) })
        }
        Text(stringResource(R.string.export_resolution), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportSizes.forEach { s ->
                FilterChip(selected = vm.exportWidth == s, onClick = { vm.exportWidth = s }, label = { Text(if (s >= 2048) "$s px HD" else "$s px") })
            }
        }
    }
}

/** Quick Generator: pick one of 8 common formats, type, done. */
@Composable
fun QuickGeneratorScreen(onBack: () -> Unit) {
    val vm: BarcodeViewModel = viewModel(key = "quick")
    AppScaffold(title = stringResource(R.string.menu_quick), onBack = onBack) { padding ->
        ScrollColumn(padding) {
            Text(stringResource(R.string.quick_subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CodeFormat.quick.forEach { f ->
                    FilterChip(selected = vm.format == f, onClick = { vm.selectFormat(f, keepInput = false) }, label = { Text(f.label) })
                }
            }
            ContentField(vm)
            CodePreview(
                bitmap = vm.preview,
                error = if (vm.preview == null) stringResource(if (vm.encodeError) R.string.error_encode else R.string.preview_placeholder) else null,
                square = false,
            )
            ValidationInfo(vm)
            ExportPanel(
                enabled = vm.validation?.isUsable == true,
                namePrefix = vm.format.label,
                shareFormat = vm.settings.exportFormat,
                shareText = null,
                render = { vm.renderHd() },
                onUsed = { vm.recordUse() },
            )
        }
    }
}

/** Extra formats: GS1, ITF-14, MSI, Code 11, 2D codes and batch creation. */
@Composable
fun MoreFormatsScreen(onBack: () -> Unit, onFormat: (CodeFormat) -> Unit, onBatch: () -> Unit) {
    AppScaffold(title = stringResource(R.string.menu_more_formats), onBack = onBack) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 300.dp),
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(CodeFormat.more) { f ->
                FormatRow(
                    icon = if (f.is2D) Icons.Rounded.GridOn else Icons.Rounded.ViewWeek,
                    title = f.label,
                    subtitle = stringResource(Texts.hint(f)),
                    onClick = { onFormat(f) },
                )
            }
            item {
                FormatRow(Icons.Rounded.DynamicFeed, stringResource(R.string.menu_batch), stringResource(R.string.batch_subtitle), onBatch)
            }
            item { Spacer(Modifier.size(16.dp)) }
        }
    }
}

@Composable
private fun FormatRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
