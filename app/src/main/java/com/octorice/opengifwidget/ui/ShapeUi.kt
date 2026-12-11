package com.octorice.opengifwidget.ui

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.data.WidgetBackground
import com.octorice.opengifwidget.shape.ShapeMask
import com.octorice.opengifwidget.shape.Shapes
import com.octorice.opengifwidget.shape.WidgetShape
import com.octorice.opengifwidget.shape.CustomShape
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource

/**
 * Makes something from a shape on a background thread (masks can take a moment: patterns, edge
 * styles, your own shapes read from a file), so scrolling and opening screens never stutter.
 * Until it's ready: the last result (switching shapes never flashes empty), or null the first time.
 */
@Composable
internal fun <T : Any> rememberInBackground(vararg keys: Any?, make: () -> T?): T? {
    var result by remember { mutableStateOf<T?>(null) }
    LaunchedEffect(*keys) {
        result = withContext(Dispatchers.Default) { runCatching(make).getOrNull() }
    }
    return result
}

/** The shape's mask at this size, made in the background (again only if the shape or size changes). */
@Composable
private fun rememberMask(shape: WidgetShape, size: IntSize): ImageBitmap? =
    rememberInBackground(shape, size) {
        if (size.width <= 0 || size.height <= 0) null
        else ShapeMask.render(shape, size.width, size.height).asImageBitmap()
    }

/**
 * Draws like a widget with a shape: the shape's box (the biggest box with the shape's aspect that
 * fits here, centered), the background taking the shape, and [content] cut by the same mask that
 * cuts the real widget frames. [cutContent] = false for frames that are already cut (the app's cards).
 */
@Composable
fun ShapedBox(
    shape: WidgetShape,
    background: WidgetBackground,
    modifier: Modifier = Modifier,
    cutContent: Boolean = true,
    shine: Boolean = cutContent, // draw the shape's light on top (cut frames usually have it already)
    content: @Composable BoxScope.() -> Unit
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val boxWidth = min(maxWidth, maxHeight * shape.aspect)
        val boxHeight = boxWidth / shape.aspect
        val sizePx = with(LocalDensity.current) { IntSize(boxWidth.roundToPx(), boxHeight.roundToPx()) }
        val mask = rememberMask(shape, sizePx)
        // The shape's light on top (the CD's shiny plastic). Cards show frames that already have it.
        val light = rememberInBackground(shape, sizePx, shine) {
            if (shine && sizePx.width > 0 && sizePx.height > 0) shape.renderShine(sizePx.width, sizePx.height)?.asImageBitmap() else null
        }
        val tint = Color(background.color)
        val alpha = background.alpha / 255f
        Box(
            Modifier
                .size(boxWidth, boxHeight)
                // The background: the mask tinted with the color, faded to the opacity (like the widget).
                .drawBehind {
                    if (alpha > 0f && mask != null) drawImage(mask, alpha = alpha, colorFilter = ColorFilter.tint(tint, BlendMode.SrcIn))
                }
                // The light last, on top of the (maybe spinning) picture, so it stays still.
                .drawWithContent {
                    drawContent()
                    light?.let { drawImage(it) }
                }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (cutContent) {
                            Modifier
                                // Drawn on its own layer, so the mask only cuts the picture, not what's behind.
                                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    // (Until the mask is ready, nothing: an uncut picture would flash.)
                                    if (mask != null) {
                                        drawContent()
                                        drawImage(mask, blendMode = BlendMode.DstIn) // keep only what the mask keeps
                                    }
                                }
                        } else {
                            Modifier
                        }
                    ),
                content = content
            )
        }
    }
}

/**
 * "None", every built-in shape, then your own shapes ([customShapes], oldest first), and always last
 * the "+" tile that adds a new one ([onAdd]). Small tiles, scrolling sideways.
 */
@Composable
fun ShapePicker(
    shape: WidgetShape?,
    customShapes: List<CustomShape>,
    enabled: Boolean,
    onAdd: () -> Unit,
    onChange: (WidgetShape?) -> Unit
) {
    // Same order as the tiles below: None, built-ins, your shapes (-1 = not found yet).
    val selectedIndex = when {
        shape == null -> 0
        shape in Shapes.all -> 1 + Shapes.all.indexOf(shape)
        shape in customShapes -> 1 + Shapes.all.size + customShapes.indexOf(shape)
        else -> -1
    }
    LazyRow(
        state = rememberRowShowing(selectedIndex),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ShapeTile(stringResource(R.string.shape_none), selected = shape == null, enabled = enabled, onClick = { onChange(null) }) { color ->
                // A crossed-out circle: "no shape".
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = 2.dp.toPx()
                    val radius = size.minDimension / 2 - stroke
                    drawCircle(color, radius, style = Stroke(stroke))
                    val d = radius * 0.7071f
                    drawLine(color, Offset(center.x - d, center.y + d), Offset(center.x + d, center.y - d), stroke)
                }
            }
        }
        items(Shapes.all, key = { it.id }) { item ->
            ShapeTile(stringResource(item.nameRes), selected = shape == item, enabled = enabled, onClick = { onChange(item) }) { color ->
                ShapeIcon(item, color)
            }
        }
        // Your shapes (no names shown: the icon is the shape itself; TalkBack says "Your shape 2").
        itemsIndexed(customShapes, key = { _, item -> item.id }) { index, item ->
            ShapeTile(
                name = null, selected = shape == item, enabled = enabled, onClick = { onChange(item) },
                description = stringResource(R.string.shape_yours_number, index + 1)
            ) { color ->
                ShapeIcon(item, color)
            }
        }
        item {
            ShapeTile(stringResource(R.string.shapes_add), selected = false, enabled = enabled, onClick = onAdd) { color ->
                Icon(painterResource(R.drawable.ic_add), contentDescription = null, tint = color, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/**
 * The scroll state for a sideways picker row that opens showing its current choice. The row stays at
 * its start (so the first options, like Transparent or None, stay in view) unless the choice is off-screen
 * there: then it jumps to it (with one tile to its left). Checked once, when the row first knows the
 * choice; taps after that never move the row. (Your shapes load a moment later, so the index can be
 * unknown at first.)
 */
@Composable
internal fun rememberRowShowing(selectedIndex: Int): LazyListState {
    val state = rememberLazyListState()
    var checked by remember { mutableStateOf(false) }
    LaunchedEffect(selectedIndex) {
        if (checked || selectedIndex < 0) return@LaunchedEffect
        // Wait until the row is laid out and holds the chosen item.
        val info = snapshotFlow { state.layoutInfo }
            .first { it.totalItemsCount > selectedIndex && it.visibleItemsInfo.isNotEmpty() }
        checked = true
        val item = info.visibleItemsInfo.firstOrNull { it.index == selectedIndex }
        val fullyInView = item != null &&
            item.offset >= info.viewportStartOffset &&
            item.offset + item.size <= info.viewportEndOffset
        if (!fullyInView) state.scrollToItem((selectedIndex - 1).coerceAtLeast(0))
    }
    return state
}

/**
 * A shape's icon, in [color]: the shape itself. Built-in shapes are drawn from their outline,
 * custom shapes from their mask (gray parts come out half see-through).
 */
@Composable
fun ShapeIcon(shape: WidgetShape, color: Color, modifier: Modifier = Modifier.fillMaxSize()) {
    if (shape.hasOutline) {
        Canvas(modifier) {
            val boxWidth = kotlin.math.min(size.width, size.height * shape.aspect)
            val boxHeight = boxWidth / shape.aspect
            val path = shape.path(boxWidth, boxHeight).asComposePath()
            path.translate(Offset((size.width - boxWidth) / 2, (size.height - boxHeight) / 2))
            drawPath(path, color)
        }
    } else {
        // A small mask is plenty for an icon (made once per shape).
        val side = 160
        val mask = rememberInBackground(shape) {
            val w = if (shape.aspect >= 1f) side else (side * shape.aspect).toInt().coerceAtLeast(1)
            val h = if (shape.aspect >= 1f) (side / shape.aspect).toInt().coerceAtLeast(1) else side
            ShapeMask.render(shape, w, h).asImageBitmap()
        }
        Canvas(modifier) {
            if (mask == null) return@Canvas
            val boxWidth = kotlin.math.min(size.width, size.height * shape.aspect)
            val boxHeight = boxWidth / shape.aspect
            drawImage(
                mask,
                dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - boxWidth) / 2).toInt(), ((size.height - boxHeight) / 2).toInt()),
                dstSize = IntSize(boxWidth.toInt().coerceAtLeast(1), boxHeight.toInt().coerceAtLeast(1)),
                colorFilter = ColorFilter.tint(color, BlendMode.SrcIn),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium
            )
        }
    }
}

/** A shape choice: an icon tile with its name under it ([name] null = no name, e.g. in the library). */
@Composable
internal fun ShapeTile(
    name: String?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    description: String? = null, // read by TalkBack when the tile shows no name (your shapes)
    icon: @Composable (Color) -> Unit
) {
    val haptics = rememberHaptics()
    val colors = MaterialTheme.colorScheme
    val tileShape = RoundedCornerShape(14.dp)
    // 64dp, or wider when the phone's text size makes one word of the name longer than that
    // ("Circl / e" at the largest size). Names may still wrap between words ("Chonky / star").
    val labelStyle = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val tileWidth = remember(name, labelStyle, density) {
        var longestWord = 0
        for (word in name.orEmpty().split(' ')) {
            longestWord = maxOf(longestWord, measurer.measure(word, labelStyle).size.width)
        }
        maxOf(64.dp, with(density) { longestWord.toDp() } + 4.dp)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(tileWidth)
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = {
                if (!selected) haptics.pick()
                onClick()
            })
            .then(if (name == null && description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(vertical = 4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(tileShape)
                .background(if (selected) colors.primaryContainer else colors.surfaceContainerHigh)
                .border(
                    if (selected) 2.dp else 1.dp,
                    if (selected) colors.primary else colors.outlineVariant,
                    tileShape
                )
                .padding(12.dp)
        ) {
            icon(if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant)
        }
        if (name == null) return@Column
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            style = labelStyle,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2 // longer names ("Chonky star") wrap instead of being cut off
        )
    }
}
