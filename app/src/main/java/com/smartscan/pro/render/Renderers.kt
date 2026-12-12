package com.smartscan.pro.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.smartscan.core.BarcodeEncoder
import com.smartscan.core.EncodedCode
import com.smartscan.core.LinearCode
import com.smartscan.core.MatrixCode
import com.smartscan.core.QrEcc
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CodeStyle(
    val foreground: Int = Color.BLACK,
    val background: Int = Color.WHITE,
    val showText: Boolean = true,
    /** Bar height as a fraction of the image width (linear codes only). */
    val heightRatio: Float = 0.35f,
    val textScale: Float = 1f,
    /** Quiet zone in modules. */
    val quietZone: Int = 10,
)

/** Renders any encoded barcode to a crisp bitmap (integer module sizes = sharp edges, scanner friendly). */
object CodeRenderer {

    fun render(code: EncodedCode, style: CodeStyle, targetWidth: Int): Bitmap = when (code) {
        is LinearCode -> renderLinear(code, style, targetWidth)
        is MatrixCode -> renderMatrix(code, style, targetWidth)
    }

    private fun textPaint(color: Int, size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }

    private fun renderLinear(code: LinearCode, style: CodeStyle, targetWidth: Int): Bitmap {
        val quiet = style.quietZone
        val total = code.modules.size + quiet * 2
        val scale = max(1, targetWidth / total)
        val width = total * scale
        val barHeight = max(scale * 20, (width * style.heightRatio).roundToInt())
        var textSize = max(14f, width * 0.055f * style.textScale)
        val paint = textPaint(style.foreground, textSize)
        // Shrink the text until it fits the image width.
        while (style.showText && paint.measureText(code.text) > width * 0.94f && textSize > 8f) {
            textSize *= 0.9f; paint.textSize = textSize
        }
        val textArea = if (style.showText && code.text.isNotEmpty()) (textSize * 1.6f).roundToInt() else 0
        val padTop = (scale * quiet / 2).coerceAtLeast(scale * 4)
        val height = padTop + barHeight + textArea + padTop / 2
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(style.background)
        val bar = Paint().apply { color = style.foreground; isAntiAlias = false }
        var i = 0
        val m = code.modules
        while (i < m.size) {
            if (m[i]) {
                var j = i
                while (j < m.size && m[j]) j++
                val left = ((i + quiet) * scale).toFloat()
                c.drawRect(left, padTop.toFloat(), ((j + quiet) * scale).toFloat(), (padTop + barHeight).toFloat(), bar)
                i = j
            } else i++
        }
        if (textArea > 0) {
            val y = padTop + barHeight + textSize * 1.2f
            c.drawText(code.text, width / 2f, y, paint)
        }
        return bmp
    }

    private fun renderMatrix(code: MatrixCode, style: CodeStyle, targetWidth: Int): Bitmap {
        val q = min(style.quietZone, 4)
        val tw = code.width + q * 2
        val th = code.height + q * 2
        val scale = max(1, targetWidth / tw)
        val width = tw * scale
        val height = th * scale
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(style.background)
        val p = Paint().apply { color = style.foreground; isAntiAlias = false }
        for (y in 0 until code.height) {
            var x = 0
            while (x < code.width) {
                if (code[x, y]) {
                    var e = x
                    while (e < code.width && code[e, y]) e++
                    c.drawRect(((x + q) * scale).toFloat(), ((y + q) * scale).toFloat(), ((e + q) * scale).toFloat(), ((y + q + 1) * scale).toFloat(), p)
                    x = e
                } else x++
            }
        }
        return bmp
    }
}

enum class ModuleShape { SQUARE, ROUNDED, DOTS, DIAMOND }
enum class EyeShape { SQUARE, ROUNDED, CIRCLE }

data class QrStyle(
    val foreground: Int = Color.BLACK,
    val background: Int = Color.WHITE,
    val gradient: Boolean = false,
    val foreground2: Int = 0xFF1E6BFF.toInt(),
    val eyeColor: Int? = null,
    val moduleShape: ModuleShape = ModuleShape.SQUARE,
    val eyeShape: EyeShape = EyeShape.SQUARE,
    val ecc: QrEcc = QrEcc.M,
    val margin: Int = 4,
    val logo: Bitmap? = null,
    /** Logo size as a fraction of the symbol width. */
    val logoScale: Float = 0.22f,
)

/** Styled QR renderer: colors, gradient, module/eye shapes and centered logo. */
object QrRenderer {

    fun render(content: String, style: QrStyle, size: Int): Bitmap {
        val ecc = if (style.logo != null) QrEcc.H else style.ecc
        val m = BarcodeEncoder.encodeQr(content, ecc)
        val n = m.width
        val cells = n + style.margin * 2
        val cell = size.toFloat() / cells
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(style.background)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.foreground
            if (style.gradient) shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), style.foreground, style.foreground2, Shader.TileMode.CLAMP)
        }
        if (style.moduleShape == ModuleShape.SQUARE) paint.isAntiAlias = false
        val origin = style.margin * cell

        // Zone kept clear for the logo (in modules).
        val logoModules = if (style.logo != null) ((n * style.logoScale).roundToInt() or 1) + 2 else 0
        val logoStart = (n - logoModules) / 2
        fun inLogo(x: Int, y: Int) = logoModules > 0 && x in logoStart until logoStart + logoModules && y in logoStart until logoStart + logoModules
        fun inFinder(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)

        val path = Path()
        val rect = RectF()
        for (y in 0 until n) for (x in 0 until n) {
            if (!m[x, y] || inFinder(x, y) || inLogo(x, y)) continue
            val l = origin + x * cell
            val t = origin + y * cell
            when (style.moduleShape) {
                ModuleShape.SQUARE -> c.drawRect(l, t, l + cell + 0.5f, t + cell + 0.5f, paint)
                ModuleShape.ROUNDED -> {
                    rect.set(l + cell * 0.04f, t + cell * 0.04f, l + cell * 0.96f, t + cell * 0.96f)
                    c.drawRoundRect(rect, cell * 0.38f, cell * 0.38f, paint)
                }
                ModuleShape.DOTS -> c.drawCircle(l + cell / 2, t + cell / 2, cell * 0.46f, paint)
                ModuleShape.DIAMOND -> {
                    path.reset()
                    path.moveTo(l + cell / 2, t); path.lineTo(l + cell, t + cell / 2)
                    path.lineTo(l + cell / 2, t + cell); path.lineTo(l, t + cell / 2); path.close()
                    c.drawPath(path, paint)
                }
            }
        }

        val eyePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            if (style.eyeColor != null) color = style.eyeColor
            else {
                color = style.foreground
                if (style.gradient) shader = paint.shader
            }
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = style.background }
        listOf(0 to 0, n - 7 to 0, 0 to n - 7).forEach { (ex, ey) ->
            val l = origin + ex * cell
            val t = origin + ey * cell
            drawEyePart(c, RectF(l, t, l + 7 * cell, t + 7 * cell), style.eyeShape, eyePaint, cell, 2.2f)
            drawEyePart(c, RectF(l + cell, t + cell, l + 6 * cell, t + 6 * cell), style.eyeShape, bgPaint, cell, 1.6f)
            drawEyePart(c, RectF(l + 2 * cell, t + 2 * cell, l + 5 * cell, t + 5 * cell), style.eyeShape, eyePaint, cell, 1.1f)
        }

        style.logo?.let { logo ->
            val box = logoModules * cell
            val left = origin + logoStart * cell
            val top = origin + logoStart * cell
            val r = RectF(left, top, left + box, top + box)
            c.drawRoundRect(r, cell * 1.5f, cell * 1.5f, bgPaint)
            val pad = cell * 0.9f
            val inner = RectF(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad)
            val ratio = min(inner.width() / logo.width, inner.height() / logo.height)
            val w = logo.width * ratio
            val h = logo.height * ratio
            val dst = RectF(inner.centerX() - w / 2, inner.centerY() - h / 2, inner.centerX() + w / 2, inner.centerY() + h / 2)
            c.drawBitmap(logo, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }
        return bmp
    }

    private fun drawEyePart(c: Canvas, r: RectF, shape: EyeShape, paint: Paint, cell: Float, roundness: Float) {
        when (shape) {
            EyeShape.SQUARE -> c.drawRect(r, paint)
            EyeShape.ROUNDED -> c.drawRoundRect(r, cell * roundness, cell * roundness, paint)
            EyeShape.CIRCLE -> c.drawOval(r, paint)
        }
    }

    /** Checks the rendered QR is still readable (custom styles and logos can break it). */
    fun isReadable(bitmap: Bitmap): Boolean = try {
        val small = if (bitmap.width > 600) Bitmap.createScaledBitmap(bitmap, 600, 600 * bitmap.height / bitmap.width, true) else bitmap
        val px = IntArray(small.width * small.height)
        small.getPixels(px, 0, small.width, 0, 0, small.width, small.height)
        val source = RGBLuminanceSource(small.width, small.height, px)
        val hints = mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(com.google.zxing.BarcodeFormat.QR_CODE))
        try {
            MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source)), hints); true
        } catch (e: Exception) {
            // Light-on-dark codes: try the inverted image.
            MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(source.invert())), hints); true
        }
    } catch (e: Exception) {
        false
    }
}

/** Relative luminance contrast ratio (WCAG). Below ~3 most scanners fail. */
fun contrastRatio(a: Int, b: Int): Double {
    fun lum(c: Int): Double {
        fun ch(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch(Color.red(c)) + 0.7152 * ch(Color.green(c)) + 0.0722 * ch(Color.blue(c))
    }
    val l1 = lum(a); val l2 = lum(b)
    return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
}
