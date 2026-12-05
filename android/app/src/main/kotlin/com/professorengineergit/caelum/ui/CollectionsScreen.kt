package com.professorengineergit.caelum.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.professorengineergit.caelum.R
import com.professorengineergit.caelum.core.CosmicImage
import com.professorengineergit.caelum.core.DailyPicker
import com.professorengineergit.caelum.data.toImage
import com.professorengineergit.caelum.ui.theme.Obsidian

/**
 * Which collections the daily wallpaper comes from — APOD alone, or a daily draw from
 * several — with today's wallpaper on top: preview it, or swap it for another.
 */
@Composable
fun CollectionsScreen(
    state: UiState,
    onBack: () -> Unit,
    onChange: (Set<String>) -> Unit,
    onPreview: (CosmicImage) -> Unit,
    onSkip: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val selection = state.settings.dailySources
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    // A tile that refuses to be unselected (the last one) gives a little shake.
    val shakes = remember { mutableStateMapOf<String, Int>() }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.collections_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 100.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "today", span = { GridItemSpan(maxLineSpan) }) {
                TodayCard(state = state, onPreview = onPreview, onSkip = onSkip)
            }
            item(key = "mode", span = { GridItemSpan(maxLineSpan) }) {
                ModeExplainer(selection)
            }
            itemsIndexed(state.sources, key = { _, source -> source.id }) { index, source ->
                val selected = source.id in selection
                val shake = remember { Animatable(0f) }
                val count = shakes[source.id] ?: 0
                LaunchedEffect(count) {
                    if (count == 0) return@LaunchedEffect
                    for (x in listOf(10f, -8f, 6f, -3f, 0f)) shake.animateTo(x, spring(stiffness = 4000f))
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(shake.value.dp.roundToPx(), 0) },
                    contentAlignment = Alignment.Center,
                ) {
                    SourceTile(
                        source = source,
                        cover = (state.feeds[source.id] as? Feed.Ready)?.images?.firstOrNull { !it.isVideo }?.thumbnailUrl(small = true),
                        polygonIndex = index,
                        selected = selected,
                        onClick = {
                            when {
                                !selected -> {
                                    haptics.toggle(true)
                                    onChange(selection + source.id)
                                }
                                selection.size > 1 -> {
                                    haptics.toggle(false)
                                    onChange(selection - source.id)
                                }
                                else -> {
                                    haptics.error()
                                    shakes[source.id] = count + 1
                                }
                            }
                        },
                    )
                }
            }
            item(key = "bottom", span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Spacer(Modifier.height(24.dp))
                    Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
                }
            }
        }
    }
}

/** Today's wallpaper, big, with "Preview" and "Another picture". */
@Composable
private fun TodayCard(state: UiState, onPreview: (CosmicImage) -> Unit, onSkip: () -> Unit) {
    val haptics = LocalHaptics.current
    val applied = state.settings.lastApplied
    val image = applied?.toImage()
    val source = applied?.let { a -> state.sources.firstOrNull { it.id == a.sourceId } }

    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Obsidian),
            ) {
                val slow = MaterialTheme.motionScheme.slowEffectsSpec<Float>()
                // While another picture is on its way, the current one sinks back a little.
                val sink by animateFloatAsState(
                    targetValue = if (state.skipping) 0.92f else 1f,
                    animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
                    label = "today-sink",
                )
                val dim by animateFloatAsState(
                    targetValue = if (state.skipping) 0.45f else 1f,
                    animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    label = "today-dim",
                )
                AnimatedContent(
                    targetState = image,
                    contentKey = { it?.id },
                    transitionSpec = { fadeIn(slow).togetherWith(fadeOut(slow)) },
                    label = "today",
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = sink
                            scaleY = sink
                            alpha = dim
                        },
                ) { shown ->
                    if (shown != null) {
                        ProgressiveImage(shown, Modifier.fillMaxSize())
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.today_none),
                                color = Color.White.copy(alpha = 0.7f),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.skipping,
                    enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                        scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec(), initialScale = 0.5f),
                    exit = fadeOut(MaterialTheme.motionScheme.defaultEffectsSpec()) +
                        scaleOut(MaterialTheme.motionScheme.defaultSpatialSpec(), targetScale = 0.5f),
                    modifier = Modifier.align(Alignment.Center),
                ) {
                    ContainedLoadingIndicator(Modifier.size(64.dp))
                }
                // A soft shade so the label stays readable on bright pictures.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(96.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Obsidian.copy(alpha = 0.75f)))),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                ) {
                    Text(
                        stringResource(R.string.today_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.75f),
                    )
                    val title = image?.title?.takeIf { it.isNotBlank() } ?: source?.name
                    if (title != null) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (source != null) {
                    Row(
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(CircleShape)
                            .background(Obsidian.copy(alpha = 0.55f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(source.accent)))
                        Text(source.name, style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        haptics.open()
                        image?.let(onPreview)
                    },
                    enabled = image != null,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.preview))
                }
                Button(
                    // Stays bright while it works: the indicator inside says "busy", not a grey button.
                    onClick = {
                        if (!state.skipping) {
                            haptics.orbit()
                            onSkip()
                        }
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1.3f).height(52.dp),
                ) {
                    if (state.skipping) {
                        LoadingIndicator(Modifier.size(24.dp), color = LocalContentColor.current)
                    } else {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(if (state.skipping) R.string.widget_busy else R.string.widget_action), maxLines = 1)
                }
            }
        }
    }
}

/** One line on what the selection does: APOD's newest picture, or a daily draw. */
@Composable
private fun ModeExplainer(selection: Set<String>) {
    val apodOnly = DailyPicker.isApodOnly(selection)
    val icon: ImageVector = if (apodOnly) Icons.Rounded.NewReleases else Icons.Rounded.AutoAwesome
    val shape = (if (apodOnly) MaterialShapes.Cookie9Sided else MaterialShapes.Sunny).toShape()
    Row(
        Modifier.padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
        AnimatedContent(
            targetState = apodOnly,
            transitionSpec = { fadeIn(effects).togetherWith(fadeOut(effects)) },
            label = "mode",
        ) { only ->
            Text(
                stringResource(if (only) R.string.collections_mode_apod else R.string.collections_mode_mix, selection.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
