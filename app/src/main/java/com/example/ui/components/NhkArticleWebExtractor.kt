package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.MotionEvent
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.DashboardNetworkRepository
import com.example.data.ExtractedArticleContent
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/**
 * Loads NHK ONE articles inside a persistent-cookie WebView so mobile layout scale is
 * calculated accurately. While extracting silently, it sits behind the opaque reader; when
 * NHK requests initial confirmation, it is presented inside a true full-screen Dialog with
 * unobstructed touch/scroll input and no app bars covering NHK's confirmation controls.
 */
@SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
@Composable
internal fun NhkArticleWebExtractor(
    url: String,
    showConsentUi: Boolean,
    reloadTrigger: Int = 0,
    extractTrigger: Int = 0,
    onConsentRequired: () -> Unit,
    onArticleExtracted: (ExtractedArticleContent) -> Unit,
    onManualExtractFinished: (Boolean) -> Unit = {},
    onExtractionFailed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val normalizedUrl = remember(url) { DashboardNetworkRepository.normalizeNhkUrl(url) }
    val currentShowConsent by rememberUpdatedState(showConsentUi)
    val currentOnConsentRequired by rememberUpdatedState(onConsentRequired)
    val currentOnArticleExtracted by rememberUpdatedState(onArticleExtracted)
    val currentOnManualExtractFinished by rememberUpdatedState(onManualExtractFinished)
    val currentOnExtractionFailed by rememberUpdatedState(onExtractionFailed)

    var webViewRef by remember(normalizedUrl) { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember(normalizedUrl) { mutableStateOf(false) }
    var extractedDone by remember(normalizedUrl) { mutableStateOf(false) }
    var loadProgress by remember(normalizedUrl) { mutableIntStateOf(0) }
    var loadError by remember(normalizedUrl) { mutableStateOf(false) }
    var renderCrashed by remember(normalizedUrl) { mutableStateOf(false) }

    val colorScheme = MaterialTheme.colorScheme
    val webBgColor = colorScheme.surface.toArgb()

    val webView = remember(normalizedUrl) {
        runCatching {
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
            }
            WebView(context).apply {
                setBackgroundColor(webBgColor)
                setInitialScale(0)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.apply {
                    javaScriptEnabled = true
                    javaScriptCanOpenWindowsAutomatically = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportMultipleWindows(false)
                    setSupportZoom(true)
                    builtInZoomControls = true
                    displayZoomControls = false
                    textZoom = 100
                    layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
                    cacheMode = WebSettings.LOAD_DEFAULT
                }
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                            view.parent?.requestDisallowInterceptTouchEvent(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                    }
                    false
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        loadProgress = newProgress.coerceIn(0, 100)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val rawUri = request?.url ?: return false
                        val scheme = rawUri.scheme?.lowercase().orEmpty()
                        if (scheme == "http" || scheme == "https") {
                            val upgraded = DashboardNetworkRepository.normalizeNhkUrl(rawUri.toString())
                            if (upgraded != rawUri.toString()) {
                                view?.loadUrl(upgraded)
                                return true
                            }
                            return false
                        }
                        // Ignore app deep-links (nhkone://, intent://, etc.) so WebView stays on the web page
                        return true
                    }

                    override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
                        super.onPageStarted(view, startedUrl, favicon)
                        loadError = false
                        pageLoaded = false
                    }

                    override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                        super.onPageFinished(view, finishedUrl)
                        pageLoaded = true
                        loadProgress = 100
                        view?.evaluateJavascript(NHK_VIEWPORT_NORMALIZE_JS, null)
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            loadError = true
                            loadProgress = 100
                        }
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        super.onReceivedHttpError(view, request, errorResponse)
                        if (request?.isForMainFrame == true && (errorResponse?.statusCode ?: 200) >= 400) {
                            loadError = true
                            loadProgress = 100
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        renderCrashed = true
                        loadError = true
                        return true
                    }
                }
                loadUrl(normalizedUrl)
            }
        }.getOrNull()
    }

    LaunchedEffect(reloadTrigger) {
        if (reloadTrigger > 0) {
            loadError = false
            pageLoaded = false
            loadProgress = 0
            webViewRef?.let { wv ->
                wv.loadUrl(normalizedUrl)
            }
        }
    }

    LaunchedEffect(webViewRef, showConsentUi) {
        if (showConsentUi) {
            webViewRef?.let { wv ->
                wv.onResume()
                wv.resumeTimers()
                wv.requestLayout()
                wv.evaluateJavascript(NHK_VIEWPORT_NORMALIZE_JS, null)
            }
        }
    }

    DisposableEffect(webView) {
        webViewRef = webView
        runCatching {
            webView?.onResume()
            webView?.resumeTimers()
        }
        onDispose {
            runCatching {
                CookieManager.getInstance().flush()
                webView?.stopLoading()
                webView?.destroy()
            }
            webViewRef = null
        }
    }

    // Helper to execute a single JS extraction snapshot against the live WebView DOM
    suspend fun runExtractionOnce(wv: WebView): Triple<String, String, String> {
        var status = "loading"
        var body = ""
        var image = ""
        var callbackDone = false
        runCatching {
            wv.evaluateJavascript(NHK_EXTRACTION_JS) { raw ->
                runCatching {
                    val decoded = if (raw != null && raw != "null") {
                        JSONArray("[$raw]").getString(0)
                    } else {
                        ""
                    }
                    if (decoded.isNotBlank()) {
                        val json = JSONObject(decoded)
                        status = json.optString("status", "loading")
                        body = json.optString("body", "").trim()
                        image = json.optString("image", "").trim()
                    }
                }
                callbackDone = true
            }
        }.onFailure {
            callbackDone = true
        }
        var waited = 0
        while (!callbackDone && waited < 600) {
            delay(40L)
            waited += 40
        }
        return Triple(status, body, image)
    }

    // Manual extraction ONLY when the user explicitly taps "OK" in the NHK setup Dialog
    LaunchedEffect(extractTrigger) {
        if (extractTrigger <= 0) return@LaunchedEffect
        val wv = webViewRef ?: run {
            currentOnManualExtractFinished(false)
            return@LaunchedEffect
        }
        runCatching { CookieManager.getInstance().flush() }
        repeat(8) { attempt ->
            val (status, body, image) = runExtractionOnce(wv)
            if (status == "ok" &&
                body.length >= 25 &&
                !DashboardNetworkRepository.isConsentOrWallBoilerplate(body) &&
                !DashboardNetworkRepository.isLiveStubBoilerplate(body)
            ) {
                extractedDone = true
                runCatching { CookieManager.getInstance().flush() }
                currentOnManualExtractFinished(true)
                currentOnArticleExtracted(ExtractedArticleContent(bodyText = body, imageUrl = image))
                return@LaunchedEffect
            }
            if (attempt < 7) delay(500L)
        }
        currentOnManualExtractFinished(false)
    }

    // Silent background extraction ONLY (never auto-switches while user is in NHK setup!)
    LaunchedEffect(webViewRef, normalizedUrl, extractedDone) {
        if (currentShowConsent) return@LaunchedEffect
        val wv = webViewRef ?: run {
            currentOnExtractionFailed()
            return@LaunchedEffect
        }
        var consentHits = 0
        var emptyHits = 0
        var mediaWaitHits = 0
        var bestTextSoFar = ""
        var bestImgSoFar = ""

        while (!extractedDone) {
            if (currentShowConsent) return@LaunchedEffect
            delay(if (pageLoaded) 700L else 600L)
            if (currentShowConsent) return@LaunchedEffect
            if (loadError) {
                if (bestTextSoFar.isNotBlank()) {
                    extractedDone = true
                    currentOnArticleExtracted(ExtractedArticleContent(bodyText = bestTextSoFar, imageUrl = bestImgSoFar))
                } else {
                    currentOnExtractionFailed()
                }
                return@LaunchedEffect
            }

            val (status, body, image) = runExtractionOnce(wv)
            if (currentShowConsent) return@LaunchedEffect

            when {
                status == "ok" &&
                    body.length >= 30 &&
                    !DashboardNetworkRepository.isConsentOrWallBoilerplate(body) &&
                    !DashboardNetworkRepository.isLiveStubBoilerplate(body) -> {
                    val hasMedia = DashboardNetworkRepository.hasInlineMediaMarkers(body)
                    val prevHasMedia = DashboardNetworkRepository.hasInlineMediaMarkers(bestTextSoFar)
                    if (bestTextSoFar.isBlank() || hasMedia || !prevHasMedia || body.length >= bestTextSoFar.length) {
                        bestTextSoFar = body
                        if (image.isNotBlank()) bestImgSoFar = image
                    }
                    // Give dynamic NHK ONE pages a couple extra ticks to finish mounting inline photos/videos
                    if (!hasMedia && mediaWaitHits < 3) {
                        mediaWaitHits++
                        continue
                    }
                    extractedDone = true
                    runCatching { CookieManager.getInstance().flush() }
                    currentOnArticleExtracted(ExtractedArticleContent(bodyText = bestTextSoFar, imageUrl = bestImgSoFar))
                    return@LaunchedEffect
                }

                status == "consent" -> {
                    consentHits++
                    emptyHits = 0
                    if (consentHits >= 2) {
                        currentOnConsentRequired()
                        return@LaunchedEffect
                    }
                }

                else -> {
                    emptyHits++
                    if (emptyHits >= 52) {
                        if (bestTextSoFar.isNotBlank()) {
                            extractedDone = true
                            currentOnArticleExtracted(ExtractedArticleContent(bodyText = bestTextSoFar, imageUrl = bestImgSoFar))
                        } else {
                            currentOnExtractionFailed()
                        }
                        return@LaunchedEffect
                    }
                }
            }
        }
    }

    if (webView != null && !renderCrashed) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .let { if (showConsentUi) it.testTag("nhk_consent_webview") else it }
        ) {
            AndroidView(
                factory = { webView },
                update = { view ->
                    view.setBackgroundColor(webBgColor)
                    view.isEnabled = showConsentUi
                    view.isClickable = showConsentUi
                    view.isLongClickable = showConsentUi
                    view.isFocusable = showConsentUi
                    view.isFocusableInTouchMode = showConsentUi
                    view.importantForAccessibility = if (showConsentUi) {
                        android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    } else {
                        android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (showConsentUi && loadProgress in 1..99 && !loadError) {
                LinearProgressIndicator(
                    progress = { loadProgress / 100f },
                    color = colorScheme.primary,
                    trackColor = colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.TopCenter)
                )
            }

            if (showConsentUi && loadError) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.surface)
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "ページを表示できませんでした",
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface
                    )
                    Text(
                        text = "通信環境やサイト側の応答により読み込みに失敗しました。再読み込みするかブラウザで開いてください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = {
                                loadError = false
                                loadProgress = 0
                                webView.loadUrl(normalizedUrl)
                            }
                        ) {
                            Text("再読み込み", color = colorScheme.onSurface)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalizedUrl)))
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.primary,
                                contentColor = colorScheme.onPrimary
                            )
                        ) {
                            Text("ブラウザで開く")
                        }
                    }
                }
            }
        }
    }
}

private const val NHK_VIEWPORT_NORMALIZE_JS: String = """
(function() {
  try {
    var vp = document.querySelector("meta[name='viewport']");
    if (!vp && document.head) {
      vp = document.createElement("meta");
      vp.name = "viewport";
      document.head.appendChild(vp);
    }
    if (vp) {
      vp.content = "width=device-width, initial-scale=1.0, maximum-scale=3.0";
    }
    if (document.documentElement) {
      document.documentElement.style.zoom = "";
      document.documentElement.style.webkitTextSizeAdjust = "100%";
    }
    if (document.body) {
      document.body.style.zoom = "";
    }
    var oldFix = document.getElementById("dashboard_nhk_consent_fix");
    if (oldFix && oldFix.parentNode) {
      oldFix.parentNode.removeChild(oldFix);
    }
  } catch (e) {}
})();
"""

private const val NHK_EXTRACTION_JS: String = """
(function() {
  try {
    var wallPhrases = [
      "ご利用にあたって",
      "番組や記事を見るには",
      "下のボタンを押すと画面が表示されます",
      "確認のうえ、ご利用ください",
      "サービスをご利用いただくには",
      "同意して進む",
      "NHK ONEをご利用いただく"
    ];
    var tailCutoffPhrases = [
      "あわせて読みたい",
      "あわせて読む",
      "最新・注目の動画",
      "注目の動画",
      "天気予報・防災情報",
      "各地のニュース",
      "地図から選ぶ",
      "関連ニュース",
      "関連記事",
      "関連する記事",
      "関連する番組",
      "よく読まれている",
      "アクセスランキング",
      "おすすめの記事",
      "このニュースをシェア",
      "SNSでシェア",
      "NHKニュース・防災アプリ",
      "最新ニュース一覧",
      "もっと見る"
    ];
    var noiseLineRe = /^(Cookie|JavaScript|Copyright|©|シェア|SNS|ログイン|新規登録|もっと見る|関連ニュース|関連記事|アクセスランキング|注目ニュース|新着ニュース|おすすめ|キーワード|メニュー|閉じる|最小化)/i;
    var noiseHeadingRe = /^(関連|アクセス|ランキング|おすすめ|新着|注目|キーワード|シェア|SNS|ログイン|新規登録|メニュー|もっと見る|番組|サービス|あわせて読みたい|天気予報|各地のニュース|地図から選ぶ)/;

    var blockedSelector = "nav, header, footer, aside, form, " +
      "[role='navigation'], [role='banner'], [role='contentinfo'], " +
      "[class*='related'], [class*='relation'], [class*='recommend'], [class*='ranking'], " +
      "[class*='pickup'], [class*='popular'], [class*='sidebar'], [class*='share'], [class*='sns'], " +
      "[class*='banner'], [class*='modal'], [class*='dialog'], [class*='breadcrumb'], " +
      "[class*='tag-list'], [class*='tagList'], [class*='keyword'], [class*='site-header'], " +
      "[class*='site-footer'], [class*='global-nav'], [class*='gnav'], [class*='local-news'], " +
      "[class*='weather-info'], [class*='video-list'], [class*='news-list'], [class*='more-news']";

    var bodyText = (document.body && document.body.innerText) ? document.body.innerText : "";
    var hasWallText = wallPhrases.some(function(p) { return bodyText.indexOf(p) !== -1; });
    if (hasWallText) {
      var pAll = Array.prototype.slice.call(document.querySelectorAll("p"));
      var realCount = 0;
      for (var k = 0; k < pAll.length; k++) {
        var tk = (pAll[k].innerText || "").trim();
        if (tk.length >= 60 && tk.indexOf("。") !== -1 &&
            !wallPhrases.some(function(p) { return tk.indexOf(p) !== -1; }) &&
            !pAll[k].closest("a, " + blockedSelector)) {
          realCount++;
        }
      }
      if (realCount < 3) {
        return JSON.stringify({ status: "consent", body: "", image: "" });
      }
    }

    function resolveUrl(raw) {
      if (!raw) return "";
      var s = raw.trim();
      if (!s || s.indexOf("data:") === 0) return "";
      if (/^https?:\/\//i.test(s)) return s;
      if (s.indexOf("//") === 0) return "https:" + s;
      try {
        return new URL(s, window.location.href).href;
      } catch (e) {
        return "";
      }
    }

    function pickBestFromSrcset(srcset) {
      if (!srcset) return "";
      var parts = srcset.split(",");
      var bestUrl = "";
      var bestW = -1;
      for (var i = 0; i < parts.length; i++) {
        var seg = parts[i].trim().split(/\s+/);
        if (!seg[0]) continue;
        var w = 0;
        if (seg[1] && /(\d+)w/i.test(seg[1])) {
          w = parseInt(seg[1], 10) || 0;
        }
        if (w >= bestW) {
          bestW = w;
          bestUrl = seg[0];
        }
      }
      return bestUrl;
    }

    function getImageCandidateUrl(el) {
      if (!el) return "";
      var pic = el.tagName === "PICTURE" ? el : el.closest("picture");
      if (pic) {
        var sources = pic.querySelectorAll("source[srcset], source[data-srcset]");
        for (var i = 0; i < sources.length; i++) {
          var sUrl = pickBestFromSrcset(sources[i].getAttribute("data-srcset") || sources[i].getAttribute("srcset") || "");
          var resolvedSrc = resolveUrl(sUrl);
          if (resolvedSrc) return resolvedSrc;
        }
      }
      var img = el.tagName === "IMG" ? el : el.querySelector("img");
      if (!img) return "";
      var candidates = [
        img.getAttribute("data-src"),
        img.getAttribute("data-lazy"),
        img.getAttribute("data-img"),
        img.getAttribute("data-original"),
        pickBestFromSrcset(img.getAttribute("data-srcset") || ""),
        pickBestFromSrcset(img.getAttribute("srcset") || ""),
        img.currentSrc,
        img.getAttribute("src")
      ];
      for (var j = 0; j < candidates.length; j++) {
        var r = resolveUrl(candidates[j] || "");
        if (r) return r;
      }
      return "";
    }

    function getBgImageUrl(el) {
      if (!el || el.nodeType !== 1) return "";
      try {
        var bg = window.getComputedStyle(el).backgroundImage || "";
        var m = bg.match(/url\(["']?([^"')]+)["']?\)/i);
        if (m && m[1]) return resolveUrl(m[1]);
      } catch (e) {}
      return "";
    }

    function isValidArticleImg(el) {
      var src = getImageCandidateUrl(el);
      if (!src) return "";
      var low = src.toLowerCase();
      if (low.indexOf("noimage") !== -1 || low.indexOf("logo") !== -1 || low.indexOf("icon") !== -1 ||
          low.indexOf("sprite") !== -1 || low.indexOf("avatar") !== -1 || low.indexOf(".svg") !== -1 ||
          low.indexOf("spacer") !== -1 || low.indexOf("blank.") !== -1) {
        return "";
      }
      var img = el.tagName === "IMG" ? el : el.querySelector("img");
      if (img) {
        var nw = img.naturalWidth || 0;
        var nh = img.naturalHeight || 0;
        if (nw > 0 && nh > 0 && (nw < 160 || nh < 90)) {
          return "";
        }
      }
      return src;
    }

    function cleanText(raw) {
      return (raw || "")
        .replace(/\r\n/g, "\n")
        .replace(/[ \t]+\n/g, "\n")
        .replace(/\n[ \t]+/g, "\n")
        .replace(/\n{3,}/g, "\n\n")
        .trim();
    }

    function isBoldNode(el) {
      if (!el || el.nodeType !== 1) return false;
      var t = el.tagName;
      if (t === "STRONG" || t === "B") return true;
      try {
        var fw = window.getComputedStyle(el).fontWeight;
        var num = parseInt(fw, 10);
        return fw === "bold" || fw === "bolder" || (!isNaN(num) && num >= 600);
      } catch (e) {
        return false;
      }
    }

    function getFontSizePx(el) {
      if (!el || el.nodeType !== 1) return 16;
      try {
        var fs = parseFloat(window.getComputedStyle(el).fontSize);
        return (!isNaN(fs) && fs > 0) ? fs : 16;
      } catch (e) {
        return 16;
      }
    }

    function serializeRichText(rootEl, parentAlreadyBold) {
      if (!rootEl) return "";
      var outParts = [];
      function walk(node, inBold) {
        if (!node) return;
        if (node.nodeType === 3) {
          var txt = node.nodeValue || "";
          if (!txt) return;
          if (inBold && txt.trim().length > 0) {
            var lead = txt.match(/^\s*/)[0];
            var trail = txt.match(/\s*$/)[0];
            outParts.push(lead + "**" + txt.trim() + "**" + trail);
          } else {
            outParts.push(txt);
          }
          return;
        }
        if (node.nodeType !== 1) return;
        var tag = node.tagName;
        if (tag === "SCRIPT" || tag === "STYLE" || tag === "NOSCRIPT" || tag === "SVG") return;
        if (tag === "BR") {
          outParts.push("\n");
          return;
        }
        var nodeBold = inBold || isBoldNode(node);
        for (var i = 0; i < node.childNodes.length; i++) {
          walk(node.childNodes[i], nodeBold);
        }
      }
      walk(rootEl, !!parentAlreadyBold);
      return cleanText(outParts.join("").replace(/\*\*\s*\*\*/g, ""));
    }

    function stripRichMarkers(txt) {
      return (txt || "")
        .replace(/^\[\[(?:H2|H3|LARGE|BOLD):/, "")
        .replace(/\]\]$/, "")
        .replace(/\*\*/g, "");
    }

    function isTailCutoffText(txt) {
      var plain = stripRichMarkers(txt);
      if (!plain) return false;
      var compact = plain.replace(/\s+/g, "");
      if (compact.length > 90) return false;
      for (var i = 0; i < tailCutoffPhrases.length; i++) {
        if (compact.indexOf(tailCutoffPhrases[i]) !== -1) return true;
      }
      return false;
    }

    function isMostlyLinks(el, textLen) {
      if (!textLen) return true;
      var links = el.querySelectorAll("a");
      if (!links.length) return false;
      var linkLen = 0;
      for (var j = 0; j < links.length; j++) {
        linkLen += (links[j].innerText || "").trim().length;
      }
      return (linkLen / textLen) > 0.45;
    }

    function scoreContainer(container) {
      if (!container) return 0;
      var els = container.querySelectorAll("p, li");
      var score = 0;
      for (var i = 0; i < els.length; i++) {
        var el = els[i];
        if (el.closest("a")) continue;
        if (el.closest(blockedSelector)) continue;
        var t = cleanText(el.innerText);
        if (t.length < 8) continue;
        if (isTailCutoffText(t)) break;
        if (isMostlyLinks(el, t.length)) continue;
        if (wallPhrases.some(function(p) { return t.indexOf(p) !== -1; })) continue;
        if (t.indexOf("。") !== -1) {
          score += t.length * 2;
        } else {
          score += Math.min(t.length, 40);
        }
      }
      return score;
    }

    var imgUrl = "";
    var og = document.querySelector("meta[property='og:image'], meta[name='og:image'], meta[name='twitter:image']");
    if (og && og.content) {
      imgUrl = resolveUrl(og.content);
    }

    // Score candidate containers; include NHK live/timeline wrappers so live articles load fully
    var candidates = [];
    var selectorList = "article, [class*='detail-body'], [class*='content--detail'], [class*='article-body'], [class*='news-body'], [class*='body-text'], [class*='article_body'], [class*='live'], [class*='timeline'], [class*='richtext'], [class*='module--detail'], section";
    Array.prototype.slice.call(document.querySelectorAll(selectorList)).forEach(function(c) {
      if (c.closest(blockedSelector)) return;
      candidates.push(c);
    });

    var mainEl = document.querySelector("main");
    var mainScore = mainEl ? scoreContainer(mainEl) : 0;
    var bestScope = mainEl || document.body;
    var bestScore = -1;

    candidates.forEach(function(c) {
      var s = scoreContainer(c);
      if (s > bestScore) {
        bestScore = s;
        bestScope = c;
      }
    });

    // Only widen to <main> if no focused container holds most of the prose (tailCutoff stops trailing sections)
    if (mainEl && mainScore > bestScore * 1.15) {
      bestScope = mainEl;
    } else if (bestScore <= 40) {
      bestScope = mainEl || document.body;
    }

    // Estimate baseline paragraph font size so larger text inside articles can be reproduced faithfully
    var samplePs = bestScope.querySelectorAll("p");
    var fsList = [];
    for (var fi = 0; fi < samplePs.length && fsList.length < 15; fi++) {
      var sp = samplePs[fi];
      if (sp.closest("a") || sp.closest(blockedSelector)) continue;
      if ((sp.innerText || "").trim().length >= 30) {
        fsList.push(getFontSizePx(sp));
      }
    }
    fsList.sort(function(a, b) { return a - b; });
    var baseFontSize = fsList.length > 0 ? fsList[Math.floor(fsList.length / 2)] : 16;

    var nodes = Array.prototype.slice.call(bestScope.querySelectorAll("p, h2, h3, h4, li, figure, picture, img, video, iframe, time, div"));
    var seenText = {};
    var seenMedia = {};
    var seenCaption = {};
    var out = [];
    var hitArticleEnd = false;
    var proseCharsSoFar = 0;

    function pushMediaImg(el, captionRaw) {
      var src = isValidArticleImg(el);
      if (!src) return false;
      var norm = src.split("?")[0];
      if (seenMedia[norm]) return false;
      seenMedia[norm] = true;
      var cap = cleanText(captionRaw || "").replace(/\n/g, " ").replace(/\|/g, " ");
      if (cap) seenCaption[cap] = true;
      out.push(cap ? "[[IMG:" + src + "|" + cap + "]]" : "[[IMG:" + src + "]]");
      return true;
    }

    function sanitizeVideoUrl(rawUrl) {
      var u = resolveUrl(rawUrl || "");
      if (!u) return "";
      var low = u.toLowerCase();
      if (low.indexOf("blob:") === 0 || low.indexOf("data:") === 0) return "";
      try {
        var parsed = new URL(u);
        var host = (parsed.hostname || "").toLowerCase();
        var path = parsed.pathname || "/";
        // Never use bare https://news.web.nhk/ root as a video URL
        if ((host === "news.web.nhk" || host === "www3.nhk.or.jp") && (path === "/" || path === "")) {
          return "";
        }
      } catch (e) {}
      return u;
    }

    function pushMediaVideo(posterRaw, videoRaw, captionRaw) {
      var poster = resolveUrl(posterRaw || "");
      var vUrl = sanitizeVideoUrl(videoRaw);
      if (!poster && !vUrl) return false;
      var key = (vUrl || poster).split("?")[0];
      if (seenMedia["v:" + key]) return false;
      seenMedia["v:" + key] = true;
      if (poster) seenMedia[poster.split("?")[0]] = true;
      var cap = cleanText(captionRaw || "").replace(/\n/g, " ").replace(/\|/g, " ");
      if (cap) seenCaption[cap] = true;
      out.push("[[VIDEO:" + poster + "|" + vUrl + "|" + cap + "]]");
      return true;
    }

    function pushText(rawPlain, richText, kind) {
      var txt = cleanText(rawPlain);
      if (!txt) return;
      if (proseCharsSoFar >= 40 && isTailCutoffText(txt)) {
        hitArticleEnd = true;
        return;
      }
      var isHeading = (kind === "H2" || kind === "H3");
      var isListItem = (kind === "LI");
      if (isHeading) {
        if (txt.length < 2 || txt.length > 100) return;
        if (noiseHeadingRe.test(txt)) return;
      } else if (isListItem) {
        if (txt.length < 4) return;
      } else {
        if (txt.length < 6) return;
      }
      if (seenCaption[txt]) return;
      if (wallPhrases.some(function(p) { return txt.indexOf(p) !== -1; })) return;
      if (noiseLineRe.test(txt)) return;
      if (txt.indexOf("プライバシーポリシー") !== -1 || txt.indexOf("無断転載") !== -1 ||
          (txt.indexOf("NHKの受信料") !== -1 && txt.length < 40)) return;

      var key = txt.replace(/\s+/g, "");
      if (!seenText[key]) {
        seenText[key] = true;
        var payload = richText || txt;
        if (isListItem && !/^[▼▽・●■◆▸▹▶]/.test(txt)) {
          payload = "・" + payload;
        }
        if (kind === "H2") {
          out.push("[[H2:" + txt + "]]");
        } else if (kind === "H3") {
          out.push("[[H3:" + txt + "]]");
        } else if (kind === "LARGE") {
          out.push("[[LARGE:" + txt + "]]");
        } else if (kind === "BOLD") {
          out.push("[[BOLD:" + txt + "]]");
        } else {
          out.push(payload);
        }
        proseCharsSoFar += txt.length;
      }
    }

    function classifyParagraphKind(el, plainLen) {
      var fs = getFontSizePx(el);
      var bold = isBoldNode(el);
      if (plainLen <= 90 && fs >= baseFontSize * 1.28) return "H2";
      if (plainLen <= 120 && fs >= baseFontSize * 1.12) return "LARGE";
      if (bold) return "BOLD";
      return "BODY";
    }

    nodes.forEach(function(el) {
      if (hitArticleEnd) return;
      if (el.closest(blockedSelector)) return;

      var tag = el.tagName;

      // Hard cutoff on any visible section title marking the end of the article body
      if (proseCharsSoFar >= 40 && (tag === "H2" || tag === "H3" || tag === "H4" || tag === "P" || tag === "DIV")) {
        var checkTxt = cleanText(el.innerText);
        if (checkTxt.length > 0 && checkTxt.length <= 90 && isTailCutoffText(checkTxt)) {
          hitArticleEnd = true;
          return;
        }
      }

      if (tag === "VIDEO" || tag === "IFRAME") {
        // Videos are intentionally excluded from NHK news reader
        return;
      }

      if (tag === "FIGURE") {
        var figVideo = el.querySelector("video, iframe");
        if (figVideo) return;
        var figCapEl = el.querySelector("figcaption");
        var figCap = figCapEl ? figCapEl.innerText || "" : "";
        var figImgEl = el.querySelector("picture, img");
        if (figImgEl) {
          pushMediaImg(figImgEl, figCap);
        }
        return;
      }

      if (tag === "PICTURE") {
        if (el.closest("figure")) return;
        var pImg = el.querySelector("img");
        pushMediaImg(el, pImg ? (pImg.getAttribute("alt") || "") : "");
        return;
      }

      if (tag === "IMG") {
        if (el.closest("figure") || el.closest("picture")) return;
        var parentA = el.closest("a");
        if (parentA) {
          var aText = cleanText(parentA.innerText);
          if (aText.length >= 25) return;
        }
        pushMediaImg(el, el.getAttribute("alt") || "");
        return;
      }

      if (el.closest("a")) return;
      if (el.closest("figcaption")) return;

      if (tag === "H2") {
        var h2Raw = el.innerText || el.textContent || "";
        if (isMostlyLinks(el, h2Raw.trim().length)) return;
        pushText(h2Raw, h2Raw, "H2");
        return;
      }

      if (tag === "H3" || tag === "H4") {
        var hRaw = el.innerText || el.textContent || "";
        if (isMostlyLinks(el, hRaw.trim().length)) return;
        pushText(hRaw, hRaw, "H3");
        return;
      }

      if (tag === "LI") {
        if (el.querySelector("ul, ol, p")) return;
        var liTxt = cleanText(el.innerText || el.textContent);
        if (isMostlyLinks(el, liTxt.length)) return;
        if (liTxt.length < 4) return;
        if (!/[。！？▼▽・0-9０-９]/.test(liTxt) && liTxt.length < 18) return;
        pushText(liTxt, serializeRichText(el, isBoldNode(el)), "LI");
        return;
      }

      if (tag === "P") {
        var pTxt = cleanText(el.innerText || el.textContent);
        if (isMostlyLinks(el, pTxt.length)) return;
        var pKind = classifyParagraphKind(el, pTxt.length);
        var pRich = (pKind === "BODY") ? serializeRichText(el, false) : pTxt;
        pushText(pTxt, pRich, pKind);
        return;
      }

      if (tag === "DIV") {
        if (el.querySelector("p, div, section, article, ul, ol, figure, picture, img, video, iframe, h2, h3, h4, li")) return;
        var dTxt = cleanText(el.innerText || el.textContent);
        if (dTxt.length < 12) return;
        if (isMostlyLinks(el, dTxt.length)) return;
        var hasPunct = /[。！？▼▽・]/.test(dTxt);
        if (!hasPunct && dTxt.length < 28) return;
        var dKind = classifyParagraphKind(el, dTxt.length);
        var dRich = (dKind === "BODY") ? serializeRichText(el, false) : dTxt;
        pushText(dTxt, dRich, dKind);
      }
    });

    var joined = out.join("\n\n").trim();
    var proseOnly = out.filter(function(b) {
      return b.indexOf("[[IMG:") !== 0 && b.indexOf("[[VIDEO:") !== 0;
    }).map(stripRichMarkers).join("\n\n");

    // Treat "この記事は、現在リアルタイムで更新中です。" alone as incomplete so we keep polling
    var proseNoLiveNotice = proseOnly
      .replace(/この記事は、現在リアルタイムで更新中です。/g, "")
      .replace(/現在リアルタイムで更新中です。/g, "")
      .replace(/\s+/g, "");
    var isLiveStubOnly = proseOnly.indexOf("リアルタイムで更新中") !== -1 && proseNoLiveNotice.length < 80;

    // Extract JSON-LD articleBody as completeness fallback
    var ldBody = "";
    var ldNodes = document.querySelectorAll("script[type='application/ld+json']");
    for (var i = 0; i < ldNodes.length; i++) {
      try {
        var data = JSON.parse(ldNodes[i].textContent || "{}");
        var stack = Array.isArray(data) ? data : [data];
        while (stack.length > 0) {
          var cur = stack.shift();
          if (!cur || typeof cur !== "object") continue;
          if (typeof cur.articleBody === "string" && cur.articleBody.length > ldBody.length &&
              !wallPhrases.some(function(p) { return cur.articleBody.indexOf(p) !== -1; })) {
            ldBody = cur.articleBody.trim();
          }
          Object.keys(cur).forEach(function(key) {
            if (cur[key] && typeof cur[key] === "object") stack.push(cur[key]);
          });
        }
      } catch (e) {}
    }

    var ldCompactLen = ldBody
      .replace(/この記事は、現在リアルタイムで更新中です。/g, "")
      .replace(/\s+/g, "").length;
    var domCompactLen = proseNoLiveNotice.length;

    // Prefer DOM extraction (with inline photos/videos/formatting) whenever it has real prose
    if (!isLiveStubOnly && domCompactLen >= 45 && (proseOnly.match(/。/g) || []).length >= 1) {
      return JSON.stringify({ status: "ok", body: joined, image: imgUrl });
    }

    // Only use JSON-LD when DOM prose is genuinely missing or still loading
    if (ldCompactLen >= 80 && domCompactLen < 60) {
      return JSON.stringify({ status: "ok", body: ldBody, image: imgUrl });
    }

    return JSON.stringify({ status: "loading", body: "", image: imgUrl });
  } catch (err) {
    return JSON.stringify({ status: "loading", body: "", image: "" });
  }
})();
"""
