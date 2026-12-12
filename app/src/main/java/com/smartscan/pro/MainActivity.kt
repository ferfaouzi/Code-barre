package com.smartscan.pro

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smartscan.pro.data.AppSettings
import com.smartscan.pro.ui.AppNavHost
import com.smartscan.pro.ui.theme.SmartScanTheme

/** Something the launcher shortcut or another app asked us to open. */
sealed interface LaunchRequest {
    data object Scan : LaunchRequest
    data object CreateQr : LaunchRequest
    data class ScanImage(val uri: Uri) : LaunchRequest
}

class MainActivity : AppCompatActivity() {

    private var launchRequest by mutableStateOf<LaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) launchRequest = parse(intent)
        val settingsFlow = application.container.settings.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            SmartScanTheme(settings) {
                AppNavHost(
                    settings = settings,
                    launchRequest = launchRequest,
                    onLaunchHandled = { launchRequest = null },
                    showIntro = savedInstanceState == null,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        parse(intent)?.let { launchRequest = it }
    }

    private fun parse(intent: Intent?): LaunchRequest? = if (intent == null) null else when (intent.action) {
        ACTION_SCAN -> LaunchRequest.Scan
        ACTION_CREATE_QR -> LaunchRequest.CreateQr
        Intent.ACTION_SEND -> {
            val uri = if (Build.VERSION.SDK_INT >= 33) {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            uri?.let { LaunchRequest.ScanImage(it) }
        }
        else -> null
    }

    companion object {
        const val ACTION_SCAN = "com.smartscan.pro.SCAN"
        const val ACTION_CREATE_QR = "com.smartscan.pro.CREATE_QR"
    }
}
