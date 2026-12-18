package com.octorice.opengifwidget.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * "The app works fine for me" on the red HyperOS card (user's design, "bloop"): the card squishes, hops up in
 * an arc and lands as a little bubble under the Settings gear with a jelly wobble, saying where it went; the
 * gear pops. Drawn on its own layer over the whole screen: the list has already dropped the card, so nothing
 * in the list takes part (that's where such animations usually break). Times in ms.
 */
object CardBloop {
    /** Wind-up, then the hop; the bubble lands at [LAND]. */
    private const val SQUISH = 120f
    private const val HOP_START = 90f
    private const val LAND = 470f
    private const val FADE_START = 2900f
    const val END = 3200f

    private fun clamp(v: Float) = v.coerceIn(0f, 1f)
    private fun easeInOut(p: Float) = if (p < 0.5f) 4 * p * p * p else 1 - (-2 * p + 2).pow(3) / 2

    /** The gear's pop at time [t]: scale and turn (degrees). It's lit while the bubble is there. */
    fun gearScale(t: Float): Float {
        val g = (t - 520f) / 1000f
        return if (g <= 0f || t >= END) 1f else 1f + 0.35f * exp(-8f * g) * sin(26f * g)
    }

    fun gearTurn(t: Float): Float {
        val g = (t - 520f) / 1000f
        return if (g <= 0f || t >= END) 0f else min(1f, g * 3f) * 60f
    }

    fun gearLit(t: Float) = t >= LAND && t < END

    /** Where the bubble ends up: under the gear, its right edge near the gear's, inside the screen. */
    private fun bubbleRect(gear: Rect, width: Float, height: Float, screenWidth: Float, margin: Float, gap: Float): Rect {
        val right = min(gear.right + margin / 2, screenWidth - margin)
        val left = max(margin, right - width)
        val top = gear.bottom + gap
        return Rect(left, top, left + width, top + height)
    }

    @Composable
    fun Overlay(
        card: Rect?,
        gear: Rect,
        text: String,
        spoken: String,
        cardContent: @Composable () -> Unit,
        cardColor: Color,
        onTime: (Float) -> Unit,
        onDone: () -> Unit
    ) {
        val density = LocalDensity.current
        val windowWidth = LocalWindowInfo.current.containerSize.width
        // The theme's dark accent shade (navy with the usual lavender colors), not the near-black snackbar.
        val bubbleColor = MaterialTheme.colorScheme.onPrimaryContainer
        val textColor = MaterialTheme.colorScheme.primaryContainer
        val style = MaterialTheme.typography.bodyMedium
        val measurer = rememberTextMeasurer()
        // This layer's top left in root coordinates (it covers the whole screen, so 0, 0 until measured:
        // drawing from the very first frame, or the card would blink out for one frame).
        var origin by remember { mutableStateOf(Offset.Zero) }
        var screenWidth by remember { mutableFloatStateOf(windowWidth.toFloat()) }
        var t by remember { mutableFloatStateOf(if (card == null) LAND else 0f) }
        val latestOnTime by rememberUpdatedState(onTime)
        val latestOnDone by rememberUpdatedState(onDone)

        LaunchedEffect(Unit) {
            val startT = t
            val start = withFrameMillis { it }
            while (t < END) {
                t = withFrameMillis { now -> startT + (now - start) }
                latestOnTime(t)
            }
            latestOnDone()
        }

        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    origin = it.positionInRoot()
                    screenWidth = it.size.width.toFloat()
                }
        ) {
            val o = origin
            with(density) {
                val padX = 16.dp.toPx()
                val padY = 8.dp.toPx()
                val margin = 12.dp.toPx()
                val measured = measurer.measure(
                    text, style,
                    constraints = Constraints(maxWidth = max(1, (screenWidth - 2 * margin - 2 * padX).roundToInt()))
                )
                val bubbleW = measured.size.width + 2 * padX
                val bubbleH = max(36.dp.toPx(), measured.size.height + 2 * padY)
                val to = bubbleRect(gear.translate(-o.x, -o.y), bubbleW, bubbleH, screenWidth, margin, 10.dp.toPx())
                val from = card?.translate(-o.x, -o.y) ?: to
                val fromRadius = if (card == null) bubbleH / 2 else 24.dp.toPx()

                // The hop: from the card to the bubble, eased, along an arc.
                val hop = clamp((t - HOP_START) / (LAND - HOP_START))
                val e = easeInOut(hop)
                fun lerpF(a: Float, b: Float) = a + (b - a) * e
                val left = lerpF(from.left, to.left)
                val top = lerpF(from.top, to.top) - sin(hop * PI.toFloat()) * 48.dp.toPx()
                val width = lerpF(from.width, to.width)
                val height = lerpF(from.height, to.height)
                val radius = lerpF(fromRadius, bubbleH / 2)

                // Squish before the hop, stretch tall in the air, jelly wobble after landing.
                val (sx, sy) = when {
                    t >= LAND -> {
                        val land = (t - LAND) / 1000f
                        val j = exp(-7f * land) * sin(28f * land)
                        (1f + 0.18f * j) to (1f - 0.16f * j)
                    }
                    hop > 0f -> {
                        val s = sin(hop * PI.toFloat())
                        (1f - 0.1f * s) to (1f + 0.12f * s)
                    }
                    else -> {
                        val s = sin(clamp(t / SQUISH) * PI.toFloat())
                        (1f - 0.08f * s) to (1f - 0.14f * s)
                    }
                }
                val fade = if (t > FADE_START) clamp(1f - (t - FADE_START) / (END - FADE_START)) else 1f
                val fadeScale = 0.8f + 0.2f * fade

                // The bubble's little arrow pointing at the gear: springs out once the bubble lands.
                val tip = (t - 500f) / 1000f
                val tipScale = if (tip > 0f) 1f - exp(-9f * tip) * kotlin.math.cos(22f * tip) else 0f
                val tipSize = 12.dp.toPx()
                val gearCenterX = gear.center.x - o.x
                Box(
                    Modifier
                        .offset { IntOffset((gearCenterX - tipSize / 2).roundToInt(), (to.top - tipSize / 2).roundToInt()) }
                        .size(12.dp)
                        .graphicsLayer {
                            rotationZ = 45f
                            scaleX = tipScale * fadeScale
                            scaleY = tipScale * fadeScale
                            alpha = fade
                        }
                        .background(bubbleColor)
                )

                Box(
                    Modifier
                        .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                        .requiredSize(width.toDp(), height.toDp())
                        .graphicsLayer {
                            scaleX = sx * fadeScale
                            scaleY = sy * fadeScale
                            alpha = fade
                        }
                        .clip(RoundedCornerShape(radius.toDp()))
                        .background(lerp(cardColor, bubbleColor, e))
                        .semantics {
                            liveRegion = LiveRegionMode.Polite
                            contentDescription = spoken
                        }
                ) {
                    // The card's own look fades out early in the hop, the bubble's words in at the end.
                    val cardAlpha = max(0f, 1f - hop * 3f)
                    if (card != null && cardAlpha > 0f) {
                        Box(
                            Modifier
                                .wrapContentSize(Alignment.TopStart, unbounded = true)
                                .requiredSize(from.width.toDp(), from.height.toDp())
                                .graphicsLayer { alpha = cardAlpha }
                        ) { cardContent() }
                    }
                    Text(
                        text,
                        style = style,
                        color = textColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .wrapContentSize(unbounded = true)
                            .requiredWidth(measured.size.width.toDp())
                            .graphicsLayer { alpha = clamp((hop - 0.65f) / 0.35f) }
                    )
                }
            }
        }
    }
}
