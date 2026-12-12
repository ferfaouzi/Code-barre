@file:OptIn(ExperimentalMaterial3Api::class)

package com.smartscan.pro.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.smartscan.core.LinkSafety
import com.smartscan.core.ParsedContent
import com.smartscan.core.ContentParser
import com.smartscan.core.RiskLevel
import com.smartscan.pro.R
import com.smartscan.pro.ui.result.ResultContent
import com.smartscan.pro.util.Actions
import com.smartscan.pro.util.Exporter
import com.smartscan.pro.util.ScanFeedback
import com.smartscan.pro.util.ScanFormats
import java.util.concurrent.Executors

@Composable
fun ScannerScreen(initialImage: Uri?, onBack: () -> Unit, onHistory: () -> Unit) {
    val context = LocalContext.current
    val vm: ScannerViewModel = viewModel()
    val settings = vm.settings
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var askedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted; askedOnce = true
    }
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { vm.scanImage(it) } }
    val feedback = remember { ScanFeedback(context) }
    DisposableEffect(Unit) { onDispose { feedback.release() } }

    LaunchedEffect(Unit) {
        if (initialImage != null) vm.scanImage(initialImage)
        else if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    LaunchedEffect(vm) {
        vm.events.collect { e ->
            when (e) {
                is ScanEvent.Detected -> {
                    feedback.play(vm.settings.beep, vm.settings.vibrate)
                    if (vm.settings.autoCopy) Actions.copy(context, e.result.text, toast = false)
                    if (e.single && vm.settings.autoOpenSafeLinks) {
                        val p = ContentParser.parse(e.result.text)
                        if (p is ParsedContent.Url && LinkSafety.analyze(p.url).level == RiskLevel.SAFE) Actions.openUrl(context, p.url)
                    }
                }
                ScanEvent.NothingFound -> Toast.makeText(context, R.string.no_code_in_image, Toast.LENGTH_LONG).show()
            }
        }
    }

    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    var torch by remember { mutableStateOf(false) }
    var zoom by remember { mutableFloatStateOf(0f) }
    var front by remember { mutableStateOf(false) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var showBatchList by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasPermission) {
            CameraPreview(
                front = front,
                highRes = settings.highResolution,
                filter = settings.scanFilter,
                onCamera = { c -> camera = c; torch = false; zoom = 0f },
                onCodes = { vm.onCodes(it) },
                previewView = previewView,
            )
            ScanOverlay(batch = vm.batchMode)
            // Pinch to zoom, tap to focus.
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(camera) {
                        detectTransformGestures { _, _, factor, _ ->
                            val cam = camera ?: return@detectTransformGestures
                            val z = cam.cameraInfo.zoomState.value ?: return@detectTransformGestures
                            if (factor == 1f) return@detectTransformGestures
                            val ratio = (z.zoomRatio * factor).coerceIn(z.minZoomRatio, z.maxZoomRatio)
                            cam.cameraControl.setZoomRatio(ratio)
                            val span = (z.maxZoomRatio - z.minZoomRatio).coerceAtLeast(0.01f)
                            zoom = ((ratio - z.minZoomRatio) / span).coerceIn(0f, 1f)
                        }
                    }
                    .pointerInput(camera) {
                        detectTapGestures { offset ->
                            val point = previewView.meteringPointFactory.createPoint(offset.x, offset.y)
                            camera?.cameraControl?.startFocusAndMetering(FocusMeteringAction.Builder(point).build())
                        }
                    },
            )
        } else {
            PermissionRequest(
                permanentlyDenied = askedOnce,
                onRequest = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onSettings = { Actions.openAppSettings(context) },
                onGallery = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            )
        }

        // Top bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIcon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), onClick = onBack)
            Spacer(Modifier.weight(1f))
            if (hasPermission) {
                if (camera?.cameraInfo?.hasFlashUnit() == true) {
                    RoundIcon(if (torch) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, stringResource(R.string.flash), active = torch) {
                        torch = !torch; camera?.cameraControl?.enableTorch(torch)
                    }
                }
                RoundIcon(Icons.Rounded.Cameraswitch, stringResource(R.string.switch_camera)) { front = !front }
            }
            RoundIcon(Icons.Rounded.DynamicFeed, stringResource(R.string.batch_scan), active = vm.batchMode) {
                vm.batchMode = !vm.batchMode
                Toast.makeText(context, if (vm.batchMode) R.string.batch_on else R.string.batch_off, Toast.LENGTH_SHORT).show()
            }
        }

        // Bottom controls
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(if (vm.batchMode) R.string.scan_hint_batch else R.string.scan_hint),
                color = Color.White, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 14.dp, vertical = 6.dp),
            )
            if (hasPermission) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.widthIn(max = 480.dp)) {
                Text("1×", color = Color.White)
                Slider(
                    value = zoom,
                    onValueChange = { zoom = it; camera?.cameraControl?.setLinearZoom(it) },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.3f)),
                )
                Text(stringResource(R.string.zoom), color = Color.White)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp)); Text("  " + stringResource(if (vm.galleryBusy) R.string.analyzing else R.string.from_gallery))
                }
                if (vm.batchMode) {
                    BadgedBox(badge = { if (vm.batch.isNotEmpty()) Badge { Text("${vm.batch.size}") } }) {
                        Button(onClick = { showBatchList = true }) { Text(stringResource(R.string.batch_results)) }
                    }
                } else {
                    OutlinedButton(onClick = onHistory) { Text(stringResource(R.string.menu_history), color = Color.White) }
                }
            }
        }
    }

    // Single result sheet
    vm.current?.let { r ->
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { vm.current = null }, sheetState = sheet) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.scan_result), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                ResultContent(raw = r.text, format = r.format, safeLinkCheck = settings.safeLinkCheck)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { vm.current = null }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.scan_again))
                }
            }
        }
    }

    // Batch list or several codes found in one picture
    val listItems = vm.galleryResults ?: if (showBatchList) vm.batch.toList() else null
    if (listItems != null) {
        ModalBottomSheet(onDismissRequest = { showBatchList = false; vm.galleryResults = null }) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text(stringResource(R.string.codes_found, listItems.size), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { Actions.copy(context, listItems.joinToString("\n") { it.text }) }) {
                        Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.copy_all))
                    }
                    FilledTonalButton(onClick = { Exporter.shareText(context, listItems.joinToString("\n") { it.text }) }) {
                        Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.share))
                    }
                    if (vm.galleryResults == null) IconButton(onClick = { vm.batch.clear() }) { Icon(Icons.Rounded.DeleteSweep, stringResource(R.string.clear)) }
                }
                LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    items(listItems) { r ->
                        var open by remember { mutableStateOf(false) }
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).padding(vertical = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(r.text, maxLines = if (open) 20 else 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                                    Text(ScanFormats.label(r.format), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { open = !open }) { Icon(Icons.Rounded.DynamicFeed, null) }
                            }
                            if (open) ResultContent(r.text, r.format, settings.safeLinkCheck, Modifier.padding(top = 8.dp))
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.padding(4.dp).size(46.dp),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (active) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.45f),
            contentColor = Color.White,
        ),
    ) { Icon(icon, label) }
}

@Composable
private fun CameraPreview(
    front: Boolean,
    highRes: Boolean,
    filter: com.smartscan.pro.data.ScanFilter,
    onCamera: (Camera) -> Unit,
    onCodes: (List<com.smartscan.pro.util.ScanResult>) -> Unit,
    previewView: PreviewView,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(front, highRes, filter) {
        val analyzer = BarcodeAnalyzer(filter) { codes -> ContextCompat.getMainExecutor(context).execute { onCodes(codes) } }
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var provider: ProcessCameraProvider? = null
        providerFuture.addListener({
            val p = runCatching { providerFuture.get() }.getOrNull() ?: return@addListener
            provider = p
            val target = if (highRes) Size(1920, 1080) else Size(1280, 720)
            val selector = ResolutionSelector.Builder()
                .setResolutionStrategy(ResolutionStrategy(target, ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                .build()
            val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(selector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(executor, analyzer) }
            val cameraSelector = if (front && runCatching { p.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false)) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            runCatching {
                p.unbindAll()
                val cam = p.bindToLifecycle(lifecycleOwner, cameraSelector, preview, analysis)
                onCamera(cam)
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { provider?.unbindAll() }
            analyzer.close()
        }
    }
    DisposableEffect(Unit) { onDispose { executor.shutdown() } }

    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

@Composable
private fun ScanOverlay(batch: Boolean) {
    val transition = rememberInfiniteTransition(label = "scan")
    val progress by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "line",
    )
    val accent = if (batch) Color(0xFF00E1A0) else Color(0xFF4D9BFF)
    Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val side = minOf(size.width * 0.72f, size.height * 0.45f, 900f)
        val w = side
        val h = side * 0.82f
        val left = (size.width - w) / 2
        val top = (size.height - h) / 2 - size.height * 0.04f
        drawRect(Color.Black.copy(alpha = 0.5f))
        drawRoundRect(Color.Transparent, Offset(left, top), GSize(w, h), CornerRadius(36f, 36f), blendMode = BlendMode.Clear)
        val len = side * 0.16f
        val stroke = Stroke(width = 10f, cap = StrokeCap.Round)
        val r = 36f
        // Four corners
        listOf(
            Triple(left, top, 0), Triple(left + w, top, 1), Triple(left, top + h, 2), Triple(left + w, top + h, 3),
        ).forEach { (x, y, i) ->
            val dx = if (i % 2 == 0) 1 else -1
            val dy = if (i < 2) 1 else -1
            drawLine(accent, Offset(x + dx * r * 0.3f, y), Offset(x + dx * len, y), strokeWidth = stroke.width, cap = StrokeCap.Round)
            drawLine(accent, Offset(x, y + dy * r * 0.3f), Offset(x, y + dy * len), strokeWidth = stroke.width, cap = StrokeCap.Round)
        }
        val y = top + 20f + (h - 40f) * progress
        drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, accent.copy(alpha = 0.55f), Color.Transparent), startY = y - 30f, endY = y + 30f),
            topLeft = Offset(left + 24f, y - 30f), size = GSize(w - 48f, 60f),
        )
        drawLine(accent, Offset(left + 24f, y), Offset(left + w - 24f, y), strokeWidth = 4f, cap = StrokeCap.Round)
    }
}

@Composable
private fun PermissionRequest(permanentlyDenied: Boolean, onRequest: () -> Unit, onSettings: () -> Unit, onGallery: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CameraAlt, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.camera_permission_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.camera_permission_body), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.allow_camera)) }
        if (permanentlyDenied) OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.open_settings)) }
        OutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp)); Text("  " + stringResource(R.string.from_gallery))
        }
    }
}
