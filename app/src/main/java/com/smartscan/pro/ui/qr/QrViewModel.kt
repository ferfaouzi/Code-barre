package com.smartscan.pro.ui.qr

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartscan.core.ContentParser
import com.smartscan.core.QrPayload
import com.smartscan.core.QrType
import com.smartscan.core.SocialNetwork
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.render.QrRenderer
import com.smartscan.pro.render.QrStyle
import com.smartscan.pro.util.ExportItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

class QrViewModel(app: Application) : AndroidViewModel(app) {

    private val history = app.container.history

    var type by mutableStateOf(QrType.URL)
    val fields = mutableStateMapOf<String, String>()
    var wifiSecurity by mutableStateOf("WPA")
    var wifiHidden by mutableStateOf(false)
    var social by mutableStateOf(SocialNetwork.INSTAGRAM)
    var allDay by mutableStateOf(false)
    var eventStart by mutableStateOf(nextHour(0))
    var eventEnd by mutableStateOf(nextHour(1))

    var style by mutableStateOf(QrStyle())
    var exportSize by mutableStateOf(1024)

    var payload by mutableStateOf("")
        private set
    var preview by mutableStateOf<Bitmap?>(null)
        private set
    var readable by mutableStateOf(true)
        private set
    var tooLong by mutableStateOf(false)
        private set
    var settings by mutableStateOf(AppSettings())
        private set

    private var initialized = false

    init {
        fields["url"] = "https://"
        viewModelScope.launch {
            app.container.settings.settings.collect { s ->
                settings = s
                if (!initialized) { exportSize = maxOf(1024, s.exportSize); initialized = true }
            }
        }
        viewModelScope.launch {
            snapshotFlow { buildPayload() to style }.collectLatest { (p, st) ->
                payload = p
                delay(50)
                if (p.isBlank()) {
                    preview = null; tooLong = false; readable = true
                    return@collectLatest
                }
                val bmp = withContext(Dispatchers.Default) { runCatching { QrRenderer.render(p, st, 800) }.getOrNull() }
                tooLong = bmp == null
                preview = bmp
                readable = bmp == null || withContext(Dispatchers.Default) { QrRenderer.isReadable(bmp) }
            }
        }
    }

    fun f(key: String) = fields[key] ?: ""
    fun set(key: String, value: String) { fields[key] = value }

    private fun buildPayload(): String = when (type) {
        QrType.URL -> f("url").let { if (it == "https://" || it.isBlank()) "" else QrPayload.url(it) }
        QrType.TEXT -> f("text")
        QrType.WIFI -> QrPayload.wifi(f("ssid"), f("wifiPass"), wifiSecurity, wifiHidden)
        QrType.CONTACT -> QrPayload.vcard(
            f("first"), f("last"), f("cPhone"), f("cEmail"), f("org"), f("title"), f("web"),
            f("street"), f("city"), f("zip"), f("country"), f("note"),
        )
        QrType.PHONE -> QrPayload.phone(f("phone"))
        QrType.SMS -> QrPayload.sms(f("smsNumber"), f("smsText"))
        QrType.EMAIL -> QrPayload.email(f("mailTo"), f("mailSubject"), f("mailBody"))
        QrType.WHATSAPP -> QrPayload.whatsapp(f("waNumber"), f("waText"))
        QrType.LOCATION -> QrPayload.location(f("lat"), f("lng"), f("place"))
        QrType.EVENT -> QrPayload.event(f("evTitle"), eventStart, eventEnd, f("evPlace"), f("evDesc"), allDay)
        QrType.SOCIAL -> QrPayload.social(social, f("user"))
    }

    /** Accepts "36.80, 10.18" or a maps link pasted in the latitude field. */
    fun pasteCoordinates(text: String): Boolean {
        val m = Regex("""(-?\d{1,2}\.\d+)\s*,\s*(-?\d{1,3}\.\d+)""").find(text) ?: return false
        fields["lat"] = m.groupValues[1]; fields["lng"] = m.groupValues[2]
        return true
    }

    fun loadLogo(uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                    var sample = 1
                    while (opts.outWidth / sample > 1024 || opts.outHeight / sample > 1024) sample *= 2
                    ctx.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    }
                }.getOrNull()
            }
            if (bmp != null) style = style.copy(logo = bmp)
        }
    }

    fun renderHd(): List<ExportItem>? {
        val p = payload.takeIf { it.isNotBlank() } ?: return null
        return runCatching { listOf(ExportItem(QrRenderer.render(p, style, exportSize), p.take(300))) }.getOrNull()
    }

    fun recordUse() {
        val p = payload.takeIf { it.isNotBlank() } ?: return
        if (!settings.saveCreated) return
        viewModelScope.launch {
            history.add(p, "QR_CODE", HistoryEntity.KIND_CREATED, ContentParser.parse(p).typeKey, type.name)
        }
    }

    companion object {
        fun nextHour(plus: Int): Long = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1 + plus); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
