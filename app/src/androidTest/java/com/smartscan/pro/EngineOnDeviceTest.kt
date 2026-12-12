package com.smartscan.pro

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import com.smartscan.core.BarcodeEncoder
import com.smartscan.core.CodeFormat
import com.smartscan.core.Validator
import com.smartscan.pro.data.AppDatabase
import com.smartscan.pro.data.ExportFormat
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.data.HistoryFilter
import com.smartscan.pro.data.HistoryRepository
import com.smartscan.pro.data.ScanFilter
import com.smartscan.pro.render.CodeRenderer
import com.smartscan.pro.render.CodeStyle
import com.smartscan.pro.render.EyeShape
import com.smartscan.pro.render.ModuleShape
import com.smartscan.pro.render.QrRenderer
import com.smartscan.pro.render.QrStyle
import com.smartscan.pro.util.ExportItem
import com.smartscan.pro.util.Exporter
import com.smartscan.pro.util.ScanFormats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/**
 * Runs on a real Android device/emulator: every generated code is read back by the on-device
 * ML Kit model used by the camera scanner (offline).
 */
@RunWith(AndroidJUnit4::class)
class EngineOnDeviceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun decode(bitmap: Bitmap): List<Pair<String, String>> {
        val scanner = BarcodeScanning.getClient(ScanFormats.mlKitOptions(ScanFilter.ALL))
        val result = Tasks.await(scanner.process(InputImage.fromBitmap(bitmap, 0)))
        scanner.close()
        return result.map { (it.rawValue ?: "") to ScanFormats.refine(ScanFormats.fromMlKit(it.format), it) }
    }

    private fun roundTrip(format: CodeFormat, input: String, vararg expectedFormat: String) {
        val v = Validator.validate(format, input)
        assertTrue("$format invalid: $v", v.isUsable)
        val bmp = CodeRenderer.render(BarcodeEncoder.encode(format, v.normalized), CodeStyle(quietZone = if (format.is2D) 4 else 12), 1200)
        val found = decode(bmp)
        assertTrue("$format not decoded", found.isNotEmpty())
        val (text, fmt) = found.first()
        assertTrue("$format format $fmt", fmt in expectedFormat)
        // Compare letters and digits only: scanners may add/remove start-stop or GS1 markers.
        val clean = { s: String -> s.replace(Regex("\\(\\d{2,4}\\)"), { it.value.filter(Char::isDigit) }).filter { it.isLetterOrDigit() } }
        val expected = clean(v.normalized).trim('A', 'B', 'C', 'D').takeLast(8)
        assertTrue("$format text '$text' vs '${v.normalized}'", clean(text).contains(expected))
    }

    @Test fun ean13() = roundTrip(CodeFormat.EAN_13, "590123412345", "EAN_13")
    @Test fun ean8() = roundTrip(CodeFormat.EAN_8, "9638507", "EAN_8")
    @Test fun upcA() = roundTrip(CodeFormat.UPC_A, "03600029145", "UPC_A")
    @Test fun upcE() = roundTrip(CodeFormat.UPC_E, "0123456", "UPC_E")
    @Test fun code128() = roundTrip(CodeFormat.CODE_128, "SMART-SCAN-128", "CODE_128")
    @Test fun code39() = roundTrip(CodeFormat.CODE_39, "SCAN39", "CODE_39")
    @Test fun code93() = roundTrip(CodeFormat.CODE_93, "CODE-93", "CODE_93")
    @Test fun codabar() = roundTrip(CodeFormat.CODABAR, "A12345678B", "CODABAR")
    @Test fun itf() = roundTrip(CodeFormat.ITF, "12345678", "ITF")
    @Test fun itf14() = roundTrip(CodeFormat.ITF_14, "1540014128876", "ITF_14")
    @Test fun gs1() = roundTrip(CodeFormat.GS1_128, "(01)09501101530003(17)271231(10)ABC123", "GS1_128", "CODE_128")
    @Test fun dataMatrix() = roundTrip(CodeFormat.DATA_MATRIX, "SMART SCAN PRO", "DATA_MATRIX")
    @Test fun aztec() = roundTrip(CodeFormat.AZTEC, "SMART SCAN PRO", "AZTEC")
    @Test fun pdf417() = roundTrip(CodeFormat.PDF_417, "SMART SCAN PRO WORLDWIDE", "PDF_417")

    @Test fun styledQrWithLogoAndUnicode() {
        val logo = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val text = "https://example.com/مرحبا/你好"
        val style = QrStyle(
            foreground = 0xFF0B4FD6.toInt(), gradient = true, foreground2 = 0xFF7C4DFF.toInt(),
            moduleShape = ModuleShape.ROUNDED, eyeShape = EyeShape.CIRCLE, logo = logo,
        )
        val bmp = QrRenderer.render(text, style, 1024)
        assertTrue(QrRenderer.isReadable(bmp))
        assertEquals(text, decode(bmp).first().first)
    }

    @Test fun exportsProduceValidFiles() {
        val bmp = QrRenderer.render("Smart Scan Pro", QrStyle(), 512)
        val png = Exporter.encode(listOf(ExportItem(bmp, "PNG")), ExportFormat.PNG)
        val jpg = Exporter.encode(listOf(ExportItem(bmp, "JPG")), ExportFormat.JPG)
        val pdf = Exporter.encode(List(30) { ExportItem(bmp, "Item $it") }, ExportFormat.PDF)
        assertEquals(0x89.toByte(), png[0])
        assertEquals(0xFF.toByte(), jpg[0])
        assertEquals("%PDF", String(pdf.copyOfRange(0, 4)))
        val table = Exporter.textTablePdf("History", listOf("a", "b"), List(200) { listOf("مرحبا $it", "日本語") }, listOf(1f, 1f))
        assertEquals("%PDF", String(table.copyOfRange(0, 4)))
    }

    @Test fun historyDatabase() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val repo = HistoryRepository(db.history())
        repo.add("https://example.com", "QR_CODE", HistoryEntity.KIND_SCAN, "URL")
        val id = repo.add("5901234123457", "EAN_13", HistoryEntity.KIND_CREATED, "PRODUCT")
        repo.add("5901234123457", "EAN_13", HistoryEntity.KIND_CREATED, "PRODUCT") // duplicate creation: refreshed, not added
        assertEquals(2, repo.all().size)
        assertEquals(1, repo.observe("example", HistoryFilter.ALL).first().size)
        assertEquals(1, repo.observe("", HistoryFilter.CREATED).first().size)
        repo.setFavorite(id, true)
        assertEquals(1, repo.observe("", HistoryFilter.FAVORITES).first().size)
        repo.delete(listOf(id))
        assertEquals(1, repo.all().size)
        repo.deleteAll()
        assertEquals(0, repo.all().size)
        db.close()
    }

    @Test fun allTenLanguagesAreTranslated() {
        val expected = mapOf(
            "en" to "Scan Barcode", "fr" to "Scanner un code", "ar" to "مسح الباركود", "es" to "Escanear código",
            "de" to "Code scannen", "it" to "Scansiona codice", "pt" to "Escanear código", "tr" to "Barkod tara",
            "zh" to "扫描条码", "ja" to "バーコードをスキャン",
        )
        expected.forEach { (lang, text) ->
            val conf = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(lang)) }
            val localized = context.createConfigurationContext(conf)
            assertEquals(lang, text, localized.getString(R.string.menu_scan))
            // Format arguments must work in every language.
            localized.getString(R.string.about_text, "1.0")
            localized.getString(R.string.batch_result, 3, 1)
        }
    }
}
