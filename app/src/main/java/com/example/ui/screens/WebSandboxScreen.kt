package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.ProfileStore
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.local.CloneInstanceEntity
import com.example.data.system.CloneSandboxManager
import com.example.data.system.FingerprintShieldScript
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch
import org.json.JSONTokener

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebSandboxScreen(
    clone: CloneInstanceEntity,
    loadCookies: suspend () -> Map<String, String>,
    saveCookies: suspend (url: String, cookies: String?) -> Unit,
    loadAllLocalStorage: suspend () -> Map<String, String>,
    saveLocalStorage: suspend (origin: String, json: String) -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var currentUrl by remember(clone.id) { mutableStateOf(clone.webSandboxUrl.ifBlank { "https://www.google.com" }) }
    var addressInput by remember(clone.id) { mutableStateOf(currentUrl) }
    var desktopMode by remember(clone.id) { mutableStateOf(clone.desktopMode) }
    var progress by remember { mutableIntStateOf(0) }
    var storageReady by remember(clone.id) { mutableStateOf(false) }
    var preloadedStorage by remember(clone.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var webViewInstanceKey by remember(clone.id) { mutableIntStateOf(0) }
    var scriptHandlerRef by remember { mutableStateOf<ScriptHandler?>(null) }
    var popupWebView by remember(clone.id) { mutableStateOf<WebView?>(null) }
    var popupUrl by remember(clone.id) { mutableStateOf("") }
    var popupScriptHandler by remember { mutableStateOf<ScriptHandler?>(null) }
    var showShieldDialog by remember { mutableStateOf(false) }

    val latestCurrentUrl by rememberUpdatedState(currentUrl)
    val latestDesktopMode by rememberUpdatedState(desktopMode)

    val multiProfileActive = remember { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }
    val docStartActive = remember { WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT) }
    @Suppress("DEPRECATION")
    val requestedWithHidden = remember {
        WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)
    }

    fun originOf(url: String): String {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return ""
        val scheme = uri.scheme ?: return ""
        val host = uri.host ?: return ""
        return "$scheme://$host"
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return if (trimmed.contains(".") && !trimmed.contains(" ")) {
            "https://$trimmed"
        } else {
            "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
    }

    fun loadWithHeaders(wv: WebView, url: String) {
        val headers = mapOf("Accept-Language" to "${clone.virtualLocale},en;q=0.9")
        wv.loadUrl(url, headers)
    }

    fun applyViewportAndUserAgent(wv: WebView, isDesktop: Boolean) {
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        wv.settings.setSupportZoom(true)
        wv.settings.builtInZoomControls = true
        wv.settings.displayZoomControls = false
        wv.settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        val targetUa = if (isDesktop) {
            CloneSandboxManager.buildDesktopUserAgent(clone.virtualUserAgent, clone.virtualCanvasSeed)
        } else {
            clone.virtualUserAgent
        }
        if (targetUa.isNotBlank()) {
            wv.settings.userAgentString = targetUa
        }
        wv.setInitialScale(0)
    }

    fun buildShieldScript(isDesktop: Boolean): String =
        FingerprintShieldScript.buildInjectionScript(
            clone = clone,
            desktopMode = isDesktop,
            preloadedLocalStorageByOrigin = if (multiProfileActive) emptyMap() else preloadedStorage
        )

    fun installShieldScript(wv: WebView, isDesktop: Boolean) {
        if (!docStartActive) return
        runCatching {
            scriptHandlerRef?.remove()
            scriptHandlerRef = WebViewCompat.addDocumentStartJavaScript(
                wv,
                buildShieldScript(isDesktop),
                setOf("*")
            )
        }
    }

    fun configureCookiesForWebView(wv: WebView) {
        runCatching {
            if (multiProfileActive) {
                val profile = ProfileStore.getInstance().getOrCreateProfile("multiclone_${clone.id}")
                val profileCookies = profile.cookieManager
                profileCookies.setAcceptCookie(true)
                profileCookies.setAcceptThirdPartyCookies(wv, true)
            }
        }
        runCatching {
            val defaultCookies = CookieManager.getInstance()
            defaultCookies.setAcceptCookie(true)
            defaultCookies.setAcceptThirdPartyCookies(wv, true)
        }
    }

    fun handleCustomSchemeOrIntent(wv: WebView?, rawUrl: String?): Boolean {
        val url = rawUrl?.trim() ?: return false
        val scheme = runCatching { Uri.parse(url).scheme?.lowercase() }.getOrNull().orEmpty()
        if (scheme in setOf("http", "https", "about", "blob", "data")) {
            return false
        }
        if (scheme == "intent") {
            val fallbackUrl = runCatching {
                val parsed = Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                parsed.getStringExtra("browser_fallback_url")
            }.getOrNull()
            if (!fallbackUrl.isNullOrBlank() &&
                (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))
            ) {
                wv?.let { loadWithHeaders(it, fallbackUrl) }
            }
            return true
        }
        // Block external app deep links (instagram://, fb://, market://, etc.) from escaping sandbox
        return true
    }

    fun closePopupWebView() {
        runCatching { popupScriptHandler?.remove() }
        popupScriptHandler = null
        val old = popupWebView
        popupWebView = null
        popupUrl = ""
        runCatching { CookieManager.getInstance().flush() }
        old?.post { runCatching { old.destroy() } }
    }

    fun configureCommonWebView(wv: WebView, isDesktop: Boolean, isPopup: Boolean) {
        wv.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        wv.setBackgroundColor(android.graphics.Color.WHITE)
        wv.isFocusable = true
        wv.isFocusableInTouchMode = true

        if (multiProfileActive) {
            runCatching {
                WebViewCompat.setProfile(wv, "multiclone_${clone.id}")
            }
        }
        configureCookiesForWebView(wv)

        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        wv.settings.databaseEnabled = true
        wv.settings.allowFileAccess = false
        wv.settings.allowContentAccess = false
        @Suppress("DEPRECATION")
        wv.settings.saveFormData = false
        wv.settings.setGeolocationEnabled(false)
        wv.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        wv.settings.javaScriptCanOpenWindowsAutomatically = true
        wv.settings.setSupportMultipleWindows(true)
        wv.settings.mediaPlaybackRequiresUserGesture = false
        wv.settings.cacheMode = WebSettings.LOAD_DEFAULT
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(wv.settings, true)
        }
        if (requestedWithHidden) {
            @Suppress("DEPRECATION")
            runCatching {
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(wv.settings, emptySet())
            }
        }
        applyViewportAndUserAgent(wv, isDesktop)
        if (isPopup) {
            if (docStartActive) {
                runCatching {
                    popupScriptHandler?.remove()
                    popupScriptHandler = WebViewCompat.addDocumentStartJavaScript(
                        wv,
                        buildShieldScript(isDesktop),
                        setOf("*")
                    )
                }
            }
        } else {
            installShieldScript(wv, isDesktop)
        }
    }

    LaunchedEffect(clone.id) {
        preloadedStorage = loadAllLocalStorage()
        if (!multiProfileActive) {
            WebStorage.getInstance().deleteAllData()
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.removeAllCookies {
                scope.launch {
                    val saved = loadCookies()
                    saved.forEach { (url, header) ->
                        header.split(";").forEach { singleCookie ->
                            val trimmed = singleCookie.trim()
                            if (trimmed.isNotEmpty()) {
                                cookieManager.setCookie(url, trimmed)
                            }
                        }
                    }
                    cookieManager.flush()
                    storageReady = true
                }
            }
        } else {
            storageReady = true
        }
    }

    DisposableEffect(clone.id) {
        onDispose {
            closePopupWebView()
            val url = latestCurrentUrl
            val origin = originOf(url)
            val wv = webViewRef
            runCatching { scriptHandlerRef?.remove() }
            scriptHandlerRef = null
            if (wv != null) {
                val cookies = runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
                if (origin.isNotBlank() && !multiProfileActive) {
                    wv.evaluateJavascript(FingerprintShieldScript.buildDumpLocalStorageScript()) { raw ->
                        val decoded = runCatching { JSONTokener(raw).nextValue()?.toString() }.getOrNull()
                        scope.launch {
                            saveCookies(url, cookies)
                            if (!decoded.isNullOrBlank()) saveLocalStorage(origin, decoded)
                        }
                        wv.destroy()
                    }
                } else {
                    if (!cookies.isNullOrBlank()) {
                        scope.launch { saveCookies(url, cookies) }
                    }
                    wv.destroy()
                }
            }
        }
    }

    BackHandler {
        val activePopup = popupWebView
        if (activePopup != null) {
            if (activePopup.canGoBack()) {
                activePopup.goBack()
            } else {
                closePopupWebView()
            }
            return@BackHandler
        }
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onClose()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Exit sandbox")
                    }
                },
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = "${clone.customLabel} • #${clone.cloneNumber}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val modeLabel = if (desktopMode) "Desktop" else "Mobile"
                        Text(
                            text = "$modeLabel • ${clone.virtualDeviceProfile} • ${if (multiProfileActive) "OS Profile" else "Vault"}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = if (desktopMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val next = !desktopMode
                            desktopMode = next
                            onToggleDesktopMode(next)
                            val wv = webViewRef ?: return@IconButton
                            applyViewportAndUserAgent(wv, next)
                            installShieldScript(wv, next)
                            val target = latestCurrentUrl
                            if (target == "multiclone://fingerprint-audit") {
                                val html = FingerprintShieldScript.buildSelfTestHtml(clone, next)
                                wv.loadDataWithBaseURL("https://multiclone.local/", html, "text/html", "UTF-8", null)
                            } else {
                                loadWithHeaders(wv, target)
                            }
                        },
                        modifier = Modifier.testTag("sandbox_desktop_mode_button")
                    ) {
                        Icon(
                            imageVector = if (desktopMode) Icons.Rounded.DesktopWindows else Icons.Rounded.Smartphone,
                            contentDescription = if (desktopMode) "Switch to Mobile Mode" else "Switch to Desktop Mode",
                            tint = if (desktopMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val wv = webViewRef ?: return@IconButton
                            val html = FingerprintShieldScript.buildSelfTestHtml(clone, desktopMode)
                            currentUrl = "multiclone://fingerprint-audit"
                            addressInput = "multiclone://fingerprint-audit"
                            wv.loadDataWithBaseURL("https://multiclone.local/", html, "text/html", "UTF-8", null)
                        },
                        modifier = Modifier.testTag("sandbox_selftest_button")
                    ) {
                        Icon(
                            Icons.Rounded.BugReport,
                            contentDescription = "Run live fingerprint self-test",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { showShieldDialog = true },
                        modifier = Modifier.testTag("sandbox_shield_info_button")
                    ) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = "Inspect spoofed device shield",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload page")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = addressInput,
                    onValueChange = { addressInput = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    placeholder = { Text("Enter URL or search…") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            focusManager.clearFocus()
                            val target = normalizeUrl(addressInput)
                            addressInput = target
                            currentUrl = target
                            webViewRef?.let { loadWithHeaders(it, target) }
                        }
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("sandbox_url_input")
                )
            }
            if (progress in 1..99) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
            if (storageReady) {
                Box(modifier = Modifier.fillMaxSize()) {
                    key(clone.id, webViewInstanceKey) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = {
                            WebView(context).apply {
                                configureCommonWebView(this, latestDesktopMode, isPopup = false)

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                    ): Boolean {
                                        return handleCustomSchemeOrIntent(view, request?.url?.toString())
                                    }

                                    override fun doUpdateVisitedHistory(
                                        view: WebView?,
                                        url: String?,
                                        isReload: Boolean,
                                    ) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (!url.isNullOrBlank() && !url.startsWith("https://multiclone.local")) {
                                            currentUrl = url
                                            addressInput = url
                                        }
                                        if (latestDesktopMode && view != null) {
                                            val (dw, _) = CloneSandboxManager.desktopScreenSize(
                                                kotlin.math.abs(clone.virtualCanvasSeed)
                                            )
                                            view.evaluateJavascript(
                                                FingerprintShieldScript.buildDesktopViewportSnippet(dw),
                                                null
                                            )
                                        }
                                    }

                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?,
                                    ) {
                                        super.onPageStarted(view, url, favicon)
                                        if (!docStartActive) {
                                            view?.evaluateJavascript(buildShieldScript(latestDesktopMode), null)
                                        }
                                        if (!url.isNullOrBlank() && !url.startsWith("https://multiclone.local")) {
                                            currentUrl = url
                                            addressInput = url
                                        }
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (!docStartActive) {
                                            view?.evaluateJavascript(buildShieldScript(latestDesktopMode), null)
                                        }
                                        if (latestDesktopMode && view != null) {
                                            val (dw, _) = CloneSandboxManager.desktopScreenSize(
                                                kotlin.math.abs(clone.virtualCanvasSeed)
                                            )
                                            view.evaluateJavascript(
                                                FingerprintShieldScript.buildDesktopViewportSnippet(dw),
                                                null
                                            )
                                            view.setInitialScale(0)
                                        }
                                        if (!url.isNullOrBlank() && !url.startsWith("https://multiclone.local")) {
                                            currentUrl = url
                                            addressInput = url
                                            if (!multiProfileActive) {
                                                val cookies = runCatching {
                                                    CookieManager.getInstance().getCookie(url)
                                                }.getOrNull()
                                                runCatching { CookieManager.getInstance().flush() }
                                                val origin = originOf(url)
                                                view?.evaluateJavascript(
                                                    FingerprintShieldScript.buildDumpLocalStorageScript()
                                                ) { raw ->
                                                    val decoded = runCatching {
                                                        JSONTokener(raw).nextValue()?.toString()
                                                    }.getOrNull()
                                                    scope.launch {
                                                        saveCookies(url, cookies)
                                                        if (origin.isNotBlank() && !decoded.isNullOrBlank()) {
                                                            saveLocalStorage(origin, decoded)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: RenderProcessGoneDetail?,
                                    ): Boolean {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            view?.post {
                                                runCatching { scriptHandlerRef?.remove() }
                                                scriptHandlerRef = null
                                                runCatching { view.destroy() }
                                                webViewRef = null
                                                webViewInstanceKey++
                                            }
                                            return true
                                        }
                                        return super.onRenderProcessGone(view, detail)
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message?,
                                    ): Boolean {
                                        val mainWv = view ?: return false
                                        val transport = resultMsg?.obj as? WebView.WebViewTransport
                                        if (transport != null) {
                                            closePopupWebView()
                                            val childWv = WebView(mainWv.context).apply {
                                                configureCommonWebView(this, latestDesktopMode, isPopup = true)
                                                webViewClient = object : WebViewClient() {
                                                    override fun shouldOverrideUrlLoading(
                                                        v: WebView?,
                                                        req: WebResourceRequest?,
                                                    ): Boolean {
                                                        return handleCustomSchemeOrIntent(v, req?.url?.toString())
                                                    }

                                                    override fun onPageStarted(
                                                        v: WebView?,
                                                        url: String?,
                                                        favicon: android.graphics.Bitmap?,
                                                    ) {
                                                        super.onPageStarted(v, url, favicon)
                                                        if (!docStartActive) {
                                                            v?.evaluateJavascript(buildShieldScript(latestDesktopMode), null)
                                                        }
                                                        if (!url.isNullOrBlank()) {
                                                            popupUrl = url
                                                        }
                                                    }

                                                    override fun onPageFinished(v: WebView?, url: String?) {
                                                        super.onPageFinished(v, url)
                                                        if (!docStartActive) {
                                                            v?.evaluateJavascript(buildShieldScript(latestDesktopMode), null)
                                                        }
                                                        if (!url.isNullOrBlank()) {
                                                            popupUrl = url
                                                        }
                                                        runCatching { CookieManager.getInstance().flush() }
                                                    }
                                                }
                                                webChromeClient = object : WebChromeClient() {
                                                    override fun onCloseWindow(window: WebView?) {
                                                        closePopupWebView()
                                                    }

                                                    override fun onGeolocationPermissionsShowPrompt(
                                                        origin: String?,
                                                        callback: GeolocationPermissions.Callback?,
                                                    ) {
                                                        callback?.invoke(origin, !clone.blockSensors, false)
                                                    }

                                                    override fun onPermissionRequest(request: PermissionRequest?) {
                                                        if (clone.blockSensors) {
                                                            request?.deny()
                                                        } else {
                                                            super.onPermissionRequest(request)
                                                        }
                                                    }
                                                }
                                            }
                                            popupWebView = childWv
                                            transport.webView = childWv
                                            resultMsg.sendToTarget()
                                            return true
                                        }
                                        val hitUrl = runCatching { mainWv.hitTestResult.extra }.getOrNull()
                                        if (!hitUrl.isNullOrBlank() &&
                                            (hitUrl.startsWith("http://") || hitUrl.startsWith("https://"))
                                        ) {
                                            loadWithHeaders(mainWv, hitUrl)
                                        }
                                        return false
                                    }

                                    override fun onGeolocationPermissionsShowPrompt(
                                        origin: String?,
                                        callback: GeolocationPermissions.Callback?,
                                    ) {
                                        callback?.invoke(origin, !clone.blockSensors, false)
                                    }

                                    override fun onPermissionRequest(request: PermissionRequest?) {
                                        if (clone.blockSensors) {
                                            request?.deny()
                                        } else {
                                            super.onPermissionRequest(request)
                                        }
                                    }
                                }
                                loadWithHeaders(this, currentUrl)
                                webViewRef = this
                            }
                        }
                    )
                    }
                    val activePopup = popupWebView
                    if (activePopup != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier
                                                    .padding(end = 6.dp)
                                                    .size(16.dp)
                                            )
                                            Text(
                                                text = popupUrl.ifBlank { "Auth / Popup Window" },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { closePopupWebView() }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Close popup window")
                                        }
                                    }
                                }
                                key(activePopup) {
                                    AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { activePopup }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showShieldDialog) {
        val (dw, dh) = CloneSandboxManager.desktopScreenSize(kotlin.math.abs(clone.virtualCanvasSeed))
        AlertDialog(
            onDismissRequest = { showShieldDialog = false },
            title = { Text("100% Virtualized Device Shield") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShieldSpecRow("Clone Instance", "#${clone.cloneNumber} (${clone.customLabel})")
                    ShieldSpecRow("Viewport Mode", if (desktopMode) "Desktop Mode (${dw}x$dh Full Fit)" else "Mobile Mode")
                    ShieldSpecRow("Document-Start Injection", if (docStartActive) "Active (Pre-script)" else "Fallback")
                    ShieldSpecRow("Chromium Storage Profile", if (multiProfileActive) "Dedicated Profile #${clone.id}" else "Isolated Vault")
                    ShieldSpecRow("App Package Header", if (requestedWithHidden) "Stripped (Hidden)" else "Standard")
                    ShieldSpecRow(
                        "Spoofed Identity",
                        if (desktopMode) {
                            "${CloneSandboxManager.desktopUaDataPlatform(clone.virtualCanvasSeed)} Desktop"
                        } else {
                            "${clone.virtualDeviceProfile} (Android ${clone.virtualOsVersion})"
                        }
                    )
                    ShieldSpecRow("Virtual Android ID", clone.virtualAndroidId)
                    ShieldSpecRow("Spoofed CPU / RAM", "${clone.virtualCpuCores} Cores • ${clone.virtualRamGb} GB")
                    ShieldSpecRow(
                        "Spoofed Screen",
                        if (desktopMode) "${dw}x$dh @1.0x"
                        else "${clone.virtualScreenWidth}x${clone.virtualScreenHeight} @${clone.virtualPixelRatio}x"
                    )
                    ShieldSpecRow("Spoofed GPU", "${clone.virtualGpuVendor} / ${clone.virtualGpuRenderer}")
                    ShieldSpecRow("Timezone / Locale", "${clone.virtualTimezone} (${clone.virtualLocale})")
                    ShieldSpecRow("Canvas / Audio / Rects", "Seed #${clone.virtualCanvasSeed}")
                    ShieldSpecRow("Battery, Storage & Voices", "Virtualized per clone")
                    ShieldSpecRow("WebRTC IP Leak", if (clone.blockWebRtc) "Blocked (Disabled)" else "Allowed")
                    ShieldSpecRow(
                        "GPS, Cam, Mic, BT/USB & Clipboard",
                        if (clone.blockSensors) "Blocked" else "Allowed"
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showShieldDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ShieldSpecRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
