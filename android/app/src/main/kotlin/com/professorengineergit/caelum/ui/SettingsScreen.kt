package com.professorengineergit.caelum.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.professorengineergit.caelum.core.DailyPicker
import com.professorengineergit.caelum.data.WidgetStyle
import com.professorengineergit.caelum.data.toImage
import com.professorengineergit.caelum.ui.theme.Obsidian
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SwipeLeft
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.graphics.shapes.RoundedPolygon
import com.professorengineergit.caelum.BuildConfig
import com.professorengineergit.caelum.R
import com.professorengineergit.caelum.data.ColorMode
import com.professorengineergit.caelum.data.DailyResult
import com.professorengineergit.caelum.work.DailyWallpaper
import com.professorengineergit.caelum.data.WallpaperTarget

@Composable
fun SettingsScreen(
    state: UiState,
    onBack: () -> Unit,
    onDailyEnabled: (Boolean) -> Unit,
    onDailyTarget: (WallpaperTarget) -> Unit,
    onUnmeteredOnly: (Boolean) -> Unit,
    onColorMode: (ColorMode) -> Unit,
    onScrolling: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onOpenCollections: () -> Unit,
    onSkipTarget: (WallpaperTarget) -> Unit,
    onWidgetStyle: (WidgetStyle) -> Unit,
    onPinWidget: suspend () -> Boolean,
    focusWidget: Boolean = false,
    onWidgetFocused: () -> Unit = {},
) {
    val settings = state.settings
    val scope = rememberCoroutineScope()
    val glowColor = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    // Every switch and choice answers with its own little haptic.
    val toggle: ((Boolean) -> Unit) -> (Boolean) -> Unit = { action ->
        { value ->
            haptics.toggle(value)
            action(value)
        }
    }
    val dailyEnabled = toggle(onDailyEnabled)
    val unmeteredOnly = toggle(onUnmeteredOnly)
    val scrolling = toggle(onScrolling)
    val hapticsToggle: (Boolean) -> Unit = { value ->
        if (value) {
            haptics.enabled = true
            haptics.toggle(true)
        }
        onHaptics(value)
    }

    // Re-read on every return to the app: the user may have just changed it in the system settings.
    var unrestricted by remember { mutableStateOf(DailyWallpaper.isUnrestricted(context)) }
    LifecycleResumeEffect(Unit) {
        unrestricted = DailyWallpaper.isUnrestricted(context)
        onPauseOrDispose { }
    }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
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
        Column(
            Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Group(stringResource(R.string.group_daily)) {
                SettingRow(
                    icon = Icons.Rounded.Schedule,
                    polygon = MaterialShapes.Cookie9Sided,
                    title = stringResource(R.string.daily_title),
                    subtitle = dailySubtitle(state),
                    position = Position.FIRST,
                    onClick = { dailyEnabled(!settings.dailyEnabled) },
                    trailing = { Switch(checked = settings.dailyEnabled, onCheckedChange = dailyEnabled) },
                )
                SettingRow(
                    icon = Icons.Rounded.Collections,
                    polygon = MaterialShapes.Flower,
                    title = stringResource(R.string.collections_title),
                    subtitle = collectionNames(state),
                    position = Position.MIDDLE,
                    onClick = {
                        haptics.open()
                        onOpenCollections()
                    },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CollectionAvatars(state)
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                        }
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.Wifi,
                    polygon = MaterialShapes.Sunny,
                    title = stringResource(R.string.unmetered_title),
                    subtitle = stringResource(R.string.unmetered_subtitle),
                    position = Position.MIDDLE,
                    enabled = settings.dailyEnabled,
                    onClick = { unmeteredOnly(!settings.unmeteredOnly) },
                    trailing = {
                        Switch(
                            checked = settings.unmeteredOnly,
                            onCheckedChange = unmeteredOnly,
                            enabled = settings.dailyEnabled,
                        )
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.Wallpaper,
                    polygon = MaterialShapes.Clover4Leaf,
                    title = stringResource(R.string.daily_target_title),
                    position = Position.MIDDLE,
                    enabled = settings.dailyEnabled,
                    below = {
                        Choice(
                            options = WallpaperTarget.entries,
                            selected = settings.dailyTarget,
                            enabled = settings.dailyEnabled,
                            label = { target -> stringResource(target.shortLabel()) },
                            onSelect = onDailyTarget,
                        )
                    },
                )
                SettingRow(
                    icon = if (unrestricted) Icons.Rounded.BatteryFull else Icons.Rounded.BatteryAlert,
                    polygon = MaterialShapes.Pentagon,
                    title = stringResource(if (unrestricted) R.string.background_ok_title else R.string.background_title),
                    subtitle = stringResource(if (unrestricted) R.string.background_ok_subtitle else R.string.background_subtitle),
                    position = Position.MIDDLE,
                    enabled = settings.dailyEnabled,
                    onClick = {
                        haptics.click()
                        openBackgroundSettings(context, unrestricted)
                    },
                )
                SettingRow(
                    icon = when (settings.lastDailyResult) {
                        DailyResult.FAILED -> Icons.Rounded.ErrorOutline
                        null -> Icons.Rounded.History
                        else -> Icons.Rounded.CheckCircle
                    },
                    polygon = MaterialShapes.Cookie6Sided,
                    title = stringResource(R.string.last_check_title),
                    subtitle = lastCheckText(settings.lastDailyCheck, settings.lastDailyResult),
                    position = Position.LAST,
                    enabled = settings.dailyEnabled,
                )
            }

            Group(stringResource(R.string.group_wallpaper)) {
                SettingRow(
                    icon = Icons.Rounded.SwipeLeft,
                    polygon = MaterialShapes.Puffy,
                    title = stringResource(R.string.scrolling_title),
                    subtitle = stringResource(if (settings.wallpaperScrolling) R.string.scrolling_on_subtitle else R.string.scrolling_off_subtitle),
                    position = Position.ONLY,
                    onClick = { scrolling(!settings.wallpaperScrolling) },
                    trailing = { Switch(checked = settings.wallpaperScrolling, onCheckedChange = scrolling) },
                )
            }

            // Opened from the widget's "Settings": scroll here and let the group glow once.
            val widgetGroup = remember { BringIntoViewRequester() }
            val glow = remember { Animatable(0f) }
            LaunchedEffect(focusWidget) {
                if (!focusWidget) return@LaunchedEffect
                // Once the screen has slid in; again after a cold start, when the list may still grow.
                delay(350)
                widgetGroup.bringIntoView()
                delay(450)
                widgetGroup.bringIntoView()
                haptics.select()
                glow.animateTo(1f, tween(220))
                glow.animateTo(0f, tween(900))
                onWidgetFocused()
            }
            Box(
                Modifier
                    .bringIntoViewRequester(widgetGroup)
                    .drawBehind {
                        if (glow.value > 0f) {
                            drawRoundRect(
                                color = glowColor.copy(alpha = 0.25f * glow.value),
                                cornerRadius = CornerRadius(32.dp.toPx()),
                            )
                        }
                    },
            ) {
            Column {
            Group(stringResource(R.string.group_skip)) {
                SettingRow(
                    icon = Icons.Rounded.Widgets,
                    polygon = MaterialShapes.Cookie4Sided,
                    title = stringResource(R.string.widget_add_title),
                    subtitle = stringResource(R.string.widget_add_subtitle),
                    position = Position.FIRST,
                    onClick = {
                        haptics.click()
                        scope.launch {
                            if (!onPinWidget()) {
                                Toast.makeText(context, R.string.widget_add_manual, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.Style,
                    polygon = MaterialShapes.Ghostish,
                    title = stringResource(R.string.widget_style_title),
                    subtitle = stringResource(
                        when (settings.widgetStyle) {
                            WidgetStyle.VISIBLE -> R.string.widget_style_visible_subtitle
                            WidgetStyle.SUBTLE -> R.string.widget_style_subtle_subtitle
                            WidgetStyle.INVISIBLE -> R.string.widget_style_invisible_subtitle
                        },
                    ),
                    position = Position.MIDDLE,
                    trailing = { WidgetPreview(state) },
                    below = {
                        Choice(
                            options = WidgetStyle.entries,
                            selected = settings.widgetStyle,
                            label = { style ->
                                stringResource(
                                    when (style) {
                                        WidgetStyle.VISIBLE -> R.string.widget_style_visible
                                        WidgetStyle.SUBTLE -> R.string.widget_style_subtle
                                        WidgetStyle.INVISIBLE -> R.string.widget_style_invisible
                                    },
                                )
                            },
                            onSelect = onWidgetStyle,
                        )
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.Shuffle,
                    polygon = MaterialShapes.Burst,
                    title = stringResource(R.string.skip_target_title),
                    subtitle = stringResource(R.string.skip_target_subtitle),
                    position = Position.LAST,
                    below = {
                        Choice(
                            options = WallpaperTarget.entries,
                            selected = settings.skipTarget,
                            label = { target -> stringResource(target.shortLabel()) },
                            onSelect = onSkipTarget,
                        )
                    },
                )
            }
            }
            }

            Group(stringResource(R.string.group_appearance)) {
                val systemColors = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                SettingRow(
                    icon = if (settings.colorMode == ColorMode.COSMIC) Icons.Rounded.AutoAwesome else Icons.Rounded.Palette,
                    polygon = MaterialShapes.Flower,
                    title = stringResource(R.string.colors_title),
                    subtitle = stringResource(
                        if (settings.colorMode == ColorMode.COSMIC) R.string.colors_cosmic_subtitle else R.string.colors_system_subtitle,
                    ),
                    position = Position.FIRST,
                    below = {
                        Choice(
                            options = if (systemColors) ColorMode.entries else listOf(ColorMode.COSMIC),
                            selected = settings.colorMode,
                            label = { mode ->
                                stringResource(if (mode == ColorMode.COSMIC) R.string.colors_cosmic else R.string.colors_system)
                            },
                            onSelect = onColorMode,
                        )
                    },
                )
                SettingRow(
                    icon = Icons.Rounded.Vibration,
                    polygon = MaterialShapes.SoftBurst,
                    title = stringResource(R.string.haptics_title),
                    subtitle = stringResource(R.string.haptics_subtitle),
                    position = Position.LAST,
                    onClick = { hapticsToggle(!settings.hapticsEnabled) },
                    trailing = { Switch(checked = settings.hapticsEnabled, onCheckedChange = hapticsToggle) },
                )
            }

            Group(stringResource(R.string.group_about)) {
                SettingRow(
                    icon = Icons.Rounded.Code,
                    polygon = MaterialShapes.Gem,
                    title = stringResource(R.string.about_app, BuildConfig.VERSION_NAME),
                    subtitle = stringResource(R.string.about_app_subtitle),
                    position = Position.ONLY,
                    onClick = {
                        haptics.click()
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, "https://github.com/ProfessorEngineergit/caelum".toUri()),
                        )
                    },
                )
            }

            Spacer(Modifier.height(24.dp))
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

internal enum class Position { FIRST, MIDDLE, LAST, ONLY }

@Composable
internal fun Group(title: String, content: @Composable () -> Unit) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, top = 24.dp, bottom = 10.dp),
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { content() }
}

/** A row of an expressive segmented list: rounded group ends, tight seams between rows. */
@Composable
internal fun SettingRow(
    icon: ImageVector,
    polygon: RoundedPolygon,
    title: String,
    position: Position,
    subtitle: String? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable () -> Unit)? = null,
) {
    val outer = 28.dp
    val inner = 6.dp
    val top = if (position == Position.FIRST || position == Position.ONLY) outer else inner
    val bottom = if (position == Position.LAST || position == Position.ONLY) outer else inner
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    val iconShape = polygon.toShape()
    val alpha = if (enabled) 1f else 0.5f

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        ListItem(
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = subtitle?.let { { Text(it) } },
            leadingContent = {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(iconShape)
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = alpha)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = alpha),
                    )
                }
            },
            trailingContent = trailing,
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                headlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                supportingColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
            ),
        )
        below?.let {
            Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { it() }
        }
    }
}

@Composable
internal fun <T> Choice(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    enabled: Boolean = true,
) {
    val haptics = LocalHaptics.current
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = {
                    if (option != selected) haptics.select()
                    onSelect(option)
                },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                enabled = enabled,
            ) {
                Text(label(option))
            }
        }
    }
}

/** Asks to lift battery optimisation, or — once lifted — opens the app's system page (ColorOS keeps "auto launch" there). */
private fun openBackgroundSettings(context: Context, unrestricted: Boolean) {
    val pkg = "package:${context.packageName}".toUri()
    val attempts = buildList {
        if (!unrestricted) add(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg))
    }
    for (intent in attempts) {
        if (runCatching { context.startActivity(intent) }.isSuccess) return
    }
}

@Composable
private fun lastCheckText(at: Long?, result: DailyResult?): String {
    if (at == null || result == null) return stringResource(R.string.last_check_never)
    val time = DateUtils.getRelativeDateTimeString(
        LocalContext.current,
        at,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.WEEK_IN_MILLIS,
        0,
    ).toString()
    return stringResource(
        when (result) {
            DailyResult.APPLIED -> R.string.last_check_applied
            DailyResult.UP_TO_DATE -> R.string.last_check_up_to_date
            DailyResult.FAILED -> R.string.last_check_failed
            DailyResult.SKIPPED -> R.string.last_check_skipped
        },
        time,
    )
}

private fun WallpaperTarget.shortLabel(): Int = when (this) {
    WallpaperTarget.HOME -> R.string.target_home_short
    WallpaperTarget.LOCK -> R.string.target_lock_short
    WallpaperTarget.BOTH -> R.string.target_both_short
}

/** What "Change automatically" does with the collections chosen. */
@Composable
private fun dailySubtitle(state: UiState): String {
    val ids = state.settings.dailySources
    return when {
        DailyPicker.isApodOnly(ids) -> stringResource(R.string.daily_subtitle_apod)
        ids.size == 1 -> stringResource(R.string.daily_subtitle_one, state.sources.firstOrNull { it.id in ids }?.name.orEmpty())
        else -> stringResource(R.string.daily_subtitle_mix, ids.size)
    }
}

/** "APOD, ESA/Hubble +2". */
@Composable
private fun collectionNames(state: UiState): String {
    val names = state.sources.filter { it.id in state.settings.dailySources }.map { it.name }
    val shown = names.take(2).joinToString(", ")
    return if (names.size > 2) stringResource(R.string.collections_more, shown, names.size - 2) else shown
}

/** The widget as it would sit on the current wallpaper, in the chosen style. */
@Composable
private fun WidgetPreview(state: UiState) {
    val style = state.settings.widgetStyle
    val wallpaper = state.settings.lastApplied?.toImage()?.thumbnailUrl(small = true)
    Box(
        Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Obsidian))),
        contentAlignment = Alignment.Center,
    ) {
        if (wallpaper != null) {
            AsyncImage(model = wallpaper, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
        val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
        AnimatedContent(
            targetState = style,
            transitionSpec = {
                (fadeIn(effects) + scaleIn(spatial, initialScale = 0.6f))
                    .togetherWith(fadeOut(effects) + scaleOut(spatial, targetScale = 0.6f))
            },
            label = "widget-style",
        ) { shown ->
            when (shown) {
                WidgetStyle.VISIBLE -> Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                }
                WidgetStyle.SUBTLE -> Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White.copy(alpha = 0.45f), modifier = Modifier.size(16.dp))
                // A faint outline only here in the preview, to show where the invisible spot sits.
                WidgetStyle.INVISIBLE -> Box(
                    Modifier
                        .size(28.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                )
            }
        }
    }
}

/** The first few chosen collections as little overlapping shapes, each wearing its newest picture. */
@Composable
private fun CollectionAvatars(state: UiState) {
    val chosen = state.sources.withIndex().filter { it.value.id in state.settings.dailySources }.take(3)
    Box(Modifier.padding(end = 4.dp)) {
        chosen.forEachIndexed { i, (index, source) ->
            val cover = (state.feeds[source.id] as? Feed.Ready)?.images?.firstOrNull { !it.isVideo }?.thumbnailUrl(small = true)
            val shape = SourceShapes[index % SourceShapes.size].toShape()
            Box(
                Modifier
                    .offset(x = (i * 18).dp)
                    .size(30.dp)
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(2.dp)
                    .clip(shape)
                    .background(Color(source.accent)),
            ) {
                if (cover != null) {
                    AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
        }
        // Reserve the width the overlapping avatars take.
        Spacer(Modifier.width((30 + (chosen.size - 1).coerceAtLeast(0) * 18).dp).height(30.dp))
    }
}
