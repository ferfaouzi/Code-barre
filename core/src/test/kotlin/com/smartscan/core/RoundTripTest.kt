package com.smartscan.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.common.HybridBinarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Generates every ZXing-readable format and decodes it back with an independent reader. */
class RoundTripTest {

    private class BoolSource(w: Int, h: Int, private val px: ByteArray) : LuminanceSource(w, h) {
        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val r = if (row == null || row.size < width) ByteArray(width) else row
            System.arraycopy(px, y * width, r, 0, width); return r
        }
        override fun getMatrix(): ByteArray = px
    }

    private fun render(code: EncodedCode): BinaryBitmap {
        val scale = 4
        val quiet = 12
        return when (code) {
            is LinearCode -> {
                val w = (code.modules.size + quiet * 2) * scale
                val h = 80
                val px = ByteArray(w * h) { -1 }
                for (y in 0 until h) for (x in 0 until w) {
                    val m = x / scale - quiet
                    if (m in code.modules.indices && code.modules[m]) px[y * w + x] = 0
                }
                BinaryBitmap(HybridBinarizer(BoolSource(w, h, px)))
            }
            is MatrixCode -> {
                val q = 4
                val w = (code.width + q * 2) * scale
                val h = (code.height + q * 2) * scale
                val px = ByteArray(w * h) { -1 }
                for (y in 0 until h) for (x in 0 until w) {
                    val mx = x / scale - q; val my = y / scale - q
                    if (mx in 0 until code.width && my in 0 until code.height && code[mx, my]) px[y * w + x] = 0
                }
                BinaryBitmap(HybridBinarizer(BoolSource(w, h, px)))
            }
        }
    }

    private fun decode(format: CodeFormat, input: String): Pair<String, BarcodeFormat> {
        val v = Validator.validate(format, input)
        assertTrue("$format '$input' -> $v", v.isUsable)
        val code = BarcodeEncoder.encode(format, v.normalized)
        val r = MultiFormatReader().decode(render(code), mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.CHARACTER_SET to "UTF-8"))
        return r.text to r.barcodeFormat
    }

    @Test fun ean13() = assertEquals("5901234123457", decode(CodeFormat.EAN_13, "590123412345").first)
    @Test fun ean13Fix() = assertEquals("5901234123457", decode(CodeFormat.EAN_13, "5901234123450").first)
    @Test fun ean8() = assertEquals("96385074", decode(CodeFormat.EAN_8, "9638507").first)
    @Test fun upcA() = assertEquals("036000291452", decode(CodeFormat.UPC_A, "03600029145").first.takeLast(12))
    @Test fun upcE() {
        val (t, f) = decode(CodeFormat.UPC_E, "0123456")
        assertEquals(BarcodeFormat.UPC_E, f)
        assertEquals(Validator.validate(CodeFormat.UPC_E, "0123456").normalized, t)
    }
    @Test fun code128() = assertEquals("Smart Scan 128!", decode(CodeFormat.CODE_128, "Smart Scan 128!").first)
    @Test fun code128Accents() = assertEquals("Cafe creme", decode(CodeFormat.CODE_128, "Café crème").first)
    @Test fun code39() = assertEquals("SCAN-39", decode(CodeFormat.CODE_39, "scan-39").first)
    @Test fun code93() = assertEquals("Code-93 ok", decode(CodeFormat.CODE_93, "Code-93 ok").first)
    @Test fun codabar() = assertTrue(decode(CodeFormat.CODABAR, "40156").first.contains("40156"))
    @Test fun itf() = assertEquals("012345", decode(CodeFormat.ITF, "12345").first)
    @Test fun itf14() = assertEquals("15400141288763", decode(CodeFormat.ITF_14, "1540014128876").first)
    @Test fun gs1() {
        val (t, f) = decode(CodeFormat.GS1_128, "(01)09501101530003(17)271231(10)ABC123")
        assertEquals(BarcodeFormat.CODE_128, f)
        assertTrue(t, t.contains("0109501101530003172712311" + "0ABC123"))
    }
    @Test fun qrUnicode() {
        val text = "مرحبا 你好 こんにちは Привет 😀"
        assertEquals(text, decode(CodeFormat.QR_CODE, text).first)
    }
    @Test fun dataMatrix() = assertEquals("SMART SCAN PRO", decode(CodeFormat.DATA_MATRIX, "SMART SCAN PRO").first)
    @Test fun dataMatrixUnicode() = assertEquals("Café ünïcode", decode(CodeFormat.DATA_MATRIX, "Café ünïcode").first)
    @Test fun aztec() {
        val code = BarcodeEncoder.encode(CodeFormat.AZTEC, "SMART SCAN PRO") as MatrixCode
        assertTrue(code.width > 10)
        val r = com.google.zxing.aztec.AztecReader().decode(render(code))
        assertEquals("SMART SCAN PRO", r.text)
    }
    @Test fun pdf417() = assertEquals("SMART SCAN PRO WORLDWIDE", decode(CodeFormat.PDF_417, "SMART SCAN PRO WORLDWIDE").first)
}
