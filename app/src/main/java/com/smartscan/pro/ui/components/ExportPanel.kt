@file:OptIn(ExperimentalLayoutApi::class)

package com.smartscan.pro.ui.components

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.smartscan.pro.R
import com.smartscan.pro.data.ExportFormat
import com.smartscan.pro.util.ExportItem
import com.smartscan.pro.util.Exporter
import com.smartscan.pro.util.ShareTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Save (PNG/JPG/PDF), save to gallery, share (any app, WhatsApp, Bluetooth, e-mail) and print.
 * [render] produces the HD image(s); it runs off the main thread. [onUsed] is called after every successful action
 * (used to record the code in the history).
 */
@Composable
fun ExportPanel(
    enabled: Boolean,
    namePrefix: String,
    shareFormat: ExportFormat,
    shareText: String?,
    render: () -> List<ExportItem>?,
    onUsed: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<ByteArray?>(null) }

    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    val onCreated: (android.net.Uri?) -> Unit = { uri ->
        val bytes = pending
        pending = null
        if (uri != null && bytes != null) scope.launch {
            val ok = Exporter.writeToUri(context, uri, bytes)
            toast(if (ok) R.string.saved else R.string.error_generic)
            if (ok) onUsed()
        }
    }
    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png"), onCreated)
    val jpgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg"), onCreated)
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), onCreated)

    fun saveFile(format: ExportFormat) = scope.launch {
        val bytes = withContext(Dispatchers.Default) { render()?.let { Exporter.encode(it, format) } } ?: return@launch toast(R.string.error_generic)
        pending = bytes
        val name = Exporter.fileName(namePrefix, format)
        when (format) {
            ExportFormat.PNG -> pngLauncher.launch(name)
            ExportFormat.JPG -> jpgLauncher.launch(name)
            ExportFormat.PDF -> pdfLauncher.launch(name)
        }
    }

    fun gallery() = scope.launch {
        val items = withContext(Dispatchers.Default) { render() } ?: return@launch toast(R.string.error_generic)
        var ok = true
        items.forEach { ok = ok && Exporter.saveToGallery(context, it.bitmap, if (shareFormat == ExportFormat.JPG) ExportFormat.JPG else ExportFormat.PNG, namePrefix) }
        toast(if (ok) R.string.saved_gallery else R.string.error_generic)
        if (ok) onUsed()
    }

    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) gallery() else toast(R.string.permission_storage_denied)
    }

    fun share(target: ShareTarget) = scope.launch {
        val files = withContext(Dispatchers.Default) {
            val items = render() ?: return@withContext null
            if (shareFormat == ExportFormat.PDF || items.size > 1 && shareFormat == ExportFormat.PDF) {
                listOf(Exporter.fileName(namePrefix, ExportFormat.PDF) to Exporter.encode(items, ExportFormat.PDF))
            } else {
                items.mapIndexed { i, it -> Exporter.fileName(namePrefix + if (items.size > 1) "_${i + 1}" else "", shareFormat) to Exporter.encode(listOf(it), shareFormat) }
            }
        } ?: return@launch toast(R.string.error_generic)
        runCatching { Exporter.shareFiles(context, files, shareFormat.mime, target, shareText) }
            .onSuccess { onUsed() }
            .onFailure { toast(R.string.no_app_found) }
    }

    fun print() = scope.launch {
        val bitmap = withContext(Dispatchers.Default) {
            render()?.let { items -> if (items.size == 1) items.first().bitmap else Exporter.sheet(items) }
        } ?: return@launch toast(R.string.error_generic)
        runCatching { Exporter.print(context, bitmap, namePrefix) }.onSuccess { onUsed() }.onFailure { toast(R.string.error_generic) }
    }

    SectionCard(title = stringResource(R.string.export_share)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { saveFile(ExportFormat.PNG) }, enabled = enabled) {
                Icon(Icons.Rounded.Image, null, Modifier.size(18.dp)); Text("  PNG")
            }
            FilledTonalButton(onClick = { saveFile(ExportFormat.JPG) }, enabled = enabled) {
                Icon(Icons.Rounded.Save, null, Modifier.size(18.dp)); Text("  JPG")
            }
            FilledTonalButton(onClick = { saveFile(ExportFormat.PDF) }, enabled = enabled) {
                Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(18.dp)); Text("  PDF")
            }
            OutlinedButton(onClick = {
                if (Exporter.needsStoragePermission(context)) storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else gallery()
            }, enabled = enabled) {
                Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.save_gallery))
            }
            OutlinedButton(onClick = { print() }, enabled = enabled) {
                Icon(Icons.Rounded.Print, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.print))
            }
        }
        ShareButtons(enabled) { share(it) }
    }
}

/** Main "Share" button plus quick WhatsApp / Bluetooth / e-mail targets. */
@Composable
fun ShareButtons(enabled: Boolean, onShare: (ShareTarget) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { onShare(ShareTarget.ANY) }, enabled = enabled) {
            Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.share))
        }
        OutlinedButton(onClick = { onShare(ShareTarget.WHATSAPP) }, enabled = enabled) {
            Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(18.dp)); Text("  WhatsApp")
        }
        Box {
            OutlinedButton(onClick = { menu = true }, enabled = enabled) { Text(stringResource(R.string.more_share)) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Bluetooth") }, leadingIcon = { Icon(Icons.Rounded.Bluetooth, null) },
                    onClick = { menu = false; onShare(ShareTarget.BLUETOOTH) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.email)) }, leadingIcon = { Icon(Icons.Rounded.Email, null) },
                    onClick = { menu = false; onShare(ShareTarget.EMAIL) },
                )
            }
        }
    }
}
