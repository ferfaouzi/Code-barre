package com.smartscan.pro.util

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.net.wifi.WifiNetworkSuggestion
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.widget.Toast
import com.smartscan.core.ContentParser
import com.smartscan.core.ParsedContent
import com.smartscan.pro.R

/** Opens the right app for each kind of scanned content. Every call is protected against missing apps. */
object Actions {

    private fun start(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show(); false
    } catch (e: SecurityException) {
        Toast.makeText(context, R.string.no_app_found, Toast.LENGTH_SHORT).show(); false
    }

    fun copy(context: Context, text: String, toast: Boolean = true) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Smart Scan Pro", text))
        // Android 13+ shows its own confirmation.
        if (toast && Build.VERSION.SDK_INT < 33) Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    fun openUrl(context: Context, url: String) {
        val u = if (url.startsWith("www.", true)) "https://$url" else url
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(u)).addCategory(Intent.CATEGORY_BROWSABLE))
    }

    fun webSearch(context: Context, query: String) {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, query)
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            openUrl(context, "https://www.google.com/search?q=" + Uri.encode(query))
        }
    }

    fun dial(context: Context, number: String) = start(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))

    fun sms(context: Context, number: String, body: String) =
        start(context, Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).putExtra("sms_body", body))

    fun email(context: Context, to: String, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        start(context, intent)
    }

    fun map(context: Context, lat: Double, lng: Double, label: String) {
        val q = if (label.isNotBlank()) "$lat,$lng(${Uri.encode(label)})" else "$lat,$lng"
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$q")))
    }

    fun addContact(context: Context, c: ParsedContent.Contact) {
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, c.name)
            c.phones.getOrNull(0)?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
            c.phones.getOrNull(1)?.let { putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, it) }
            c.emails.getOrNull(0)?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
            if (c.organization.isNotBlank()) putExtra(ContactsContract.Intents.Insert.COMPANY, c.organization)
            if (c.title.isNotBlank()) putExtra(ContactsContract.Intents.Insert.JOB_TITLE, c.title)
            if (c.address.isNotBlank()) putExtra(ContactsContract.Intents.Insert.POSTAL, c.address)
            val notes = listOf(c.website, c.note).filter { it.isNotBlank() }.joinToString("\n")
            if (notes.isNotBlank()) putExtra(ContactsContract.Intents.Insert.NOTES, notes)
        }
        start(context, intent)
    }

    fun addEvent(context: Context, e: ParsedContent.Event) {
        val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).apply {
            putExtra(CalendarContract.Events.TITLE, e.summary)
            putExtra(CalendarContract.Events.EVENT_LOCATION, e.location)
            putExtra(CalendarContract.Events.DESCRIPTION, e.description)
            ContentParser.parseICalDate(e.start)?.let { putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, it) }
            ContentParser.parseICalDate(e.end)?.let { putExtra(CalendarContract.EXTRA_EVENT_END_TIME, it) }
            if (!e.start.contains('T')) putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        }
        start(context, intent)
    }

    /**
     * Android 11+: system dialog that adds the network (no permission needed).
     * Older versions: copy the password and open Wi-Fi settings.
     */
    fun connectWifi(context: Context, w: ParsedContent.Wifi) {
        if (Build.VERSION.SDK_INT >= 30 && w.ssid.isNotBlank()) {
            val builder = WifiNetworkSuggestion.Builder().setSsid(w.ssid).setIsHiddenSsid(w.hidden)
            val sec = w.security.uppercase()
            when {
                sec.contains("WPA3") || sec == "SAE" -> builder.setWpa3Passphrase(w.password)
                sec.contains("WPA") -> builder.setWpa2Passphrase(w.password)
                else -> Unit
            }
            val ok = runCatching {
                val intent = Intent(Settings.ACTION_WIFI_ADD_NETWORKS).putParcelableArrayListExtra(
                    Settings.EXTRA_WIFI_NETWORK_LIST, arrayListOf(builder.build()),
                )
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (ok) return
        }
        if (w.password.isNotEmpty()) {
            copy(context, w.password, toast = false)
            Toast.makeText(context, R.string.wifi_password_copied, Toast.LENGTH_LONG).show()
        }
        start(context, Intent(Settings.ACTION_WIFI_SETTINGS))
    }

    fun openAppSettings(context: Context) {
        start(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    }
}

/** Beep + vibration after a successful scan. */
class ScanFeedback(context: Context) {
    private val tone: ToneGenerator? = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80) }.getOrNull()
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun play(beep: Boolean, vibrate: Boolean) {
        if (beep) runCatching { tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 120) }
        if (vibrate) runCatching {
            vibrator?.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    fun release() {
        runCatching { tone?.release() }
    }
}
