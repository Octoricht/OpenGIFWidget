package com.octorice.opengifwidget.ui

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.widget.XiaomiHome
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * "How do I resize my widget?" Apps can't change a widget's size (only the home screen app can),
 * so the app explains how to do it there: a short looping drawing (press, the frame appears, drag
 * its edge) and three steps worded for the phone's brand.
 */

/** The steps for this phone's brand, and what to try when nothing happens. */
private class BrandSteps(val brand: String?, val steps: List<Int>, @StringRes val trouble: Int) {
    /** Most brands: hold, drag ([drag] says what), tap away. */
    constructor(brand: String?, @StringRes drag: Int, @StringRes trouble: Int) :
        this(brand, listOf(R.string.resize_step_hold, drag, R.string.resize_step_done), trouble)
}

/** Xiaomi, Redmi and POCO phones (MIUI / HyperOS). */
fun isXiaomi(): Boolean {
    val maker = Build.MANUFACTURER.orEmpty().lowercase()
    return maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco")
}

private fun brandSteps(context: Context): BrandSteps {
    val maker = Build.MANUFACTURER.orEmpty().lowercase()
    return when {
        // One UI: a frame with a dot in the middle of each side; a setting can lock the layout.
        maker.contains("samsung") -> BrandSteps("Samsung", R.string.resize_step_drag_dots, R.string.resize_trouble_samsung)
        // HyperOS 4: the frame is behind "Adjust size", and icons in the way block it without a word.
        XiaomiHome.isRewritten(context) ->
            BrandSteps(
                "Xiaomi",
                listOf(R.string.resize_step_make_room, R.string.resize_step_adjust_size, R.string.resize_step_drag_edges),
                R.string.resize_trouble_xiaomi
            )
        // MIUI / HyperOS 1-3: drag the frame's borders.
        isXiaomi() ->
            BrandSteps("Xiaomi", R.string.resize_step_drag_edges, R.string.resize_trouble)
        // OxygenOS / ColorOS / realme UI share the same home screen.
        maker.contains("oneplus") -> BrandSteps("OnePlus", R.string.resize_step_drag_edges, R.string.resize_trouble)
        maker.contains("oppo") -> BrandSteps("OPPO", R.string.resize_step_drag_edges, R.string.resize_trouble)
        maker.contains("realme") -> BrandSteps("realme", R.string.resize_step_drag_edges, R.string.resize_trouble)
        maker.contains("google") -> BrandSteps("Pixel", R.string.resize_step_drag_dots, R.string.resize_trouble)
        maker.contains("motorola") -> BrandSteps("Motorola", R.string.resize_step_drag_dots, R.string.resize_trouble)
        maker.contains("nothing") -> BrandSteps("Nothing Phone", R.string.resize_step_drag_dots, R.string.resize_trouble)
        else -> BrandSteps(null, R.string.resize_step_drag_dots, R.string.resize_trouble)
    }
}

/** The quiet link under the editor's preview. */
@Composable
fun ResizeHelpLink(onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
        modifier = modifier.height(32.dp)
    ) {
        Text(stringResource(R.string.resize_help_link), style = MaterialTheme.typography.labelLarge)
    }
}

/** The pull-up explanation: why it's done on the home screen, a moving drawing, then the steps. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResizeHelpSheet(onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val steps = brandSteps(LocalContext.current)
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(stringResource(R.string.resize_help_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.resize_help_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            ResizeDemo(
                Modifier
                    .widthIn(max = 260.dp)
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(16.dp))
            Surface(color = colors.primaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (steps.brand != null) stringResource(R.string.resize_help_on_brand, steps.brand)
                        else stringResource(R.string.resize_help_on_phone),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onPrimaryContainer
                    )
                    steps.steps.forEachIndexed { index, step -> ResizeStep(index + 1, stringResource(step)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(R.string.resize_help_adjusts),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(steps.trouble),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) {
                Text(stringResource(R.string.shape_help_got_it))
            }
        }
    }
}

/** One numbered step, in the highlighted box. */
@Composable
private fun ResizeStep(number: Int, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = colors.primary, contentColor = colors.onPrimary, modifier = Modifier.size(24.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
    }
}

/** What the drawing shows: one of the user's GIFs (null = a moving gradient) and four of the phone's app icons. */
private class ResizeDemoArt(val gif: DemoGif?, val apps: List<ImageBitmap>)

/**
 * A tiny home screen (4 x 3 grid) where a widget grows from 2 to 4 cells wide, playing one of the
 * user's own GIFs (a random one each time). Loops.
 * - Most phones: press, the frame appears, the finger drags its right edge out.
 * - HyperOS 4, whose home screen never moves apps out of the way ([XiaomiHome]): the first drag bumps into
 *   two apps and springs back, the finger moves the apps down, and then the same drag works.
 * Drawn in code, in the theme's colors (light and dark mode).
 */
@Composable
fun ResizeDemo(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val blockedByApps = remember { XiaomiHome.isRewritten(context) }
    val description = stringResource(
        if (blockedByApps) R.string.resize_demo_description_xiaomi else R.string.resize_demo_description
    )
    val art by produceState<ResizeDemoArt?>(null) {
        value = withContext(Dispatchers.IO) {
            // Moving ones only, unless all widgets are still pictures (they come last in the list).
            val gifs = runCatching { loadDemoPictures(context).gifs }.getOrDefault(emptyList())
            val gif = gifs.filter { it.frames.frameCount > 1 }.ifEmpty { gifs }.randomOrNull()
            val apps = runCatching { loadDemoApps(context)?.icons }.getOrNull().orEmpty()
            ResizeDemoArt(gif, apps.shuffled().take(4))
        }
    }
    val frame = rememberDemoFrame(art?.gif)
    val loopMs = if (blockedByApps) 8400 else 4400
    val time by rememberInfiniteTransition(label = "resize").animateFloat(
        initialValue = 0f,
        targetValue = loopMs.toFloat(),
        animationSpec = infiniteRepeatable(tween(loopMs, easing = LinearEasing), RepeatMode.Restart),
        label = "resize"
    )
    // The gradient's own clock (only seen without any widget picture yet).
    val gradientMs by rememberInfiniteTransition(label = "gif").animateFloat(
        initialValue = 0f,
        targetValue = 2600f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "gif"
    )
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.semantics { contentDescription = description }) {
        // Everything is drawn for a 260dp-wide demo and scaled down for smaller ones (the tip card).
        val k = (size.width / 260.dp.toPx()).coerceIn(0.3f, 1f)
        val grid = DemoGrid(this, k)
        drawRoundRect(colors.surfaceContainerHighest, cornerRadius = CornerRadius(16.dp.toPx() * k))
        // Apps in the bottom row (on HyperOS the two in the middle start next to the widget, in its way).
        for (column in if (blockedByApps) listOf(0, 3) else listOf(0, 1, 2, 3)) {
            drawDemoApp(art?.apps?.getOrNull(column), colors, grid.cell(column, 2), grid.iconSide)
        }

        val scene = if (blockedByApps) blockedScene(time, grid) else simpleScene(time, grid)

        // The widget: your GIF covering it, like the real widget in Fill.
        val widget = Rect(grid.widgetLeft, grid.widgetTop, grid.widgetLeft + scene.widgetWidth, grid.widgetTop + grid.widgetHeight)
        val corner = 12.dp.toPx() * k
        val outline = Path().apply { addRoundRect(RoundRect(widget, CornerRadius(corner))) }
        clipPath(outline) {
            when {
                // Still looking for a GIF: a plain box, so the gradient doesn't flash first.
                frame == null && (art == null || art?.gif != null) -> drawRect(colors.surfaceVariant, widget.topLeft, widget.size)
                else -> drawPicture(frame, widget, gradientMs.toLong())
            }
        }

        // The two apps in the way.
        if (blockedByApps) {
            scene.apps.forEachIndexed { index, center ->
                drawDemoApp(art?.apps?.getOrNull(1 + index), colors, center, grid.iconSide * scene.appScale)
            }
        }

        // The frame with a dot in the middle of each side; red while the widget can't grow.
        if (scene.frameAlpha > 0f) {
            val out = 3.dp.toPx() * k
            val color = lerp(colors.primary, colors.error, scene.blocked).copy(alpha = scene.frameAlpha)
            drawRoundRect(
                color,
                topLeft = Offset(widget.left - out, widget.top - out),
                size = Size(widget.width + 2 * out, widget.height + 2 * out),
                cornerRadius = CornerRadius(corner + out),
                style = Stroke(2.dp.toPx() * k)
            )
            val dot = 5.dp.toPx() * k
            listOf(
                Offset(widget.center.x, widget.top - out), Offset(widget.center.x, widget.bottom + out),
                Offset(widget.left - out, widget.center.y), Offset(widget.right + out, widget.center.y)
            ).forEach {
                drawCircle(Color.White.copy(alpha = scene.frameAlpha), dot + 1.5.dp.toPx() * k, it)
                drawCircle(color, dot, it)
            }
        }
        drawFinger(scene, colors, k)
    }
}

/** Where things are on the tiny home screen. */
private class DemoGrid(scope: DrawScope, k: Float) {
    private val pad = with(scope) { 10.dp.toPx() } * k
    private val gap = with(scope) { 6.dp.toPx() } * k
    private val cellWidth = (scope.size.width - 2 * pad) / 4
    private val cellHeight = (scope.size.height - 2 * pad) / 3
    val iconSide = minOf(cellWidth, cellHeight) * 0.6f
    val widgetLeft = pad + gap / 2
    val widgetTop = pad + gap / 2
    val widgetHeight = cellHeight * 2 - gap
    val small = cellWidth * 2 - gap
    val large = cellWidth * 4 - gap

    /** The widget's width when its frame touches the app next to it. */
    val touching = cell(2, 0).x - iconSide / 2 - 5 * k * scope.density - widgetLeft

    /** The right dot, for a widget this wide. */
    fun dot(width: Float, k: Float, density: Float) = Offset(widgetLeft + width + 3 * density * k, widgetTop + widgetHeight / 2)
    fun cell(column: Int, row: Int) = Offset(pad + cellWidth * (column + 0.5f), pad + cellHeight * (row + 0.5f))
    val press = Offset(widgetLeft + small / 2, widgetTop + widgetHeight / 2)
    val dotShort = dot(small, k, scope.density)
    val dotTouching = dot(touching, k, scope.density)
    val dotLong = dot(large, k, scope.density)
}

/** One moment of the drawing. */
private class DemoScene(
    val widgetWidth: Float,
    val frameAlpha: Float,
    val finger: Offset,
    val fingerAlpha: Float,
    /** 0..1 while a press starts: a ring grows around the finger. 1 = no ring. */
    val press: Float,
    /** 0..1: how red the frame is (the widget can't grow). */
    val blocked: Float = 0f,
    val apps: List<Offset> = emptyList(),
    val appScale: Float = 1f
)

private fun ramp(t: Float, from: Int, to: Int) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun smooth(t: Float, from: Int, to: Int) = FastOutSlowInEasing.transform(ramp(t, from, to))
private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f

/** Press, the frame appears, drag the right dot out, let go. [t] in ms. */
private fun simpleScene(t: Float, grid: DemoGrid): DemoScene {
    val width = mix(grid.small, grid.large, smooth(t, 1950, 3150) * (1f - smooth(t, 3960, 4400)))
    return DemoScene(
        widgetWidth = width,
        frameAlpha = smooth(t, 800, 1230) * (1f - ramp(t, 3700, 3960)),
        finger = when {
            t < 1950 -> lerp(grid.press, grid.dotShort, smooth(t, 1320, 1850))
            else -> lerp(grid.dotShort, grid.dotLong, smooth(t, 1950, 3150))
        },
        fingerAlpha = ramp(t, 0, 260) * (1f - ramp(t, 3250, 3500)),
        press = ramp(t, 180, 900)
    )
}

/** HyperOS 4: the drag hits two apps and springs back; move the apps down; now it fits. [t] in ms. */
private fun blockedScene(t: Float, grid: DemoGrid): DemoScene {
    val bump = 1750 // the widget's edge reaches the apps
    val undo = smooth(t, 7950, 8400) // the end of the loop: everything goes back to its place
    val width = when {
        t < bump -> mix(grid.small, grid.touching, ramp(t, 1350, bump).let { it * it })
        t < 2900 -> mix(grid.touching, grid.small, smooth(t, 2350, 2700))
        else -> mix(grid.small, grid.large, smooth(t, 6050, 7100) * (1f - undo))
    }
    // The apps: shaken by the bump, then carried to the free places below, side by side.
    val shake = if (t >= bump && t < 2350) {
        sin((t - bump) / 45f) * (1f - ramp(t, bump, 2350)) * grid.iconSide * 0.14f
    } else {
        0f
    }
    val carry = smooth(t, 3650, 4500) * (1f - undo)
    val apps = listOf(0, 1).map { index ->
        val from = grid.cell(2 + index, 0)
        val to = grid.cell(1 + index, 2)
        // In an arc around the widget's corner, like a hand would do it.
        val arc = sin(PI.toFloat() * carry) * grid.iconSide * 0.85f
        lerp(from, to, carry) + Offset(shake + arc, 0f)
    }
    val lifted = smooth(t, 3300, 3550) * (1f - smooth(t, 4550, 4750))
    val firstFrame = smooth(t, 600, 850) * (1f - ramp(t, 2700, 2900))
    val secondFrame = smooth(t, 5400, 5650) * (1f - ramp(t, 7500, 7750))
    val finger = when {
        t < 1350 -> lerp(grid.press, grid.dotShort, smooth(t, 900, 1250))
        t < 2900 -> {
            val pull = if (t < bump) ramp(t, 1350, bump).let { it * it } else 1f - smooth(t, 2350, 2700)
            lerp(grid.dotShort, grid.dotTouching, pull)
        }
        t < 4700 -> (apps[0] + apps[1]) / 2f
        t < 6050 -> lerp(grid.press, grid.dotShort, smooth(t, 5650, 5950))
        else -> lerp(grid.dotShort, grid.dotLong, smooth(t, 6050, 7100))
    }
    // Three separate touches: resize, move the apps, resize again. The finger fades between them.
    val fingerAlpha = when {
        t < 2900 -> ramp(t, 0, 200) * (1f - ramp(t, 2650, 2850))
        t < 4850 -> ramp(t, 2950, 3150) * (1f - ramp(t, 4500, 4690))
        else -> ramp(t, 4850, 5050) * (1f - ramp(t, 7200, 7400))
    }
    return DemoScene(
        widgetWidth = width,
        frameAlpha = max(firstFrame, secondFrame),
        finger = finger,
        fingerAlpha = fingerAlpha,
        press = when {
            t < 2900 -> ramp(t, 150, 700)
            t < 4850 -> ramp(t, 3050, 3500)
            else -> ramp(t, 4950, 5500)
        },
        blocked = ramp(t, bump - 40, bump + 60) * (1f - ramp(t, 2350, 2700)),
        apps = apps,
        appScale = 1f + 0.16f * lifted
    )
}

/** One of the phone's apps: its real icon, or a gray tile while the icons load (or if they can't be read). */
private fun DrawScope.drawDemoApp(icon: ImageBitmap?, colors: ColorScheme, center: Offset, side: Float) {
    val corner = Offset(center.x - side / 2, center.y - side / 2)
    if (icon == null) {
        drawRoundRect(colors.onSurfaceVariant.copy(alpha = 0.18f), corner, Size(side, side), CornerRadius(side * 0.3f))
        return
    }
    drawImage(
        icon,
        dstOffset = IntOffset(corner.x.roundToInt(), corner.y.roundToInt()),
        dstSize = IntSize(side.roundToInt(), side.roundToInt()),
        filterQuality = FilterQuality.Medium
    )
}

/** The finger: a soft circle. While it presses, a ring grows around it. */
private fun DrawScope.drawFinger(scene: DemoScene, colors: ColorScheme, k: Float) {
    val alpha = scene.fingerAlpha
    if (alpha <= 0f) return
    val radius = 13.dp.toPx() * k
    if (scene.press < 1f) {
        drawCircle(
            colors.onSurface.copy(alpha = 0.25f * (1f - scene.press) * alpha),
            radius * (1f + scene.press),
            scene.finger,
            style = Stroke(2.dp.toPx() * k)
        )
    }
    drawCircle(colors.onSurface.copy(alpha = 0.28f * alpha), radius, scene.finger)
    drawCircle(colors.onSurface.copy(alpha = 0.5f * alpha), radius, scene.finger, style = Stroke(1.5.dp.toPx() * k))
}
