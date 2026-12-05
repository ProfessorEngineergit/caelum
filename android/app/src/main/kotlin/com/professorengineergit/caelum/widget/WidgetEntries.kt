package com.professorengineergit.caelum.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import com.professorengineergit.caelum.MainActivity
import com.professorengineergit.caelum.work.DailyWallpaper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * The widget's "Settings" (long-press on launchers that offer it, Android 12+), and the
 * app shortcut of the same name for launchers that don't (ColorOS among them): opens
 * the app right at the widget's settings. Adding the widget never needs it.
 */
class WidgetSettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Older launchers ask on adding the widget too: say yes, so it's always placed.
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        }
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN, MainActivity.OPEN_WIDGET_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
    }
}

/** The "Another picture" app shortcut: does what the widget's tap does, without opening the app. */
class SkipShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            if (!SkipWidgetState.isBusy(app)) {
                SkipWidgetState.start(app)
                DailyWallpaper.skipNow(app, fromWidget = true)
            }
        }
        finish()
    }
}
