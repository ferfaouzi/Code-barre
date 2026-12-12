package com.smartscan.pro.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.google.zxing.MultiFormatReader
import com.smartscan.pro.data.ScanFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One decoded code, independent of the engine that found it. */
data class ScanResult(val text: String, val format: String)

object ScanFormats {
    /** Human label for a format key stored in the history. */
    fun label(format: String): String = when (format) {
        "QR_CODE" -> "QR Code"; "EAN_13" -> "EAN-13"; "EAN_8" -> "EAN-8"; "UPC_A" -> "UPC-A"; "UPC_E" -> "UPC-E"
        "CODE_128" -> "Code 128"; "CODE_39" -> "Code 39"; "CODE_93" -> "Code 93"; "CODABAR" -> "Codabar"
        "ITF" -> "ITF"; "ITF_14" -> "ITF-14"; "DATA_MATRIX" -> "Data Matrix"; "PDF_417" -> "PDF417"; "AZTEC" -> "Aztec"
        "CODE_11" -> "Code 11"; "MSI" -> "MSI"; "GS1_128" -> "GS1-128"; "MAXICODE" -> "MaxiCode"
        else -> format.replace('_', ' ')
    }

    fun fromMlKit(f: Int): String = when (f) {
        Barcode.FORMAT_QR_CODE -> "QR_CODE"; Barcode.FORMAT_EAN_13 -> "EAN_13"; Barcode.FORMAT_EAN_8 -> "EAN_8"
        Barcode.FORMAT_UPC_A -> "UPC_A"; Barcode.FORMAT_UPC_E -> "UPC_E"; Barcode.FORMAT_CODE_128 -> "CODE_128"
        Barcode.FORMAT_CODE_39 -> "CODE_39"; Barcode.FORMAT_CODE_93 -> "CODE_93"; Barcode.FORMAT_CODABAR -> "CODABAR"
        Barcode.FORMAT_ITF -> "ITF"; Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"; Barcode.FORMAT_PDF417 -> "PDF_417"
        Barcode.FORMAT_AZTEC -> "AZTEC"; else -> "UNKNOWN"
    }

    fun mlKitOptions(filter: ScanFilter): BarcodeScannerOptions {
        val b = BarcodeScannerOptions.Builder()
        when (filter) {
            ScanFilter.ALL -> b.setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            ScanFilter.QR_ONLY -> b.setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            ScanFilter.CODES_2D -> b.setBarcodeFormats(Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX, Barcode.FORMAT_AZTEC, Barcode.FORMAT_PDF417)
            ScanFilter.BARCODES_ONLY -> b.setBarcodeFormats(
                Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E, Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39, Barcode.FORMAT_CODE_93, Barcode.FORMAT_CODABAR, Barcode.FORMAT_ITF,
            )
        }
        return b.build()
    }

    /** GS1-128 is reported as Code 128; ITF with 14 digits is ITF-14. */
    fun refine(format: String, raw: Barcode?): String = when {
        format == "ITF" && raw?.rawValue?.length == 14 -> "ITF_14"
        format == "CODE_128" && raw?.rawValue?.let { it.startsWith("]C1") || it.startsWith("\u001d") } == true -> "GS1_128"
        else -> format
    }
}

/** Decodes every code found in a picture from the gallery. ML Kit first, ZXing as a fallback. Fully offline. */
object ImageScanner {

    private fun loadBitmap(context: Context, uri: Uri): Bitmap? = runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val max = 2400
                val w = info.size.width; val h = info.size.height
                if (w > max || h > max) {
                    val s = max.toFloat() / maxOf(w, h)
                    d.setTargetSize((w * s).toInt(), (h * s).toInt())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
        }
    }.getOrNull()

    suspend fun scan(context: Context, uri: Uri): List<ScanResult> = withContext(Dispatchers.Default) {
        val bitmap = loadBitmap(context, uri) ?: return@withContext emptyList()
        val scanner: BarcodeScanner = BarcodeScanning.getClient(ScanFormats.mlKitOptions(ScanFilter.ALL))
        val found = runCatching {
            Tasks.await(scanner.process(InputImage.fromBitmap(bitmap, 0)))
                .mapNotNull { b ->
                    val text = b.rawValue ?: return@mapNotNull null
                    ScanResult(text, ScanFormats.refine(ScanFormats.fromMlKit(b.format), b))
                }
        }.getOrDefault(emptyList())
        scanner.close()
        if (found.isNotEmpty()) return@withContext found.distinctBy { it.text }
        zxing(bitmap)
    }

    private fun zxing(bitmap: Bitmap): List<ScanResult> {
        val px = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(px, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val source = RGBLuminanceSource(bitmap.width, bitmap.height, px)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to "UTF-8")
        for (s in listOf(source, source.invert())) {
            val results = runCatching {
                GenericMultipleBarcodeReader(MultiFormatReader()).decodeMultiple(BinaryBitmap(HybridBinarizer(s)), hints)
            }.getOrNull()
            if (!results.isNullOrEmpty()) return results.map { ScanResult(it.text, it.barcodeFormat.name) }.distinctBy { it.text }
        }
        return emptyList()
    }
}
