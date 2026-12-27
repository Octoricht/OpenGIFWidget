package com.octorice.opengifwidget.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.config.GifConfigActivity
import com.octorice.opengifwidget.data.AppSettings
import com.octorice.opengifwidget.data.GifStorage
import com.octorice.opengifwidget.data.ScaleMode
import com.octorice.opengifwidget.data.TapAction
import com.octorice.opengifwidget.data.Transition
import com.octorice.opengifwidget.data.WidgetTap
import com.octorice.opengifwidget.data.WidgetTaps
import com.octorice.opengifwidget.data.AppLanguage
import com.octorice.opengifwidget.data.WidgetStore
import com.octorice.opengifwidget.gif.FrameSet
import com.octorice.opengifwidget.gif.Spin
import com.octorice.opengifwidget.provider.FrameProvider

/**
 * The home screen widget. Android calls these methods; we answer by sending
 * RemoteViews (a description of the layout) to the launcher, which draws it.
 *
 * "open" so [SlideshowWidgetProvider] can reuse all of it: the launcher lists the two as separate
 * widgets, but both kinds are drawn, resized and cleaned up by this same code.
 */
open class GifWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
        // onUpdate runs on reboot, app updates and when widgets are added,
        // which makes it a good moment to sweep away files of widgets that no longer exist.
        // Both kinds count: a slideshow's update must never sweep away a normal widget's files.
        val allIds = allWidgetIds(context)
        // Safety: if Android reports no widgets while we're updating some, something is off; skip.
        if (allIds.isNotEmpty()) {
            val activeIds = (allIds + appWidgetIds).toSet()
            WidgetStore.removeAllExcept(context, activeIds)
            GifStorage.deleteAllExcept(context, activeIds)
        }
    }

    /**
     * The widget was resized (or placed, or the phone rotated). If its frames no longer fit its
     * size or shape, remake them in the background from the master frames (about a second).
     */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pending = goAsync() // keep the app alive until the remake is done
        Thread {
            try {
                WidgetFrames.refreshIfNeeded(context.applicationContext, appWidgetId)
            } finally {
                pending.finish()
            }
        }.start()
    }

    /** A widget was removed from the home screen: delete its GIF, frames and settings. */
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            SlowSlideshow.cancel(context, appWidgetId)
            WidgetStore.remove(context, appWidgetId)
            GifStorage.deleteWidgetFiles(context, appWidgetId)
        }
    }

    /**
     * The last widget of THIS kind was removed. Android calls this once per kind, so only clear
     * everything when no widget of the other kind is left either.
     */
    override fun onDisabled(context: Context) {
        if (allWidgetIds(context).isNotEmpty()) return
        WidgetStore.removeAllExcept(context, emptySet())
        GifStorage.deleteAllExcept(context, emptySet())
    }

    companion object {
        /** The layouts that turn what's inside them: seconds per turn (see Spin.SECONDS_PER_TURN) to layout. */
        private val SPINNERS = mapOf(
            12f to R.layout.widget_spin_12, 8f to R.layout.widget_spin_8, 6f to R.layout.widget_spin_6,
            4f to R.layout.widget_spin_4, 3f to R.layout.widget_spin_3, 2f to R.layout.widget_spin_2,
            1.5f to R.layout.widget_spin_1_5, 1f to R.layout.widget_spin_1
        )

        /** About how often a spinning disc starts its turn again, in case the launcher stopped it. */
        private const val SPIN_RESTART_MS = 20_000
        private const val SPIN_RESTART_EARLY_MS = 10 // measured on the OnePlus: with this, the restart can't be seen

        /** The widget's flippers: plain (animations, slideshows without a transition), then one per transition. */
        private val FLIPPERS = intArrayOf(R.id.widget_flipper, R.id.widget_flipper_fade, R.id.widget_flipper_slide)

        /**
         * Shows [flipper] and hides the others (all of them when null). Always set explicitly,
         * because launchers re-apply updates on top of what they showed before.
         */
        private fun showOnlyFlipper(views: RemoteViews, flipper: Int?) {
            for (id in FLIPPERS) views.setViewVisibility(id, if (id == flipper) View.VISIBLE else View.GONE)
        }

        /** Every widget of ours on the home screen: normal widgets and slideshows. */
        fun allWidgetIds(context: Context): IntArray {
            val manager = AppWidgetManager.getInstance(context)
            return manager.getAppWidgetIds(ComponentName(context, GifWidgetProvider::class.java)) +
                manager.getAppWidgetIds(ComponentName(context, SlideshowWidgetProvider::class.java))
        }

        /** True if this widget was added as a slideshow (the launcher remembers which kind it is). */
        fun isSlideshow(context: Context, appWidgetId: Int): Boolean =
            AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className ==
                SlideshowWidgetProvider::class.java.name

        /** Redraws every widget, e.g. after the FPS cap changed in Settings. */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            for (id in allWidgetIds(context)) {
                updateWidget(context, manager, id)
            }
        }

        /** Builds the look of one widget and sends it to the launcher. */
        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val views = RemoteViews(context.packageName, R.layout.widget_gif)
            val gif = WidgetStore.getGif(context, appWidgetId)
            val frames = gif?.frames

            if (frames == null) {
                // No frames yet: show the placeholder and a hint (and no slideshow timer).
                SlowSlideshow.cancel(context, appWidgetId)
                val texts = AppLanguage.wrap(context) // in the language chosen in Settings
                val label = if (gif == null) {
                    texts.getString(
                        if (isSlideshow(context, appWidgetId)) R.string.widget_tap_to_choose_slideshow
                        else R.string.widget_tap_to_choose
                    )
                } else {
                    texts.getString(R.string.widget_tap_to_repick)
                }
                views.setTextViewText(R.id.widget_label, label)
            } else {
                views.setViewVisibility(R.id.widget_placeholder, View.GONE)
                views.setViewVisibility(R.id.widget_label, View.GONE)

                // Fit and Fill are two tiny layouts that differ only in the ImageView's scaleType.
                // Shaped and custom-zoom frames already have their box's shape: they're only
                // centered (Fit), never cropped again.
                val slideshow = isSlideshow(context, appWidgetId)
                val fill = WidgetStore.getScaleMode(context, appWidgetId) == ScaleMode.FILL
                val frameLayout = when {
                    frames.masked -> R.layout.widget_frame_fit
                    // A Fill slideshow without a shape: its frames already have the widget's shape, but
                    // the launcher's real size can differ a little from the size it reports. Cropping the
                    // last few pixels (Fill) keeps it edge to edge instead of leaving thin empty strips.
                    slideshow && fill -> R.layout.widget_frame_fill
                    frames.boxed -> R.layout.widget_frame_fit
                    !fill -> R.layout.widget_frame_fit
                    WidgetStore.getScaleMode(context, appWidgetId) == ScaleMode.FIT -> R.layout.widget_frame_fit
                    else -> R.layout.widget_frame_fill
                }
                // The launcher often re-applies an update on top of the widget it already shows
                // instead of rebuilding it, so clear the old frames first. Without this, every
                // update (Fit/Fill switch, new GIF, reinstall) piled another full set of frames on top.
                for (flipper in FLIPPERS) views.removeAllViews(flipper)
                views.removeAllViews(R.id.widget_still)

                // A slow slideshow (5 min or more per picture) shows one picture at a time; a timer
                // (SlowSlideshow) redraws it with the next one.
                val slow = slideshow && frames.frameCount > 1 && SlowSlideshow.isSlow(context, appWidgetId)
                if (frames.turning && !slideshow) {
                    // A spinning CD: the launcher turns the disc.
                    addSpinningDisc(context, views, appWidgetId, frames, frameLayout)
                    views.setViewVisibility(R.id.widget_still, View.VISIBLE)
                    showOnlyFlipper(views, null)
                } else if (frames.frameCount == 1 || slow) {
                    // A still picture: one plain ImageView, no flipper (nothing to flip).
                    val frame = if (slow) {
                        SlowSlideshow.currentFrame(context, appWidgetId, frames.frameCount, WidgetStore.getShuffle(context, appWidgetId))
                    } else {
                        0
                    }
                    val frameViews = RemoteViews(context.packageName, frameLayout)
                    frameViews.setImageViewUri(
                        R.id.frame_image,
                        FrameProvider.frameUri(context, appWidgetId, frames.version, frame)
                    )
                    views.addView(R.id.widget_still, frameViews)
                    views.setViewVisibility(R.id.widget_still, View.VISIBLE)
                    showOnlyFlipper(views, null)
                } else {
                    val order: List<Int>
                    val intervalMs: Int
                    val flipper: Int
                    if (slideshow) {
                        // A slideshow's frames are its pictures: all shown, each for "Time per picture",
                        // in a new random order every time the widget is drawn if Shuffle is on.
                        val all = (0 until frames.frameCount).toList()
                        order = if (WidgetStore.getShuffle(context, appWidgetId)) all.shuffled() else all
                        intervalMs = WidgetStore.getSlideSeconds(context, appWidgetId) * 1000
                        // Each transition is its own flipper in the layout (animations can't be set from code).
                        flipper = slideshowFlipper(context, appWidgetId)
                    } else {
                        // Fast animations show fewer frames, spread evenly, so the launcher never flips
                        // faster than the FPS cap (see Playback). Frames left out aren't loaded at all.
                        val plan = Playback.plan(
                            frames.frameCount,
                            frames.intervalMs,
                            speed = WidgetStore.getSpeed(context, appWidgetId),
                            fpsCap = AppSettings.getFpsCap(context)
                        )
                        order = plan.frames
                        intervalMs = plan.intervalMs
                        flipper = R.id.widget_flipper
                    }
                    // HyperOS 4: one animated picture the home screen plays by itself (see WidgetAnimation).
                    val animation = if (XiaomiHome.playsAnimatedPictures(context)) {
                        WidgetAnimation.uri(context, appWidgetId, frames.version, order, intervalMs)
                    } else {
                        null
                    }
                    if (animation != null) {
                        val frameViews = RemoteViews(context.packageName, frameLayout)
                        frameViews.setImageViewUri(R.id.frame_image, animation)
                        views.addView(R.id.widget_still, frameViews)
                        views.setViewVisibility(R.id.widget_still, View.VISIBLE)
                        showOnlyFlipper(views, null)
                    } else {
                        // Add one ImageView per shown frame to the ViewFlipper. We only send the frame's
                        // address (Uri); the launcher loads the WebP itself through FrameProvider.
                        for (index in order) {
                            val frameViews = RemoteViews(context.packageName, frameLayout)
                            frameViews.setImageViewUri(
                                R.id.frame_image,
                                FrameProvider.frameUri(context, appWidgetId, frames.version, index)
                            )
                            views.addView(flipper, frameViews)
                        }
                        views.setInt(flipper, "setFlipInterval", intervalMs)
                        showOnlyFlipper(views, flipper)
                        views.setViewVisibility(R.id.widget_still, View.GONE)
                    }
                }
                // The slow slideshow's timer: (re)set while it's slow, stopped otherwise.
                if (slow) SlowSlideshow.schedule(context, appWidgetId, WidgetStore.getSlideSeconds(context, appWidgetId))
                else SlowSlideshow.cancel(context, appWidgetId)
            }

            // Background color and opacity: the rounded shape is tinted to the color, then faded.
            val background = WidgetStore.getBackground(context, appWidgetId)
            if (frames != null && frames.masked) {
                // A shape: the background takes the shape too. Its mask (white where the shape is)
                // is tinted the same way, so changing the color never remakes frames. The launcher
                // loads the small mask file itself; no bitmap travels through RemoteViews.
                views.setViewVisibility(R.id.widget_bg, View.GONE)
                views.setImageViewUri(R.id.widget_shape_bg, FrameProvider.maskUri(context, appWidgetId, frames.version))
                views.setInt(R.id.widget_shape_bg, "setColorFilter", background.color)
                views.setInt(R.id.widget_shape_bg, "setImageAlpha", background.alpha)
                views.setViewVisibility(R.id.widget_shape_bg, View.VISIBLE)
            } else {
                // No shape: exactly the v1.0 widget. The visibilities are the layout's defaults; they're
                // set anyway because launchers re-apply updates on top of the old widget (after Heart -> None).
                views.setViewVisibility(R.id.widget_shape_bg, View.GONE)
                views.setViewVisibility(R.id.widget_bg, View.VISIBLE)
                views.setInt(R.id.widget_bg, "setColorFilter", background.color)
                views.setInt(R.id.widget_bg, "setImageAlpha", background.alpha)
            }

            // What a tap does (When tapped in the editor). Without a picture yet, a tap always opens the
            // editor, so a new widget can always be set up. Nothing = no tap action at all (null).
            val tap = if (frames == null) WidgetTap.EDIT else WidgetTaps.usable(context, appWidgetId, isSlideshow(context, appWidgetId))
            views.setOnClickPendingIntent(android.R.id.background, tapIntent(context, appWidgetId, tap))

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        /**
         * A spinning CD, in widget_still: a "spinner" the launcher turns by itself (one picture turning
         * smoothly, instead of a pile of pre-turned ones), holding the picture or a flipper playing the
         * GIF, then the disc's light on top, which stays still.
         */
        private fun addSpinningDisc(context: Context, views: RemoteViews, appWidgetId: Int, frames: FrameSet, frameLayout: Int) {
            fun picture(uri: Uri) = RemoteViews(context.packageName, frameLayout).apply { setImageViewUri(R.id.frame_image, uri) }

            val seconds = Spin.closestChoice(WidgetStore.getSpin(context, appWidgetId) ?: Spin.DEFAULT_SECONDS_PER_TURN)
            val spinner = RemoteViews(context.packageName, SPINNERS.getValue(seconds))
            val plan = Playback.plan(
                frames.frameCount, frames.intervalMs,
                speed = WidgetStore.getSpeed(context, appWidgetId), fpsCap = AppSettings.getFpsCap(context)
            )
            // HyperOS 4: a GIF on the disc is one animated picture the home screen plays (see WidgetAnimation).
            val animation = if (frames.frameCount > 1 && XiaomiHome.playsAnimatedPictures(context)) {
                WidgetAnimation.uri(context, appWidgetId, frames.version, plan.frames, plan.intervalMs)
            } else {
                null
            }
            fun disc() = if (frames.frameCount == 1) {
                picture(FrameProvider.frameUri(context, appWidgetId, frames.version, 0))
            } else if (animation != null) {
                picture(animation)
            } else {
                val player = RemoteViews(context.packageName, R.layout.widget_spin_frames)
                for (index in plan.frames) {
                    player.addView(R.id.widget_spin_frames, picture(FrameProvider.frameUri(context, appWidgetId, frames.version, index)))
                }
                player.setInt(R.id.widget_spin_frames, "setFlipInterval", plan.intervalMs)
                player
            }
            spinner.addView(R.id.widget_spinner, disc())
            // HyperOS 4 only turns the disc when it flips to a DIFFERENT child, so there it gets two equal
            // ones and starts by showing the second. It also needs a fresh place on every redraw, or it
            // keeps the old speeds (see widget_spin_shift). Other phones stay at one: it's half the RAM.
            val rewrittenHome = XiaomiHome.isRewritten(context)
            if (rewrittenHome) {
                spinner.addView(R.id.widget_spinner, disc())
                if (WidgetStore.flipSpinShift(context, appWidgetId)) {
                    views.addView(R.id.widget_still, RemoteViews(context.packageName, R.layout.widget_spin_shift))
                }
            }
            // "Showing" its only child starts the turning right away. After that it flips to that same child
            // every now and then, on a whole turn, which starts it again if the launcher ever stopped it
            // (a little early, because it takes the launcher a few screen refreshes to get to it).
            val turnMs = (seconds * 1000).toInt()
            val turns = (SPIN_RESTART_MS + turnMs - 1) / turnMs
            spinner.setInt(R.id.widget_spinner, "setFlipInterval", turns * turnMs - SPIN_RESTART_EARLY_MS)
            spinner.setDisplayedChild(R.id.widget_spinner, if (rewrittenHome) 1 else 0)
            views.addView(R.id.widget_still, spinner)

            val light = picture(FrameProvider.shineUri(context, appWidgetId, frames.version))
            light.setContentDescription(R.id.frame_image, "") // TalkBack: just the picture's, not twice
            views.addView(R.id.widget_still, light)
        }

        /** The flipper a fast slideshow plays in: each transition is its own flipper in the layout. */
        private fun slideshowFlipper(context: Context, appWidgetId: Int): Int =
            when (WidgetStore.getTransition(context, appWidgetId)) {
                Transition.NONE -> R.id.widget_flipper
                Transition.FADE -> R.id.widget_flipper_fade
                Transition.SLIDE -> R.id.widget_flipper_slide
            }

        /** The tap's PendingIntent, or null for "Do nothing". requestCode = widget id, as everywhere. */
        private fun tapIntent(context: Context, appWidgetId: Int, tap: WidgetTap): PendingIntent? =
            when (tap.action) {
                TapAction.EDIT -> configIntent(context, appWidgetId)
                TapAction.NOTHING -> null
                // (usable() already checked that the app is installed / that this is a slow slideshow.)
                TapAction.APP -> tap.app?.let { WidgetTaps.launchIntent(context, it) }?.let {
                    PendingIntent.getActivity(
                        context, appWidgetId, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                } ?: configIntent(context, appWidgetId)
                TapAction.NEXT -> SlowSlideshow.tapNextIntent(context, appWidgetId)
            }

        private fun configIntent(context: Context, appWidgetId: Int): PendingIntent {
            val intent = Intent(context, GifConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(GifConfigActivity.EXTRA_ON_HOME_SCREEN, true) // tapped on the home screen
            }
            // requestCode = widget id, so each widget gets its own PendingIntent.
            return PendingIntent.getActivity(
                context,
                appWidgetId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
