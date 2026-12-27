package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.NewsArticle
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private const val VIRTUAL_LOOP_MULTIPLIER = 1000

internal fun mapRealIndexToDotIndex(realIndex: Int, totalCount: Int, maxDots: Int = 12): Int {
    if (totalCount <= 1) return 0
    val dotCount = minOf(totalCount, maxDots)
    if (dotCount <= 1) return 0
    val clamped = realIndex.coerceIn(0, totalCount - 1)
    if (totalCount == dotCount) return clamped
    return ((clamped.toFloat() / (totalCount - 1).toFloat()) * (dotCount - 1))
        .roundToInt()
        .coerceIn(0, dotCount - 1)
}

@Composable
fun NewsSection(
    articles: List<NewsArticle>,
    selectedIndex: Int,
    isLoading: Boolean,
    errorMessage: String?,
    cardColor: Color,
    onOpenArticle: (NewsArticle) -> Unit,
    @Suppress("UNUSED_PARAMETER") onNextArticle: () -> Unit = {},
    onSelectArticleIndex: (Int) -> Unit = {},
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val count = articles.size
    val safeSelectedIndex = if (count > 0) selectedIndex.coerceIn(0, count - 1) else 0
    val virtualCount = if (count > 1) count * VIRTUAL_LOOP_MULTIPLIER else count.coerceAtLeast(1)
    val baseStart = if (count > 1) (VIRTUAL_LOOP_MULTIPLIER / 2) * count else 0
    val initialVirtualPage = baseStart + safeSelectedIndex

    val pagerState = rememberPagerState(
        initialPage = initialVirtualPage,
        pageCount = { virtualCount }
    )

    val currentRealIndex = if (count > 0) pagerState.currentPage % count else 0

    // Keep ViewModel selectedIndex aligned when user swipes horizontally (including wrap-around)
    LaunchedEffect(currentRealIndex, count) {
        if (count > 0 && currentRealIndex != safeSelectedIndex) {
            onSelectArticleIndex(currentRealIndex)
        }
    }

    // Re-center if article list changes completely (e.g. RSS source switch)
    LaunchedEffect(count) {
        if (count > 1) {
            val targetVirtual = (VIRTUAL_LOOP_MULTIPLIER / 2) * count + safeSelectedIndex
            if (pagerState.currentPage % count != safeSelectedIndex) {
                pagerState.scrollToPage(targetVirtual)
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        PillSectionHeader(
            title = "ニュース",
            trailingBadge = if (count > 0) "${currentRealIndex + 1}/$count" else null
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .testTag("news_card"),
            shape = RoundedCornerShape(22.dp),
            color = cardColor
        ) {
            when {
                isLoading && articles.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            strokeWidth = 2.dp
                        )
                    }
                }

                articles.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = errorMessage ?: "ニュースを読み込めませんでした",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "再読み込み",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                else -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .testTag("news_horizontal_pager")
                        ) { virtualPage ->
                            val realIndex = virtualPage % count
                            val article = articles[realIndex]
                            val pageOffset = (
                                (pagerState.currentPage - virtualPage) + pagerState.currentPageOffsetFraction
                            ).absoluteValue

                            NewsArticlePage(
                                article = article,
                                pageOffset = pageOffset,
                                onOpenArticle = { onOpenArticle(article) }
                            )
                        }

                        // Accurate page indicator dots: first article -> first dot, last article -> last dot
                        if (count > 1) {
                            val dotCount = minOf(count, 12)
                            val activeDot = mapRealIndexToDotIndex(
                                realIndex = currentRealIndex,
                                totalCount = count,
                                maxDots = 12
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                                    .testTag("news_page_indicator_row"),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(dotCount) { index ->
                                    val isCurrent = index == activeDot
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isCurrent) 16.dp else 5.dp,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "news_dot_width"
                                    )
                                    val dotColor by animateColorAsState(
                                        targetValue = if (isCurrent) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        animationSpec = tween(200),
                                        label = "news_dot_color"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .height(4.dp)
                                            .width(dotWidth)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsArticlePage(
    article: NewsArticle,
    pageOffset: Float,
    onOpenArticle: () -> Unit
) {
    val safeThumb = remember(article.thumbnailUrl) {
        article.thumbnailUrl.takeUnless {
            com.example.data.DashboardNetworkRepository.isGenericPlaceholderImageUrl(it)
        }.orEmpty()
    }
    var imageLoadFailed by remember(safeThumb) { mutableStateOf(false) }
    val showThumbnail = safeThumb.isNotBlank() && !imageLoadFailed

    val frac = 1f - pageOffset.coerceIn(0f, 1f)
    val scale = 0.92f + (1f - 0.92f) * frac
    val alpha = 0.4f + (1f - 0.4f) * frac

    Column(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                translationX = if (pageOffset > 0f) pageOffset * 18f else 0f
            }
            .clickable(onClick = onOpenArticle)
            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = article.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 17.sp,
            lineHeight = 23.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = if (showThumbnail) Arrangement.spacedBy(14.dp) else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = article.summary.ifBlank { article.title },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 18.sp,
                maxLines = if (showThumbnail) 4 else 5,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (showThumbnail) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = safeThumb,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        onError = { imageLoadFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${article.sourceName}・${article.pubDateLabel}・タップで全文を読む",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
