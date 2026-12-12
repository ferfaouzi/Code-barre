package com.smartscan.pro.ui

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartscan.core.CodeFormat
import com.smartscan.core.QrType
import com.smartscan.pro.LaunchRequest
import com.smartscan.pro.R
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.data.HomeTile
import com.smartscan.pro.ui.generator.BarcodeGeneratorScreen
import com.smartscan.pro.ui.generator.BatchScreen
import com.smartscan.pro.ui.generator.MoreFormatsScreen
import com.smartscan.pro.ui.generator.QuickGeneratorScreen
import com.smartscan.pro.ui.history.HistoryDetailScreen
import com.smartscan.pro.ui.history.HistoryScreen
import com.smartscan.pro.ui.home.HomeScreen
import com.smartscan.pro.ui.qr.QrGeneratorScreen
import com.smartscan.pro.ui.scan.ScannerScreen
import com.smartscan.pro.ui.settings.CustomizeHomeScreen
import com.smartscan.pro.ui.settings.SettingsScreen
import com.smartscan.pro.ui.theme.BrandBlueDark
import com.smartscan.pro.ui.theme.BrandSky
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val SCAN = "scan?image={image}"
    const val BARCODE = "barcode?format={format}"
    const val QR = "qr?type={type}"
    const val QUICK = "quick"
    const val MORE = "more"
    const val BATCH = "batch?format={format}"
    const val HISTORY = "history"
    const val DETAIL = "history/{id}"
    const val SETTINGS = "settings"
    const val CUSTOMIZE = "customize"

    fun scan(image: Uri? = null) = "scan?image=" + (image?.let { Uri.encode(it.toString()) } ?: "")
    fun barcode(f: CodeFormat? = null) = "barcode?format=" + (f?.name ?: "")
    fun qr(t: QrType? = null) = "qr?type=" + (t?.name ?: "")
    fun batch(f: CodeFormat? = null) = "batch?format=" + (f?.name ?: "")
    fun detail(id: Long) = "history/$id"
}

@Composable
fun AppNavHost(settings: AppSettings, launchRequest: LaunchRequest?, onLaunchHandled: () -> Unit, showIntro: Boolean) {
    val nav = rememberNavController()
    var introDone by rememberSaveable { mutableStateOf(!showIntro) }

    LaunchedEffect(launchRequest) {
        when (launchRequest) {
            LaunchRequest.Scan -> nav.navigate(Routes.scan())
            LaunchRequest.CreateQr -> nav.navigate(Routes.qr())
            is LaunchRequest.ScanImage -> nav.navigate(Routes.scan(launchRequest.uri))
            null -> return@LaunchedEffect
        }
        onLaunchHandled()
    }

    val stringArg = { name: String -> navArgument(name) { type = NavType.StringType; defaultValue = "" } }
    val back: () -> Unit = { nav.popBackStack() }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            enterTransition = { slideInHorizontally(tween(280)) { it / 6 } + fadeIn(tween(280)) },
            exitTransition = { fadeOut(tween(200)) },
            popEnterTransition = { fadeIn(tween(250)) },
            popExitTransition = { slideOutHorizontally(tween(250)) { it / 6 } + fadeOut(tween(250)) },
        ) {
            composable(Routes.HOME) {
                HomeScreen(settings) { tile ->
                    when (tile) {
                        HomeTile.SCAN -> nav.navigate(Routes.scan())
                        HomeTile.CREATE_BARCODE -> nav.navigate(Routes.barcode())
                        HomeTile.CREATE_QR -> nav.navigate(Routes.qr())
                        HomeTile.HISTORY -> nav.navigate(Routes.HISTORY)
                        HomeTile.QUICK -> nav.navigate(Routes.QUICK)
                        HomeTile.MORE_FORMATS -> nav.navigate(Routes.MORE)
                        HomeTile.BATCH -> nav.navigate(Routes.batch())
                        HomeTile.SETTINGS -> nav.navigate(Routes.SETTINGS)
                    }
                }
            }
            composable(Routes.SCAN, arguments = listOf(stringArg("image"))) { entry ->
                val image = entry.arguments?.getString("image")?.takeIf { it.isNotEmpty() }?.let { Uri.parse(Uri.decode(it)) }
                ScannerScreen(initialImage = image, onBack = back, onHistory = { nav.navigate(Routes.HISTORY) })
            }
            composable(Routes.BARCODE, arguments = listOf(stringArg("format"))) { entry ->
                BarcodeGeneratorScreen(
                    initialFormat = CodeFormat.fromName(entry.arguments?.getString("format")),
                    onBack = back,
                    onBatch = { nav.navigate(Routes.batch(it)) },
                )
            }
            composable(Routes.QR, arguments = listOf(stringArg("type"))) { entry ->
                val t = entry.arguments?.getString("type")?.let { n -> QrType.entries.firstOrNull { it.name == n } }
                QrGeneratorScreen(initialType = t, onBack = back)
            }
            composable(Routes.QUICK) { QuickGeneratorScreen(onBack = back) }
            composable(Routes.MORE) {
                MoreFormatsScreen(
                    onBack = back,
                    onFormat = { f -> if (f == CodeFormat.QR_CODE) nav.navigate(Routes.qr()) else nav.navigate(Routes.barcode(f)) },
                    onBatch = { nav.navigate(Routes.batch()) },
                )
            }
            composable(Routes.BATCH, arguments = listOf(stringArg("format"))) { entry ->
                BatchScreen(initialFormat = CodeFormat.fromName(entry.arguments?.getString("format")), onBack = back)
            }
            composable(Routes.HISTORY) { HistoryScreen(onBack = back, onOpen = { nav.navigate(Routes.detail(it)) }) }
            composable(Routes.DETAIL, arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                HistoryDetailScreen(id = entry.arguments?.getLong("id") ?: 0L, onBack = back)
            }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = back, onCustomizeHome = { nav.navigate(Routes.CUSTOMIZE) }) }
            composable(Routes.CUSTOMIZE) { CustomizeHomeScreen(onBack = back) }
        }

        AnimatedVisibility(
            visible = !introDone && settings.showIntro,
            enter = fadeIn(tween(0)),
            exit = fadeOut(tween(350)) + scaleOut(tween(350), targetScale = 1.1f),
        ) {
            IntroScreen(onFinished = { introDone = true })
        }
    }
}

/** Animated in-app splash: logo pops in, scan line sweeps, title fades in. */
@Composable
fun IntroScreen(onFinished: () -> Unit) {
    val logo = remember { Animatable(0.6f) }
    val line = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { logo.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        launch { line.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
        launch { delay(250); text.animateTo(1f, tween(400)) }
        delay(1000)
        onFinished()
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier.size(128.dp).graphicsLayer { scaleX = logo.value; scaleY = logo.value }
                    .clip(RoundedCornerShape(38.dp)).background(Brush.linearGradient(listOf(BrandSky, BrandBlueDark))),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_launcher_monochrome), null, Modifier.size(170.dp))
                Box(
                    Modifier.size(width = 70.dp, height = 3.dp)
                        .graphicsLayer { translationY = (line.value - 0.5f) * 110f }
                        .background(androidx.compose.ui.graphics.Color(0xFF7FD8FF)),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "SMART SCAN PRO", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
                modifier = Modifier.graphicsLayer { alpha = text.value; translationY = (1 - text.value) * 20f },
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                stringResource(R.string.tagline), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.graphicsLayer { alpha = text.value },
            )
        }
    }
}
