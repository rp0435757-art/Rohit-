package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import com.example.ui.theme.ReaderCharcoal
import com.example.ui.theme.ReaderTrueBlack
import com.example.ui.theme.ReaderWarmPaper
import com.example.ui.viewmodel.ReaderUiState
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    uiState: ReaderUiState,
    onBack: () -> Unit,
    onPageChanged: (Int) -> Unit,
    onSetReadingMode: (ReadingMode) -> Unit,
    onSetBackground: (ReaderBackground) -> Unit,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onToggleBookmark: () -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var hudVisible by remember { mutableStateOf(true) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var customBrightness by remember { mutableFloatStateOf(-1f) } // -1f = system default
    val scope = rememberCoroutineScope()

    val view = LocalView.current
    val context = LocalContext.current

    // Keep Screen On handling
    DisposableEffect(uiState.keepScreenOn, view) {
        val prev = view.keepScreenOn
        view.keepScreenOn = uiState.keepScreenOn
        onDispose { view.keepScreenOn = prev }
    }

    // Window brightness override (cleanly restored on exit)
    DisposableEffect(customBrightness, context) {
        val activity = context as? Activity
        val window = activity?.window
        val previousBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window != null && customBrightness >= 0f) {
            val attrs = window.attributes
            attrs.screenBrightness = customBrightness.coerceIn(0.05f, 1f)
            window.attributes = attrs
        }
        onDispose {
            if (window != null && customBrightness >= 0f) {
                val attrs = window.attributes
                attrs.screenBrightness = previousBrightness
                window.attributes = attrs
            }
        }
    }

    val bgColor = when (uiState.background) {
        ReaderBackground.OLED_BLACK -> ReaderTrueBlack
        ReaderBackground.CHARCOAL -> ReaderCharcoal
        ReaderBackground.WARM_PAPER -> ReaderWarmPaper
    }

    val onBgColor = if (uiState.background == ReaderBackground.WARM_PAPER) {
        Color(0xFF1F1C18)
    } else {
        Color.White
    }

    // State for pager / webtoon jumping via slider or tap zones
    var jumpRequest by remember { mutableStateOf<Pair<Int, Long>?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        when {
            uiState.isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Loading pages…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = onBgColor.copy(alpha = 0.75f)
                    )
                }
            }

            uiState.errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.titleMedium,
                        color = onBgColor,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry")
                    }
                }
            }

            uiState.pages.isNotEmpty() -> {
                androidx.compose.runtime.key(uiState.chapter?.id) {
                when (uiState.readingMode) {
                    ReadingMode.WEBTOON -> {
                        val listState = rememberLazyListState(
                            initialFirstVisibleItemIndex = uiState.currentPage.coerceIn(0, uiState.pages.lastIndex)
                        )
                        val visibleIndex by remember {
                            derivedStateOf { listState.firstVisibleItemIndex }
                        }
                        LaunchedEffect(visibleIndex) {
                            onPageChanged(visibleIndex)
                        }
                        LaunchedEffect(jumpRequest) {
                            val target = jumpRequest?.first ?: return@LaunchedEffect
                            listState.scrollToItem(target.coerceIn(0, uiState.pages.lastIndex))
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { hudVisible = !hudVisible }
                                .testTag("reader_webtoon_list")
                        ) {
                            itemsIndexed(
                                items = uiState.pages,
                                key = { idx, src -> "${uiState.chapter?.id}_${idx}_$src" }
                            ) { index, pageSrc ->
                                ReaderPageImage(
                                    source = pageSrc,
                                    pageNumber = index + 1,
                                    contentScale = ContentScale.FillWidth,
                                    onBgColor = onBgColor,
                                    allowZoom = false,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (uiState.hasNextChapter) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp, vertical = 40.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Button(
                                            onClick = onNextChapter,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                        ) {
                                            Text("Next Chapter")
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    ReadingMode.PAGED_RTL, ReadingMode.PAGED_LTR -> {
                        val isRtl = uiState.readingMode == ReadingMode.PAGED_RTL
                        val pagerState = rememberPagerState(
                            initialPage = uiState.currentPage.coerceIn(0, uiState.pages.lastIndex),
                            pageCount = { uiState.pages.size }
                        )

                        LaunchedEffect(pagerState.currentPage) {
                            onPageChanged(pagerState.currentPage)
                        }
                        LaunchedEffect(jumpRequest) {
                            val target = jumpRequest?.first ?: return@LaunchedEffect
                            pagerState.scrollToPage(target.coerceIn(0, uiState.pages.lastIndex))
                        }

                        HorizontalPager(
                            state = pagerState,
                            reverseLayout = isRtl,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("reader_horizontal_pager")
                        ) { pageIndex ->
                            ReaderPageImage(
                                source = uiState.pages[pageIndex],
                                pageNumber = pageIndex + 1,
                                contentScale = ContentScale.Fit,
                                onBgColor = onBgColor,
                                allowZoom = true,
                                onTapZone = { xFraction ->
                                    if (!uiState.tapNavigation) {
                                        hudVisible = !hudVisible
                                    } else {
                                        when {
                                            xFraction < 0.28f -> {
                                                val delta = if (isRtl) 1 else -1
                                                val target = pagerState.currentPage + delta
                                                if (target in 0..uiState.pages.lastIndex) {
                                                    scope.launch { pagerState.animateScrollToPage(target) }
                                                } else if (delta > 0 && uiState.hasNextChapter) {
                                                    onNextChapter()
                                                } else if (delta < 0 && uiState.hasPrevChapter) {
                                                    onPrevChapter()
                                                }
                                            }
                                            xFraction > 0.72f -> {
                                                val delta = if (isRtl) -1 else 1
                                                val target = pagerState.currentPage + delta
                                                if (target in 0..uiState.pages.lastIndex) {
                                                    scope.launch { pagerState.animateScrollToPage(target) }
                                                } else if (delta > 0 && uiState.hasNextChapter) {
                                                    onNextChapter()
                                                } else if (delta < 0 && uiState.hasPrevChapter) {
                                                    onPrevChapter()
                                                }
                                            }
                                            else -> hudVisible = !hudVisible
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
                }
            }
        }

        // Top Floating HUD
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Surface(
                color = Color(0xE6111318),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reader_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = uiState.series?.title ?: "Reader",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.chapter?.title ?: ""} · ${uiState.readingMode.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("reader_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.isCurrentPageBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_bookmark),
                            tint = if (uiState.isCurrentPageBookmarked) MaterialTheme.colorScheme.primary else Color.White
                        )
                    }

                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("reader_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = stringResource(R.string.cd_reader_settings),
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Bottom Floating HUD Scrubber
        AnimatedVisibility(
            visible = hudVisible && uiState.pages.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = Color(0xE6111318),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onPrevChapter,
                            enabled = uiState.hasPrevChapter
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.NavigateBefore,
                                contentDescription = stringResource(R.string.cd_prev_chapter),
                                tint = if (uiState.hasPrevChapter) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Slider(
                                value = uiState.currentPage.toFloat(),
                                onValueChange = { newVal ->
                                    val idx = newVal.toInt().coerceIn(0, uiState.pages.lastIndex)
                                    jumpRequest = idx to System.nanoTime()
                                    onPageChanged(idx)
                                },
                                valueRange = 0f..(uiState.pages.lastIndex.coerceAtLeast(1)).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reader_page_slider")
                            )
                            Text(
                                text = "PAGE ${uiState.currentPage + 1} / ${uiState.pages.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }

                        IconButton(
                            onClick = onNextChapter,
                            enabled = uiState.hasNextChapter
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.NavigateNext,
                                contentDescription = stringResource(R.string.cd_next_chapter),
                                tint = if (uiState.hasNextChapter) Color.White else Color.White.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Reader Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Reading mode
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reading Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReadingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.readingMode == mode,
                                onClick = { onSetReadingMode(mode) },
                                label = { Text(mode.shortLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Background
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Page Canvas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReaderBackground.entries.forEach { bg ->
                            FilterChip(
                                selected = uiState.background == bg,
                                onClick = { onSetBackground(bg) },
                                label = { Text(bg.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Screen Brightness Override
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Screen Brightness",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (customBrightness < 0f) "System" else "${(customBrightness * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Slider(
                        value = if (customBrightness < 0f) 0.5f else customBrightness,
                        onValueChange = { customBrightness = it },
                        valueRange = 0.05f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                // Keep screen on switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Keep Screen On",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Prevent display timeout while reading",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.keepScreenOn,
                        onCheckedChange = onSetKeepScreenOn
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ReaderPageImage(
    source: String,
    pageNumber: Int,
    contentScale: ContentScale,
    onBgColor: Color,
    allowZoom: Boolean,
    onTapZone: ((Float) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var scale by remember(source) { mutableFloatStateOf(1f) }
    var offset by remember(source) { mutableStateOf(Offset.Zero) }

    val model: Any = if (source.startsWith("http")) source else File(source)

    val gestureModifier = if (allowZoom) {
        Modifier
            .pointerInput(source) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.2f
                        }
                    },
                    onTap = { tapOffset ->
                        val frac = if (size.width > 0) tapOffset.x / size.width.toFloat() else 0.5f
                        onTapZone?.invoke(frac)
                    }
                )
            }
            .pointerInput(source) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                    if (nextScale > 1.01f) {
                        val maxX = (size.width * (nextScale - 1f)) / 2f
                        val maxY = (size.height * (nextScale - 1f)) / 2f
                        offset = Offset(
                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    } else {
                        offset = Offset.Zero
                    }
                    scale = nextScale
                }
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier.then(gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(model)
                .crossfade(false)
                .build(),
            contentDescription = "Page $pageNumber",
            contentScale = contentScale,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "$pageNumber",
                            style = MaterialTheme.typography.labelMedium,
                            color = onBgColor.copy(alpha = 0.5f)
                        )
                    }
                }
            },
            error = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Page $pageNumber failed to load",
                        style = MaterialTheme.typography.bodySmall,
                        color = onBgColor.copy(alpha = 0.6f)
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}
