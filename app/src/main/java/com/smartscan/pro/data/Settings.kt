package com.smartscan.pro.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class ExportFormat(val extension: String, val mime: String) {
    PNG("png", "image/png"),
    JPG("jpg", "image/jpeg"),
    PDF("pdf", "application/pdf"),
}

/** Which symbologies the camera looks for. */
enum class ScanFilter { ALL, QR_ONLY, BARCODES_ONLY, CODES_2D }

enum class HomeTile { SCAN, CREATE_BARCODE, CREATE_QR, HISTORY, QUICK, MORE_FORMATS, BATCH, SETTINGS }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val beep: Boolean = true,
    val vibrate: Boolean = true,
    val autoCopy: Boolean = false,
    val batchByDefault: Boolean = false,
    val ignoreDuplicates: Boolean = true,
    val safeLinkCheck: Boolean = true,
    val autoOpenSafeLinks: Boolean = false,
    val saveScans: Boolean = true,
    val saveCreated: Boolean = true,
    val keepScreenOn: Boolean = true,
    val highResolution: Boolean = false,
    val scanFilter: ScanFilter = ScanFilter.ALL,
    val exportFormat: ExportFormat = ExportFormat.PNG,
    val exportSize: Int = 1024,
    val showIntro: Boolean = true,
    val homeOrder: List<HomeTile> = HomeTile.entries.toList(),
    val hiddenTiles: Set<HomeTile> = emptySet(),
) {
    val visibleTiles: List<HomeTile> get() = homeOrder.filter { it !in hiddenTiles }
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val dynamic = booleanPreferencesKey("dynamic")
        val beep = booleanPreferencesKey("beep")
        val vibrate = booleanPreferencesKey("vibrate")
        val autoCopy = booleanPreferencesKey("auto_copy")
        val batch = booleanPreferencesKey("batch")
        val ignoreDup = booleanPreferencesKey("ignore_dup")
        val safe = booleanPreferencesKey("safe_link")
        val autoOpen = booleanPreferencesKey("auto_open")
        val saveScans = booleanPreferencesKey("save_scans")
        val saveCreated = booleanPreferencesKey("save_created")
        val keepOn = booleanPreferencesKey("keep_on")
        val hiRes = booleanPreferencesKey("hi_res")
        val filter = stringPreferencesKey("scan_filter")
        val exportFormat = stringPreferencesKey("export_format")
        val exportSize = intPreferencesKey("export_size")
        val intro = booleanPreferencesKey("intro")
        val order = stringPreferencesKey("home_order")
        val hidden = stringPreferencesKey("home_hidden")
    }

    private inline fun <reified T : Enum<T>> parse(value: String?, default: T): T =
        value?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default

    val settings: Flow<AppSettings> = context.dataStore.data.map { readFrom(it) }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val n = transform(readFrom(p))
            p[Keys.theme] = n.theme.name
            p[Keys.dynamic] = n.dynamicColor
            p[Keys.beep] = n.beep
            p[Keys.vibrate] = n.vibrate
            p[Keys.autoCopy] = n.autoCopy
            p[Keys.batch] = n.batchByDefault
            p[Keys.ignoreDup] = n.ignoreDuplicates
            p[Keys.safe] = n.safeLinkCheck
            p[Keys.autoOpen] = n.autoOpenSafeLinks
            p[Keys.saveScans] = n.saveScans
            p[Keys.saveCreated] = n.saveCreated
            p[Keys.keepOn] = n.keepScreenOn
            p[Keys.hiRes] = n.highResolution
            p[Keys.filter] = n.scanFilter.name
            p[Keys.exportFormat] = n.exportFormat.name
            p[Keys.exportSize] = n.exportSize
            p[Keys.intro] = n.showIntro
            p[Keys.order] = n.homeOrder.joinToString(",") { it.name }
            p[Keys.hidden] = n.hiddenTiles.joinToString(",") { it.name }
        }
    }

    private fun readFrom(p: Preferences): AppSettings {
        val d = AppSettings()
        val order = p[Keys.order]?.split(',')?.mapNotNull { n -> HomeTile.entries.firstOrNull { it.name == n } }
            ?.let { saved -> saved + HomeTile.entries.filter { it !in saved } } ?: d.homeOrder
        return AppSettings(
            theme = parse(p[Keys.theme], d.theme),
            dynamicColor = p[Keys.dynamic] ?: d.dynamicColor,
            beep = p[Keys.beep] ?: d.beep,
            vibrate = p[Keys.vibrate] ?: d.vibrate,
            autoCopy = p[Keys.autoCopy] ?: d.autoCopy,
            batchByDefault = p[Keys.batch] ?: d.batchByDefault,
            ignoreDuplicates = p[Keys.ignoreDup] ?: d.ignoreDuplicates,
            safeLinkCheck = p[Keys.safe] ?: d.safeLinkCheck,
            autoOpenSafeLinks = p[Keys.autoOpen] ?: d.autoOpenSafeLinks,
            saveScans = p[Keys.saveScans] ?: d.saveScans,
            saveCreated = p[Keys.saveCreated] ?: d.saveCreated,
            keepScreenOn = p[Keys.keepOn] ?: d.keepScreenOn,
            highResolution = p[Keys.hiRes] ?: d.highResolution,
            scanFilter = parse(p[Keys.filter], d.scanFilter),
            exportFormat = parse(p[Keys.exportFormat], d.exportFormat),
            exportSize = p[Keys.exportSize] ?: d.exportSize,
            showIntro = p[Keys.intro] ?: d.showIntro,
            homeOrder = order,
            hiddenTiles = p[Keys.hidden]?.split(',')?.filter { it.isNotBlank() }
                ?.mapNotNull { n -> HomeTile.entries.firstOrNull { it.name == n } }?.toSet() ?: d.hiddenTiles,
        )
    }
}
