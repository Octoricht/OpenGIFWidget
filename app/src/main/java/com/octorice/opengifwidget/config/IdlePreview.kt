package com.octorice.opengifwidget.config

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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

    fun show(id: Long) {
        fadingBack = false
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
        val stayMs = playback.seconds.coerceAtMost(MAX_SECONDS) * 1000L
        while (true) {
            for (id in order) {
                state.show(id)
                delay(stayMs)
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
