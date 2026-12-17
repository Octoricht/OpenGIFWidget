package com.octorice.opengifwidget.config

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.octorice.opengifwidget.R
import kotlinx.coroutines.delay

/*
 * The slideshow editor's idle preview: leave the screen alone for 2 seconds and the preview starts going
 * through the pictures like the widget will. Touch anywhere and it fades back to the picture you were on.
 */

/** No touch for this long = start playing. */
private const val IDLE_MS = 2000L

/** Pictures never stay longer than this here: a "1 hour" slideshow would look like it isn't playing. */
private const val MAX_SECONDS = 5

/** Fading back is done by then (the fade itself takes 1 s, plus loading the picture). */
private const val FADE_BACK_MS = 1300L

internal class IdlePreviewState {
    /** The picture the idle preview shows now, or null while it isn't playing. */
    var slideId by mutableStateOf<Long?>(null)
        private set

    /** How long the picture shown now stays (for the ring in the title bar). */
    var stayMs by mutableIntStateOf(0)
        private set

    /** True right after it stopped: your picture comes back with a fade, whatever the transition is. */
    var fadingBack by mutableStateOf(false)

    var fingerDown by mutableStateOf(false)
        private set

    /**
     * Counts presses, releases and mouse moves. Needed next to [fingerDown]: a very quick tap goes down and
     * up between two screen refreshes, so [fingerDown] alone would look like nothing happened.
     */
    var touches by mutableIntStateOf(0)
        private set

    fun show(id: Long, stayMs: Int) {
        fadingBack = false
        this.stayMs = stayMs
        slideId = id
    }

    fun stop() {
        if (slideId == null) return
        fadingBack = true
        slideId = null
    }

    fun onPointer(down: Boolean) {
        stop()
        if (down != fingerDown || !down) touches++
        fingerDown = down
    }
}

/** Sees every touch first and passes it on untouched, so the button you tap still works. */
internal fun Modifier.wakesIdlePreview(state: IdlePreviewState): Modifier = pointerInput(state) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            state.onPointer(event.changes.any { it.pressed })
        }
    }
}

/**
 * Runs the idle preview: waits, then shows the pictures one after another, starting with the one after
 * [selectedId]. Any change (a touch, a setting, [activity]) starts the wait again.
 */
@Composable
internal fun IdlePreview(
    state: IdlePreviewState,
    slideIds: List<Long>,
    selectedId: Long?,
    playback: SlideshowPlayback,
    allowed: Boolean,
    activity: Any?
) {
    LaunchedEffect(slideIds, selectedId, playback, allowed, activity, state.fingerDown, state.touches) {
        state.stop()
        if (!allowed || state.fingerDown || slideIds.size < MIN_SLIDES) return@LaunchedEffect
        delay(IDLE_MS)
        // The widget's order: as in the grid, or one random order (Shuffle) that repeats.
        val others = if (playback.shuffle) {
            slideIds.filter { it != selectedId }.shuffled()
        } else {
            val start = slideIds.indexOf(selectedId) + 1
            slideIds.drop(start) + slideIds.take((start - 1).coerceAtLeast(0))
        }
        val order = others + listOfNotNull(selectedId)
        val stayMs = playback.seconds.coerceAtMost(MAX_SECONDS) * 1000
        while (true) {
            for (id in order) {
                state.show(id, stayMs)
                delay(stayMs.toLong())
            }
        }
    }
    LaunchedEffect(state.fadingBack) {
        if (state.fadingBack) {
            delay(FADE_BACK_MS)
            state.fadingBack = false
        }
    }
}

/**
 * The sign in the title bar that says the preview plays by itself (not a button). Playing: a play symbol in
 * a ring that fills up until the next picture. Touched: gray pause bars in an empty ring (user's choice: calm,
 * nothing moves while you edit).
 */
@Composable
internal fun IdlePreviewRing(state: IdlePreviewState, modifier: Modifier = Modifier) {
    val playing = state.slideId != null
    val colors = MaterialTheme.colorScheme
    val color by animateColorAsState(if (playing) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.6f), tween(300), label = "ring color")
    val play by animateFloatAsState(if (playing) 1f else 0f, tween(250), label = "play or pause")
    val filled = remember { Animatable(0f) }
    LaunchedEffect(state.slideId) {
        if (state.slideId == null) {
            filled.animateTo(0f, tween(400))
        } else {
            filled.snapTo(0f)
            filled.animateTo(1f, tween(state.stayMs, easing = LinearEasing))
        }
    }
    val description = stringResource(if (playing) R.string.slideshow_preview_playing else R.string.slideshow_preview_paused)
    Canvas(modifier.size(26.dp).semantics { contentDescription = description }) {
        // Drawn on a 26 x 26 grid.
        val u = size.minDimension / 26f
        val line = Stroke(2.5f * u, cap = StrokeCap.Round)
        val corner = Offset(3 * u, 3 * u)
        val box = Size(20 * u, 20 * u)
        drawCircle(color.copy(alpha = color.alpha * 0.25f), 10 * u, style = line)
        if (filled.value > 0.005f) drawArc(color, -90f, 360f * filled.value, false, corner, box, style = line)
        if (play > 0f) {
            val triangle = Path().apply {
                moveTo(11f * u, 9.3f * u)
                lineTo(11f * u, 16.7f * u)
                lineTo(16.6f * u, 13f * u)
                close()
            }
            scale(0.6f + 0.4f * play) {
                val fade = color.copy(alpha = color.alpha * play)
                drawPath(triangle, fade)
                drawPath(triangle, fade, style = Stroke(1f * u, join = StrokeJoin.Round)) // soft corners
            }
        }
        if (play < 1f) {
            scale(1f - 0.4f * play) {
                for (x in listOf(9.3f, 14.1f)) {
                    drawRoundRect(
                        color.copy(alpha = color.alpha * (1f - play)),
                        Offset(x * u, 9 * u), Size(2.6f * u, 8 * u), CornerRadius(u)
                    )
                }
            }
        }
    }
}
