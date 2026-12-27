package com.octorice.opengifwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import com.octorice.opengifwidget.ui.LocalizedActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.octorice.opengifwidget.config.GifConfigActivity
import com.octorice.opengifwidget.home.HomeScreen
import com.octorice.opengifwidget.home.PinnedWidget
import com.octorice.opengifwidget.settings.SettingsActivity
import com.octorice.opengifwidget.ui.theme.OpenGIFWidgetTheme
import com.octorice.opengifwidget.widget.GifWidgetProvider
import com.octorice.opengifwidget.widget.WidgetFrames
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : LocalizedActivity() {

    // Goes up by one every time the screen comes back into view, which makes it reload
    // (e.g. after changing a GIF, or adding a widget from the launcher's dialog).
    private var refreshKey by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OpenGIFWidgetTheme {
                HomeScreen(
                    refreshKey = refreshKey,
                    onOpenWidget = { openWidgetSettings(it) },
                    onOpenSettings = { startActivity(Intent(this, SettingsActivity::class.java)) }
                )
            }
        }
        // A widget added with "Add widget": once the launcher has placed it, open its editor
        // straight away (only while this screen is in front, never over another app).
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                PinnedWidget.justPlaced.collect { id ->
                    if (id != null) PinnedWidget.take()?.let { openWidgetSettings(it, newWidget = true) }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Widgets made by older versions (or whose size changed while the app was closed) get
        // frames fitted to their current size, then the list refreshes with the new numbers.
        lifecycleScope.launch {
            val changed = withContext(Dispatchers.IO) {
                val remade = WidgetFrames.refreshAll(applicationContext)
                // Redraw every widget too. After an app update the launcher shows the empty starting
                // layout until the app redraws it, and some phones (OxygenOS) never wake the app up
                // for that in the background, so RestoreWidgetsReceiver doesn't run. Opening the
                // app always brings the pictures back.
                GifWidgetProvider.updateAll(applicationContext)
                remade
            }
            if (changed > 0) refreshKey++
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
    }

    /** Opens the same "Choose a GIF" screen you get when tapping the widget itself. */
    private fun openWidgetSettings(appWidgetId: Int, newWidget: Boolean = false) {
        startActivity(
            Intent(this, GifConfigActivity::class.java)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .putExtra(GifConfigActivity.EXTRA_ON_HOME_SCREEN, true)
                .putExtra(GifConfigActivity.EXTRA_NEW_FROM_APP, newWidget)
        )
    }
}
