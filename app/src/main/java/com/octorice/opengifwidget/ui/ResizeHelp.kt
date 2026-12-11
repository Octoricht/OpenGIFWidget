package com.octorice.opengifwidget.ui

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.octorice.opengifwidget.R

/*
 * "How do I resize my widget?" Apps can't change a widget's size (only the home screen app can),
 * so the app explains how to do it there: a short looping drawing (press, the frame appears, drag
 * its edge) and three steps worded for the phone's brand.
 */

/** The steps for this phone's brand: what to drag, and what to try when nothing happens. */
private class BrandSteps(val brand: String?, @StringRes val drag: Int, @StringRes val trouble: Int)

/** Xiaomi, Redmi and POCO phones (MIUI / HyperOS). */
fun isXiaomi(): Boolean {
    val maker = Build.MANUFACTURER.orEmpty().lowercase()
    return maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco")
}

private fun brandSteps(): BrandSteps {
    val maker = Build.MANUFACTURER.orEmpty().lowercase()
    return when {
        // One UI: a frame with a dot in the middle of each side; a setting can lock the layout.
        maker.contains("samsung") -> BrandSteps("Samsung", R.string.resize_step_drag_dots, R.string.resize_trouble_samsung)
        // MIUI / HyperOS: drag the frame's borders.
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
    val steps = brandSteps()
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
                    ResizeStep(1, stringResource(R.string.resize_step_hold))
                    ResizeStep(2, stringResource(steps.drag))
                    ResizeStep(3, stringResource(R.string.resize_step_done))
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

/**
 * A tiny home screen (4 x 3 grid) where a finger presses a widget, its frame appears, and the
 * finger drags the right edge out: the widget grows from 2 to 4 cells wide. Loops every 4.4 s.
 * Drawn in code, in the theme's colors (light and dark mode).
 */
@Composable
fun ResizeDemo(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.resize_demo_description)
    val t by rememberInfiniteTransition(label = "resize").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4400, easing = LinearEasing), RepeatMode.Restart),
        label = "resize"
    )
    // The pretend GIF inside the widget.
    val phase by rememberInfiniteTransition(label = "gif").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "gif"
    )
    Canvas(modifier.semantics { contentDescription = description }) {
        fun ramp(from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
        fun ease(x: Float) = FastOutSlowInEasing.transform(x)
        // Everything is drawn for a 260dp-wide demo and scaled down for smaller ones (the tip card).
        val k = (size.width / 260.dp.toPx()).coerceIn(0.3f, 1f)

        // The home screen.
        val corner = 16.dp.toPx() * k
        drawRoundRect(colors.surfaceContainerHighest, cornerRadius = CornerRadius(corner))
        val pad = 10.dp.toPx() * k
        val cellW = (size.width - 2 * pad) / 4
        val cellH = (size.height - 2 * pad) / 3
        val gap = 6.dp.toPx() * k
        // Faint app icons in the cells the widget never covers (bottom row).
        for (col in 0 until 4) {
            val iconSide = minOf(cellW, cellH) * 0.42f
            val cx = pad + cellW * (col + 0.5f)
            val cy = pad + cellH * 2.5f
            drawRoundRect(
                colors.onSurfaceVariant.copy(alpha = 0.18f),
                topLeft = Offset(cx - iconSide / 2, cy - iconSide / 2),
                size = Size(iconSide, iconSide),
                cornerRadius = CornerRadius(iconSide * 0.3f)
            )
        }

        // Timeline: press (0-0.2), frame appears (0.18-0.28), finger moves to the right dot (0.3-0.42),
        // drags (0.44-0.72), lets go (0.74-0.8), frame goes (0.84-0.9), widget shrinks back (0.9-1).
        val grow = ease(ramp(0.44f, 0.72f)) * (1f - ease(ramp(0.9f, 1f)))
        val widthCells = 2f + 2f * grow
        val left = pad + gap / 2
        val top = pad + gap / 2
        val w = cellW * widthCells - gap
        val h = cellH * 2 - gap
        val radius = CornerRadius(12.dp.toPx() * k)
        val shift = w * 2 * phase
        drawRoundRect(
            Brush.linearGradient(
                listOf(Color(0xFFFF5FA2), Color(0xFFFFB347), Color(0xFF7C4DFF), Color(0xFFFF5FA2)),
                start = Offset(left + shift - w, top),
                end = Offset(left + shift + w, top + h),
                tileMode = TileMode.Repeated
            ),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = radius
        )

        // The frame with a dot in the middle of each side.
        val frame = ease(ramp(0.18f, 0.28f)) * (1f - ramp(0.84f, 0.9f))
        if (frame > 0f) {
            val out = 3.dp.toPx() * k
            drawRoundRect(
                colors.primary.copy(alpha = frame),
                topLeft = Offset(left - out, top - out),
                size = Size(w + 2 * out, h + 2 * out),
                cornerRadius = CornerRadius(radius.x + out),
                style = Stroke(2.dp.toPx() * k)
            )
            val dot = 5.dp.toPx() * k
            listOf(
                Offset(left + w / 2, top - out), Offset(left + w / 2, top + h + out),
                Offset(left - out, top + h / 2), Offset(left + w + out, top + h / 2)
            ).forEach {
                drawCircle(Color.White.copy(alpha = frame), dot + 1.5.dp.toPx() * k, it)
                drawCircle(colors.primary.copy(alpha = frame), dot, it)
            }
        }

        // The finger: a soft circle. Pressed = a ring grows around it.
        val fingerAlpha = ramp(0f, 0.06f) * (1f - ramp(0.74f, 0.8f))
        if (fingerAlpha > 0f) {
            val start = Offset(left + cellW - gap / 2, top + h / 2)
            val dotSpot = Offset(left + w + 3.dp.toPx() * k, top + h / 2)
            val move = ease(ramp(0.3f, 0.42f))
            // Until the drag starts, slide from the widget's middle to the right dot; then follow the dot.
            val finger = if (t < 0.44f) {
                Offset(start.x + (dotSpot.x - start.x) * move, start.y)
            } else {
                dotSpot
            }
            val fingerR = 13.dp.toPx() * k
            val ring = ramp(0.04f, 0.2f)
            if (t < 0.24f) {
                drawCircle(
                    colors.onSurface.copy(alpha = 0.25f * (1f - ring) * fingerAlpha),
                    fingerR * (1f + ring),
                    finger,
                    style = Stroke(2.dp.toPx() * k)
                )
            }
            drawCircle(colors.onSurface.copy(alpha = 0.28f * fingerAlpha), fingerR, finger)
            drawCircle(colors.onSurface.copy(alpha = 0.5f * fingerAlpha), fingerR, finger, style = Stroke(1.5.dp.toPx() * k))
        }
    }
}
