package com.professorengineergit.caelum.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.professorengineergit.caelum.R
import com.professorengineergit.caelum.container
import com.professorengineergit.caelum.data.WidgetStyle
import com.professorengineergit.caelum.work.DailyWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * "Another picture": one tap swaps today's wallpaper (an APOD that is mostly text,
 * say) for a random picture from your collections. It can be a tonal button, a faint
 * icon, or an invisible spot on the home screen ([WidgetStyle]).
 */
class SkipWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = context.container.settings
        val initialStyle = settings.current().widgetStyle
        SkipWidgetState.load(context)
        provideContent {
            // Observed, not read once: a running widget session only recomposes, so the
            // hourglass and a new style must arrive as state.
            val style by remember { settings.settings.map { it.widgetStyle } }.collectAsState(initialStyle)
            val busySince by SkipWidgetState.busySince.collectAsState()
            GlanceTheme { Content(style, SkipWidgetState.isBusy(busySince)) }
        }
    }

    private companion object {
        val SMALL = DpSize(48.dp, 48.dp)
        val WIDE = DpSize(140.dp, 48.dp)
    }
}

@Composable
private fun Content(style: WidgetStyle, busy: Boolean) {
    val context = LocalContext.current
    val label = context.getString(if (busy) R.string.widget_busy else R.string.widget_action)
    val wide = LocalSize.current.width >= 120.dp
    val icon = ImageProvider(if (busy) R.drawable.ic_widget_hourglass else R.drawable.ic_widget_shuffle)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .clickable(actionRunCallback<SkipAction>())
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        when (style) {
            WidgetStyle.VISIBLE -> Row(
                modifier = GlanceModifier
                    .height(48.dp)
                    .then(if (wide) GlanceModifier.padding(horizontal = 18.dp) else GlanceModifier.width(48.dp))
                    .cornerRadius(24.dp)
                    .background(GlanceTheme.colors.primaryContainer),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(
                    provider = icon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimaryContainer),
                    modifier = GlanceModifier.size(24.dp),
                )
                if (wide) {
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        text = label,
                        maxLines = 1,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                }
            }
            WidgetStyle.SUBTLE -> Image(
                provider = icon,
                contentDescription = null,
                colorFilter = ColorFilter.tint(ColorProvider(Color.White.copy(alpha = 0.45f))),
                modifier = GlanceModifier.size(22.dp),
            )
            // Nothing drawn: the whole cell is the button.
            WidgetStyle.INVISIBLE -> Unit
        }
    }
}

class SkipWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkipWidget()
}

/** The tap: show the hourglass, then let the worker find and set another picture. */
class SkipAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        if (SkipWidgetState.isBusy(context)) return
        SkipWidgetState.start(context)
        DailyWallpaper.skipNow(context, fromWidget = true)
    }
}

/** Whether a skip is running (for the hourglass), and the feedback when it ends. */
object SkipWidgetState {
    private const val BUSY_SINCE = "busy_since"

    /** A skip that never reported back (the process died) stops showing as busy after this. */
    private const val BUSY_TIMEOUT = 2 * 60_000L

    private fun prefs(context: Context) = context.getSharedPreferences("skip_widget", Context.MODE_PRIVATE)

    /** When the running skip started (0 if none); mirrored to disk for a fresh process. */
    val busySince = MutableStateFlow(0L)

    fun load(context: Context) {
        busySince.value = prefs(context).getLong(BUSY_SINCE, 0L)
    }

    fun isBusy(since: Long): Boolean = since > 0L && System.currentTimeMillis() - since < BUSY_TIMEOUT

    fun isBusy(context: Context): Boolean = isBusy(prefs(context).getLong(BUSY_SINCE, 0L))

    suspend fun start(context: Context) {
        val now = System.currentTimeMillis()
        prefs(context).edit { putLong(BUSY_SINCE, now) }
        busySince.value = now
        refresh(context)
    }

    /** The skip ended: back to the shuffle icon, a short buzz, and a word if it failed. */
    suspend fun finish(context: Context, ok: Boolean, haptics: Boolean) {
        prefs(context).edit { remove(BUSY_SINCE) }
        busySince.value = 0L
        refresh(context)
        if (haptics) vibrate(context, ok)
        if (!ok) {
            withContext(Dispatchers.Main) {
                Toast.makeText(context, R.string.widget_failed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Redraws every placed widget, e.g. after its style changed. */
    suspend fun refresh(context: Context) {
        runCatching { SkipWidget().updateAll(context) }
    }

    /** Whether the launcher can place the widget for the user (Android 8+, most launchers). */
    fun canPin(context: Context): Boolean =
        context.getSystemService(AppWidgetManager::class.java)?.isRequestPinAppWidgetSupported == true

    /** Asks the launcher to place the widget; false when it can't. */
    suspend fun requestPin(context: Context): Boolean =
        canPin(context) && GlanceAppWidgetManager(context).requestPinGlanceAppWidget(SkipWidgetReceiver::class.java)

    private fun vibrate(context: Context, ok: Boolean) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            val effect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                VibrationEffect.createPredefined(if (ok) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_DOUBLE_CLICK)
            } else {
                VibrationEffect.createOneShot(if (ok) 30L else 80L, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
        }
    }
}
