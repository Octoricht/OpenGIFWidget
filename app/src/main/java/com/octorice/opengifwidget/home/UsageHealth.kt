package com.octorice.opengifwidget.home

import android.content.Context
import com.octorice.opengifwidget.data.AppSettings
import com.octorice.opengifwidget.data.DeviceProfile
import com.octorice.opengifwidget.data.DeviceTier
import com.octorice.opengifwidget.data.WidgetStore
import com.octorice.opengifwidget.data.GifStorage
import com.octorice.opengifwidget.gif.FrameLimits
import com.octorice.opengifwidget.gif.FrameSet
import com.octorice.opengifwidget.widget.GifWidgetProvider
import com.octorice.opengifwidget.widget.SlowSlideshow
import com.octorice.opengifwidget.widget.XiaomiHome
import com.octorice.opengifwidget.widget.Playback
import kotlin.math.roundToInt

/** How hard the widgets push this phone, from fine to too much. */
enum class HealthLevel { GOOD, HEAVY, TOO_MUCH }

/** What a warning is about. */
enum class HealthReason { MEMORY, ANIMATION, STORAGE }

/**
 * The verdict shown in the main screen's header.
 * [memoryBytes]: estimated launcher memory for all widgets; [memoryAtLowerCap]: the same with a
 * lower FPS cap ([lowerCap]), to suggest it; [flipsPerSecond]: all widgets together;
 * [heavyWidgetIds]: widgets that cost the most (tagged "Heavy" on their cards);
 * [limitBytes]: the hard limit (see [UsageHealth.memoryLimitBytes]); [widgetMemory]: each widget's share.
 */
data class Health(
    val level: HealthLevel,
    val reason: HealthReason?,
    val memoryBytes: Long,
    val memoryAtLowerCap: Long,
    val lowerCap: Int?,
    val flipsPerSecond: Int,
    val freeStorageBytes: Long,
    val heavyWidgetIds: Set<Int>,
    val limitBytes: Long,
    val widgetMemory: Map<Int, Long>
) {
    /**
     * Amber because of the widgets themselves (RAM or animation), not the phone's storage: still
     * fine, so the app reassures instead of warning. Only red asks the user to do something.
     */
    val isCalm: Boolean get() = level == HealthLevel.HEAVY && reason != HealthReason.STORAGE
}

/**
 * Estimates what the widgets cost, compared with limits that scale with the phone:
 * - Memory: the launcher keeps every shown frame in memory, about 4 bytes per pixel.
 *   Heavy above 60% of the hard limit, too much above 80% (the panel's bar: about 565 / 750 MB on a
 *   12 GB phone, 85 / 115 MB on a 3 GB phone). 12 widgets at ~255 MB ran fine on the test phone.
 * - Animation: frame flips per second of all widgets. Widgets on other home screen pages are
 *   paused, and we can't know which page each one is on, so this only ever suggests (amber),
 *   above 8 widgets' worth at the phone's highest FPS cap.
 * - Storage: only a problem when the phone itself is nearly full.
 * It's an estimate: apps can't read another app's (the launcher's) real memory use.
 */
object UsageHealth {

    private const val LOW_STORAGE_BYTES = 1_000_000_000L      // 1 GB
    const val VERY_LOW_STORAGE_BYTES = 300_000_000L           // 300 MB: below this, no new frames are saved

    // RAM colors, as a share of the hard limit (= how full the panel's bar is). User's choice.
    private const val HEAVY_SHARE = 0.6      // amber from 60% full
    private const val TOO_MUCH_SHARE = 0.8   // red from 80% full

    /**
     * The hard limit: past this much estimated launcher memory, the editor won't save a heavier widget.
     * 8% of RAM, but 5% on low-RAM phones: the system itself takes a fixed chunk (often 1-1.5 GB),
     * so a small phone has much less truly free memory than the percentage suggests.
     * (12 GB phone: ~1 GB. 4 GB tablet: ~320 MB. 2 GB phone: ~100 MB.) Red starts at 80% of it,
     * so nobody hits it by surprise.
     */
    fun memoryLimitBytes(context: Context): Long {
        val percent = if (DeviceProfile.tier(context) == DeviceTier.LOW) 5 else 8
        return DeviceProfile.totalRamBytes(context) / 100 * percent
    }

    /** Estimated launcher memory of every widget on the home screen except [appWidgetId]. */
    fun memoryOfOthers(context: Context, appWidgetId: Int): Long {
        val fpsCap = AppSettings.getFpsCap(context)
        return GifWidgetProvider.allWidgetIds(context)
            .filter { it != appWidgetId }
            .sumOf { id ->
                WidgetStore.getGif(context, id)?.frames
                    ?.let { widgetCost(context, it, WidgetStore.getSpeed(context, id), fpsCap, SlowSlideshow.isSlow(context, id)).first } ?: 0L
            }
    }

    /**
     * Launcher memory and flips per second of one widget, with this speed and FPS cap.
     * A shaped widget also shows its mask as the background layer: one more frame.
     * A spinning disc shows its light on top as well: one more again.
     * HyperOS 4 needs the disc's frames twice (see GifWidgetProvider.addSpinningDisc).
     * [onePicture]: a slow slideshow, which only ever shows one of its pictures (and never flips).
     */
    fun widgetCost(context: Context, frames: FrameSet, speed: Float, fpsCap: Int, onePicture: Boolean = false): Pair<Long, Float> {
        val frameBytes = frames.width.toLong() * frames.height * 4
        val maskBytes = (if (frames.masked) frameBytes else 0L) + (if (frames.turning) frameBytes else 0L)
        val copies = if (frames.turning && XiaomiHome.isRewritten(context)) 2 else 1
        if (frames.frameCount <= 1 || onePicture) return frameBytes * copies + maskBytes to 0f // a still picture doesn't flip
        val plan = Playback.plan(frames.frameCount, frames.intervalMs, speed, fpsCap)
        return plan.frames.size * frameBytes * copies + maskBytes to 1000f / plan.intervalMs
    }

    fun evaluate(context: Context, widgets: List<WidgetSummary>): Health {
        val fpsCap = AppSettings.getFpsCap(context)
        val maxFps = AppSettings.maxFpsCap(context)

        val costs = widgets.mapNotNull { widget ->
            widget.gif?.frames?.let { widget.appWidgetId to widgetCost(context, it, widget.speed, fpsCap, widget.slowSlideshow) }
        }
        val memory = costs.sumOf { it.second.first }
        val flips = costs.sumOf { it.second.second.toDouble() }.roundToInt()

        // What a lower cap would save (only worth suggesting if there is a lower option).
        val lowerCap = AppSettings.FPS_CAP_OPTIONS.filter { it < fpsCap }.maxOrNull()?.let { minOf(it, 15) }
        val memoryAtLowerCap = if (lowerCap == null) memory else widgets.sumOf { widget ->
            widget.gif?.frames?.let { widgetCost(context, it, widget.speed, lowerCap, widget.slowSlideshow).first } ?: 0L
        }

        // Colors follow the panel's RAM bar (which ends at the hard limit), so they always agree.
        val limit = memoryLimitBytes(context)
        val memoryLevel = when {
            memory > limit * TOO_MUCH_SHARE -> HealthLevel.TOO_MUCH
            memory > limit * HEAVY_SHARE -> HealthLevel.HEAVY
            else -> HealthLevel.GOOD
        }
        val animationLevel = if (flips > maxFps * 8) HealthLevel.HEAVY else HealthLevel.GOOD
        val free = GifStorage.freeStorageBytes(context)
        val storageLevel = when {
            widgets.isEmpty() -> HealthLevel.GOOD
            free < VERY_LOW_STORAGE_BYTES -> HealthLevel.TOO_MUCH
            free < LOW_STORAGE_BYTES -> HealthLevel.HEAVY
            else -> HealthLevel.GOOD
        }

        // The worst one decides the color; on a tie, memory matters most, then animation.
        val (level, reason) = listOf(
            memoryLevel to HealthReason.MEMORY,
            animationLevel to HealthReason.ANIMATION,
            storageLevel to HealthReason.STORAGE
        ).maxBy { it.first.ordinal }

        // A widget is "heavy" if it uses most (60%+) of the memory one widget may use on this phone
        // (usually long GIFs and videos). Only tagged when RAM is really too much (red): amber is
        // still fine, and people shouldn't feel punished for adding GIFs.
        val perWidgetBudget = FrameLimits.forDevice(context).maxTotalPixels * 4L
        val heavyIds = if (memoryLevel != HealthLevel.TOO_MUCH) {
            emptySet()
        } else {
            costs.filter { it.second.first >= perWidgetBudget * 0.6 }.map { it.first }.toSet()
        }

        return Health(
            level = level,
            reason = if (level == HealthLevel.GOOD) null else reason,
            memoryBytes = memory,
            memoryAtLowerCap = memoryAtLowerCap,
            lowerCap = lowerCap,
            flipsPerSecond = flips,
            freeStorageBytes = free,
            heavyWidgetIds = heavyIds,
            limitBytes = limit,
            widgetMemory = costs.associate { it.first to it.second.first }
        )
    }
}
