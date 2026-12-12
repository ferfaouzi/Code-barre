package com.smartscan.pro.ui.settings

import android.app.Application
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.pro.BuildConfig
import com.smartscan.pro.R
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.ExportFormat
import com.smartscan.pro.data.HomeTile
import com.smartscan.pro.data.ScanFilter
import com.smartscan.pro.data.ThemeMode
import com.smartscan.pro.ui.Texts
import com.smartscan.pro.ui.components.AppScaffold
import com.smartscan.pro.ui.components.ScrollColumn
import com.smartscan.pro.ui.components.SectionCard
import com.smartscan.pro.ui.components.SwitchRow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.container.settings
    val settings = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    fun update(t: (AppSettings) -> AppSettings) = viewModelScope.launch { repo.update(t) }
    fun clearHistory() = viewModelScope.launch { getApplication<Application>().container.history.deleteAll() }
}

/** Supported languages: tag to native name. Empty tag = follow the phone. */
val Languages = listOf(
    "" to null,
    "en" to "English", "fr" to "Français", "ar" to "العربية", "es" to "Español", "de" to "Deutsch",
    "it" to "Italiano", "pt" to "Português", "tr" to "Türkçe", "zh" to "中文", "ja" to "日本語",
)

fun currentLanguageTag(): String = AppCompatDelegate.getApplicationLocales().let { if (it.isEmpty) "" else it[0]?.language ?: "" }

@Composable
fun SettingsScreen(onBack: () -> Unit, onCustomizeHome: () -> Unit) {
    val vm: SettingsViewModel = viewModel()
    val s by vm.settings.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<String?>(null) }
    val systemLabel = stringResource(R.string.system_default)

    AppScaffold(title = stringResource(R.string.menu_settings), onBack = onBack) { padding ->
        ScrollColumn(padding) {
            SectionCard(title = stringResource(R.string.appearance)) {
                val themeLabel = stringResource(
                    when (s.theme) { ThemeMode.SYSTEM -> R.string.system_default; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark },
                )
                NavRow(if (s.theme == ThemeMode.DARK) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, stringResource(R.string.theme), themeLabel) { dialog = "theme" }
                val tag = currentLanguageTag()
                NavRow(Icons.Rounded.Language, stringResource(R.string.language), Languages.firstOrNull { it.first == tag }?.second ?: systemLabel) { dialog = "lang" }
                if (Build.VERSION.SDK_INT >= 31) {
                    SwitchRow(stringResource(R.string.dynamic_colors), s.dynamicColor, { v -> vm.update { it.copy(dynamicColor = v) } }, icon = Icons.Rounded.Palette)
                }
                NavRow(Icons.Rounded.Dashboard, stringResource(R.string.customize_home), stringResource(R.string.customize_home_sub), onCustomizeHome)
                SwitchRow(stringResource(R.string.intro_animation), s.showIntro, { v -> vm.update { it.copy(showIntro = v) } }, icon = Icons.Rounded.AutoAwesome)
            }
            SectionCard(title = stringResource(R.string.scanner_settings)) {
                SwitchRow(stringResource(R.string.beep), s.beep, { v -> vm.update { it.copy(beep = v) } }, icon = Icons.Rounded.VolumeUp)
                SwitchRow(stringResource(R.string.vibrate), s.vibrate, { v -> vm.update { it.copy(vibrate = v) } }, icon = Icons.Rounded.Vibration)
                SwitchRow(stringResource(R.string.auto_copy), s.autoCopy, { v -> vm.update { it.copy(autoCopy = v) } }, icon = Icons.Rounded.ContentCopy)
                SwitchRow(stringResource(R.string.safe_link_check), s.safeLinkCheck, { v -> vm.update { it.copy(safeLinkCheck = v) } }, stringResource(R.string.safe_link_check_sub), Icons.Rounded.Shield)
                SwitchRow(stringResource(R.string.auto_open), s.autoOpenSafeLinks, { v -> vm.update { it.copy(autoOpenSafeLinks = v) } }, stringResource(R.string.auto_open_sub), Icons.Rounded.OpenInBrowser)
                SwitchRow(stringResource(R.string.batch_default), s.batchByDefault, { v -> vm.update { it.copy(batchByDefault = v) } }, icon = Icons.Rounded.DynamicFeed)
                SwitchRow(stringResource(R.string.ignore_duplicates), s.ignoreDuplicates, { v -> vm.update { it.copy(ignoreDuplicates = v) } }, icon = Icons.Rounded.GppGood)
                SwitchRow(stringResource(R.string.keep_screen_on), s.keepScreenOn, { v -> vm.update { it.copy(keepScreenOn = v) } }, icon = Icons.Rounded.ScreenLockPortrait)
                SwitchRow(stringResource(R.string.high_resolution), s.highResolution, { v -> vm.update { it.copy(highResolution = v) } }, stringResource(R.string.high_resolution_sub), Icons.Rounded.HighQuality)
                NavRow(Icons.Rounded.FilterAlt, stringResource(R.string.scan_formats), stringResource(filterLabel(s.scanFilter))) { dialog = "filter" }
            }
            SectionCard(title = stringResource(R.string.generator_settings)) {
                NavRow(Icons.Rounded.Save, stringResource(R.string.default_share_format), s.exportFormat.name) { dialog = "format" }
                NavRow(Icons.Rounded.PhotoSizeSelectLarge, stringResource(R.string.export_resolution), "${s.exportSize} px") { dialog = "size" }
            }
            SectionCard(title = stringResource(R.string.data_privacy)) {
                SwitchRow(stringResource(R.string.save_scans), s.saveScans, { v -> vm.update { it.copy(saveScans = v) } }, icon = Icons.Rounded.History)
                SwitchRow(stringResource(R.string.save_created), s.saveCreated, { v -> vm.update { it.copy(saveCreated = v) } }, icon = Icons.Rounded.CenterFocusStrong)
                NavRow(Icons.Rounded.History, stringResource(R.string.delete_all), stringResource(R.string.delete_all_sub)) { dialog = "clear" }
                Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionCard(title = stringResource(R.string.about)) {
                NavRow(Icons.Rounded.Info, "Smart Scan Pro – Worldwide", stringResource(R.string.version, BuildConfig.VERSION_NAME)) { dialog = "about" }
            }
            Spacer(Modifier.padding(8.dp))
        }
    }

    when (dialog) {
        "theme" -> ChoiceDialog(
            stringResource(R.string.theme),
            listOf(stringResource(R.string.system_default), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
            s.theme.ordinal, { dialog = null },
        ) { i -> vm.update { it.copy(theme = ThemeMode.entries[i]) } }
        "lang" -> ChoiceDialog(
            stringResource(R.string.language), Languages.map { it.second ?: systemLabel },
            Languages.indexOfFirst { it.first == currentLanguageTag() }.coerceAtLeast(0), { dialog = null },
        ) { i ->
            val tag = Languages[i].first
            AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
        }
        "filter" -> ChoiceDialog(
            stringResource(R.string.scan_formats), ScanFilter.entries.map { stringResource(filterLabel(it)) }, s.scanFilter.ordinal, { dialog = null },
        ) { i -> vm.update { it.copy(scanFilter = ScanFilter.entries[i]) } }
        "format" -> ChoiceDialog(
            stringResource(R.string.default_share_format), ExportFormat.entries.map { it.name }, s.exportFormat.ordinal, { dialog = null },
        ) { i -> vm.update { it.copy(exportFormat = ExportFormat.entries[i]) } }
        "size" -> {
            val sizes = listOf(512, 1024, 2048, 4096)
            ChoiceDialog(stringResource(R.string.export_resolution), sizes.map { "$it px" }, sizes.indexOf(s.exportSize).coerceAtLeast(0), { dialog = null }) { i ->
                vm.update { it.copy(exportSize = sizes[i]) }
            }
        }
        "clear" -> AlertDialog(
            onDismissRequest = { dialog = null },
            text = { Text(stringResource(R.string.delete_all_confirm)) },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); dialog = null }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.cancel)) } },
        )
        "about" -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = { Text("Smart Scan Pro – Worldwide") },
            text = { Text(stringResource(R.string.about_text, BuildConfig.VERSION_NAME)) },
            confirmButton = { TextButton(onClick = { dialog = null }) { Text(stringResource(R.string.ok)) } },
        )
    }
}

private fun filterLabel(f: ScanFilter) = when (f) {
    ScanFilter.ALL -> R.string.filter_formats_all
    ScanFilter.QR_ONLY -> R.string.filter_formats_qr
    ScanFilter.BARCODES_ONLY -> R.string.filter_formats_1d
    ScanFilter.CODES_2D -> R.string.filter_formats_2d
}

@Composable
private fun NavRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                items(options.size) { i ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onSelect(i); onDismiss() }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = i == selected, onClick = { onSelect(i); onDismiss() })
                        Text(options[i], style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Reorder and show/hide the home screen tiles. */
@Composable
fun CustomizeHomeScreen(onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel()
    val s by vm.settings.collectAsStateWithLifecycle()
    AppScaffold(
        title = stringResource(R.string.customize_home), onBack = onBack,
        actions = {
            TextButton(onClick = { vm.update { it.copy(homeOrder = HomeTile.entries.toList(), hiddenTiles = emptySet()) } }) { Text(stringResource(R.string.reset)) }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(s.homeOrder, key = { it.name }) { tile ->
                val index = s.homeOrder.indexOf(tile)
                val hidden = tile in s.hiddenTiles
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(Texts.tile(tile)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                            color = if (hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        IconButton(enabled = tile != HomeTile.SETTINGS, onClick = {
                            vm.update { it.copy(hiddenTiles = if (hidden) it.hiddenTiles - tile else it.hiddenTiles + tile) }
                        }) { Icon(if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, stringResource(R.string.show_hide)) }
                        IconButton(enabled = index > 0, onClick = { vm.update { it.copy(homeOrder = it.homeOrder.move(index, index - 1)) } }) {
                            Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.move_up))
                        }
                        IconButton(enabled = index < s.homeOrder.lastIndex, onClick = { vm.update { it.copy(homeOrder = it.homeOrder.move(index, index + 1)) } }) {
                            Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.move_down))
                        }
                    }
                }
            }
        }
    }
}

private fun <T> List<T>.move(from: Int, to: Int): List<T> = toMutableList().apply { add(to, removeAt(from)) }
