package com.octorice.opengifwidget.widget

import android.content.Context
import android.net.Uri
import android.util.Log
import com.octorice.opengifwidget.data.GifStorage
import com.octorice.opengifwidget.gif.AnimatedWebp
import com.octorice.opengifwidget.gif.FrameFiles
import com.octorice.opengifwidget.provider.FrameProvider
import java.util.zip.CRC32

/**
 * HyperOS 4's home screen plays animated pictures by itself (measured Dec 2026), while its flippers
 * can be stuck at one picture every 3 seconds. So there, a widget shows its frames joined into ONE
 * animated WebP in a plain picture view: the home screen plays it, nothing from our app runs.
 * Other home screens never get this (a normal picture view would only show the first frame).
 */
object WidgetAnimation {

    private const val TAG = "WidgetAnimation"
    private val lock = Any()

    /**
     * How long the home screen shows one frame, measured at 60 Hz: it waits whole screen refreshes,
     * always rounding UP, and refreshes wobble by a millisecond or two. So 34 ms showed for 50, and
     * even 66 ms sometimes for 83: a 30 fps GIF played 1.5x too slow. Each frame therefore gets a whole
     * number of 60 Hz refreshes, chosen so the whole loop keeps its real length, written [MARGIN_MS]
     * short so the wobble never adds one more. Whole 60 Hz refreshes are whole 120 Hz ones too, and 4 ms
     * is under half a 120 Hz refresh, so it stays exact there. Measured after this: 30 fps, exact loop.
     */
    private const val REFRESH_MS = 1000.0 / 60
    private const val MARGIN_MS = 4

    fun durations(frameCount: Int, intervalMs: Int): List<Int> {
        var shownTicks = 0L
        return List(frameCount) { i ->
            // The refresh this frame should end on, rounded, minus where the last one ended.
            val endTicks = Math.round((i + 1) * intervalMs / REFRESH_MS)
            val ticks = maxOf(1L, endTicks - shownTicks)
            shownTicks += ticks
            (ticks * REFRESH_MS).toInt() - MARGIN_MS
        }
    }

    /**
     * The address of [order]'s frames (indexes into the set [version]), each shown for [intervalMs],
     * as one animated picture. Made the first time and reused after; a different order or speed is
     * another file with another address (the home screen caches pictures by address), and the old
     * ones of this set are deleted. Null if it couldn't be made: then use the flipper.
     */
    fun uri(context: Context, appWidgetId: Int, version: Long, order: List<Int>, intervalMs: Int): Uri? {
        val durationsMs = durations(order.size, intervalMs)
        val crc = CRC32()
        for ((index, duration) in order.zip(durationsMs)) {
            crc.update(index)
            crc.update(index ushr 8)
            crc.update(duration)
            crc.update(duration ushr 8)
            crc.update(duration ushr 16)
        }
        val key = crc.value
        val target = GifStorage.animationFile(context, appWidgetId, version, key)
        synchronized(lock) {
            try {
                if (!target.isFile) {
                    val frames = order.map { GifStorage.frameFile(context, appWidgetId, version, it) }
                    AnimatedWebp.write(frames, durationsMs, target)
                }
                // Only the newest one is shown: the others are just taking space.
                target.parentFile?.listFiles { file ->
                    file.name.startsWith(FrameFiles.ANIMATION_PREFIX) && file.name != target.name
                }?.forEach { it.delete() }
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't join the frames of widget $appWidgetId", e)
                target.delete()
                return null
            }
        }
        return FrameProvider.animationUri(context, appWidgetId, version, key)
    }
}
