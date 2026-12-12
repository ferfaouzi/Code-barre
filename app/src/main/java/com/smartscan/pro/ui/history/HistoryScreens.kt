@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalCoroutinesApi::class)

package com.smartscan.pro.ui.history

import android.app.Application
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.core.BarcodeEncoder
import com.smartscan.core.CodeFormat
import com.smartscan.core.Csv
import com.smartscan.core.Validator
import com.smartscan.pro.R
import com.smartscan.pro.container
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HistoryEntity
import com.smartscan.pro.data.HistoryFilter
import com.smartscan.pro.render.CodeRenderer
import com.smartscan.pro.render.CodeStyle
import com.smartscan.pro.render.QrRenderer
import com.smartscan.pro.render.QrStyle
import com.smartscan.pro.ui.Texts
import com.smartscan.pro.ui.components.AppScaffold
import com.smartscan.pro.ui.components.CodePreview
import com.smartscan.pro.ui.components.ExportPanel
import com.smartscan.pro.ui.components.IconBadge
import com.smartscan.pro.ui.components.ScrollColumn
import com.smartscan.pro.ui.components.SectionCard
import com.smartscan.pro.ui.result.ResultContent
import com.smartscan.pro.util.Actions
import com.smartscan.pro.util.ExportItem
import com.smartscan.pro.util.Exporter
import com.smartscan.pro.util.ScanFormats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.container.history
    val query = MutableStateFlow("")
    val filter = MutableStateFlow(HistoryFilter.ALL)

    val items = combine(query, filter) { q, f -> q to f }
        .flatMapLatest { (q, f) -> repo.observe(q, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings = app.container.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun toggleFavorite(item: HistoryEntity) = viewModelScope.launch { repo.setFavorite(item.id, !item.favorite) }
    fun delete(ids: Collection<Long>) = viewModelScope.launch { repo.delete(ids) }
    fun deleteAll() = viewModelScope.launch { repo.deleteAll() }

    fun observe(id: Long) = repo.observeById(id)

    /** CSV or PDF of the given entries (or of the whole history). */
    suspend fun export(ids: Set<Long>, pdf: Boolean, labels: ExportLabels): ByteArray = withContext(Dispatchers.Default) {
        val list = if (ids.isEmpty()) repo.all() else repo.byIds(ids)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val rows = list.map {
            listOf(
                df.format(Date(it.createdAt)),
                if (it.isScan) labels.scan else labels.created,
                ScanFormats.label(it.format),
                labels.type(it.contentType),
                it.content,
                if (it.favorite) "★" else "",
            )
        }
        val header = listOf(labels.date, labels.kind, labels.format, labels.contentType, labels.content, labels.favorite)
        if (pdf) Exporter.textTablePdf("Smart Scan Pro – ${labels.title}", header, rows, listOf(1.3f, 0.8f, 0.9f, 0.8f, 4.5f, 0.4f))
        else Csv.build(header, rows).toByteArray(Charsets.UTF_8)
    }
}

class ExportLabels(
    val title: String, val date: String, val kind: String, val format: String, val contentType: String,
    val content: String, val favorite: String, val scan: String, val created: String, val type: (String) -> String,
)

@Composable
private fun rememberExportLabels(): ExportLabels {
    val context = LocalContext.current
    return ExportLabels(
        title = stringResource(R.string.menu_history), date = stringResource(R.string.col_date), kind = stringResource(R.string.col_kind),
        format = stringResource(R.string.format), contentType = stringResource(R.string.col_type), content = stringResource(R.string.content),
        favorite = stringResource(R.string.favorites), scan = stringResource(R.string.scanned), created = stringResource(R.string.created),
        type = { key -> context.getString(Texts.contentType(key)) },
    )
}

@Composable
fun HistoryScreen(onBack: () -> Unit, onOpen: (Long) -> Unit) {
    val vm: HistoryViewModel = viewModel()
    val context = LocalContext.current
    val items by vm.items.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val filter by vm.filter.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var menu by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val labels = rememberExportLabels()
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    val write: (android.net.Uri?) -> Unit = { uri ->
        val b = pending; pending = null
        if (uri != null && b != null) scope.launch {
            val ok = Exporter.writeToUri(context, uri, b)
            Toast.makeText(context, if (ok) R.string.saved else R.string.error_generic, Toast.LENGTH_SHORT).show()
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), write)
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf"), write)
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    fun export(pdf: Boolean) = scope.launch {
        pending = vm.export(selected, pdf, labels)
        if (pdf) pdfLauncher.launch("SmartScan_history_$stamp.pdf") else csvLauncher.launch("SmartScan_history_$stamp.csv")
    }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    AppScaffold(
        title = if (selecting) stringResource(R.string.selected_count, selected.size) else stringResource(R.string.menu_history),
        onBack = if (selecting) ({ selected = emptySet() }) else onBack,
        actions = {
            if (selecting) {
                IconButton(onClick = { selected = items.map { it.id }.toSet() }) { Icon(Icons.Rounded.SelectAll, stringResource(R.string.select_all)) }
                IconButton(onClick = {
                    val text = items.filter { it.id in selected }.joinToString("\n") { it.content }
                    Exporter.shareText(context, text)
                }) { Icon(Icons.Rounded.Share, stringResource(R.string.share)) }
                IconButton(onClick = { confirmDeleteSelected = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.export_csv)) }, onClick = { menu = false; export(false) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.export_pdf)) }, onClick = { menu = false; export(true) })
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_all), color = MaterialTheme.colorScheme.error) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteForever, null, tint = MaterialTheme.colorScheme.error) },
                        onClick = { menu = false; confirmDeleteAll = true },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 840.dp).padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { vm.query.value = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { vm.query.value = "" }) { Icon(Icons.Rounded.Close, null) } },
                    placeholder = { Text(stringResource(R.string.search_history)) },
                    singleLine = true, shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    val filters = listOf(
                        HistoryFilter.ALL to R.string.filter_all, HistoryFilter.SCANS to R.string.filter_scans,
                        HistoryFilter.CREATED to R.string.filter_created, HistoryFilter.FAVORITES to R.string.favorites,
                    )
                    items(filters) { (f, label) ->
                        FilterChip(selected = filter == f, onClick = { vm.filter.value = f }, label = { Text(stringResource(label)) })
                    }
                }
            }
            if (items.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBadge(Icons.Rounded.History, size = 72.dp)
                    Spacer(Modifier.size(12.dp))
                    Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    Modifier.widthIn(max = 840.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        HistoryRow(
                            item = item,
                            selected = item.id in selected,
                            onClick = {
                                if (selecting) selected = if (item.id in selected) selected - item.id else selected + item.id
                                else onOpen(item.id)
                            },
                            onLongClick = { selected = selected + item.id },
                            onFavorite = { vm.toggleFavorite(item) },
                            onCopy = { Actions.copy(context, item.content) },
                            onShare = { Exporter.shareText(context, item.content) },
                            onDelete = { vm.delete(listOf(item.id)) },
                        )
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) ConfirmDialog(stringResource(R.string.delete_all_confirm), { confirmDeleteAll = false }) { vm.deleteAll(); confirmDeleteAll = false }
    if (confirmDeleteSelected) ConfirmDialog(stringResource(R.string.delete_selected_confirm, selected.size), { confirmDeleteSelected = false }) {
        vm.delete(selected); selected = emptySet(); confirmDeleteSelected = false
    }
}

@Composable
private fun ConfirmDialog(text: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.DeleteForever, null) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun HistoryRow(
    item: HistoryEntity, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit,
    onFavorite: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit, onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
            else IconBadge(if (item.isScan) Icons.Rounded.QrCodeScanner else Icons.Rounded.QrCode2)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.content, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                val date = DateFormat.getMediumDateFormat(context).format(Date(item.createdAt)) + " " + DateFormat.getTimeFormat(context).format(Date(item.createdAt))
                Text(
                    "${ScanFormats.label(item.format)} · ${stringResource(Texts.contentType(item.contentType))} · $date",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(if (item.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(R.string.favorite), tint = if (item.favorite) Color(0xFFF5B400) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, null) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.copy)) }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { menu = false; onCopy() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.share)) }, leadingIcon = { Icon(Icons.Rounded.Share, null) }, onClick = { menu = false; onShare() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

/** Renders the stored entry as an image again (scanned codes too), when the format can be generated. */
private fun regenerate(item: HistoryEntity, width: Int): Bitmap? = runCatching {
    if (item.format == "QR_CODE") return@runCatching QrRenderer.render(item.content, QrStyle(), width)
    val format = CodeFormat.fromName(item.format) ?: return@runCatching null
    val v = Validator.validate(format, item.content)
    if (!v.isUsable) null else CodeRenderer.render(BarcodeEncoder.encode(format, v.normalized), CodeStyle(quietZone = if (format.is2D) 4 else 10), width)
}.getOrNull()

@Composable
fun HistoryDetailScreen(id: Long, onBack: () -> Unit) {
    val vm: HistoryViewModel = viewModel()
    val flow = remember(id) { vm.observe(id) }
    val item by flow.collectAsStateWithLifecycle(initialValue = null)
    val settings by vm.settings.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf(false) }
    AppScaffold(
        title = stringResource(if (item?.isScan == true) R.string.scanned else R.string.created),
        onBack = onBack,
        actions = {
            item?.let { it ->
                IconButton(onClick = { vm.toggleFavorite(it) }) {
                    Icon(if (it.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder, stringResource(R.string.favorite), tint = if (it.favorite) Color(0xFFF5B400) else MaterialTheme.colorScheme.onSurface)
                }
                IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
            }
        },
    ) { padding ->
        val current = item ?: return@AppScaffold
        val preview = remember(current.content, current.format) { regenerate(current, 800) }
        ScrollColumn(padding) {
            if (preview != null) CodePreview(preview, null, square = current.format == "QR_CODE" || CodeFormat.fromName(current.format)?.is2D == true)
            SectionCard {
                val context = LocalContext.current
                Text(
                    DateFormat.getLongDateFormat(context).format(Date(current.createdAt)) + " · " + DateFormat.getTimeFormat(context).format(Date(current.createdAt)),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ResultContent(current.content, current.format, settings.safeLinkCheck)
            }
            if (preview != null) ExportPanel(
                enabled = true,
                namePrefix = ScanFormats.label(current.format),
                shareFormat = settings.exportFormat,
                shareText = null,
                render = { regenerate(current, settings.exportSize.coerceAtLeast(1024))?.let { listOf(ExportItem(it, current.content.take(300))) } },
                onUsed = {},
            )
            Spacer(Modifier.size(8.dp))
        }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.delete_selected_confirm, 1), { confirm = false }) {
        item?.let { vm.delete(listOf(it.id)) }; confirm = false; onBack()
    }
}

@Suppress("unused")
private fun Modifier.bg(c: Color) = this.background(c)
