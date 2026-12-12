@file:OptIn(ExperimentalLayoutApi::class)

package com.smartscan.pro.ui.generator

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.core.BarcodeEncoder
import com.smartscan.core.CodeFormat
import com.smartscan.core.ContentParser
import com.smartscan.core.Validator
import com.smartscan.pro.R
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.render.CodeRenderer
import com.smartscan.pro.render.CodeStyle
import com.smartscan.pro.render.QrRenderer
import com.smartscan.pro.render.QrStyle
import com.smartscan.pro.ui.components.AppScaffold
import com.smartscan.pro.ui.components.ChoiceChips
import com.smartscan.pro.ui.components.ExportPanel
import com.smartscan.pro.ui.components.MessageBanner
import com.smartscan.pro.ui.components.ScrollColumn
import com.smartscan.pro.ui.components.SectionCard
import com.smartscan.pro.util.ExportItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BatchItem(val input: String, val value: String?, val thumb: Bitmap?)

/** Creates many codes at once, from a list or a numbered sequence. */
class BatchViewModel(app: Application) : AndroidViewModel(app) {
    private val history = app.container.history

    var format by mutableStateOf(CodeFormat.CODE_128)
    var mode by mutableStateOf(0) // 0 = list, 1 = sequence
    var listText by mutableStateOf("")
    var prefix by mutableStateOf("SSP-")
    var start by mutableStateOf("1")
    var count by mutableStateOf("20")
    var step by mutableStateOf("1")
    var digits by mutableStateOf("4")
    var suffix by mutableStateOf("")
    var items by mutableStateOf<List<BatchItem>>(emptyList())
        private set
    var busy by mutableStateOf(false)
        private set
    var settings by mutableStateOf(AppSettings())
        private set

    init {
        viewModelScope.launch { app.container.settings.settings.collect { settings = it } }
    }

    private fun inputs(): List<String> = if (mode == 0) {
        listText.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(MAX)
    } else {
        val s = start.toLongOrNull() ?: 1L
        val n = (count.toIntOrNull() ?: 0).coerceIn(0, MAX)
        val st = step.toLongOrNull()?.takeIf { it != 0L } ?: 1L
        val d = (digits.toIntOrNull() ?: 0).coerceIn(0, 18)
        (0 until n).map { i -> prefix + (s + i * st).toString().padStart(d, '0') + suffix }
    }

    private fun renderOne(value: String, width: Int): Bitmap? = runCatching {
        if (format == CodeFormat.QR_CODE) QrRenderer.render(value, QrStyle(), width)
        else CodeRenderer.render(BarcodeEncoder.encode(format, value), CodeStyle(quietZone = if (format.is2D) 4 else 10, showText = true), width)
    }.getOrNull()

    fun generate() {
        viewModelScope.launch {
            busy = true
            items = withContext(Dispatchers.Default) {
                inputs().map { raw ->
                    val v = Validator.validate(format, raw)
                    val value = if (v.isUsable) v.normalized else null
                    BatchItem(raw, value, value?.let { renderOne(it, 360) })
                }
            }
            busy = false
        }
    }

    fun renderAll(): List<ExportItem>? {
        val ok = items.filter { it.value != null }
        if (ok.isEmpty()) return null
        return ok.mapNotNull { item -> renderOne(item.value!!, 800)?.let { ExportItem(it, item.value) } }
    }

    fun recordAll() {
        if (!settings.saveCreated) return
        val values = items.mapNotNull { it.value }
        viewModelScope.launch {
            values.forEach { history.add(it, format.name, HistoryEntity.KIND_CREATED, ContentParser.parse(it).typeKey, format.label) }
        }
    }

    companion object { const val MAX = 500 }
}

@Composable
fun BatchScreen(initialFormat: CodeFormat?, onBack: () -> Unit) {
    val vm: BatchViewModel = viewModel()
    LaunchedEffect(initialFormat) { if (initialFormat != null) vm.format = initialFormat }
    AppScaffold(title = stringResource(R.string.menu_batch), onBack = onBack) { padding ->
        ScrollColumn(padding, maxWidth = 900.dp) {
            SectionCard(title = stringResource(R.string.format)) {
                FormatDropdown(vm.format, CodeFormat.entries.toList()) { vm.format = it }
                ChoiceChips(listOf(stringResource(R.string.batch_list), stringResource(R.string.batch_sequence)), vm.mode) { vm.mode = it }
                if (vm.mode == 0) {
                    OutlinedTextField(
                        value = vm.listText, onValueChange = { vm.listText = it },
                        label = { Text(stringResource(R.string.batch_list_hint)) },
                        minLines = 5, modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(vm.prefix, { vm.prefix = it }, label = { Text(stringResource(R.string.prefix)) }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(vm.suffix, { vm.suffix = it }, label = { Text(stringResource(R.string.suffix)) }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(stringResource(R.string.start_number), vm.start, Modifier.weight(1f)) { vm.start = it }
                        NumberField(stringResource(R.string.count), vm.count, Modifier.weight(1f)) { vm.count = it }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumberField(stringResource(R.string.step), vm.step, Modifier.weight(1f)) { vm.step = it }
                        NumberField(stringResource(R.string.digits), vm.digits, Modifier.weight(1f)) { vm.digits = it }
                    }
                }
                Button(onClick = { vm.generate() }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
                    if (vm.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Icon(Icons.Rounded.PlayArrow, null)
                    Text("  " + stringResource(R.string.generate))
                }
            }
            if (vm.items.isNotEmpty()) {
                val invalid = vm.items.count { it.value == null }
                MessageBanner(stringResource(R.string.batch_result, vm.items.size - invalid, invalid), warning = invalid > 0)
                ExportPanel(
                    enabled = vm.items.any { it.value != null },
                    namePrefix = "Series_" + vm.format.label,
                    shareFormat = vm.settings.exportFormat,
                    shareText = null,
                    render = { vm.renderAll() },
                    onUsed = { vm.recordAll() },
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.items.take(120).forEach { BatchThumb(it) }
                }
                if (vm.items.size > 120) Text(stringResource(R.string.batch_more, vm.items.size - 120), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { t -> onChange(t.filter { it.isDigit() || it == '-' }) },
        label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun BatchThumb(item: BatchItem) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.size(width = 150.dp, height = 130.dp),
    ) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(8.dp)).background(Color.White), contentAlignment = Alignment.Center) {
                if (item.thumb != null) Image(item.thumb.asImageBitmap(), null, contentScale = ContentScale.Fit)
                else Text("⚠", color = Color(0xFFE5484D))
            }
            Text(item.value ?: item.input, color = Color.DarkGray, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
