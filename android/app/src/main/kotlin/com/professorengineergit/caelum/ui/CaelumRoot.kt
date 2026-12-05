package com.professorengineergit.caelum.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.palette.graphics.Palette
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.professorengineergit.caelum.MainActivity
import com.professorengineergit.caelum.core.CosmicImage
import com.professorengineergit.caelum.ui.theme.CaelumTheme
import com.professorengineergit.caelum.ui.theme.isCosmicAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [depth] orders the sliding screens: deeper ones come in from the right. */
private enum class Screen(val depth: Int) { HOME(0), SETTINGS(1), COLLECTIONS(2), PREVIEW(1) }

@Composable
fun CaelumRoot(
    viewModel: MainViewModel,
    onShowSystemWallpaper: (Boolean) -> Unit = {},
    openRequest: String? = null,
    onOpened: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val seed by rememberSeedColor(state.image, fallback = Color(state.source.accent))

    CaelumTheme(seed = seed, colorMode = state.settings.colorMode) {
        ProvideHaptics(enabled = state.settings.hapticsEnabled) {
            val haptics = LocalHaptics.current
            var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
            // The preview closes back to where it was opened from.
            var previewFrom by rememberSaveable { mutableStateOf(Screen.HOME) }
            val back = {
                haptics.close()
                screen = when (screen) {
                    Screen.PREVIEW -> previewFrom
                    Screen.COLLECTIONS -> Screen.SETTINGS
                    else -> Screen.HOME
                }
            }
            BackHandler(enabled = screen != Screen.HOME, onBack = back)

            // Opened from the widget's "Settings" or the app shortcut: straight to the widget's settings.
            var focusWidget by remember { mutableStateOf(false) }
            LaunchedEffect(openRequest) {
                if (openRequest == MainActivity.OPEN_WIDGET_SETTINGS) {
                    screen = Screen.SETTINGS
                    focusWidget = true
                }
                if (openRequest != null) onOpened()
            }

            // A skip started in the app lands with the same thud as setting a wallpaper by hand.
            var skippedFrom by remember { mutableStateOf<String?>(null) }
            var wasSkipping by remember { mutableStateOf(state.skipping) }
            LaunchedEffect(state.skipping) {
                val applied = state.settings.lastApplied?.id
                if (state.skipping && !wasSkipping) skippedFrom = applied
                if (wasSkipping && !state.skipping) {
                    if (applied != null && applied != skippedFrom) haptics.land() else haptics.error()
                }
                wasSkipping = state.skipping
            }

            // Setting a wallpaper ends with a haptic; the picture on the home screen then
            // wears its "current" outline. The app stays where it is.
            val apply = state.apply
            LaunchedEffect(apply?.status, apply?.startedAt) {
                when (apply?.status) {
                    ApplyStatus.DONE -> {
                        haptics.land()
                        viewModel.finishApply()
                    }
                    ApplyStatus.FAILED -> {
                        haptics.error()
                        viewModel.finishApply()
                    }
                    else -> Unit
                }
            }

            val openSettings = {
                haptics.open()
                screen = Screen.SETTINGS
            }

            Box(Modifier.fillMaxSize()) {
                val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
                val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
                val grow = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        if (targetState == Screen.PREVIEW || initialState == Screen.PREVIEW) {
                            // The preview grows out of the picture, and shrinks back into it.
                            val opening = targetState == Screen.PREVIEW
                            (fadeIn(effects) + scaleIn(grow, initialScale = if (opening) 0.92f else 1.04f))
                                .togetherWith(fadeOut(effects) + scaleOut(grow, targetScale = if (opening) 1.04f else 0.92f))
                        } else {
                            val forward = targetState.depth > initialState.depth
                            (slideInHorizontally(spatial) { if (forward) it / 3 else -it / 3 } + fadeIn(effects))
                                .togetherWith(slideOutHorizontally(spatial) { if (forward) -it / 3 else it / 3 } + fadeOut(effects))
                        }
                    },
                    label = "screen",
                    modifier = Modifier.fillMaxSize(),
                ) { current ->
                    when (current) {
                        Screen.HOME -> HomeScreen(
                            state = state,
                            messages = viewModel.messages,
                            onSelectSource = viewModel::selectSource,
                            onPick = viewModel::pick,
                            onStep = viewModel::step,
                            onRetry = viewModel::refresh,
                            onPrepare = viewModel::prepareCurrent,
                            onSetWallpaper = viewModel::setWallpaper,
                            onOpenPreview = {
                                haptics.open()
                                previewFrom = Screen.HOME
                                screen = Screen.PREVIEW
                            },
                            onOpenSettings = openSettings,
                        )
                        Screen.PREVIEW -> PreviewScreen(
                            state = state,
                            messages = viewModel.messages,
                            onPick = viewModel::pick,
                            onPrepare = viewModel::prepareCurrent,
                            onSetWallpaper = viewModel::setWallpaper,
                            onClose = { screen = previewFrom },
                            onShowSystemWallpaper = onShowSystemWallpaper,
                        )
                        Screen.SETTINGS -> SettingsScreen(
                            state = state,
                            onBack = back,
                            onDailyEnabled = { viewModel.setDailyEnabled(it) },
                            onDailyTarget = { viewModel.setDailyTarget(it) },
                            onUnmeteredOnly = { viewModel.setUnmeteredOnly(it) },
                            onColorMode = { viewModel.setColorMode(it) },
                            onScrolling = { viewModel.setWallpaperScrolling(it) },
                            onHaptics = { viewModel.setHaptics(it) },
                            onOpenCollections = { screen = Screen.COLLECTIONS },
                            onSkipTarget = { viewModel.setSkipTarget(it) },
                            onWidgetStyle = { viewModel.setWidgetStyle(it) },
                            onPinWidget = viewModel::pinWidget,
                            focusWidget = focusWidget,
                            onWidgetFocused = { focusWidget = false },
                        )
                        Screen.COLLECTIONS -> CollectionsScreen(
                            state = state,
                            onBack = back,
                            onChange = viewModel::setDailySources,
                            onPreview = { image ->
                                viewModel.browse(image)
                                previewFrom = Screen.COLLECTIONS
                                screen = Screen.PREVIEW
                            },
                            onSkip = viewModel::skipNow,
                        )
                    }
                }

            }
        }
    }
}

/**
 * The most vibrant colour of [image], read from a tiny copy of its preview; the
 * source's accent until it's known.
 */
@Composable
private fun rememberSeedColor(image: CosmicImage?, fallback: Color): State<Color> {
    val context = LocalContext.current
    return produceState(initialValue = fallback, image?.id, fallback) {
        if (image == null) {
            value = fallback
            return@produceState
        }
        val request = ImageRequest.Builder(context)
            .data(image.thumbnailUrl(small = true))
            .size(96)
            .allowHardware(false)
            .build()
        val bitmap = (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
            ?: return@produceState
        val swatch = withContext(Dispatchers.Default) {
            Palette.from(bitmap).generate().let { it.vibrantSwatch ?: it.lightVibrantSwatch ?: it.dominantSwatch }
        }
        value = swatch?.let { Color(it.rgb) }?.takeIf(::isCosmicAccent) ?: fallback
    }
}
