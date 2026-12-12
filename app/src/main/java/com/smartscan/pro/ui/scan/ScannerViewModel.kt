package com.smartscan.pro.ui.scan

import androidx.annotation.OptIn
import android.app.Application
import android.net.Uri
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.smartscan.core.ContentParser
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.data.ScanFilter
import com.smartscan.pro.util.ImageScanner
import com.smartscan.pro.util.ScanFormats
import com.smartscan.pro.util.ScanResult
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** Camera frame analyzer using the bundled (offline) ML Kit barcode model. */
class BarcodeAnalyzer(filter: ScanFilter, private val onCodes: (List<ScanResult>) -> Unit) : ImageAnalysis.Analyzer {
    private val scanner = BarcodeScanning.getClient(ScanFormats.mlKitOptions(filter))
    private val busy = AtomicBoolean(false)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        val media = image.image
        if (media == null || !busy.compareAndSet(false, true)) {
            image.close(); return
        }
        val input = InputImage.fromMediaImage(media, image.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { codes ->
                val results = codes.mapNotNull { b ->
                    val text = b.rawValue ?: return@mapNotNull null
                    ScanResult(text, ScanFormats.refine(ScanFormats.fromMlKit(b.format), b))
                }
                if (results.isNotEmpty()) onCodes(results)
            }
            .addOnCompleteListener {
                image.close()
                busy.set(false)
            }
    }

    fun close() = scanner.close()
}

class ScannerViewModel(app: Application) : AndroidViewModel(app) {
    private val history = app.container.history

    var settings by mutableStateOf(AppSettings())
        private set
    var batchMode by mutableStateOf(false)
    val batch = mutableStateListOf<ScanResult>()
    var current by mutableStateOf<ScanResult?>(null)
    var galleryResults by mutableStateOf<List<ScanResult>?>(null)
    var galleryBusy by mutableStateOf(false)
        private set

    private val _events = MutableSharedFlow<ScanEvent>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private var lastText: String? = null
    private var lastTime = 0L
    private var settingsLoaded = false

    init {
        viewModelScope.launch {
            app.container.settings.settings.collect { s ->
                settings = s
                if (!settingsLoaded) { batchMode = s.batchByDefault; settingsLoaded = true }
            }
        }
    }

    /** Called on the main thread for every frame that contains codes. */
    fun onCodes(codes: List<ScanResult>) {
        val now = System.currentTimeMillis()
        if (!batchMode) {
            if (current != null || galleryResults != null) return
            val r = codes.first()
            current = r
            record(r)
            _events.tryEmit(ScanEvent.Detected(r, single = true))
            return
        }
        for (r in codes) {
            val recent = r.text == lastText && now - lastTime < 2500
            val duplicate = settings.ignoreDuplicates && batch.any { it.text == r.text }
            if (recent || duplicate) continue
            lastText = r.text; lastTime = now
            batch.add(0, r)
            record(r)
            _events.tryEmit(ScanEvent.Detected(r, single = false))
        }
    }

    private fun record(r: ScanResult) {
        if (!settings.saveScans) return
        viewModelScope.launch {
            history.add(r.text, r.format, HistoryEntity.KIND_SCAN, ContentParser.parse(r.text).typeKey)
        }
    }

    fun scanImage(uri: Uri) {
        viewModelScope.launch {
            galleryBusy = true
            val found = ImageScanner.scan(getApplication<Application>(), uri)
            galleryBusy = false
            when (found.size) {
                0 -> _events.tryEmit(ScanEvent.NothingFound)
                1 -> { current = found.first(); record(found.first()); _events.tryEmit(ScanEvent.Detected(found.first(), single = true)) }
                else -> { found.forEach { record(it) }; galleryResults = found; _events.tryEmit(ScanEvent.Detected(found.first(), single = false)) }
            }
        }
    }
}

sealed interface ScanEvent {
    data class Detected(val result: ScanResult, val single: Boolean) : ScanEvent
    data object NothingFound : ScanEvent
}
