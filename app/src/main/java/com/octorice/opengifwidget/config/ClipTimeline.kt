package com.octorice.opengifwidget.config

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.octorice.opengifwidget.gif.VideoSource
import com.octorice.opengifwidget.ui.rememberHaptics
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** What a finger on the timeline is moving right now. */
enum class TrimDrag { START, END, MOVE }

/** Videos longer than this get the overview bar and a zoomed-in filmstrip (55 s felt cramped without). */
private const val ZOOM_ABOVE_MS = 45_000L

/** How much of a long video the zoomed-in filmstrip shows at once. */
private const val ZOOM_WINDOW_MS = 30_000L

/** Size asked for each filmstrip picture (longest side, px): small, so they load fast. */
private const val THUMB_PX = 320

/**
 * One line to pick a clip, like a phone gallery's video trimmer: a filmstrip of the video with
 * a bracket around the chosen part (handles at both ends), the start and end times above the
 * handles, and a white playhead that follows the clip while it plays.
 * - Drag a handle to move that end (the clip stays between [minLengthMs] and [maxLengthMs]).
 * - Drag inside the bracket to slide the whole clip.
 * - Videos longer than 45 s: the filmstrip shows 30 s around the clip, and a thin bar above
 *   it shows the whole video; drag or tap that bar to go elsewhere (the clip comes along).
 * [onChange] reports the new start/end and what is being dragged; [onDragEnd] when the finger lifts.
 */
@Composable
fun ClipTimeline(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    minLengthMs: Long,
    maxLengthMs: Long,
    playheadMs: Long?, // null = don't show it (dragging, or the video can't play here)
    fps: Int,
    loadThumbnail: suspend (timeMs: Long, maxSidePx: Int) -> Bitmap?,
    onChange: (startMs: Long, endMs: Long, drag: TrimDrag) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHaptics()
    val zoomed = durationMs > ZOOM_ABOVE_MS
    val windowMs = if (zoomed) ZOOM_WINDOW_MS else durationMs.coerceAtLeast(1L)
    // Where the filmstrip's window begins (always 0 for short videos). Starts with the clip in it.
    var windowStart by remember {
        mutableFloatStateOf(
            if (zoomed) (startMs - (windowMs - (endMs - startMs)) / 2f).coerceIn(0f, (durationMs - windowMs).toFloat()) else 0f
        )
    }
    var dragging by remember { mutableStateOf<TrimDrag?>(null) }
    // The filmstrip loads pictures for where the window settled, not for every step of a drag.
    var settledWindow by remember { mutableFloatStateOf(windowStart) }

    val latestStart by rememberUpdatedState(startMs)
    val latestEnd by rememberUpdatedState(endMs)
    val latestOnChange by rememberUpdatedState(onChange)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)

    val colors = MaterialTheme.colorScheme
    val bracket = colors.primary
    val grip = colors.onPrimary
    val placeholder = colors.surfaceVariant
    val track = colors.surfaceContainerHighest
    val outline = colors.onSurface

    Column(modifier) {
        if (zoomed) {
            val maxWindow = (durationMs - windowMs).toFloat()
            // Where things were when the finger came down; moves are measured from there (a fast
            // touch screen sends several moves per frame, before the new values are drawn).
            var anchorWindow = 0f
            var anchorStart = 0L
            var length = 0L
            var lastStart = 0L
            fun anchor() {
                anchorWindow = windowStart
                anchorStart = latestStart
                length = latestEnd - latestStart
                lastStart = latestStart
            }
            // Puts the window [totalMs] away from the anchor, with the clip keeping its spot on the filmstrip.
            fun shiftWindow(totalMs: Float) {
                windowStart = (anchorWindow + totalMs).coerceIn(0f, maxWindow)
                val newStart = (anchorStart + (windowStart - anchorWindow).roundToInt()).coerceIn(0L, durationMs - length)
                haptics.step(lastStart / 100, newStart / 100, small = true) // every 0.1 s
                lastStart = newStart
                latestOnChange(newStart, newStart + length, TrimDrag.MOVE)
            }
            var total = 0f
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .padding(horizontal = HANDLE_WIDTH)
                    .pointerInput(durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = {
                                anchor()
                                total = 0f
                                dragging = TrimDrag.MOVE
                            },
                            onDragEnd = {
                                dragging = null
                                settledWindow = windowStart
                                latestOnDragEnd()
                            },
                            onDragCancel = {
                                dragging = null
                                settledWindow = windowStart
                                latestOnDragEnd()
                            },
                            onHorizontalDrag = { change, dx ->
                                change.consume()
                                total += dx / size.width * durationMs
                                shiftWindow(total)
                            }
                        )
                    }
                    .pointerInput(durationMs) {
                        detectTapGestures { tap ->
                            // Center the window where the bar was tapped.
                            anchor()
                            val target = tap.x / size.width * durationMs - windowMs / 2f
                            shiftWindow(target - windowStart)
                            settledWindow = windowStart
                            latestOnDragEnd()
                        }
                    }
            ) {
                val barH = 6.dp.toPx()
                val midY = size.height / 2
                val x = { t: Float -> t / durationMs * size.width }
                drawRoundRect(track, Offset(0f, midY - barH / 2), Size(size.width, barH), CornerRadius(barH / 2))
                val clipLeft = x(startMs.toFloat())
                val clipWidth = max(x(endMs.toFloat()) - clipLeft, 3.dp.toPx())
                drawRoundRect(bracket, Offset(clipLeft, midY - barH / 2), Size(clipWidth, barH), CornerRadius(barH / 2))
                val winH = 16.dp.toPx()
                val stroke = 1.5.dp.toPx()
                drawRoundRect(
                    outline,
                    Offset(x(windowStart) + stroke / 2, midY - winH / 2),
                    Size(x(windowMs.toFloat()) - stroke, winH),
                    CornerRadius(4.dp.toPx()),
                    style = Stroke(stroke)
                )
            }
        }

        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val density = LocalDensity.current
            val trackWidthDp = maxWidth - HANDLE_WIDTH * 2
            // About one picture per 44 dp of filmstrip.
            val tileCount = (trackWidthDp.value / 44f).roundToInt().coerceIn(5, 12)
            val tileMs = windowMs / tileCount.toFloat()
            val thumbs = remember(tileMs) { mutableStateMapOf<Int, ImageBitmap>() }

            // Load the pictures for the visible part, closest to the clip first; forget far-away ones.
            LaunchedEffect(tileMs, settledWindow) {
                val first = floor(settledWindow / tileMs).toInt()
                val last = ceil((settledWindow + windowMs) / tileMs).toInt() - 1
                thumbs.keys.filter { it < first - tileCount || it > last + tileCount }.forEach { thumbs.remove(it) }
                val clipMiddle = (latestStart + latestEnd) / 2f
                val wanted = (first..last).filter { it !in thumbs }
                    .sortedBy { abs((it + 0.5f) * tileMs - clipMiddle) }
                for (index in wanted) {
                    val timeMs = ((index + 0.5f) * tileMs).toLong().coerceIn(0L, (durationMs - 1).coerceAtLeast(0L))
                    loadThumbnail(timeMs, THUMB_PX)?.let { thumbs[index] = it.asImageBitmap() }
                }
            }

            Column {
                TimeChips(
                    startX = with(density) { HANDLE_WIDTH.toPx() } +
                        (startMs - windowStart) / windowMs * with(density) { trackWidthDp.toPx() },
                    endX = with(density) { HANDLE_WIDTH.toPx() } +
                        (endMs - windowStart) / windowMs * with(density) { trackWidthDp.toPx() },
                    startText = formatClipTime(startMs),
                    endText = formatClipTime(endMs),
                    active = dragging
                )
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(STRIP_HEIGHT)
                        .pointerInput(durationMs, windowMs) {
                            var target: TrimDrag? = null
                            var anchorStart = 0f
                            var anchorEnd = 0f
                            var moved = 0f
                            var lastStart = 0L
                            var lastEnd = 0L
                            detectHorizontalDragGestures(
                                onDragStart = { down ->
                                    val handle = HANDLE_WIDTH.toPx()
                                    val trackW = size.width - handle * 2
                                    val sx = handle + (latestStart - windowStart) / windowMs * trackW
                                    val ex = handle + (latestEnd - windowStart) / windowMs * trackW
                                    val reach = 28.dp.toPx()
                                    target = when {
                                        down.x < sx && down.x > sx - reach -> TrimDrag.START
                                        down.x > ex && down.x < ex + reach -> TrimDrag.END
                                        down.x in sx..ex -> TrimDrag.MOVE
                                        // Just outside a tiny clip: the closer end.
                                        abs(down.x - sx) < reach || abs(down.x - ex) < reach ->
                                            if (abs(down.x - sx) < abs(down.x - ex)) TrimDrag.START else TrimDrag.END
                                        else -> null
                                    }
                                    anchorStart = latestStart.toFloat()
                                    anchorEnd = latestEnd.toFloat()
                                    lastStart = latestStart
                                    lastEnd = latestEnd
                                    moved = 0f
                                    dragging = target
                                },
                                onDragEnd = {
                                    if (target != null) latestOnDragEnd()
                                    target = null
                                    dragging = null
                                },
                                onDragCancel = {
                                    if (target != null) latestOnDragEnd()
                                    target = null
                                    dragging = null
                                },
                                onHorizontalDrag = { change, dx ->
                                    val which = target ?: return@detectHorizontalDragGestures
                                    change.consume()
                                    val trackW = size.width - HANDLE_WIDTH.toPx() * 2
                                    moved += dx / trackW * windowMs
                                    val lo = windowStart
                                    val hi = windowStart + windowMs
                                    var newStart = lastStart
                                    var newEnd = lastEnd
                                    when (which) {
                                        TrimDrag.START -> newStart = (anchorStart + moved)
                                            .coerceAtLeast(max(lo, anchorEnd - maxLengthMs))
                                            .coerceAtMost(anchorEnd - minLengthMs).roundToInt().toLong()
                                        TrimDrag.END -> newEnd = (anchorEnd + moved)
                                            .coerceAtMost(min(hi, anchorStart + maxLengthMs))
                                            .coerceAtLeast(anchorStart + minLengthMs).roundToInt().toLong()
                                        TrimDrag.MOVE -> {
                                            val length = (anchorEnd - anchorStart).roundToInt()
                                            newStart = (anchorStart + moved).coerceIn(lo, max(lo, hi - length)).roundToInt().toLong()
                                            newEnd = newStart + length
                                        }
                                    }
                                    newStart = newStart.coerceIn(0L, durationMs)
                                    newEnd = newEnd.coerceIn(newStart, durationMs)
                                    if (which == TrimDrag.END) {
                                        // A tick for every frame added or taken away (the number under the filmstrip).
                                        haptics.step(VideoSource.frameCount(lastEnd - lastStart, fps), VideoSource.frameCount(newEnd - newStart, fps), small = true)
                                    } else {
                                        haptics.step(lastStart / 100, newStart / 100, small = true) // every 0.1 s
                                    }
                                    if (newStart != lastStart || newEnd != lastEnd) {
                                        lastStart = newStart
                                        lastEnd = newEnd
                                        latestOnChange(newStart, newEnd, which)
                                    }
                                }
                            )
                        }
                ) {
                    val handle = HANDLE_WIDTH.toPx()
                    val edge = BRACKET_EDGE.toPx()
                    val trackW = size.width - handle * 2
                    val x = { t: Float -> handle + (t - windowStart) / windowMs * trackW }
                    val radius = 8.dp.toPx()
                    val film = RoundRect(Rect(handle, edge, handle + trackW, size.height - edge), CornerRadius(radius / 2))

                    // The filmstrip (gray tiles until their pictures arrive).
                    clipPath(Path().apply { addRoundRect(film) }) {
                        drawRect(placeholder, Offset(film.left, film.top), Size(film.width, film.height))
                        val first = floor(windowStart / tileMs).toInt()
                        val last = ceil((windowStart + windowMs) / tileMs).toInt() - 1
                        for (index in first..last) {
                            val left = x(index * tileMs)
                            val right = x((index + 1) * tileMs)
                            val image = thumbs[index]
                            if (image != null) {
                                drawCenterCropped(image, Offset(left, film.top), Size(right - left, film.height))
                            }
                            // A thin gap between pictures, like real film.
                            drawLine(Color.Black.copy(alpha = 0.35f), Offset(right, film.top), Offset(right, film.bottom), 1f)
                        }
                        // Dim what's left out of the clip.
                        val dim = Color.Black.copy(alpha = 0.6f)
                        val sx = x(startMs.toFloat())
                        val ex = x(endMs.toFloat())
                        drawRect(dim, Offset(film.left, film.top), Size(max(0f, sx - film.left), film.height))
                        drawRect(dim, Offset(ex, film.top), Size(max(0f, film.right - ex), film.height))
                    }

                    drawBracket(x(startMs.toFloat()), x(endMs.toFloat()), handle, edge, radius, bracket, grip)

                    // The playhead: where the preview is right now.
                    if (playheadMs != null && playheadMs in startMs..endMs) {
                        val px = x(playheadMs.toFloat())
                        val top = edge + 2.dp.toPx()
                        val bottom = size.height - edge - 2.dp.toPx()
                        drawLine(Color.Black.copy(alpha = 0.4f), Offset(px, top), Offset(px, bottom), 5.dp.toPx(), StrokeCap.Round)
                        drawLine(Color.White, Offset(px, top), Offset(px, bottom), 2.5.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
    }
}

private val HANDLE_WIDTH = 16.dp
private val BRACKET_EDGE = 3.dp
private val STRIP_HEIGHT = 56.dp

/**
 * The bracket around the clip: a thick line along the top and bottom, and a handle at each end
 * (outside the clip, so even a tiny clip stays visible), each with a small grip line.
 */
private fun DrawScope.drawBracket(sx: Float, ex: Float, handle: Float, edge: Float, radius: Float, color: Color, grip: Color) {
    drawRect(color, Offset(sx, 0f), Size(ex - sx, edge))
    drawRect(color, Offset(sx, size.height - edge), Size(ex - sx, edge))
    val left = Path().apply {
        addRoundRect(
            RoundRect(
                Rect(sx - handle, 0f, sx, size.height),
                topLeft = CornerRadius(radius), bottomLeft = CornerRadius(radius),
                topRight = CornerRadius.Zero, bottomRight = CornerRadius.Zero
            )
        )
    }
    val right = Path().apply {
        addRoundRect(
            RoundRect(
                Rect(ex, 0f, ex + handle, size.height),
                topLeft = CornerRadius.Zero, bottomLeft = CornerRadius.Zero,
                topRight = CornerRadius(radius), bottomRight = CornerRadius(radius)
            )
        )
    }
    drawPath(left, color)
    drawPath(right, color)
    val gripH = 16.dp.toPx()
    val gripW = 2.5.dp.toPx()
    for (cx in listOf(sx - handle / 2, ex + handle / 2)) {
        drawLine(grip, Offset(cx, size.height / 2 - gripH / 2), Offset(cx, size.height / 2 + gripH / 2), gripW, StrokeCap.Round)
    }
}

/** Draws [image] filling [size] at [topLeft], cutting off whatever sticks out (like centerCrop). */
private fun DrawScope.drawCenterCropped(image: ImageBitmap, topLeft: Offset, size: Size) {
    if (size.width <= 0f || size.height <= 0f) return
    val scale = max(size.width / image.width, size.height / image.height)
    val srcW = (size.width / scale).roundToInt().coerceIn(1, image.width)
    val srcH = (size.height / scale).roundToInt().coerceIn(1, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - srcW) / 2, (image.height - srcH) / 2),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset(topLeft.x.roundToInt(), topLeft.y.roundToInt()),
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
    )
}

/**
 * The start and end times, each centered over its handle. If they would overlap (a short clip)
 * they're pushed apart; they never go past the edges. The one being dragged stays bright.
 */
@Composable
private fun TimeChips(startX: Float, endX: Float, startText: String, endText: String, active: TrimDrag?) {
    val gap = with(LocalDensity.current) { 6.dp.toPx() }
    Layout(
        content = {
            TimeChip(startText, bright = active != TrimDrag.END)
            TimeChip(endText, bright = active != TrimDrag.START)
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
    ) { measurables, constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val (a, b) = measurables.map { it.measure(loose) }
        val width = constraints.maxWidth
        var aLeft = startX - a.width / 2f
        var bLeft = endX - b.width / 2f
        val overlap = aLeft + a.width + gap - bLeft
        if (overlap > 0) {
            aLeft -= overlap / 2
            bLeft += overlap / 2
        }
        // Keep both inside, then make sure they still don't overlap after being pushed in.
        aLeft = aLeft.coerceIn(0f, max(0f, width - a.width - gap - b.width))
        bLeft = bLeft.coerceIn(aLeft + a.width + gap, max(aLeft + a.width + gap, width - b.width.toFloat()))
        layout(width, max(a.height, b.height)) {
            a.place(aLeft.roundToInt(), 0)
            b.place(bLeft.roundToInt(), 0)
        }
    }
}

@Composable
private fun TimeChip(text: String, bright: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (bright) colors.primary else colors.surfaceContainerHighest,
        contentColor = if (bright) colors.onPrimary else colors.onSurfaceVariant
    ) {
        Text(
            text,
            // Same-width digits, so the chip doesn't wobble while the time changes.
            style = MaterialTheme.typography.labelMedium.merge(TextStyle(fontFeatureSettings = "tnum")),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
