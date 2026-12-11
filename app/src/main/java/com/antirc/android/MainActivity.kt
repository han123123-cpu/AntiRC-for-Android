package com.antirc.android

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import com.antirc.android.bridge.ConversationBridge
import com.antirc.android.data.AppRepository
import com.antirc.android.model.ConnectionRecord
import com.antirc.android.ui.screens.ConnectScreen
import com.antirc.android.ui.screens.QRScannerScreen
import com.antirc.android.ui.screens.RemoteWebScreen
import com.antirc.android.ui.theme.AntiRCTheme
import com.antirc.android.ui.theme.isDarkThemeActive
import com.antirc.android.utils.UrlHelper

sealed interface ScreenRoute {
    data object Connect : ScreenRoute
    data object Scanner : ScreenRoute
    data class Remote(val record: ConnectionRecord) : ScreenRoute
}

class MainActivity : ComponentActivity() {
    private lateinit var repository: AppRepository
    private var clipboardHint by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        repository = AppRepository(applicationContext)
        Thread { ConversationBridge.preloadDictionary(applicationContext) }.start()

        setContent {
            var connections by remember { mutableStateOf(repository.loadConnections()) }
            var settings by remember { mutableStateOf(repository.loadSettings()) }
            var route by remember { mutableStateOf<ScreenRoute>(ScreenRoute.Connect) }
            var cachedRemoteRecord by remember { mutableStateOf<ConnectionRecord?>(null) }

            val isDark = isDarkThemeActive(settings.themeMode)
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightIcons = !isDark && route !is ScreenRoute.Scanner
                controller.isAppearanceLightStatusBars = lightIcons
                controller.isAppearanceLightNavigationBars = lightIcons
            }

            LaunchedEffect(settings.keepScreenOn, route) {
                val keepOn = settings.keepScreenOn && route is ScreenRoute.Remote
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            fun openUrl(rawUrl: String) {
                val clean = UrlHelper.sanitizeUrl(rawUrl)
                val record = repository.saveOrUpdateConnection(clean)
                connections = repository.loadConnections()
                cachedRemoteRecord = record
                route = ScreenRoute.Remote(record)
            }

            AntiRCTheme(themeMode = settings.themeMode) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // 保持已连接的 WebView 在后台存活，切回大厅后再次进入同一设备可 0 秒瞬开
                    val activeRemote = cachedRemoteRecord
                    if (activeRemote != null) {
                        key(activeRemote.id) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .zIndex(if (route is ScreenRoute.Remote) 2f else 0f)
                            ) {
                                RemoteWebScreen(
                                    record = activeRemote,
                                    settings = settings,
                                    isActive = route is ScreenRoute.Remote,
                                    onSessionIndexObserved = { index ->
                                        repository.updateSessionIndex(activeRemote.id, index)
                                        connections = repository.loadConnections()
                                    },
                                    onBack = {
                                        connections = repository.loadConnections()
                                        route = ScreenRoute.Connect
                                    }
                                )
                            }
                        }
                    }

                    if (route is ScreenRoute.Connect) {
                        Box(modifier = Modifier.fillMaxSize().zIndex(1f)) {
                            ConnectScreen(
                                connections = connections,
                                settings = settings,
                                clipboardUrl = clipboardHint,
                                onConnectUrl = ::openUrl,
                                onConnectRecord = { rec ->
                                    val updated = repository.saveOrUpdateConnection(rec.url, rec.name)
                                    connections = repository.loadConnections()
                                    cachedRemoteRecord = updated
                                    route = ScreenRoute.Remote(updated)
                                },
                                onDeleteRecord = { id ->
                                    repository.deleteConnection(id)
                                    if (cachedRemoteRecord?.id == id) {
                                        cachedRemoteRecord = null
                                    }
                                    connections = repository.loadConnections()
                                },
                                onRenameRecord = { id, name ->
                                    repository.renameConnection(id, name)
                                    connections = repository.loadConnections()
                                },
                                onOpenScanner = { route = ScreenRoute.Scanner },
                                onUpdateSettings = { newSettings ->
                                    settings = newSettings
                                    repository.saveSettings(newSettings)
                                }
                            )
                        }
                    }

                    if (route is ScreenRoute.Scanner) {
                        Box(modifier = Modifier.fillMaxSize().zIndex(3f)) {
                            QRScannerScreen(
                                onScannedUrl = { scanned ->
                                    if (UrlHelper.isValidUrl(scanned)) {
                                        openUrl(scanned)
                                    } else {
                                        route = ScreenRoute.Connect
                                    }
                                },
                                onBack = { route = ScreenRoute.Connect }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            refreshClipboardHint()
        }
    }

    private fun refreshClipboardHint() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString()
        clipboardHint = UrlHelper.extractRemoteUrlFromClipboard(text)
    }
}
