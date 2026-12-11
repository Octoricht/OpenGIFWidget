package com.octorice.opengifwidget.gif

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.createBitmap
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.data.ImportException
import com.octorice.opengifwidget.shape.ShapeMask
import com.octorice.opengifwidget.shape.WidgetShape
import pl.droidsonroids.gif.GifDecoder
import pl.droidsonroids.gif.InputSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

/** A set of frames saved in one folder: frame_000.webp, frame_001.webp, ... */
data class FrameSet(
    val version: Long,         // folder name; a new one for every set of frames
    val frameCount: Int,       // frames saved
    val sourceFrameCount: Int, // frames in the original file
    val intervalMs: Int,       // average time per saved frame, at normal speed
    val width: Int,
    val height: Int,
    val masked: Boolean = false, // widget frames cut into a shape (the folder also has a mask file)
    val boxed: Boolean = false,  // widget frames made with a custom zoom: they already have the box's shape
    val turning: Boolean = false // a disc the launcher turns: unturned frames, and the folder also has a shine file
)

/**
 * One slideshow picture for [FrameExtractor.deriveSlideshowFrames]: its master frame and folder, and
 * its own zoom and center (null zoom = the slideshow's Fit / Fill, centered).
 */
data class SlidePicture(val master: FrameSet, val dir: File, val zoom: Float?, val centerX: Float, val centerY: Float)

/**
 * Which part of the picture to keep, for Fill mode: a region with the widget's shape
 * ([aspectRatio] = width / height), centered as close as possible to
 * ([centerX], [centerY]), which go from 0 (left/top edge) to 1 (right/bottom edge).
 */
data class Crop(val centerX: Float, val centerY: Float, val aspectRatio: Float)

/**
 * Turns pictures into frames, in two steps:
 * 1. [extractMasterFromGif]: decode the original once into "master" frames: uncropped,
 *    sized by [masterMaxSide] (at most [MASTER_MAX_SIDE_PX]). These are kept, and the original is not.
 * 2. [deriveWidgetFrames]: make the frames the widget actually shows from the master frames:
 *    cropped for Fill, within [FrameLimits] (smaller on low-RAM phones), small WebP files.
 * Changing Fit/Fill or the crop only repeats step 2, so the original is never needed again.
 */
object FrameExtractor {

    // Master frames are bigger than widget frames so that a Fill crop still has detail left.
    private const val MASTER_MAX_SIDE_PX = 768
    private const val MASTER_MIN_SIDE_PX = 256
    private const val MASTER_QUALITY = 85

    /**
     * How big master frames need to be. The memory budget makes widget frames smaller when there
     * are many of them (e.g. 90 frames -> about 300 px), so masters only need about twice that
     * (room for a Fill crop), not the full 768 px. Saves a lot of storage on long animations.
     */
    fun masterMaxSide(frameCount: Int, limits: FrameLimits): Int {
        val widgetSide = sqrt(limits.maxTotalPixels / frameCount.coerceAtLeast(1).toDouble())
        return (2 * widgetSide).roundToInt().coerceIn(MASTER_MIN_SIDE_PX, MASTER_MAX_SIDE_PX)
    }
    const val MAX_FRAMES = 150

    // The launcher holds ALL widget frames in memory at once, so these stay small.
    private const val WIDGET_QUALITY = 80

    // Still pictures: only one bitmap in the launcher, so they can be much sharper.
    private const val STILL_MASTER_MAX_SIDE_PX = 1620 // room for a Fill crop
    private const val STILL_QUALITY = 90
    private const val MASK_QUALITY = 90
    private const val STILL_INTERVAL_MS = 1000 // unused for display; a still has one frame

    // Browsers treat very short delays (0-10 ms) as 100 ms, so GIFs play at the speed people expect.
    private const val MIN_FRAME_MS = 20
    private const val DEFAULT_FRAME_MS = 100

    /** Slow: decodes the whole GIF. Call it off the main thread. */
    fun extractMasterFromGif(
        gifFile: File,
        outDir: File,
        version: Long,
        limits: FrameLimits = FrameLimits.NORMAL,
        onProgress: (done: Int, total: Int) -> Unit
    ): FrameSet {
        val decoder = GifDecoder(InputSource.FileSource(gifFile))
        try {
            val sourceCount = decoder.numberOfFrames
            val width = decoder.width
            val height = decoder.height
            if (sourceCount < 1 || width < 1 || height < 1) throw ImportException(R.string.error_unsupported)

            // Keep every frame, or every 2nd/3rd/... frame for very long GIFs.
            // (Fast GIFs keep all their frames: the FPS cap is applied when the widget is drawn.)
            val durations = IntArray(sourceCount) { frameDuration(decoder, it) }
            val step = max(1, ceil(sourceCount / MAX_FRAMES.toDouble()).toInt())
            val keptIndices = (0 until sourceCount step step).toList()

            val scale = min(1.0, masterMaxSide(keptIndices.size, limits) / max(width, height).toDouble())
            val outWidth = max(1, (width * scale).roundToInt())
            val outHeight = max(1, (height * scale).roundToInt())

            outDir.mkdirs()
            // The decoder draws each full frame into [buffer]; it's then shrunk into [output].
            val buffer = createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val output = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG) // smooth shrinking
            val whole = Rect(0, 0, width, height)
            val target = Rect(0, 0, outWidth, outHeight)
            var totalMs = 0L
            try {
                keptIndices.forEachIndexed { savedIndex, sourceIndex ->
                    // Always moving forward, so the decoder never has to restart from frame 0.
                    decoder.seekToFrame(sourceIndex, buffer)
                    output.eraseColor(Color.TRANSPARENT) // keep transparent GIFs transparent
                    canvas.drawBitmap(buffer, whole, target, paint)
                    FrameFiles.writeWebp(output, File(outDir, FrameFiles.frameFileName(savedIndex)), MASTER_QUALITY)

                    // A saved frame lasts as long as itself plus the frames we skipped after it.
                    for (i in sourceIndex until min(sourceIndex + step, sourceCount)) totalMs += durations[i]
                    onProgress(savedIndex + 1, keptIndices.size)
                }
            } finally {
                buffer.recycle()
                output.recycle()
            }

            return FrameSet(
                version = version,
                frameCount = keptIndices.size,
                sourceFrameCount = sourceCount,
                intervalMs = (totalMs / keptIndices.size).toInt(),
                width = outWidth,
                height = outHeight
            )
        } finally {
            decoder.recycle()
        }
    }

    /**
     * Takes frames from a video clip ([startMs], [lengthMs] long) at [fps] frames per second
     * (at most [MAX_FRAMES]) and saves them as master frames. Cancelling the coroutine
     * (the Cancel button) stops it before the next frame.
     *
     * Android 9+: frames are decoded in batches, which is very fast. Otherwise (or if the video
     * doesn't allow it) each frame is fetched by its time, which is slow because every frame means
     * decoding again from the previous keyframe, so several workers share that job.
     */
    suspend fun extractMasterFromVideo(
        openVideo: () -> VideoSource,
        outDir: File,
        version: Long,
        startMs: Long,
        lengthMs: Long,
        fps: Int,
        limits: FrameLimits = FrameLimits.NORMAL,
        onProgress: (done: Int, total: Int) -> Unit
    ): FrameSet = coroutineScope {
        val count = VideoSource.frameCount(lengthMs, fps)
        val maxSide = masterMaxSide(count, limits)
        val stepMs = lengthMs.toDouble() / count
        val times = List(count) { startMs + (it * stepMs).roundToLong() }
        outDir.mkdirs()
        val size = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) videoInBatches(openVideo, times, outDir, maxSide, onProgress) else null)
            ?: videoFrameByFrame(openVideo, times, outDir, maxSide, onProgress)
        FrameSet(
            version = version,
            frameCount = count,
            sourceFrameCount = count,
            intervalMs = max(1, stepMs.roundToInt()),
            width = size.first,
            height = size.second
        )
    }

    /**
     * Fast path (Android 9+): decodes runs of consecutive frames in one go and keeps the ones we need.
     * Returns the frame size, or null if this video can't be read this way (then use the slow path).
     */
    @RequiresApi(Build.VERSION_CODES.P)
    private suspend fun videoInBatches(
        openVideo: () -> VideoSource,
        times: List<Long>,
        outDir: File,
        maxSide: Int,
        onProgress: (Int, Int) -> Unit
    ): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        openVideo().use { video ->
            val total = video.totalFrames ?: return@withContext null
            val wanted = times.map { video.indexAt(it) } // frame number for each saved frame
            var size = 0 to 0
            var next = 0 // first saved frame not written yet
            val written = AtomicInteger(0)
            try {
                while (next < wanted.size) {
                    ensureActive()
                    val first = wanted[next]
                    val count = min(video.batchSize(), total - first)
                    val batch = video.framesAtIndex(first, count, maxSide)
                    if (batch.isEmpty()) return@withContext null
                    try {
                        // Every saved frame whose frame number falls inside this batch...
                        val jobs = mutableListOf<Pair<Int, Bitmap>>()
                        while (next < wanted.size && wanted[next] - first < batch.size) {
                            jobs += next to batch[wanted[next] - first]
                            next++
                        }
                        size = jobs.first().second.width to jobs.first().second.height
                        // ...is saved in parallel: encoding WebP is the slow part, and frames don't depend on each other.
                        coroutineScope {
                            jobs.map { (index, frame) ->
                                async(Dispatchers.Default) {
                                    FrameFiles.writeWebp(frame, File(outDir, FrameFiles.frameFileName(index)), MASTER_QUALITY)
                                    onProgress(written.incrementAndGet(), wanted.size)
                                }
                            }.awaitAll()
                        }
                    } finally {
                        batch.forEach { it.recycle() }
                    }
                }
                size
            } catch (e: IllegalStateException) {
                null // This video can't be decoded in batches: use the slow path.
            } catch (e: IllegalArgumentException) {
                null
            }
        }
    }

    /** Slow path: fetches each frame by its time; several workers share the frames. */
    private suspend fun videoFrameByFrame(
        openVideo: () -> VideoSource,
        times: List<Long>,
        outDir: File,
        maxSide: Int,
        onProgress: (Int, Int) -> Unit
    ): Pair<Int, Int> = coroutineScope {
        val count = times.size
        val done = AtomicInteger(0)
        val workers = VIDEO_WORKERS.coerceAtMost(count)
        // Worker w handles frames w, w + workers, w + 2 * workers, ...
        (0 until workers).map { worker ->
            async(Dispatchers.IO) {
                openVideo().use { video ->
                    var size = 0 to 0
                    for (index in worker until count step workers) {
                        ensureActive() // stop here if cancelled
                        // Near the very end a video may have no picture: use the last one there is.
                        val frame = video.frameAt(times[index], maxSide)
                            ?: video.frameAt(maxOf(0L, video.info.durationMs - 100), maxSide)
                            ?: throw ImportException(R.string.error_unsupported_video)
                        try {
                            size = frame.width to frame.height
                            FrameFiles.writeWebp(frame, File(outDir, FrameFiles.frameFileName(index)), MASTER_QUALITY)
                        } finally {
                            frame.recycle()
                        }
                        onProgress(done.incrementAndGet(), count)
                    }
                    size
                }
            }
        }.awaitAll().first()
    }

    /** How many video readers work at once: half the CPU cores, 2 to 4. */
    private val VIDEO_WORKERS = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

    /** Decodes a still picture into a single master frame. Call it off the main thread. */
    fun extractMasterFromImage(imageFile: File, outDir: File, version: Long): FrameSet {
        val bitmap = StillImageDecoder.decode(imageFile, STILL_MASTER_MAX_SIDE_PX)
            ?: throw ImportException(R.string.error_unsupported)
        try {
            outDir.mkdirs()
            FrameFiles.writeWebp(bitmap, File(outDir, FrameFiles.frameFileName(0)), STILL_QUALITY)
            return FrameSet(version, 1, 1, STILL_INTERVAL_MS, bitmap.width, bitmap.height)
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Makes the widget's frames from the master frames in [masterDir]:
     * the whole picture (Fit, [crop] = null) or the Fill crop, small enough for the launcher.
     * With a [shape], the frames get the shape's box shape (for Fill, [crop] must use the shape's
     * aspect; for Fit the picture is centered inside the box), everything outside the shape is
     * made see-through, and the mask is saved next to the frames for the widget's background.
     * With a custom [zoom] (1 = Fill, see [Zoom]), [crop] gives the box's aspect and center, and the
     * frames are the box: the picture zoomed and placed in it, empty space see-through.
     * Without [zoom] (Fit / Fill presets), everything works exactly as before zoom existed.
     */
    fun deriveWidgetFrames(
        master: FrameSet,
        masterDir: File,
        outDir: File,
        version: Long,
        crop: Crop?,
        limits: FrameLimits = FrameLimits.NORMAL,
        widgetMaxSidePx: Int? = null, // the widget's longest side on screen, if known
        cornerRadiusFraction: Float = 0f, // > 0: cut rounded corners (radius = this x frame width)
        shape: WidgetShape? = null,
        zoom: Float? = null,
        spin: Spin? = null, // turn the picture under the shape (CD), baked into the frames
        turning: Boolean = false, // the launcher turns the disc: its light is saved as its own picture, to stay still on top
        onProgress: (done: Int, total: Int) -> Unit
    ): FrameSet {
        // Which master frame each widget frame shows, and how far it's turned (no spin: each once, not turned).
        val spinPlan = spin?.plan(master)
        val steps = spinPlan?.steps ?: List(master.frameCount) { Spin.Step(it, 0f) }
        // Custom zoom: the part of the picture the box shows (may reach past its edges).
        val zoomBox = if (zoom != null && crop != null) {
            Zoom.box(master.width.toFloat(), master.height.toFloat(), crop.aspectRatio, zoom, crop.centerX, crop.centerY)
        } else {
            null
        }
        val source = if (crop == null || zoomBox != null) {
            Rect(0, 0, master.width, master.height)
        } else {
            cropRect(master.width, master.height, crop)
        }
        // The frame's size before shrinking: the picture itself, or for Fit with a shape, the
        // shape's box around it (the picture then sits in its middle).
        var boxWidth = source.width().toDouble()
        var boxHeight = source.height().toDouble()
        if (zoomBox != null) {
            boxWidth = zoomBox.width().toDouble()
            boxHeight = zoomBox.height().toDouble()
        } else if (shape != null && crop == null) {
            if (boxWidth / boxHeight > shape.aspect) boxHeight = boxWidth / shape.aspect else boxWidth = boxHeight * shape.aspect
        }

        // Shrink to the size limit, then more if all frames together are still too big.
        val still = steps.size == 1
        // Never bigger than the widget shows them (if we know its size), nor than the phone's limit.
        val limitSide = if (still) limits.stillMaxSidePx else limits.animationMaxSidePx
        val maxSide = if (widgetMaxSidePx != null && widgetMaxSidePx > 0) minOf(limitSide, widgetMaxSidePx) else limitSide
        val quality = if (still) STILL_QUALITY else WIDGET_QUALITY
        var scale = min(1.0, maxSide / max(boxWidth, boxHeight))
        // A shape's background layer counts as one more frame.
        val layers = steps.size + (if (shape != null) 1 else 0) + (if (turning) 1 else 0) // (the light is another)
        val totalPixels = layers * (boxWidth * scale) * (boxHeight * scale)
        // (The launcher holds all frames in memory at once: about 4 bytes per pixel.)
        if (totalPixels > limits.maxTotalPixels) scale *= sqrt(limits.maxTotalPixels / totalPixels)
        val outWidth = max(1, (boxWidth * scale).roundToInt())
        val outHeight = max(1, (boxHeight * scale).roundToInt())
        val pictureWidth = max(1, (source.width() * scale).roundToInt()).coerceAtMost(outWidth)
        val pictureHeight = max(1, (source.height() * scale).roundToInt()).coerceAtMost(outHeight)
        val left = (outWidth - pictureWidth) / 2
        val top = (outHeight - pictureHeight) / 2

        outDir.mkdirs()
        val output = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val target = Rect(left, top, left + pictureWidth, top + pictureHeight)
        // Custom zoom: where the whole master frame lands in the output (parts outside are simply cut off).
        val zoomTarget = zoomBox?.let { box ->
            val k = outWidth / box.width()
            RectF(-box.left * k, -box.top * k, (master.width - box.left) * k, (master.height - box.top) * k)
        }
        // Rounded corners (for Android 8-11, which don't round widgets): the four corner areas,
        // erased after each frame is drawn. Anti-aliased, so the edges stay smooth.
        val corners = if (cornerRadiusFraction > 0f && shape == null) {
            val radius = cornerRadiusFraction * outWidth
            val full = RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat())
            Path().apply {
                addRect(full, Path.Direction.CW)
                op(Path().apply { addRoundRect(full, radius, radius, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            }
        } else {
            null
        }
        val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        // Shape: each frame keeps only as much of itself as the mask has (DST_IN multiplies
        // the frame's transparency by the mask's), so soft edges and gray areas work.
        val mask = shape?.let { ShapeMask.render(it, outWidth, outHeight) }
        val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        // The shape's light (the CD's shiny plastic), drawn on top after cutting. Not turned by a spin.
        val shine = shape?.renderShine(outWidth, outHeight)
        var masterFrame: Bitmap? = null
        try {
            if (mask != null) FrameFiles.writeWebp(mask, File(outDir, FrameFiles.MASK_FILE_NAME), MASK_QUALITY)
            if (shine != null && turning) FrameFiles.writeWebp(shine, File(outDir, FrameFiles.SHINE_FILE_NAME), MASK_QUALITY)
            var decodedIndex = -1
            for ((index, step) in steps.withIndex()) {
                if (step.masterIndex != decodedIndex) {
                    val file = File(masterDir, FrameFiles.frameFileName(step.masterIndex))
                    masterFrame = FrameFiles.decode(file, reuse = masterFrame)
                        ?: throw ImportException(R.string.error_frames_missing)
                    decodedIndex = step.masterIndex
                }
                val frame = masterFrame!!
                output.eraseColor(Color.TRANSPARENT)
                // Spin: turn the picture around the middle; the shape (cut below) stays still.
                canvas.save()
                if (step.degrees != 0f) canvas.rotate(step.degrees, outWidth / 2f, outHeight / 2f)
                if (zoomTarget != null) {
                    canvas.drawBitmap(frame, null, zoomTarget, paint)
                } else {
                    canvas.drawBitmap(frame, source, target, paint)
                }
                canvas.restore()
                if (corners != null) canvas.drawPath(corners, erasePaint)
                if (mask != null) canvas.drawBitmap(mask, 0f, 0f, maskPaint)
                if (shine != null && !turning) canvas.drawBitmap(shine, 0f, 0f, null)
                FrameFiles.writeWebp(output, File(outDir, FrameFiles.frameFileName(index)), quality)
                onProgress(index + 1, steps.size)
            }
        } finally {
            output.recycle()
            mask?.recycle()
            shine?.recycle()
            masterFrame?.recycle()
        }

        return master.copy(
            version = version, width = outWidth, height = outHeight, masked = mask != null, boxed = zoomBox != null,
            turning = turning && shine != null, frameCount = steps.size,
            intervalMs = spinPlan?.intervalMs ?: master.intervalMs
        )
    }

    /**
     * Makes a slideshow's widget frames: one frame per picture ([pictures]), in this order. Every frame
     * is the same "box" ([boxAspect] = the shape's box, or the whole widget): each picture is Fit or
     * Fill-ed into it (centered), or placed with its own Reposition (zoom + center, the same math as
     * the editor's preview, see [Zoom]); empty space stays see-through. So every frame has the same size, and the widget shows them all the same way.
     * The launcher holds ALL pictures at once, so they share the per-widget pixel budget (like an
     * animation's frames). The shape, its mask and the CD's shine work exactly like [deriveWidgetFrames].
     */
    fun deriveSlideshowFrames(
        pictures: List<SlidePicture>,
        outDir: File,
        version: Long,
        boxAspect: Float,
        fill: Boolean,
        intervalMs: Int,
        limits: FrameLimits = FrameLimits.NORMAL,
        widgetMaxSidePx: Int? = null,
        cornerRadiusFraction: Float = 0f,
        shape: WidgetShape? = null,
        onProgress: (done: Int, total: Int) -> Unit
    ): FrameSet {
        if (pictures.isEmpty()) throw ImportException(R.string.error_frames_missing)
        // Box size: as sharp as a still picture may be (and no bigger than the widget), then smaller
        // until all pictures (plus a shape's background layer) fit the budget together.
        val limitSide = limits.stillMaxSidePx
        val maxSide = if (widgetMaxSidePx != null && widgetMaxSidePx > 0) minOf(limitSide, widgetMaxSidePx) else limitSide
        var outWidth: Int
        var outHeight: Int
        if (boxAspect >= 1f) {
            outWidth = maxSide
            outHeight = max(1, (maxSide / boxAspect).roundToInt())
        } else {
            outHeight = maxSide
            outWidth = max(1, (maxSide * boxAspect).roundToInt())
        }
        val layers = pictures.size + (if (shape != null) 1 else 0)
        val totalPixels = layers.toDouble() * outWidth * outHeight
        if (totalPixels > limits.maxTotalPixels) {
            val k = sqrt(limits.maxTotalPixels / totalPixels)
            outWidth = max(1, (outWidth * k).roundToInt())
            outHeight = max(1, (outHeight * k).roundToInt())
        }

        outDir.mkdirs()
        val output = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        val corners = if (cornerRadiusFraction > 0f && shape == null) {
            val radius = cornerRadiusFraction * outWidth
            val full = RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat())
            Path().apply {
                addRect(full, Path.Direction.CW)
                op(Path().apply { addRoundRect(full, radius, radius, Path.Direction.CW) }, Path.Op.DIFFERENCE)
            }
        } else {
            null
        }
        val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
        val mask = shape?.let { ShapeMask.render(it, outWidth, outHeight) }
        val maskPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        val shine = shape?.renderShine(outWidth, outHeight)
        try {
            if (mask != null) FrameFiles.writeWebp(mask, File(outDir, FrameFiles.MASK_FILE_NAME), MASK_QUALITY)
            for ((index, item) in pictures.withIndex()) {
                val master = item.master
                val dir = item.dir
                // Decoded only about as big as needed (a 1620 px master for a 400 px frame is halved twice).
                val picture = FrameFiles.decode(File(dir, FrameFiles.frameFileName(0)), maxSidePx = max(outWidth, outHeight))
                    ?: throw ImportException(R.string.error_frames_missing)
                try {
                    val w = master.width.toFloat()
                    val h = master.height.toFloat()
                    val zoom = item.zoom ?: if (fill) 1f else Zoom.fitZoom(w, h, boxAspect)
                    // The part of the picture the box shows, in master pixels; drawn so it fills the frame.
                    val box = if (item.zoom != null) {
                        Zoom.box(w, h, boxAspect, zoom, item.centerX, item.centerY)
                    } else {
                        Zoom.box(w, h, boxAspect, zoom, 0.5f, 0.5f)
                    }
                    val k = outWidth / box.width()
                    val target = RectF(-box.left * k, -box.top * k, (w - box.left) * k, (h - box.top) * k)
                    output.eraseColor(Color.TRANSPARENT)
                    canvas.drawBitmap(picture, null, target, paint)
                    if (corners != null) canvas.drawPath(corners, erasePaint)
                    if (mask != null) canvas.drawBitmap(mask, 0f, 0f, maskPaint)
                    if (shine != null) canvas.drawBitmap(shine, 0f, 0f, null)
                    FrameFiles.writeWebp(output, File(outDir, FrameFiles.frameFileName(index)), STILL_QUALITY)
                } finally {
                    picture.recycle()
                }
                onProgress(index + 1, pictures.size)
            }
        } finally {
            output.recycle()
            mask?.recycle()
            shine?.recycle()
        }
        return FrameSet(
            version = version,
            frameCount = pictures.size,
            sourceFrameCount = pictures.size,
            intervalMs = intervalMs,
            width = outWidth,
            height = outHeight,
            masked = mask != null,
            boxed = true
        )
    }

    /**
     * The biggest region with the crop's shape that fits in the frame, slid as close as
     * possible to the chosen center (it can't go past the frame's edges).
     */
    fun cropRect(width: Int, height: Int, crop: Crop): Rect {
        val cropWidth: Int
        val cropHeight: Int
        if (width.toFloat() / height > crop.aspectRatio) {
            cropHeight = height // picture is wider than the widget: keep full height
            cropWidth = max(1, (height * crop.aspectRatio).roundToInt()).coerceAtMost(width)
        } else {
            cropWidth = width // picture is taller than the widget: keep full width
            cropHeight = max(1, (width / crop.aspectRatio).roundToInt()).coerceAtMost(height)
        }
        val left = (crop.centerX * width - cropWidth / 2f).roundToInt().coerceIn(0, width - cropWidth)
        val top = (crop.centerY * height - cropHeight / 2f).roundToInt().coerceIn(0, height - cropHeight)
        return Rect(left, top, left + cropWidth, top + cropHeight)
    }

    private fun frameDuration(decoder: GifDecoder, index: Int): Int {
        val ms = decoder.getFrameDuration(index)
        return if (ms < MIN_FRAME_MS) DEFAULT_FRAME_MS else ms
    }
}
