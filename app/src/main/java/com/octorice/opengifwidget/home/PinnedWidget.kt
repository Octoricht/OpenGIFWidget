package com.octorice.opengifwidget.home

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * "Add widget" from the app: once the launcher has placed the new widget, it tells us its id
 * (through [callback]), and the main screen opens the editor for it right away, so nobody has to
 * hunt for the new card at the bottom of the list.
 */
object PinnedWidget {

    private val pending = MutableStateFlow<Int?>(null)

    /** The id of a widget the launcher just placed and whose editor hasn't opened yet. */
    val justPlaced: StateFlow<Int?> = pending

    /** Id of the last widget whose editor opened (some launchers open it themselves). */
    @Volatile
    var editorOpenedFor: Int? = null

    /** A new widget that was just saved: the main screen scrolls to its card and makes it glow (once). */
    @Volatile
    var highlight: Int? = null

    /**
     * Handed to the launcher with the pin request. The launcher adds the new widget's id to it
     * and sends it once the widget is on the home screen. Mutable, or it couldn't add the id.
     */
    fun callback(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, WidgetPlacedReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
    )

    /** Takes the waiting id (once), or null if there is none or its editor already opened. */
    fun take(): Int? {
        val id = pending.value ?: return null
        pending.value = null
        return id.takeIf { it != editorOpenedFor }
    }

    internal fun placed(id: Int) {
        if (id != AppWidgetManager.INVALID_APPWIDGET_ID) pending.value = id
    }
}

/** Receives the launcher's "your widget is placed" message (see [PinnedWidget.callback]). */
class WidgetPlacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        PinnedWidget.placed(intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID))
    }
}
