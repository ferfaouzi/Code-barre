package com.smartscan.pro.ui.generator

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartscan.core.BarcodeEncoder
import com.smartscan.core.CodeFormat
import com.smartscan.core.ContentParser
import com.smartscan.core.ValidationResult
import com.smartscan.core.Validator
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.render.CodeRenderer
import com.smartscan.pro.render.CodeStyle
import com.smartscan.pro.util.ExportItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Barcode generator state: validates, auto-corrects and renders a live preview on every keystroke. */
class BarcodeViewModel(app: Application) : AndroidViewModel(app) {

    private val history = app.container.history

    var format by mutableStateOf(CodeFormat.EAN_13)
        private set
    var input by mutableStateOf(CodeFormat.EAN_13.sample)
    var style by mutableStateOf(CodeStyle())
    var exportWidth by mutableStateOf(1024)

    var validation by mutableStateOf<ValidationResult?>(null)
        private set
    var preview by mutableStateOf<Bitmap?>(null)
        private set
    var encodeError by mutableStateOf(false)
        private set

    var settings by mutableStateOf(AppSettings())
        private set
    private var initialized = false

    init {
        viewModelScope.launch {
            app.container.settings.settings.collect { s ->
                settings = s
                if (!initialized) { exportWidth = s.exportSize; initialized = true }
            }
        }
        viewModelScope.launch {
            snapshotFlow { Triple(format, input, style) }.collectLatest { (f, text, st) ->
                delay(40)
                val v = Validator.validate(f, text)
                val bmp = withContext(Dispatchers.Default) {
                    if (!v.isUsable) null
                    else runCatching { CodeRenderer.render(BarcodeEncoder.encode(f, v.normalized), st, 900) }.getOrNull()
                }
                validation = v
                encodeError = v.isUsable && bmp == null
                preview = bmp
            }
        }
    }

    private var lastSample: String? = null

    fun selectFormat(f: CodeFormat, keepInput: Boolean = false) {
        val previous = format
        format = f
        // Show a working example immediately when the field still holds the previous example.
        if (!keepInput && (input.isBlank() || input == previous.sample || input == lastSample)) input = f.sample
        lastSample = f.sample
        style = if (f.is2D) style.copy(showText = false, quietZone = 4) else style.copy(quietZone = 10, showText = if (previous.is2D) true else style.showText)
    }

    fun applyCorrection() {
        validation?.takeIf { it.isUsable }?.let { input = it.normalized }
    }

    /** HD image for export/share/print. */
    fun renderHd(): List<ExportItem>? {
        val v = validation?.takeIf { it.isUsable } ?: return null
        return runCatching {
            val bmp = CodeRenderer.render(BarcodeEncoder.encode(format, v.normalized), style, exportWidth)
            listOf(ExportItem(bmp, "${format.label}  ·  ${v.normalized}"))
        }.getOrNull()
    }

    fun recordUse() {
        val v = validation?.takeIf { it.isUsable } ?: return
        if (!settings.saveCreated) return
        viewModelScope.launch {
            history.add(v.normalized, format.name, HistoryEntity.KIND_CREATED, ContentParser.parse(v.normalized).typeKey, format.label)
        }
    }
}
