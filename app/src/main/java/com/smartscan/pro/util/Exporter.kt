package com.smartscan.pro.util

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.print.PrintHelper
import com.smartscan.pro.data.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

enum class ShareTarget { ANY, WHATSAPP, BLUETOOTH, EMAIL }

/** A code ready to be written to disk: the image plus a caption for PDFs. */
data class ExportItem(val bitmap: Bitmap, val caption: String)

object Exporter {

    fun fileName(prefix: String, format: ExportFormat): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safe = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_").take(24)
        return "SmartScan_${safe}_$stamp.${format.extension}"
    }

    /** Encodes one or more codes in the requested format. Several items are only possible with PDF. */
    fun encode(items: List<ExportItem>, format: ExportFormat): ByteArray = when (format) {
        ExportFormat.PNG -> compress(items.first().bitmap, Bitmap.CompressFormat.PNG)
        ExportFormat.JPG -> compress(flatten(items.first().bitmap), Bitmap.CompressFormat.JPEG)
        ExportFormat.PDF -> pdf(items)
    }

    private fun compress(b: Bitmap, f: Bitmap.CompressFormat): ByteArray =
        ByteArrayOutputStream().use { out -> b.compress(f, 100, out); out.toByteArray() }

    /** JPG has no transparency: draw on white first. */
    private fun flatten(b: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.WHITE); drawBitmap(b, 0f, 0f, null) }
        return out
    }

    /** A4 PDF. One code: big and centered. Several codes: a label grid (3 columns). */
    private fun pdf(items: List<ExportItem>): ByteArray {
        val doc = PdfDocument()
        val pageW = 595; val pageH = 842; val margin = 36f
        val caption = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 9f }
        val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
        if (items.size == 1) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
            val item = items.first()
            val maxW = pageW - margin * 4
            val ratio = min(maxW / item.bitmap.width, (pageH * 0.6f) / item.bitmap.height)
            val w = item.bitmap.width * ratio; val h = item.bitmap.height * ratio
            val top = 120f
            page.canvas.drawBitmap(item.bitmap, null, RectF((pageW - w) / 2, top, (pageW + w) / 2, top + h), bmpPaint)
            caption.textSize = 12f
            drawWrapped(page.canvas, item.caption, caption, margin * 2, top + h + 24f, (pageW - margin * 4).toInt())
            doc.finishPage(page)
        } else {
            val cols = 3
            val cellW = (pageW - margin * 2) / cols
            val cellH = 150f
            val rows = ((pageH - margin * 2) / cellH).toInt()
            val perPage = cols * rows
            items.chunked(perPage).forEachIndexed { pageIndex, chunk ->
                val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageIndex + 1).create())
                chunk.forEachIndexed { i, item ->
                    val col = i % cols; val row = i / cols
                    val l = margin + col * cellW; val t = margin + row * cellH
                    val maxW = cellW - 16f; val maxH = cellH - 34f
                    val ratio = min(maxW / item.bitmap.width, maxH / item.bitmap.height)
                    val w = item.bitmap.width * ratio; val h = item.bitmap.height * ratio
                    page.canvas.drawBitmap(item.bitmap, null, RectF(l + (cellW - w) / 2, t + 6f, l + (cellW + w) / 2, t + 6f + h), bmpPaint)
                    drawWrapped(page.canvas, item.caption.take(60), caption, l + 8f, t + 10f + h, (cellW - 16f).toInt(), maxLines = 2)
                }
                doc.finishPage(page)
            }
        }
        return ByteArrayOutputStream().use { out -> doc.writeTo(out); doc.close(); out.toByteArray() }
    }

    fun drawWrapped(canvas: Canvas, text: String, paint: TextPaint, x: Float, y: Float, width: Int, maxLines: Int = 6): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(maxLines)
            .setEllipsize(android.text.TextUtils.TruncateAt.END)
            .build()
        canvas.save(); canvas.translate(x, y); layout.draw(canvas); canvas.restore()
        return layout.height.toFloat()
    }

    suspend fun writeToUri(context: Context, uri: Uri, bytes: ByteArray): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("no stream")
        }.isSuccess
    }

    private fun cacheFile(context: Context, name: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        // Keep the cache small.
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 3_600_000 }?.forEach { it.delete() }
        val f = File(dir, name)
        f.writeBytes(bytes)
        return FileProvider.getUriForFile(context, context.packageName + ".fileprovider", f)
    }

    fun shareFiles(context: Context, files: List<Pair<String, ByteArray>>, mime: String, target: ShareTarget, text: String? = null) {
        val uris = files.map { (name, bytes) -> cacheFile(context, name, bytes) }
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply { putExtra(Intent.EXTRA_STREAM, uris.first()) }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply { putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)) }
        }
        intent.type = mime
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (!text.isNullOrBlank()) intent.putExtra(Intent.EXTRA_TEXT, text)
        launch(context, intent, target)
    }

    fun shareText(context: Context, text: String, target: ShareTarget = ShareTarget.ANY) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        launch(context, intent, target)
    }

    private fun launch(context: Context, intent: Intent, target: ShareTarget) {
        val chooser = { i: Intent -> Intent.createChooser(i, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        when (target) {
            ShareTarget.ANY -> context.startActivity(chooser(intent))
            ShareTarget.WHATSAPP -> {
                val ok = listOf("com.whatsapp", "com.whatsapp.w4b").any { pkg ->
                    try {
                        context.startActivity(Intent(intent).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
                    } catch (e: ActivityNotFoundException) { false }
                }
                if (!ok) context.startActivity(chooser(intent))
            }
            ShareTarget.BLUETOOTH -> try {
                context.startActivity(Intent(intent).setPackage("com.android.bluetooth").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                context.startActivity(chooser(intent))
            }
            ShareTarget.EMAIL -> {
                intent.selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                try {
                    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: ActivityNotFoundException) {
                    intent.selector = null
                    context.startActivity(chooser(intent))
                }
            }
        }
    }

    /** A4 sheet (150 dpi) with up to 24 codes, used to print a series. */
    fun sheet(items: List<ExportItem>): Bitmap {
        val w = 1240; val h = 1754; val cols = 3; val rows = 8; val m = 40f
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(Color.WHITE)
        val cellW = (w - m * 2) / cols; val cellH = (h - m * 2) / rows
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 18f }
        items.take(cols * rows).forEachIndexed { i, item ->
            val l = m + (i % cols) * cellW; val t = m + (i / cols) * cellH
            val ratio = min((cellW - 24f) / item.bitmap.width, (cellH - 50f) / item.bitmap.height)
            val bw = item.bitmap.width * ratio; val bh = item.bitmap.height * ratio
            c.drawBitmap(item.bitmap, null, RectF(l + (cellW - bw) / 2, t + 8f, l + (cellW + bw) / 2, t + 8f + bh), paint)
            drawWrapped(c, item.caption.take(50), text, l + 12f, t + 12f + bh, (cellW - 24f).toInt(), maxLines = 1)
        }
        return out
    }

    fun print(context: Context, bitmap: Bitmap, jobName: String) {
        PrintHelper(context).apply {
            scaleMode = PrintHelper.SCALE_MODE_FIT
            colorMode = PrintHelper.COLOR_MODE_COLOR
        }.printBitmap(jobName, bitmap)
    }

    fun needsStoragePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < 29 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /** Saves an image in Pictures/SmartScanPro so it appears in the Gallery. */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap, format: ExportFormat, prefix: String): Boolean = withContext(Dispatchers.IO) {
        val fmt = if (format == ExportFormat.JPG) ExportFormat.JPG else ExportFormat.PNG
        val name = fileName(prefix, fmt)
        val bytes = encode(listOf(ExportItem(bitmap, "")), fmt)
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(MediaStore.Images.Media.MIME_TYPE, fmt.mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SmartScanPro")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert failed")
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SmartScanPro").apply { mkdirs() }
                val f = File(dir, name)
                f.writeBytes(bytes)
                MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), arrayOf(fmt.mime), null)
            }
        }.isSuccess
    }

    /** Simple multi-page text PDF (used for the history export). */
    fun textTablePdf(title: String, header: List<String>, rows: List<List<String>>, weights: List<Float>): ByteArray {
        val doc = PdfDocument()
        val pageW = 842; val pageH = 595 // landscape A4
        val margin = 30f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD; color = 0xFF1E6BFF.toInt() }
        val headPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; color = Color.BLACK }
        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.DKGRAY }
        val line = Paint().apply { color = 0xFFDDE5F2.toInt(); strokeWidth = 0.8f }
        val usable = pageW - margin * 2
        val total = weights.sum()
        val widths = weights.map { usable * it / total }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            val c = page!!.canvas
            c.drawText(title, margin, margin + 10f, titlePaint)
            y = margin + 28f
            var x = margin
            header.forEachIndexed { i, h -> c.drawText(h, x + 2f, y, headPaint); x += widths[i] }
            y += 6f
            c.drawLine(margin, y, pageW - margin, y, line)
            y += 4f
        }
        newPage()
        rows.forEach { r ->
            val layouts = r.mapIndexed { i, v ->
                StaticLayout.Builder.obtain(v, 0, v.length, cellPaint, (widths[i] - 4f).toInt().coerceAtLeast(10))
                    .setMaxLines(4).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
            }
            val h = (layouts.maxOf { it.height } + 6).toFloat()
            if (y + h > pageH - margin) newPage()
            val c = page!!.canvas
            var x = margin
            layouts.forEachIndexed { i, l ->
                c.save(); c.translate(x + 2f, y); l.draw(c); c.restore(); x += widths[i]
            }
            y += h
            c.drawLine(margin, y - 2f, pageW - margin, y - 2f, line)
        }
        page?.let { doc.finishPage(it) }
        return ByteArrayOutputStream().use { out -> doc.writeTo(out); doc.close(); out.toByteArray() }
    }
}
