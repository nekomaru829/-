package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import androidx.compose.ui.graphics.Color
import com.example.data.DashboardNetworkRepository
import com.example.data.ExtractedArticleContent
import com.example.model.NewsArticle

/**
 * Clean warm-ivory ModalBottomSheet article reader supporting:
 * - Full-viewport NHK ONE WebView extraction behind the opaque reader (prevents 1dp zoom bug!)
 * - Inline photos rendered in exact reading order between paragraphs (`[[IMG:url|caption]]`)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewsArticleDetailSheet(
    article: NewsArticle?,
    @Suppress("UNUSED_PARAMETER") allArticles: List<NewsArticle> = emptyList(),
    onFetchArticleContent: suspend (String) -> ExtractedArticleContent = { url ->
        DashboardNetworkRepository().fetchFullArticleContent(url)
    },
    onDismiss: () -> Unit
) {
    if (article == null) return
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeUrl = remember(article.link) {
        val trimmed = DashboardNetworkRepository.normalizeNhkUrl(article.link.trim())
        if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else ""
    }
    val isNhkSource = remember(safeUrl, article.sourceName) {
        safeUrl.contains("nhk", ignoreCase = true) || article.sourceName.contains("NHK", ignoreCase = true)
    }

    var fullBodyText by remember(article.link) { mutableStateOf("") }
    var fetchedImageUrl by remember(article.link) { mutableStateOf("") }
    var isFetchingBody by remember(article.link) { mutableStateOf(safeUrl.isNotBlank()) }
    var fetchFailed by remember(article.link) { mutableStateOf(false) }

    var useNhkWebExtractor by remember(article.link) { mutableStateOf(false) }
    var showNhkConsentUi by remember(article.link) { mutableStateOf(false) }
    var nhkReloadTrigger by remember(article.link) { mutableIntStateOf(0) }
    var nhkExtractTrigger by remember(article.link) { mutableIntStateOf(0) }
    var nhkManualExtracting by remember(article.link) { mutableStateOf(false) }
    var nhkManualExtractHint by remember(article.link) { mutableStateOf("") }

    val safeThumbUrl = remember(article.thumbnailUrl) {
        article.thumbnailUrl.takeUnless { DashboardNetworkRepository.isGenericPlaceholderImageUrl(it) }.orEmpty()
    }
    val safeFetchedHeroUrl = remember(fetchedImageUrl) {
        fetchedImageUrl.takeUnless { DashboardNetworkRepository.isGenericPlaceholderImageUrl(it) }.orEmpty()
    }

    // Parse body blocks and detect if the first inline image is the SAME photo as the hero thumbnail (e.g. BBC low-res vs high-res!)
    val baseHeroCandidate = remember(safeThumbUrl, safeFetchedHeroUrl) {
        when {
            safeFetchedHeroUrl.isBlank() -> safeThumbUrl
            safeThumbUrl.isBlank() -> safeFetchedHeroUrl
            DashboardNetworkRepository.canonicalImageKey(safeFetchedHeroUrl) ==
                DashboardNetworkRepository.canonicalImageKey(safeThumbUrl) -> {
                if (DashboardNetworkRepository.imageWidthHint(safeFetchedHeroUrl) >=
                    DashboardNetworkRepository.imageWidthHint(safeThumbUrl)
                ) safeFetchedHeroUrl else safeThumbUrl
            }
            else -> safeFetchedHeroUrl
        }
    }
    val baseHeroKey = remember(baseHeroCandidate) {
        DashboardNetworkRepository.canonicalImageKey(baseHeroCandidate)
    }
    val parsedBlocks = remember(fullBodyText, isNhkSource) {
        if (fullBodyText.isBlank()) {
            emptyList()
        } else {
            val cleaned = if (isNhkSource) {
                DashboardNetworkRepository.stripTrailingNhkNoise(fullBodyText)
            } else {
                fullBodyText
            }
            if (cleaned.isBlank()) emptyList() else cleaned.split("\n\n")
        }
    }
    val matchingTopInlineImg = remember(parsedBlocks, baseHeroKey) {
        parsedBlocks.take(3).firstNotNullOfOrNull { block ->
            val inline = DashboardNetworkRepository.parseInlineImageMarker(block) ?: return@firstNotNullOfOrNull null
            val key = DashboardNetworkRepository.canonicalImageKey(inline.first)
            if (baseHeroKey.isNotBlank() && key == baseHeroKey) inline.first else null
        }.orEmpty()
    }
    val resolvedImageUrl = remember(baseHeroCandidate, matchingTopInlineImg) {
        if (matchingTopInlineImg.isNotBlank() &&
            DashboardNetworkRepository.imageWidthHint(matchingTopInlineImg) >=
            DashboardNetworkRepository.imageWidthHint(baseHeroCandidate)
        ) {
            matchingTopInlineImg
        } else {
            baseHeroCandidate
        }
    }
    val resolvedHeroKey = remember(resolvedImageUrl) {
        DashboardNetworkRepository.canonicalImageKey(resolvedImageUrl)
    }
    var imageFailed by remember(resolvedImageUrl) { mutableStateOf(false) }
    var imageLoaded by remember(resolvedImageUrl) { mutableStateOf(false) }
    val imageAlpha by animateFloatAsState(
        targetValue = if (imageLoaded) 1f else 0.15f,
        animationSpec = tween(260),
        label = "article_image_alpha"
    )
    val scrollState = rememberScrollState()

    LaunchedEffect(safeUrl) {
        if (safeUrl.isBlank()) {
            isFetchingBody = false
            return@LaunchedEffect
        }
        isFetchingBody = true
        fetchFailed = false
        useNhkWebExtractor = false
        showNhkConsentUi = false

        val fetched = runCatching { onFetchArticleContent(safeUrl) }
            .getOrDefault(ExtractedArticleContent())
        if (fetched.imageUrl.isNotBlank()) {
            fetchedImageUrl = fetched.imageUrl.trim()
        }
        val cleanText = fetched.bodyText.trim()
        val isUsableBody = cleanText.isNotBlank() &&
            !DashboardNetworkRepository.isConsentOrWallBoilerplate(cleanText) &&
            !DashboardNetworkRepository.isLiveStubBoilerplate(cleanText)

        if (isNhkSource) {
            // Show fast OkHttp prose immediately only if it is real body text (not a live-update stub),
            // and ALWAYS run NhkArticleWebExtractor to load full live updates, inline photos, and videos.
            if (isUsableBody) {
                fullBodyText = cleanText
            }
            useNhkWebExtractor = true
            isFetchingBody = true
            fetchFailed = false
        } else if (isUsableBody) {
            fullBodyText = cleanText
            isFetchingBody = false
            fetchFailed = false
        } else {
            fetchFailed = true
            isFetchingBody = false
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colorScheme.surfaceContainerLow,
        contentColor = colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .testTag("news_detail_sheet")
        ) {
            // Top bar: source/date label + 確認 (open in browser) + close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(start = 20.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${article.sourceName}・${article.pubDateLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (safeUrl.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = colorScheme.secondaryContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                HapticUtils.tick(context)
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                                }
                            }
                            .testTag("open_article_confirm_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "ブラウザで確認",
                                tint = colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "確認",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colorScheme.onSecondaryContainer,
                                maxLines = 1
                            )
                        }
                    }
                }
                IconButton(
                    onClick = {
                        HapticUtils.tick(context)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("close_article_button")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "閉じる", tint = colorScheme.onSurface)
                }
            }

            // Fixed 3.dp progress slot so loading never shifts content vertically
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            ) {
                if (isFetchingBody && !showNhkConsentUi) {
                    LinearProgressIndicator(
                        color = colorScheme.primary,
                        trackColor = colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    HorizontalDivider(color = colorScheme.outlineVariant)
                }
            }

            // Main content area: WebView ALWAYS gets full mobile viewport size behind opaque reader
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (useNhkWebExtractor && !showNhkConsentUi) {
                    NhkArticleWebExtractor(
                        url = safeUrl,
                        showConsentUi = false,
                        onConsentRequired = { showNhkConsentUi = true },
                        onArticleExtracted = { extracted ->
                            val newText = extracted.bodyText.trim()
                            val hasMedia = DashboardNetworkRepository.hasInlineMediaMarkers(newText)
                            val prevHasMedia = DashboardNetworkRepository.hasInlineMediaMarkers(fullBodyText)
                            if (newText.isNotBlank() && (fullBodyText.isBlank() || hasMedia || !prevHasMedia || newText.length >= fullBodyText.length * 0.7)) {
                                fullBodyText = newText
                            }
                            if (extracted.imageUrl.isNotBlank() && fetchedImageUrl.isBlank()) {
                                fetchedImageUrl = extracted.imageUrl
                            }
                            useNhkWebExtractor = false
                            showNhkConsentUi = false
                            isFetchingBody = false
                            fetchFailed = false
                        },
                        onExtractionFailed = {
                            useNhkWebExtractor = false
                            showNhkConsentUi = false
                            isFetchingBody = false
                            fetchFailed = fullBodyText.isBlank()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Opaque reader overlays the hidden extractor cleanly
                Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colorScheme.surfaceContainerLow)
                            .nestedScroll(rememberVerticalOverscrollLock())
                            .verticalScroll(scrollState)
                            .padding(horizontal = 22.dp, vertical = 16.dp)
                            .testTag("article_reader_body"),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            lineHeight = 30.sp
                        )

                        if (resolvedImageUrl.isNotBlank() && !imageFailed) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(214.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(colorScheme.surfaceContainerHigh)
                                    .testTag("article_reader_image")
                            ) {
                                AsyncImage(
                                    model = resolvedImageUrl,
                                    contentDescription = article.title,
                                    contentScale = ContentScale.Crop,
                                    onSuccess = { imageLoaded = true },
                                    onError = { imageFailed = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(imageAlpha)
                                )
                            }
                        }

                        if (parsedBlocks.isNotEmpty()) {
                            val seenInlineKeys = mutableSetOf<String>()
                            parsedBlocks.forEach { block ->
                                val inlineImg = DashboardNetworkRepository.parseInlineImageMarker(block)
                                val inlineVideo = if (inlineImg == null) {
                                    DashboardNetworkRepository.parseInlineVideoMarker(block)
                                } else null
                                when {
                                    inlineImg != null -> {
                                        val (imgUrl, caption) = inlineImg
                                        val key = DashboardNetworkRepository.canonicalImageKey(imgUrl)
                                        val isPlaceholder = DashboardNetworkRepository.isGenericPlaceholderImageUrl(imgUrl)
                                        val isHeroDuplicate = resolvedHeroKey.isNotBlank() && key == resolvedHeroKey
                                        if (!isPlaceholder && !isHeroDuplicate && (key.isBlank() || seenInlineKeys.add(key))) {
                                            ArticleInlinePhoto(
                                                imageUrl = imgUrl,
                                                caption = caption,
                                                fallbackDescription = article.title
                                            )
                                        }
                                    }
                                    inlineVideo != null && !isNhkSource -> {
                                        val (posterUrl, videoUrl, caption) = inlineVideo
                                        ArticleInlineVideo(
                                            posterUrl = posterUrl,
                                            caption = caption,
                                            fallbackDescription = article.title,
                                            onOpenVideo = {
                                                val sanitizedVideo = videoUrl.takeIf {
                                                    DashboardNetworkRepository.isUsableExternalVideoUrl(it)
                                                }.orEmpty()
                                                val target = sanitizedVideo.ifBlank { safeUrl }
                                                if (target.isNotBlank()) {
                                                    HapticUtils.tick(context)
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                                                    }
                                                }
                                            }
                                        )
                                    }
                                    inlineVideo != null -> Unit
                                    else -> {
                                        val rich = DashboardNetworkRepository.parseRichTextBlock(block)
                                        if (rich.text.isNotBlank()) {
                                            when (rich.kind) {
                                                DashboardNetworkRepository.Companion.RichTextKind.HEADING_LG -> {
                                                    Text(
                                                        text = rich.text.replace("**", ""),
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 20.sp,
                                                        lineHeight = 28.sp,
                                                        color = colorScheme.onSurface,
                                                        modifier = Modifier.padding(top = 6.dp)
                                                    )
                                                }
                                                DashboardNetworkRepository.Companion.RichTextKind.HEADING_MD -> {
                                                    Text(
                                                        text = rich.text.replace("**", ""),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 18.sp,
                                                        lineHeight = 26.sp,
                                                        color = colorScheme.onSurface,
                                                        modifier = Modifier.padding(top = 4.dp)
                                                    )
                                                }
                                                DashboardNetworkRepository.Companion.RichTextKind.LARGE -> {
                                                    Text(
                                                        text = rich.text.replace("**", ""),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.Medium,
                                                        fontSize = 18.sp,
                                                        lineHeight = 28.sp,
                                                        color = colorScheme.onSurface
                                                    )
                                                }
                                                DashboardNetworkRepository.Companion.RichTextKind.BOLD -> {
                                                    Text(
                                                        text = rich.text.replace("**", ""),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colorScheme.onSurface,
                                                        lineHeight = 27.sp
                                                    )
                                                }
                                                DashboardNetworkRepository.Companion.RichTextKind.BODY -> {
                                                    Text(
                                                        text = buildRichAnnotatedString(rich.text, colorScheme.onSurface),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = colorScheme.onSurface.copy(alpha = 0.92f),
                                                        lineHeight = 27.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = article.summary.ifBlank { article.title },
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurface.copy(alpha = 0.92f),
                                lineHeight = 27.sp
                            )

                            if (isFetchingBody) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isNhkSource) "NHKの全文を読み込み中です..." else "全文を読み込み中です...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            } else if (fetchFailed && safeUrl.isNotBlank()) {
                                HorizontalDivider(color = colorScheme.outlineVariant)
                                Text(
                                    text = if (isNhkSource) {
                                        "NHKの全文を取得できませんでした。右上の「確認」または下のボタンからブラウザで開いて本文を確認できます。"
                                    } else {
                                        "このサイトは全文の自動取得に対応していないため、要約を表示しています。右上の「確認」または下のボタンから元記事を開けます。"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    lineHeight = 20.sp
                                )
                                if (isNhkSource) {
                                    TextButton(
                                        onClick = {
                                            useNhkWebExtractor = true
                                            showNhkConsentUi = true
                                            isFetchingBody = true
                                        },
                                        modifier = Modifier.testTag("nhk_open_consent_button")
                                    ) {
                                        Text("NHKの確認画面を開いて全文を読み込む", color = colorScheme.primary)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
            }

            if (safeUrl.isNotBlank()) {
                Button(
                    onClick = {
                        HapticUtils.tick(context)
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.primary,
                        contentColor = colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(48.dp)
                        .testTag("open_article_external_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ブラウザで元記事を開く")
                }
            }
        }
    }

    // Full-screen unobstructed Dialog for NHK's one-time confirmation screen so
    // ModalBottomSheet never steals touches/scrolls or clips fixed bottom buttons.
    if (useNhkWebExtractor && showNhkConsentUi && safeUrl.isNotBlank()) {
        Dialog(
            onDismissRequest = {
                showNhkConsentUi = false
                useNhkWebExtractor = false
                isFetchingBody = false
                fetchFailed = true
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainerLow)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("nhk_consent_dialog")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(start = 4.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            HapticUtils.tick(context)
                            showNhkConsentUi = false
                            useNhkWebExtractor = false
                            nhkManualExtracting = false
                            nhkManualExtractHint = ""
                            isFetchingBody = false
                            fetchFailed = true
                        },
                        modifier = Modifier.testTag("close_nhk_consent_button")
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "閉じる", tint = colorScheme.onSurface)
                    }
                    Text(
                        text = "NHK 確認",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            HapticUtils.tick(context)
                            nhkManualExtractHint = ""
                            nhkReloadTrigger++
                        },
                        modifier = Modifier.testTag("reload_nhk_consent_button")
                    ) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "再読み込み", tint = colorScheme.onSurface)
                    }
                    IconButton(
                        onClick = {
                            HapticUtils.tick(context)
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
                            }
                        },
                        modifier = Modifier.testTag("browser_nhk_consent_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = "ブラウザで開く",
                            tint = colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Button(
                        onClick = {
                            HapticUtils.tick(context)
                            nhkManualExtracting = true
                            nhkManualExtractHint = ""
                            nhkExtractTrigger++
                        },
                        enabled = !nhkManualExtracting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(38.dp)
                            .testTag("nhk_consent_ok_button")
                    ) {
                        if (nhkManualExtracting) {
                            CircularProgressIndicator(
                                color = colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Text(
                                text = "OK",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        nhkManualExtracting -> "記事の本文を読み込んでいます..."
                        nhkManualExtractHint.isNotBlank() -> nhkManualExtractHint
                        else -> "設定が終わったら右上の「OK」を押すと、全文をリーダー表示します。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (nhkManualExtractHint.isNotBlank()) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (nhkManualExtractHint.isNotBlank()) {
                                colorScheme.secondaryContainer
                            } else {
                                colorScheme.surfaceContainerHigh
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
                HorizontalDivider(color = colorScheme.outlineVariant)
                NhkArticleWebExtractor(
                    url = safeUrl,
                    showConsentUi = true,
                    reloadTrigger = nhkReloadTrigger,
                    extractTrigger = nhkExtractTrigger,
                    onConsentRequired = {},
                    onArticleExtracted = { extracted ->
                        fullBodyText = extracted.bodyText
                        if (extracted.imageUrl.isNotBlank() && fetchedImageUrl.isBlank()) {
                            fetchedImageUrl = extracted.imageUrl
                        }
                        useNhkWebExtractor = false
                        showNhkConsentUi = false
                        nhkManualExtracting = false
                        nhkManualExtractHint = ""
                        isFetchingBody = false
                        fetchFailed = false
                    },
                    onManualExtractFinished = { success ->
                        nhkManualExtracting = false
                        if (!success) {
                            nhkManualExtractHint = "本文をまだ確認できませんでした。設定完了後にもう一度OKを押してください。"
                        }
                    },
                    onExtractionFailed = {
                        useNhkWebExtractor = false
                        showNhkConsentUi = false
                        nhkManualExtracting = false
                        nhkManualExtractHint = ""
                        isFetchingBody = false
                        fetchFailed = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ArticleInlinePhoto(
    imageUrl: String,
    caption: String,
    fallbackDescription: String
) {
    var failed by remember(imageUrl) { mutableStateOf(false) }
    var loaded by remember(imageUrl) { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (loaded) 1f else 0.15f,
        animationSpec = tween(260),
        label = "inline_article_img_alpha"
    )
    if (failed) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("article_inline_image"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = caption.ifBlank { fallbackDescription },
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                onError = { failed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(alpha)
            )
        }
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
private fun ArticleInlineVideo(
    posterUrl: String,
    caption: String,
    fallbackDescription: String,
    onOpenVideo: () -> Unit
) {
    var posterFailed by remember(posterUrl) { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("article_inline_video"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onOpenVideo,
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .height(206.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (posterUrl.isNotBlank() && !posterFailed) {
                    AsyncImage(
                        model = posterUrl,
                        contentDescription = caption.ifBlank { fallbackDescription },
                        contentScale = ContentScale.Crop,
                        onError = { posterFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colorScheme.scrim.copy(alpha = 0.40f))
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colorScheme.surfaceContainerHighest.copy(alpha = 0.90f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "動画",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = colorScheme.primaryContainer.copy(alpha = 0.95f),
                    modifier = Modifier
                        .size(56.dp)
                        .align(Alignment.Center)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "動画を再生",
                            tint = colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
        }
    }
}

private fun buildRichAnnotatedString(raw: String, boldColor: Color): AnnotatedString {
    if (!raw.contains("**")) return AnnotatedString(raw)
    return buildAnnotatedString {
        var idx = 0
        while (idx < raw.length) {
            val open = raw.indexOf("**", idx)
            if (open < 0) {
                append(raw.substring(idx))
                break
            }
            if (open > idx) {
                append(raw.substring(idx, open))
            }
            val close = raw.indexOf("**", open + 2)
            if (close < 0) {
                append(raw.substring(open + 2))
                break
            }
            val boldSegment = raw.substring(open + 2, close)
            if (boldSegment.isNotEmpty()) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                    append(boldSegment)
                }
            }
            idx = close + 2
        }
    }
}
