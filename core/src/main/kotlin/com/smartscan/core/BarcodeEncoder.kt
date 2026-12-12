package com.smartscan.core

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.aztec.AztecWriter
import com.google.zxing.datamatrix.DataMatrixWriter
import com.google.zxing.oned.CodaBarWriter
import com.google.zxing.oned.Code128Writer
import com.google.zxing.oned.Code39Writer
import com.google.zxing.oned.Code93Writer
import com.google.zxing.oned.EAN13Writer
import com.google.zxing.oned.EAN8Writer
import com.google.zxing.oned.ITFWriter
import com.google.zxing.oned.UPCEWriter
import com.google.zxing.pdf417.PDF417Writer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder

sealed interface EncodedCode

/** A linear code: one boolean per module, true = bar. Quiet zones are NOT included. */
class LinearCode(val modules: BooleanArray, val text: String) : EncodedCode

/** A 2D code without quiet zone. */
class MatrixCode(val width: Int, val height: Int, private val bits: BooleanArray) : EncodedCode {
    operator fun get(x: Int, y: Int): Boolean = bits[y * width + x]
}

class EncodeException(message: String, cause: Throwable? = null) : Exception(message, cause)

enum class QrEcc { L, M, Q, H }

object BarcodeEncoder {

    fun encode(format: CodeFormat, normalized: String): EncodedCode = try {
        when (format) {
            CodeFormat.EAN_13 -> LinearCode(EAN13Writer().encode(normalized), normalized)
            CodeFormat.EAN_8 -> LinearCode(EAN8Writer().encode(normalized), normalized)
            CodeFormat.UPC_A -> LinearCode(EAN13Writer().encode("0$normalized"), normalized)
            CodeFormat.UPC_E -> LinearCode(UPCEWriter().encode(normalized), normalized)
            CodeFormat.CODE_128 -> LinearCode(Code128Writer().encode(normalized), normalized)
            CodeFormat.CODE_39 -> LinearCode(Code39Writer().encode(normalized), normalized)
            CodeFormat.CODE_93 -> LinearCode(Code93Writer().encode(normalized), normalized)
            CodeFormat.CODABAR -> LinearCode(CodaBarWriter().encode(normalized), normalized)
            CodeFormat.ITF, CodeFormat.ITF_14 -> LinearCode(ITFWriter().encode(normalized), normalized)
            CodeFormat.CODE_11 -> Code11Encoder.encode(normalized)
            CodeFormat.MSI -> MsiEncoder.encode(normalized)
            CodeFormat.GS1_128 -> {
                val parts = Gs1.parse(normalized) ?: throw EncodeException("Invalid GS1 data")
                LinearCode(Code128Writer().encode(Gs1.toBarcodeData(parts)), normalized)
            }
            CodeFormat.QR_CODE -> encodeQr(normalized, QrEcc.M)
            CodeFormat.DATA_MATRIX -> matrix(DataMatrixWriter().encode(normalized, BarcodeFormat.DATA_MATRIX, 0, 0, hints2D(normalized, dataMatrix = true)))
            CodeFormat.AZTEC -> matrix(AztecWriter().encode(normalized, BarcodeFormat.AZTEC, 0, 0, hints2D(normalized)))
            CodeFormat.PDF_417 -> matrix(PDF417Writer().encode(normalized, BarcodeFormat.PDF_417, 0, 0, hints2D(normalized)))
        }
    } catch (e: EncodeException) {
        throw e
    } catch (e: Exception) {
        throw EncodeException(e.message ?: "Encoding failed", e)
    }

    /** QR matrix (no quiet zone) used by the styled QR renderer. Unicode is encoded as UTF-8. */
    fun encodeQr(content: String, ecc: QrEcc): MatrixCode {
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val level = when (ecc) {
            QrEcc.L -> ErrorCorrectionLevel.L
            QrEcc.M -> ErrorCorrectionLevel.M
            QrEcc.Q -> ErrorCorrectionLevel.Q
            QrEcc.H -> ErrorCorrectionLevel.H
        }
        val qr = try {
            Encoder.encode(content, level, hints)
        } catch (e: Exception) {
            throw EncodeException(e.message ?: "QR encoding failed", e)
        }
        val m = qr.matrix
        val bits = BooleanArray(m.width * m.height) { m.get(it % m.width, it / m.width).toInt() == 1 }
        return MatrixCode(m.width, m.height, bits)
    }

    private fun hints2D(content: String, dataMatrix: Boolean = false): Map<EncodeHintType, Any> {
        val h = mutableMapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to 0)
        if (content.any { it.code > 127 }) {
            h[EncodeHintType.CHARACTER_SET] = "UTF-8"
            if (dataMatrix) h[EncodeHintType.DATA_MATRIX_COMPACT] = true
        }
        return h
    }

    private fun matrix(bm: com.google.zxing.common.BitMatrix): MatrixCode {
        // Trim any white border so the renderer controls the quiet zone.
        val rect = bm.enclosingRectangle ?: throw EncodeException("Empty symbol")
        val (left, top, w, h) = rect.toList()
        val bits = BooleanArray(w * h) { bm.get(left + it % w, top + it / w) }
        return MatrixCode(w, h, bits)
    }
}

/** Code 11 (USD-8). Narrow = 2 modules, wide = 5 modules (ratio 2.5:1). Adds C, and K when length >= 10. */
object Code11Encoder {
    private val PATTERNS = mapOf(
        '0' to "00001", '1' to "10001", '2' to "01001", '3' to "11000", '4' to "00101",
        '5' to "10100", '6' to "01100", '7' to "00011", '8' to "10010", '9' to "10000",
        '-' to "00100", '*' to "00110",
    )
    private const val NARROW = 2
    private const val WIDE = 5

    fun withChecks(data: String): String {
        val c = Checksums.code11Check(data, 10)
        var full = data + c
        if (data.length >= 10) full += Checksums.code11Check(full, 9)
        return full
    }

    fun encode(data: String): LinearCode {
        if (data.isEmpty() || data.any { it !in "0123456789-" }) throw EncodeException("Code 11 accepts digits and '-'")
        val full = withChecks(data)
        val out = ArrayList<Boolean>()
        val sequence = "*$full*"
        sequence.forEachIndexed { index, ch ->
            val p = PATTERNS.getValue(ch)
            p.forEachIndexed { i, w ->
                val bar = i % 2 == 0
                repeat(if (w == '1') WIDE else NARROW) { out += bar }
            }
            if (index != sequence.lastIndex) repeat(NARROW) { out += false }
        }
        return LinearCode(out.toBooleanArray(), full)
    }
}

/** MSI / Modified Plessey with a Luhn mod-10 check digit. */
object MsiEncoder {
    fun encode(data: String): LinearCode {
        if (data.isEmpty() || !data.all(Char::isDigit)) throw EncodeException("MSI accepts digits only")
        val full = data + Checksums.luhnCheckDigit(data)
        val sb = StringBuilder("110")
        full.forEach { c ->
            val v = c.digitToInt()
            for (bit in 3 downTo 0) sb.append(if ((v shr bit) and 1 == 1) "110" else "100")
        }
        sb.append("1001")
        // Each pattern char is one unit; use 2 modules per unit for better print quality.
        val modules = BooleanArray(sb.length * 2) { sb[it / 2] == '1' }
        return LinearCode(modules, full)
    }
}
