package com.professorengineergit.caelum.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.professorengineergit.caelum.core.CosmicImage
import com.professorengineergit.caelum.core.Resolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** Which screens get the wallpaper. */
enum class WallpaperTarget { HOME, LOCK, BOTH }

/** How the "another picture" widget shows on the home screen. */
enum class WidgetStyle {
    /** A tonal circle with the shuffle icon. */
    VISIBLE,
    /** Just a faint icon, no background. */
    SUBTLE,
    /** Nothing to see: a transparent spot to tap. */
    INVISIBLE,
}

/** Where the interface takes its colours from. */
enum class ColorMode {
    /** From the picture on screen — "the UI wears the cosmos". */
    COSMIC,
    /** From the system wallpaper (Material You), on Android 12 and later. */
    SYSTEM,
}

data class Settings(
    /** The source shown on the home screen of the app (browsing only). */
    val sourceId: String = "apod",
    val dailyEnabled: Boolean = false,
    /** The collections the daily wallpaper is drawn from; APOD alone means "the newest APOD". */
    val dailySources: Set<String> = setOf("apod"),
    val dailyTarget: WallpaperTarget = WallpaperTarget.BOTH,
    val unmeteredOnly: Boolean = true,
    val colorMode: ColorMode = ColorMode.COSMIC,
    /**
     * What the daily job last applied (an image id, or a day for mixed collections),
     * so it neither sets it twice nor undoes a picture skipped to by hand.
     */
    val lastDailyKey: String? = null,
    /** The pictures shown lately, newest first, so the draw doesn't repeat them soon. */
    val recentDailyIds: List<String> = emptyList(),
    /** Where the "another picture" widget puts its picture. */
    val skipTarget: WallpaperTarget = WallpaperTarget.HOME,
    val widgetStyle: WidgetStyle = WidgetStyle.VISIBLE,
    /**
     * Whether the home wallpaper may be wider than the screen so it scrolls with the
     * launcher pages. Off crops it to exactly the screen, so nothing can scroll —
     * whatever the launcher (or ColorOS after a wallpaper change) is set to.
     */
    val wallpaperScrolling: Boolean = false,
    val hapticsEnabled: Boolean = true,
    /** The picture last set by hand or by the daily job, so a changed crop can be re-applied. */
    val lastApplied: AppliedWallpaper? = null,
    /** When the daily job last ran, and what came of it. */
    val lastDailyCheck: Long? = null,
    val lastDailyResult: DailyResult? = null,
)

data class AppliedWallpaper(
    val id: String,
    /** The whole picture, with title and credit, when it was recorded by this version. */
    val image: CosmicImage?,
    val sourceId: String,
    val imageUrl: String,
    val previewUrl: String,
    val target: WallpaperTarget,
)

/** The outcome of the daily job's latest run, shown in the settings. */
enum class DailyResult { APPLIED, UP_TO_DATE, FAILED, SKIPPED }

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val source = stringPreferencesKey("source")
        val dailyEnabled = booleanPreferencesKey("daily_enabled")
        val dailySources = stringSetPreferencesKey("daily_sources")
        val recent = stringPreferencesKey("recent_daily_ids")
        val skipTarget = stringPreferencesKey("skip_target")
        val widgetStyle = stringPreferencesKey("widget_style")
        val appliedImage = stringPreferencesKey("applied_image")
        val dailyTarget = stringPreferencesKey("daily_target")
        val unmeteredOnly = booleanPreferencesKey("unmetered_only")
        val colorMode = stringPreferencesKey("color_mode")
        val lastDaily = stringPreferencesKey("last_daily_image")
        val scrolling = booleanPreferencesKey("wallpaper_scrolling")
        val haptics = booleanPreferencesKey("haptics")
        val appliedId = stringPreferencesKey("applied_id")
        val appliedSource = stringPreferencesKey("applied_source")
        val appliedUrl = stringPreferencesKey("applied_url")
        val appliedPreview = stringPreferencesKey("applied_preview")
        val appliedTarget = stringPreferencesKey("applied_target")
        val lastCheck = longPreferencesKey("last_daily_check")
        val lastResult = stringPreferencesKey("last_daily_result")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        val defaults = Settings()
        Settings(
            sourceId = p[Keys.source] ?: defaults.sourceId,
            dailyEnabled = p[Keys.dailyEnabled] ?: defaults.dailyEnabled,
            // Before collections, the daily job followed the source picked on the home screen.
            dailySources = p[Keys.dailySources]?.takeIf { it.isNotEmpty() } ?: setOf(p[Keys.source] ?: defaults.sourceId),
            dailyTarget = p[Keys.dailyTarget].toEnum(defaults.dailyTarget),
            unmeteredOnly = p[Keys.unmeteredOnly] ?: defaults.unmeteredOnly,
            colorMode = p[Keys.colorMode].toEnum(defaults.colorMode),
            lastDailyKey = p[Keys.lastDaily],
            recentDailyIds = p[Keys.recent]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty(),
            skipTarget = p[Keys.skipTarget].toEnum(defaults.skipTarget),
            widgetStyle = p[Keys.widgetStyle].toEnum(defaults.widgetStyle),
            wallpaperScrolling = p[Keys.scrolling] ?: defaults.wallpaperScrolling,
            hapticsEnabled = p[Keys.haptics] ?: defaults.hapticsEnabled,
            lastApplied = run {
                val id = p[Keys.appliedId]
                val url = p[Keys.appliedUrl]
                if (id == null || url == null) {
                    null
                } else {
                    AppliedWallpaper(
                        id = id,
                        image = p[Keys.appliedImage]?.let { json -> runCatching { Json.decodeFromString(CosmicImage.serializer(), json) }.getOrNull() },
                        sourceId = p[Keys.appliedSource].orEmpty(),
                        imageUrl = url,
                        previewUrl = p[Keys.appliedPreview] ?: url,
                        target = p[Keys.appliedTarget].toEnum(WallpaperTarget.BOTH),
                    )
                }
            },
            lastDailyCheck = p[Keys.lastCheck],
            lastDailyResult = p[Keys.lastResult]?.let { name -> DailyResult.entries.firstOrNull { it.name == name } },
        )
    }.distinctUntilChanged()

    suspend fun current(): Settings = settings.first()

    suspend fun setSource(id: String) = edit { it[Keys.source] = id }
    suspend fun setDailyEnabled(enabled: Boolean) = edit { it[Keys.dailyEnabled] = enabled }
    suspend fun setDailyTarget(target: WallpaperTarget) = edit { it[Keys.dailyTarget] = target.name }
    suspend fun setUnmeteredOnly(value: Boolean) = edit { it[Keys.unmeteredOnly] = value }
    suspend fun setColorMode(mode: ColorMode) = edit { it[Keys.colorMode] = mode.name }
    suspend fun setDailySources(ids: Set<String>) = edit { it[Keys.dailySources] = ids }
    suspend fun setSkipTarget(target: WallpaperTarget) = edit { it[Keys.skipTarget] = target.name }
    suspend fun setWidgetStyle(style: WidgetStyle) = edit { it[Keys.widgetStyle] = style.name }

    /** The daily job set [image] for [key]. */
    suspend fun recordDaily(key: String, image: CosmicImage, target: WallpaperTarget) = edit {
        it[Keys.lastDaily] = key
        it.remember(image.id)
        it.writeApplied(image, target)
        it[Keys.lastCheck] = System.currentTimeMillis()
        it[Keys.lastResult] = DailyResult.APPLIED.name
    }

    /** The user skipped to [image]; the daily key stays, so the next new picture takes over again. */
    suspend fun recordSkip(image: CosmicImage, target: WallpaperTarget) = edit {
        it.remember(image.id)
        it.writeApplied(image, target)
        it[Keys.lastCheck] = System.currentTimeMillis()
        it[Keys.lastResult] = DailyResult.SKIPPED.name
    }
    suspend fun setWallpaperScrolling(value: Boolean) = edit { it[Keys.scrolling] = value }
    suspend fun setHaptics(value: Boolean) = edit { it[Keys.haptics] = value }
    suspend fun recordApplied(image: CosmicImage, target: WallpaperTarget) = edit { it.writeApplied(image, target) }

    private fun MutablePreferences.writeApplied(image: CosmicImage, target: WallpaperTarget) {
        this[Keys.appliedId] = image.id
        this[Keys.appliedImage] = Json.encodeToString(CosmicImage.serializer(), image)
        this[Keys.appliedSource] = image.sourceId
        this[Keys.appliedUrl] = image.imageUrl
        this[Keys.appliedPreview] = image.previewUrl
        this[Keys.appliedTarget] = target.name
    }

    private fun MutablePreferences.remember(id: String) {
        val recent = this[Keys.recent]?.split('\n')?.filter { it.isNotEmpty() }.orEmpty()
        this[Keys.recent] = (listOf(id) + (recent - id)).take(RECENT_SIZE).joinToString("\n")
    }
    suspend fun recordDailyRun(result: DailyResult, at: Long = System.currentTimeMillis()) = edit {
        it[Keys.lastCheck] = at
        it[Keys.lastResult] = result.name
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    private companion object {
        const val RECENT_SIZE = 30
    }

    private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
        this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
}

/** Enough of the picture to set it again (all of it, when known). */
fun AppliedWallpaper.toImage() = image ?: CosmicImage(
    id = id,
    title = "",
    credit = "",
    explanation = null,
    date = null,
    sourceId = sourceId,
    pageUrl = null,
    imageUrl = imageUrl,
    thumbUrl = previewUrl,
    isVideo = false,
    resolution = Resolution.HD,
)
