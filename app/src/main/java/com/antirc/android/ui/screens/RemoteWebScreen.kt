package com.antirc.android.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.antirc.android.R
import com.antirc.android.bridge.ConversationBridge
import com.antirc.android.model.AppSettings
import com.antirc.android.model.ConnectionRecord
import com.antirc.android.model.ConversationSnapshot
import com.antirc.android.ui.theme.isDarkThemeActive
import com.antirc.android.utils.UrlHelper
import java.util.Locale

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RemoteWebScreen(
    record: ConnectionRecord,
    settings: AppSettings,
    isActive: Boolean = true,
    onSessionIndexObserved: (String) -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isLightTheme = !isDarkThemeActive(settings.themeMode)
    val isChineseLocale = remember { Locale.getDefault().language == "zh" }
    val targetUrl = remember(record.id, record.url, record.googleSessionIndex) {
        UrlHelper.prepareConnectionUrl(record.url, record.googleSessionIndex)
    }

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentPageUrl by remember { mutableStateOf(targetUrl) }
    var isLoading by remember { mutableStateOf(true) }
    var nativeMode by remember { mutableStateOf(false) }
    var snapshot by remember { mutableStateOf(ConversationSnapshot()) }
    var draftText by remember { mutableStateOf("") }

    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        pendingFileCallback?.onReceiveValue(uris.toTypedArray())
        pendingFileCallback = null
    }

    BackHandler(enabled = isActive) {
        val wv = webViewRef
        if (nativeMode) {
            nativeMode = false
        } else if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    LaunchedEffect(isLightTheme, webViewRef) {
        webViewRef?.evaluateJavascript(
            ConversationBridge.buildWebAppearanceScript(isLightTheme),
            null
        )
    }

    fun ensureZhInjected(view: WebView?, url: String?) {
        if (!isChineseLocale) return
        val wv = view ?: return
        if (url != null && url.contains("accounts.google.com")) return
        wv.evaluateJavascript(ConversationBridge.ZH_TRANSLATOR_ENGINE_SCRIPT, null)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(snapshot.messages.size) {
        if (snapshot.messages.isNotEmpty()) {
            listState.animateScrollToItem(snapshot.messages.size - 1)
        }
    }

    Scaffold(
        containerColor = colors.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back), tint = colors.onSurface)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        snapshot.title.ifBlank { record.name },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        when {
                            isLoading -> stringResource(R.string.connecting)
                            snapshot.isGenerating -> stringResource(R.string.agent_running)
                            snapshot.status == "login" -> stringResource(R.string.google_login_needed)
                            snapshot.status == "ready" -> stringResource(R.string.session_ready, snapshot.messages.size)
                            currentPageUrl.contains("accounts.google.com") -> stringResource(R.string.google_login_needed)
                            else -> currentPageUrl
                        },
                        fontSize = 11.sp,
                        color = if (snapshot.isGenerating) colors.secondary else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { nativeMode = !nativeMode }) {
                    Icon(
                        if (nativeMode) Icons.Default.Language else Icons.Default.ChatBubbleOutline,
                        contentDescription = stringResource(
                            if (nativeMode) R.string.switch_to_web else R.string.switch_to_native
                        ),
                        tint = if (nativeMode) colors.secondary else colors.onSurface
                    )
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.refresh), tint = colors.onSurface)
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
        ) {
            val bgArgb = colors.background.toArgb()
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val appSettings = settings
                    WebView(ctx).apply {
                        val webView = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        setBackgroundColor(bgArgb)

                        this.settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportMultipleWindows(false)
                            javaScriptCanOpenWindowsAutomatically = true
                            userAgentString = UrlHelper.buildSafeUserAgent(
                                userAgentString,
                                appSettings.desktopUserAgent
                            )
                        }

                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(webView, true)
                        }

                        val bridge = ConversationBridge(
                            context = ctx.applicationContext,
                            onSnapshotUpdated = { newSnap ->
                                post { snapshot = newSnap }
                            }
                        )
                        addJavascriptInterface(bridge, ConversationBridge.JS_INTERFACE_NAME)

                        if (isChineseLocale && WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                            WebViewCompat.addDocumentStartJavaScript(
                                webView,
                                ConversationBridge.ZH_TRANSLATOR_ENGINE_SCRIPT,
                                setOf("*")
                            )
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                isLoading = true
                                if (!url.isNullOrBlank()) currentPageUrl = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                isLoading = false
                                if (!url.isNullOrBlank()) currentPageUrl = url
                                view?.evaluateJavascript(ConversationBridge.OBSERVER_SCRIPT, null)
                                view?.evaluateJavascript(
                                    ConversationBridge.buildWebAppearanceScript(isLightTheme),
                                    null
                                )
                                ensureZhInjected(view, url)
                                url?.let {
                                    UrlHelper.extractGoogleSessionIndex(it)?.let(onSessionIndexObserved)
                                }
                            }

                            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                if (!url.isNullOrBlank()) currentPageUrl = url
                                view?.evaluateJavascript(ConversationBridge.OBSERVER_SCRIPT, null)
                                view?.evaluateJavascript(
                                    ConversationBridge.buildWebAppearanceScript(isLightTheme),
                                    null
                                )
                                ensureZhInjected(view, url)
                                url?.let {
                                    UrlHelper.extractGoogleSessionIndex(it)?.let(onSessionIndexObserved)
                                }
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                pendingFileCallback?.onReceiveValue(null)
                                pendingFileCallback = filePathCallback
                                val acceptTypes = fileChooserParams?.acceptTypes?.filter { it.isNotBlank() }?.toTypedArray()
                                fileChooserLauncher.launch(if (acceptTypes.isNullOrEmpty()) arrayOf("*/*") else acceptTypes)
                                return true
                            }
                        }

                        loadUrl(targetUrl)
                        webViewRef = this
                    }
                },
                update = { it.setBackgroundColor(bgArgb) }
            )

            if (nativeMode) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                ) {
                    if (snapshot.status != "ready") {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    if (snapshot.status == "login") {
                                        stringResource(R.string.login_in_web_hint)
                                    } else {
                                        stringResource(R.string.waiting_session)
                                    },
                                    color = colors.onBackground,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { nativeMode = false }) {
                                    Text(stringResource(R.string.open_web_view))
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 12.dp)
                        ) {
                            items(snapshot.messages, key = { it.id }) { msg ->
                                val isUser = msg.role == "user"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 310.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isUser) colors.primary else colors.surfaceVariant)
                                            .border(
                                                1.dp,
                                                if (isUser) Color.Transparent else colors.outline,
                                                RoundedCornerShape(14.dp)
                                            )
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            msg.text,
                                            color = if (isUser) Color.White else colors.onSurface,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.surface)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.send_placeholder), fontSize = 13.sp) },
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val wv = webViewRef ?: return@IconButton
                                val content = draftText.trim()
                                if (content.isNotEmpty()) {
                                    ConversationBridge.sendMessageToPage(wv, content) { ok ->
                                        if (ok) draftText = ""
                                    }
                                }
                            },
                            enabled = draftText.isNotBlank() && snapshot.status == "ready"
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = stringResource(R.string.send), tint = colors.secondary)
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    color = colors.secondary
                )
            }
        }
    }
}
