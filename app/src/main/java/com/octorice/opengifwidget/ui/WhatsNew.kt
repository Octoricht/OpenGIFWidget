package com.octorice.opengifwidget.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.text.drawText
import com.octorice.opengifwidget.BuildConfig
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.data.GifStorage
import com.octorice.opengifwidget.data.WidgetBackground
import com.octorice.opengifwidget.data.WidgetStore
import com.octorice.opengifwidget.gif.FrameFiles
import com.octorice.opengifwidget.gif.FrameSet
import com.octorice.opengifwidget.shape.CustomShapes
import com.octorice.opengifwidget.shape.ShapeMask
import com.octorice.opengifwidget.shape.Shapes
import com.octorice.opengifwidget.shape.WidgetShape
import com.octorice.opengifwidget.widget.GifWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * "What's new": a pull-up shown once, the first time the app opens after an update. A few pages you
 * swipe through, each a short looping drawing (made in code, like the resize demo) with a title and
 * one line. The drawings play the user's OWN widgets' pictures when there are some, so people see
 * their GIF being cut into a heart; without any, a moving gradient stands in.
 * The last page has the "Get future updates" link (the app never checks for updates by itself).
 */

object WhatsNew {
    /** The versionCode whose news this sheet shows. Bump it (and the pages) for the next version. */
    private const val NEWS_VERSION = 2

    private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /**
     * True the first time the app opens after updating to a version with news. A fresh install has
     * nothing "new" (everything is new), so it's marked as seen right away.
     */
    fun shouldShow(context: Context): Boolean {
        if (prefs(context).getInt("whats_new_seen", 0) >= NEWS_VERSION) return false
        val info = try {
            context.packageManager.getPackageInfo(context.packageName, 0)
        } catch (_: Exception) {
            null
        }
        if (info != null && info.firstInstallTime == info.lastUpdateTime) {
            markSeen(context)
            return false
        }
        return true
    }

    fun markSeen(context: Context) {
        prefs(context).edit { putInt("whats_new_seen", NEWS_VERSION) }
    }
}

// ---------------------------------------------------------------------------------------------
// The user's pictures

/** One of the user's widgets, played from its master frames (uncropped). */
internal class DemoGif(val dir: File, val frames: FrameSet)

internal class DemoPictures(val gifs: List<DemoGif>, val stills: List<File>)

/** The user's widgets' pictures: animations first; still pictures (slideshows' too) for the slideshow page. */
internal fun loadDemoPictures(context: Context): DemoPictures {
    val gifs = mutableListOf<DemoGif>()
    val stills = mutableListOf<File>()
    for (id in GifWidgetProvider.allWidgetIds(context).sorted()) {
        if (WidgetStore.isHidden(context, id)) continue
        if (GifWidgetProvider.isSlideshow(context, id)) {
            WidgetStore.getSlides(context, id).forEach { slide ->
                stills += GifStorage.frameFile(context, id, slide.master.version, 0)
            }
        } else {
            val master = WidgetStore.getGif(context, id)?.master ?: continue
            val dir = GifStorage.framesDir(context, id, master.version)
            if (!File(dir, FrameFiles.frameFileName(0)).exists()) continue
            gifs += DemoGif(dir, master)
        }
    }
    val sorted = gifs.sortedByDescending { it.frames.frameCount > 1 }
    // Slideshow pictures first, then the first frame of each widget.
    val allStills = (stills + sorted.map { File(it.dir, FrameFiles.frameFileName(0)) }).filter { it.exists() }
    return DemoPictures(sorted, allStills.distinct().take(5))
}

// ---------------------------------------------------------------------------------------------
// The sheet

private class NewsPage(
    @StringRes val title: Int,
    @StringRes val text: Int,
    val demo: @Composable (DemoPictures?) -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(onClose: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val pictures by produceState<DemoPictures?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { loadDemoPictures(context) }.getOrNull() }
    }
    val pages = listOf(
        NewsPage(R.string.whats_new_slideshow_title, R.string.whats_new_slideshow_text) { p ->
            SlideshowDemo(p?.stills.orEmpty())
        },
        NewsPage(R.string.whats_new_shapes_title, R.string.whats_new_shapes_text) { p ->
            CutterDemo(p?.gifs?.getOrNull(0), listOf(Shapes.HEART, Shapes.STAR, Shapes.FLOWER, Shapes.MOON, Shapes.CIRCLE).map { shapeSource(it) })
        },
        NewsPage(R.string.whats_new_custom_title, R.string.whats_new_custom_text) { p ->
            CatCutterDemo(p?.gifs?.let { it.getOrNull(1) ?: it.getOrNull(0) })
        },
        NewsPage(R.string.whats_new_cd_title, R.string.whats_new_cd_text) { p ->
            CdDemo(p?.gifs?.let { it.getOrNull(2) ?: it.getOrNull(0) })
        },
        NewsPage(R.string.whats_new_tap_title, R.string.whats_new_tap_text) { p ->
            TapDemo(p?.gifs?.getOrNull(0))
        },
        NewsPage(0, 0) { _ -> MoreList() }
    )
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == pages.lastIndex

    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(
                stringResource(R.string.whats_new_header, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(12.dp))
            HorizontalPager(pager, verticalAlignment = Alignment.Top) { index ->
                val page = pages[index]
                Box(Modifier.fillMaxWidth()) {
                    // Every page has the same layout (drawing, title line, two text lines), so the sheet keeps its
                    // height while swiping. The last page lays it out invisibly and puts its list over all of it.
                    val listPage = page.title == 0
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .then(if (listPage) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val title = if (listPage) " " else stringResource(page.title)
                        Box(
                            Modifier
                                .widthIn(max = 300.dp)
                                .fillMaxWidth()
                                .aspectRatio(1.12f)
                                .semantics { contentDescription = title }
                        ) {
                            if (!listPage) page.demo(pictures)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (page.text != 0) stringResource(page.text) else "",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            minLines = 2
                        )
                    }
                    if (listPage) Column(
                        Modifier.matchParentSize().padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.widthIn(max = 300.dp).fillMaxWidth().weight(1f)) { page.demo(pictures) }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            stringResource(R.string.whats_new_more_text),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                // Page dots.
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(pages.size) { i ->
                        Box(
                            Modifier
                                .size(if (i == pager.currentPage) 10.dp else 7.dp)
                                .align(Alignment.CenterVertically)
                                .clip(CircleShape)
                                .background(if (i == pager.currentPage) colors.primary else colors.outlineVariant)
                        )
                    }
                }
                if (last) {
                    Button(onClick = onClose) { Text(stringResource(R.string.whats_new_done)) }
                } else {
                    FilledTonalButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                        Text(stringResource(R.string.whats_new_next))
                    }
                }
            }
        }
    }
}

/** The last page: the smaller things, as a list where the other pages have their drawing. */
@Composable
private fun MoreList() {
    // In the drawing's place, the same size as the other pages' drawings, so the sheet never changes
    // height when swiping here. With very big text it scrolls inside that space instead of growing.
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        MoreRow(R.drawable.ic_recenter, R.string.whats_new_more_zoom)
        MoreRow(R.drawable.ic_duration, R.string.whats_new_more_video)
        MoreRow(R.drawable.ic_pixel_edges, R.string.whats_new_more_edges)
        MoreRow(R.drawable.ic_trim, R.string.whats_new_more_trim)
        MoreRow(R.drawable.ic_sparkles, R.string.whats_new_more_smoother)
        MoreRow(R.drawable.ic_resize, R.string.whats_new_more_resize)
    }
}

@Composable
private fun MoreRow(@DrawableRes icon: Int, @StringRes text: Int) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Surface(shape = CircleShape, color = colors.primaryContainer, modifier = Modifier.size(30.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, tint = colors.onPrimaryContainer, modifier = Modifier.size(17.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(stringResource(text), style = MaterialTheme.typography.bodyMedium)
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing helpers

/** Milliseconds since this drawing appeared, updated every frame (read it only while drawing). */
@Composable
private fun rememberClock(): State<Long> = produceState(0L) {
    val start = withFrameMillis { it }
    while (true) withFrameMillis { value = it - start }
}

private fun ramp(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun ease(x: Float) = FastOutSlowInEasing.transform(x)

/** Stand-in pictures when the user has none yet: moving gradients, a different one each time. */
private val PALETTES = listOf(
    listOf(Color(0xFFFF5FA2), Color(0xFFFFB347), Color(0xFF7C4DFF), Color(0xFFFF5FA2)),
    listOf(Color(0xFF00C2A8), Color(0xFF2F80ED), Color(0xFFB2FF59), Color(0xFF00C2A8)),
    listOf(Color(0xFFFFD54F), Color(0xFFFF7043), Color(0xFFEC407A), Color(0xFFFFD54F)),
    listOf(Color(0xFF7E57C2), Color(0xFF26C6DA), Color(0xFFFF8A65), Color(0xFF7E57C2))
)

/** The picture covering [rect] (Fill, centered), or a moving gradient. Clip it yourself. */
internal fun DrawScope.drawPicture(image: ImageBitmap?, rect: Rect, timeMs: Long, palette: Int = 0) {
    if (image == null) {
        val w = rect.width
        val shift = w * 2 * ((timeMs % 2600) / 2600f)
        drawRect(
            Brush.linearGradient(
                PALETTES[palette % PALETTES.size],
                start = Offset(rect.left + shift - w, rect.top),
                end = Offset(rect.left + shift + w, rect.bottom),
                tileMode = TileMode.Repeated
            ),
            rect.topLeft,
            rect.size
        )
        return
    }
    val scale = max(rect.width / image.width, rect.height / image.height)
    val w = image.width * scale
    val h = image.height * scale
    drawImage(
        image,
        dstOffset = IntOffset((rect.center.x - w / 2).roundToInt(), (rect.center.y - h / 2).roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        filterQuality = FilterQuality.Medium
    )
}

@Composable
internal fun rememberDemoFrame(gif: DemoGif?): ImageBitmap? =
    rememberFramePlayer(gif?.dir, gif?.frames, maxSidePx = 420)

// ---------------------------------------------------------------------------------------------
// Cookie cutter

/** Something to cut with: its proportions (width / height) and its mask at a given size. */
private class CutterSource(val key: String, val aspect: Float, val render: (Int, Int) -> Bitmap)

private fun shapeSource(shape: WidgetShape) = CutterSource(shape.id, shape.aspect) { w, h -> ShapeMask.render(shape, w, h) }

/** A cutter made for one widget size: where its box sits in the widget, its mask, and its metal ring. */
private class CutterArt(val box: Rect, val mask: ImageBitmap, val ring: ImageBitmap, val thick: Float)

/**
 * The cutter's metal edge: the mask grown by [thick] px all around, minus the mask itself, painted
 * with shiny silver stripes. Made from the mask, so it works for any shape (also custom ones).
 */
private fun makeRing(mask: Bitmap, thick: Int): Bitmap {
    val out = Bitmap.createBitmap(mask.width + 2 * thick, mask.height + 2 * thick, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(out)
    val paint = android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG or android.graphics.Paint.ANTI_ALIAS_FLAG)
    // Grow: the mask stamped in a circle around itself (two rings of stamps so thin parts fill too).
    for (radius in listOf(thick * 0.5f, thick.toFloat())) {
        val steps = 32
        for (i in 0 until steps) {
            val a = 2 * PI * i / steps
            canvas.drawBitmap(mask, thick + (cos(a) * radius).toFloat(), thick + (sin(a) * radius).toFloat(), paint)
        }
    }
    // Silver: keep the grown shape, paint it with diagonal metal stripes.
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    paint.shader = LinearGradient(
        0f, 0f, out.width.toFloat(), out.height.toFloat(),
        intArrayOf(0xFFF7F9FB.toInt(), 0xFFAEB5BE.toInt(), 0xFFEEF1F4.toInt(), 0xFF8B939D.toInt(), 0xFFDDE2E7.toInt(), 0xFFA3AAB3.toInt()),
        null, Shader.TileMode.CLAMP
    )
    canvas.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), paint)
    // Hollow: take the shape itself out, leaving only the edge.
    paint.shader = null
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    canvas.drawBitmap(mask, thick.toFloat(), thick.toFloat(), paint)
    return out
}

/** Makes every cutter for a widget of [side] x [side] px (off the main thread). */
@Composable
private fun rememberCutters(sources: List<CutterSource>, side: Int, thick: Int): List<CutterArt>? {
    val keys = sources.joinToString { it.key }
    val state = produceState<List<CutterArt>?>(null, keys, side, thick) {
        if (side <= 0) return@produceState
        value = withContext(Dispatchers.Default) {
            sources.mapNotNull { source ->
                runCatching {
                    // The shape's box: the biggest box of its proportions in the widget, centered (like the real widget).
                    val inset = side * 0.9f
                    // Whole pixels, so the mask covers its box exactly (no uncut line at the edge).
                    val w = min(inset, inset * source.aspect).roundToInt().coerceAtLeast(1)
                    val h = (w / source.aspect).roundToInt().coerceAtLeast(1)
                    val box = Rect(Offset(((side - w) / 2).toFloat(), ((side - h) / 2).toFloat()), Size(w.toFloat(), h.toFloat()))
                    val mask = source.render(w, h)
                    CutterArt(box, mask.asImageBitmap(), makeRing(mask, thick).asImageBitmap(), thick.toFloat())
                }.getOrNull()
            }
        }
    }
    return state.value
}

/** Built-in shapes, one after the other, cutting the user's GIF. */
@Composable
private fun CutterDemo(gif: DemoGif?, sources: List<CutterSource>) {
    CutterScene(rememberDemoFrame(gif), sources, palette = 0)
}

/** The cat for "Your own shapes": its cutter, and its outline (0..1 in its box) for the laser. */
private class CatArt(val source: CutterSource, val outline: List<Offset>)

/**
 * The outer edge of a mask, in order, as points from 0 to 1 across its box. Moore-neighbor tracing
 * on a small copy (the laser only needs the rough path), then smoothed so the line isn't jagged.
 */
private fun traceOutline(mask: Bitmap, maxSide: Int = 160): List<Offset> {
    val k = min(1f, maxSide / max(mask.width, mask.height).toFloat())
    val w = max(1, (mask.width * k).roundToInt())
    val h = max(1, (mask.height * k).roundToInt())
    val small = Bitmap.createScaledBitmap(mask, w, h, true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    fun inside(x: Int, y: Int) = x in 0 until w && y in 0 until h && (pixels[y * w + x] ushr 24) >= 128
    val start = pixels.indices.firstOrNull { inside(it % w, it / w) } ?: return emptyList()
    val sx = start % w
    val sy = start / w
    // Neighbors clockwise (y points down): W, NW, N, NE, E, SE, S, SW.
    val dx = intArrayOf(-1, -1, 0, 1, 1, 1, 0, -1)
    val dy = intArrayOf(0, -1, -1, -1, 0, 1, 1, 1)
    val points = mutableListOf(Offset(sx + 0.5f, sy + 0.5f))
    var cx = sx
    var cy = sy
    var back = 0 // the first pixel was found scanning rows, so its west side is outside
    for (guard in 0 until w * h * 4) {
        var moved = false
        for (i in 1..8) {
            val d = (back + i) % 8
            val nx = cx + dx[d]
            val ny = cy + dy[d]
            if (inside(nx, ny)) {
                // The outside pixel checked just before becomes the new starting point of the search.
                val px = cx + dx[(d + 7) % 8]
                val py = cy + dy[(d + 7) % 8]
                back = (0 until 8).firstOrNull { dx[it] == px - nx && dy[it] == py - ny } ?: 0
                cx = nx
                cy = ny
                moved = true
                break
            }
        }
        if (!moved || (cx == sx && cy == sy)) break
        points += Offset(cx + 0.5f, cy + 0.5f)
    }
    // Smooth (average of neighbors) and scale to 0..1.
    val n = points.size
    return points.indices.map { i ->
        var x = 0f
        var y = 0f
        for (j in -2..2) {
            val q = points[(i + j + n) % n]
            x += q.x
            y += q.y
        }
        Offset(x / 5f / w, y / 5f / h)
    }
}

/** "Your own shapes": a picture is laser-cut into a cutter, which then cuts the GIF. */
@Composable
private fun CatCutterDemo(gif: DemoGif?) {
    val context = LocalContext.current
    val cat by produceState<CatArt?>(null) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val mask = CustomShapes.makeMaskFromPicture(context, R.drawable.tutorial_cat)
                CatArt(
                    CutterSource("cat", mask.width / mask.height.toFloat()) { w, h -> Bitmap.createScaledBitmap(mask, w, h, true) },
                    traceOutline(mask)
                )
            }.getOrNull()
        }
    }
    val art = cat
    if (art != null) LaserScene(rememberDemoFrame(gif), art)
}

/** A little four-point twinkle. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    if (radius <= 0f) return
    val thin = radius * 0.22f
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticTo(center.x + thin, center.y - thin, center.x + radius, center.y)
        quadraticTo(center.x + thin, center.y + thin, center.x, center.y + radius)
        quadraticTo(center.x - thin, center.y + thin, center.x - radius, center.y)
        quadraticTo(center.x - thin, center.y - thin, center.x, center.y - radius)
        close()
    }
    drawPath(path, color)
}

/**
 * The "Your own shapes" story, always centered (the camera follows the cutter):
 * a paper with the cat drawing slides in from the right, a laser traces around the cat, the traced
 * line turns into a metal cutter and the paper falls away in two pieces, the cutter hops with a
 * sparkle (it's new!), the user's GIF slides in from the left under it, and the cutter cuts it.
 */
@Composable
private fun LaserScene(frame: ImageBitmap?, cat: CatArt) {
    val clock = rememberClock()
    val laser = Color(0xFFFF3B5C)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val heightPx = with(density) { maxHeight.toPx() }
        val side = (heightPx * 0.82f).roundToInt()
        val thick = with(density) { 6.dp.roundToPx() }
        val art = rememberCutters(listOf(cat.source), side, thick)?.firstOrNull() ?: return@BoxWithConstraints
        Canvas(Modifier.fillMaxSize()) {
            val period = 7000L
            val t = clock.value
            val u = (t % period) / period.toFloat()
            val square = Rect(
                Offset(((size.width - side) / 2).roundToInt().toFloat(), ((size.height - side) / 2).roundToInt().toFloat()),
                Size(side.toFloat(), side.toFloat())
            )
            val corner = CornerRadius(side * 0.08f)
            val box = art.box.translate(square.topLeft)
            val mask = art.mask
            val ink = Color(0xFF1C1B1F)

            clipRect {
                // 1. The paper slides in from the right (0-0.09).
                val paperIn = ease(ramp(u, 0f, 0.09f))
                val paperX = (1f - paperIn) * size.width
                // 4. The paper falls in two pieces (0.4-0.56): the sheet first, then the cat a moment later.
                val sheetFall = FastOutLinearInEasing.transform(ramp(u, 0.4f, 0.54f))
                val catFall = FastOutLinearInEasing.transform(ramp(u, 0.44f, 0.58f))
                if (u < 0.58f) {
                    // The sheet without the cat.
                    if (sheetFall < 1f) withTransform({
                        translate(paperX, sheetFall * size.height)
                        rotate(-12f * sheetFall, square.center)
                    }) {
                        // The paper is a bit bigger than the cat, so it reads as a sheet with a drawing on it.
                        val sheet = square.inflate(side * 0.08f)
                        drawContext.canvas.saveLayer(sheet.inflate(2f), Paint())
                        drawRoundRect(Color.White, sheet.topLeft, sheet.size, CornerRadius(side * 0.05f))
                        if (u >= 0.4f) drawImage(mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), blendMode = BlendMode.DstOut)
                        else drawImage(mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), colorFilter = ColorFilter.tint(ink, BlendMode.SrcIn))
                        drawContext.canvas.restore()
                    }
                    // The cat piece.
                    if (u >= 0.4f && catFall < 1f) withTransform({
                        translate(0f, catFall * size.height)
                        rotate(10f * catFall, box.center)
                    }) {
                        drawImage(mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), colorFilter = ColorFilter.tint(ink, BlendMode.SrcIn))
                    }
                }

                // 2. The laser traces around the cat (0.1-0.36), leaving a glowing line.
                val trace = ramp(u, 0.1f, 0.36f)
                val glowFade = 1f - ramp(u, 0.36f, 0.44f)
                if (trace > 0f && glowFade > 0f && cat.outline.size > 2) {
                    val outline = Path().apply {
                        cat.outline.forEachIndexed { i, q ->
                            val x = box.left + q.x * box.width
                            val y = box.top + q.y * box.height
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                    val measure = androidx.compose.ui.graphics.PathMeasure()
                    measure.setPath(outline, false)
                    val length = measure.length
                    val done = Path()
                    measure.getSegment(0f, length * trace, done, true)
                    drawPath(done, laser.copy(alpha = 0.35f * glowFade), style = Stroke(7.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    drawPath(done, Color.White.copy(alpha = 0.9f * glowFade), style = Stroke(1.8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    if (trace < 1f) {
                        // The laser's hot spot, with a few sparks flying off.
                        val spot = measure.getPosition(length * trace)
                        drawCircle(
                            Brush.radialGradient(listOf(Color.White, laser, laser.copy(alpha = 0f)), center = spot, radius = 14.dp.toPx()),
                            14.dp.toPx(),
                            spot
                        )
                        for (i in 0 until 5) {
                            val seed = ((t / 60) + i * 7) % 11
                            val angle = (seed / 11f) * 2f * PI.toFloat() + i
                            val len = (6 + (seed % 4) * 3).toFloat().dp.toPx()
                            val from = spot + Offset(cos(angle), sin(angle)) * 4.dp.toPx()
                            drawLine(Color(0xFFFFD27A), from, from + Offset(cos(angle), sin(angle)) * len, 1.5.dp.toPx())
                        }
                    }
                }

                // 6. The GIF slides in from the left (0.62-0.74) and gets cut (0.8).
                val gifIn = ease(ramp(u, 0.62f, 0.74f))
                if (gifIn > 0f) {
                    val gifX = -(1f - gifIn) * size.width
                    val squareClip = Path().apply { addRoundRect(RoundRect(square.translate(Offset(gifX, 0f)), corner)) }
                    val cut = u >= 0.8f
                    val fade = 1f - ramp(u, 0.96f, 1f)
                    if (!cut) {
                        clipPath(squareClip) { drawPicture(frame, square.translate(Offset(gifX, 0f)), t, 1) }
                    } else {
                        val fall = FastOutLinearInEasing.transform(ramp(u, 0.8f, 0.9f))
                        if (fall < 1f) withTransform({ translate(0f, fall * size.height * 0.6f); rotate(fall * 10f, square.center) }) {
                            drawContext.canvas.saveLayer(square.inflate(2f), Paint().apply { alpha = 1f - fall })
                            clipPath(squareClip) { drawPicture(frame, square, t, 1) }
                            drawImage(mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), blendMode = BlendMode.DstOut)
                            drawContext.canvas.restore()
                        }
                        val pop = 1f + 0.04f * sin(PI.toFloat() * ramp(u, 0.8f, 0.86f))
                        withTransform({ scale(pop, pop, box.center) }) {
                            drawContext.canvas.saveLayer(box.inflate(2f), Paint().apply { alpha = fade })
                            clipRect(box.left, box.top, box.right, box.bottom) { clipPath(squareClip) { drawPicture(frame, square, t, 1) } }
                            drawImage(mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), blendMode = BlendMode.DstIn)
                            drawContext.canvas.restore()
                        }
                    }
                }

                // 3-7. The cutter: appears where the laser went (0.36-0.42), hops with a sparkle
                // (0.5-0.62), hovers while the GIF comes (0.6-0.74), comes down and presses (0.74-0.8),
                // then lifts off and fades (0.83-0.92).
                val ringAlpha = ramp(u, 0.36f, 0.42f) * (1f - ramp(u, 0.84f, 0.92f))
                if (ringAlpha > 0f) {
                    val hop = sin(PI.toFloat() * ramp(u, 0.5f, 0.62f)) * size.height * 0.12f
                    val hover = ease(ramp(u, 0.58f, 0.66f)) * (1f - ease(ramp(u, 0.74f, 0.8f))) + ease(ramp(u, 0.83f, 0.92f))
                    val press = sin(PI.toFloat() * ramp(u, 0.78f, 0.82f))
                    val scale = 1f + 0.25f * hover - 0.03f * press
                    val ringTopLeft = Offset(box.left - art.thick, box.top - art.thick)
                    val ringSize = IntSize(art.ring.width, art.ring.height)
                    // Shadow while it's off the ground.
                    val air = max(hover, hop / (size.height * 0.12f))
                    val shadowX = 4.dp.toPx() + air * 14.dp.toPx()
                    val shadowY = 6.dp.toPx() + air * 18.dp.toPx()
                    if (air > 0f) withTransform({ translate(shadowX, shadowY); scale(scale, scale, box.center) }) {
                        drawImage(art.ring, dstOffset = ringTopLeft.round(), dstSize = ringSize, alpha = 0.3f * ringAlpha, colorFilter = ColorFilter.tint(Color.Black, BlendMode.SrcIn))
                    }
                    withTransform({ translate(0f, -hop); scale(scale, scale, box.center) }) {
                        drawImage(art.ring, dstOffset = ringTopLeft.round(), dstSize = ringSize, alpha = ringAlpha)
                        // The shine: a quick white flash at the top of the hop.
                        val flash = sin(PI.toFloat() * ramp(u, 0.52f, 0.62f))
                        if (flash > 0f) drawImage(
                            art.ring, dstOffset = ringTopLeft.round(), dstSize = ringSize,
                            alpha = 0.7f * flash * ringAlpha, colorFilter = ColorFilter.tint(Color.White, BlendMode.SrcIn)
                        )
                    }
                    // Sparkles around it during the hop, each twinkling at its own moment.
                    val spots = listOf(Offset(-0.08f, 0.1f), Offset(1.06f, 0.22f), Offset(0.92f, -0.06f), Offset(0.1f, 0.92f), Offset(1.02f, 0.85f))
                    spots.forEachIndexed { i, q ->
                        val start = 0.52f + i * 0.018f
                        val tw = sin(PI.toFloat() * ramp(u, start, start + 0.08f))
                        if (tw > 0f) drawSparkle(
                            Offset(box.left + q.x * box.width, box.top + q.y * box.height - hop),
                            (if (i % 2 == 0) 11f else 7f).dp.toPx() * tw,
                            Color.White.copy(alpha = tw)
                        )
                    }
                }
            }
        }
    }
}

/**
 * A widget playing the picture. A metal cookie cutter comes toward it from the viewer (big and faint,
 * then smaller and solid as it lands, its shadow tightening), presses, and the outside of the picture
 * falls away, leaving the widget in that shape. The cutter lifts back off, the shape stays a moment,
 * and the next cutter comes.
 */
@Composable
private fun CutterScene(frame: ImageBitmap?, sources: List<CutterSource>, palette: Int) {
    val clock = rememberClock()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val heightPx = with(density) { maxHeight.toPx() }
        val side = (heightPx * 0.86f).roundToInt()
        val thick = with(density) { 6.dp.roundToPx() }
        val cutters = rememberCutters(sources, side, thick)
        Canvas(Modifier.fillMaxSize()) {
            val period = 3800L
            val t = clock.value
            val cycle = (t / period).toInt()
            val u = (t % period) / period.toFloat()
            val art = cutters?.takeIf { it.isNotEmpty() }?.let { it[cycle % it.size] }

            // The widget: a square in the middle.
            val square = Rect(Offset(((size.width - side) / 2).roundToInt().toFloat(), ((size.height - side) / 2).roundToInt().toFloat()), Size(side.toFloat(), side.toFloat()))
            val corner = CornerRadius(side * 0.08f)
            val squareClip = Path().apply { addRoundRect(RoundRect(square, corner)) }

            clipRect {
                if (art == null || u < 0.25f) {
                    // Not cut yet: the whole widget.
                    clipPath(squareClip) { drawPicture(frame, square, t, palette) }
                } else {
                    val box = art.box.translate(square.topLeft)
                    val pop = 1f + 0.04f * sin(PI.toFloat() * ramp(u, 0.25f, 0.4f))
                    val back = ramp(u, 0.9f, 1f) // the rest comes back for the next round
                    // The outside: falls and turns away, then fades back in at the end.
                    val fall = FastOutLinearInEasing.transform(ramp(u, 0.27f, 0.55f))
                    val outsideAlpha = if (u >= 0.9f) back else 1f - fall
                    if (outsideAlpha > 0f) {
                        val drop = if (u >= 0.9f) 0f else fall * size.height * 0.6f
                        withTransform({
                            translate(0f, drop)
                            rotate(if (u >= 0.9f) 0f else fall * 10f, square.center)
                        }) {
                            drawContext.canvas.saveLayer(square.inflate(2f), Paint().apply { alpha = outsideAlpha })
                            clipPath(squareClip) { drawPicture(frame, square, t, palette) }
                            drawImage(art.mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), blendMode = BlendMode.DstOut)
                            drawContext.canvas.restore()
                        }
                    }
                    // The inside: the widget in its new shape, with a little pop when it's cut.
                    withTransform({ scale(pop, pop, box.center) }) {
                        drawContext.canvas.saveLayer(box.inflate(2f), Paint())
                        clipRect(box.left, box.top, box.right, box.bottom) {
                            clipPath(squareClip) { drawPicture(frame, square, t, palette) }
                        }
                        drawImage(art.mask, dstOffset = box.topLeft.round(), dstSize = box.size.round(), blendMode = BlendMode.DstIn)
                        drawContext.canvas.restore()
                    }
                }

                if (art != null) {
                    val box = art.box.translate(square.topLeft)
                    // How far the cutter is from the screen: 1 = close to your eyes, 0 = on the widget.
                    // Comes in (0-0.22), presses (0.22-0.3), goes back up (0.34-0.52).
                    val away = (1f - ease(ramp(u, 0f, 0.22f))) + ease(ramp(u, 0.34f, 0.52f))
                    val press = sin(PI.toFloat() * ramp(u, 0.22f, 0.3f))
                    val scale = 1f + 0.55f * away - 0.03f * press
                    val alpha = if (u < 0.3f) ramp(u, 0f, 0.06f) * (1f - 0.75f * away) else (1f - away).coerceIn(0f, 1f)
                    val ringTopLeft = Offset(box.left - art.thick, box.top - art.thick)
                    val ringSize = IntSize(art.ring.width, art.ring.height)
                    if (alpha > 0f) {
                        // Shadow: offset and faint while far, right under the edge when it lands.
                        val shadowShift = 4.dp.toPx() + away * 22.dp.toPx()
                        withTransform({ translate(shadowShift * 0.4f, shadowShift); scale(1f + 0.2f * away, 1f + 0.2f * away, box.center) }) {
                            drawImage(
                                art.ring,
                                dstOffset = ringTopLeft.round(),
                                dstSize = ringSize,
                                alpha = (0.35f * alpha * (1f - away * 0.6f)).coerceIn(0f, 1f),
                                colorFilter = ColorFilter.tint(Color.Black, BlendMode.SrcIn)
                            )
                        }
                        withTransform({ scale(scale, scale, box.center) }) {
                            drawImage(art.ring, dstOffset = ringTopLeft.round(), dstSize = ringSize, alpha = alpha)
                        }
                    }
                }
            }
        }
    }
}

private fun Offset.round() = IntOffset(x.roundToInt(), y.roundToInt())
private fun Size.round() = IntSize(width.roundToInt(), height.roundToInt())

// ---------------------------------------------------------------------------------------------
// CD

/** The user's GIF on the CD, turning, with the disc's shine staying still on top. */
@Composable
private fun CdDemo(gif: DemoGif?) {
    val colors = MaterialTheme.colorScheme
    val frame = rememberDemoFrame(gif)
    val clock = rememberClock()
    Box(Modifier.fillMaxSize()) {
        ShapedBox(
            shape = Shapes.CD,
            background = WidgetBackground(0, 0),
            modifier = Modifier.fillMaxSize()
        ) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = (clock.value % 4000) / 4000f * 360f }
            ) {
                drawPicture(frame, Rect(Offset.Zero, size), clock.value, palette = 2)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Slideshow

/**
 * A big widget whose pictures take turns, showing two of the transitions: a fade, then a slide,
 * and so on. Dots under it say which picture is on.
 */
@Composable
private fun SlideshowDemo(stills: List<File>) {
    val colors = MaterialTheme.colorScheme
    val clock = rememberClock()
    val images by produceState<List<ImageBitmap>>(emptyList(), stills) {
        value = withContext(Dispatchers.IO) { stills.mapNotNull { FrameFiles.decode(it, 520)?.asImageBitmap() } }
    }
    Canvas(Modifier.fillMaxSize()) {
        // Too few of the user's own pictures: gradients make up the rest (at least 3 slides).
        val count = max(3, images.size)
        val t = clock.value
        val each = 1800L
        val change = 550f
        val step = t / each
        val index = (step % count).toInt()
        val next = (index + 1) % count
        val into = ease((max(0L, (t % each) - (each - change.toLong())) / change).coerceIn(0f, 1f))
        val slide = step % 2 == 1L // every other change slides instead of fading
        val dotsRoom = 18.dp.toPx()
        val h = min(size.height - dotsRoom, size.width / 1.3f)
        val w = h * 1.3f
        val rect = Rect(Offset((size.width - w) / 2, 0f), Size(w, h))
        val clip = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(h * 0.08f))) }
        clipPath(clip) {
            if (slide && into > 0f) {
                withTransform({ translate(-w * into, 0f) }) { drawPicture(images.getOrNull(index), rect, 0L, palette = index) }
                withTransform({ translate(w * (1f - into), 0f) }) { drawPicture(images.getOrNull(next), rect, 0L, palette = next) }
            } else {
                drawPicture(images.getOrNull(index), rect, 0L, palette = index)
                if (into > 0f) {
                    drawContext.canvas.saveLayer(rect, Paint().apply { alpha = into })
                    drawPicture(images.getOrNull(next), rect, 0L, palette = next)
                    drawContext.canvas.restore()
                }
            }
        }
        // The dots.
        val dot = 3.dp.toPx()
        val gap = 10.dp.toPx()
        val startX = size.width / 2 - (count - 1) * gap / 2
        val shown = if (into > 0.5f) next else index
        for (i in 0 until count) {
            drawCircle(
                if (i == shown) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.35f),
                if (i == shown) dot * 1.3f else dot,
                Offset(startX + i * gap, size.height - dotsRoom / 2)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Tap to open an app

/** The apps in the tray: a few real ones from this phone, and the one that gets picked (a messaging app if there is one). */
internal class DemoApps(val icons: List<ImageBitmap>, val chosen: Int, val label: String)

private val MESSAGING = listOf(
    "jp.naver.line", "whatsapp", "telegram", "org.thoughtcrime", "com.facebook.orca", "discord",
    "kakao", "messaging", "mms", "messages", "viber", "wechat", "tencent.mm", "snapchat"
)

/** Up to 16 launcher apps (icons only for those), or null if none can be read. */
internal fun loadDemoApps(context: Context): DemoApps? {
    val pm = context.packageManager
    val intent = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    val found = pm.queryIntentActivities(intent, 0)
        .filter { it.activityInfo != null && it.activityInfo.packageName != context.packageName }
        .distinctBy { it.activityInfo.packageName }
    if (found.isEmpty()) return null
    val chat = found.firstOrNull { info -> MESSAGING.any { info.activityInfo.packageName.contains(it) } }
    // The others in a fixed mixed order (the same every time), the picked one in the middle.
    val others = found.filter { it !== chat }.shuffled(java.util.Random(7)).take(if (chat != null) 15 else 16)
    val picked = chat ?: others.getOrNull(8) ?: others.first()
    val list = others.filter { it !== picked }.toMutableList().apply { add(min(8, size), picked) }
    val icons = list.mapNotNull { info ->
        runCatching { info.loadIcon(pm).toBitmap(108, 108).asImageBitmap() }.getOrNull()
    }
    if (icons.size != list.size) return null
    return DemoApps(icons, list.indexOf(picked), picked.loadLabel(pm).toString().trim())
}

/**
 * "Tap to open an app": a little tray of the phone's own apps scrolls and stops, one app is picked,
 * jumps out and lands as a small badge on the widget's corner (the widget bounces a little from the
 * hit), the tray goes and the widget glides to the middle. A finger taps the badge, and the app opens
 * out of it: a phone-shaped (this phone's proportions) chat app where messages pop in, one with the
 * user's GIF. Then it closes back into the badge.
 */
@Composable
private fun TapDemo(gif: DemoGif?) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val frame = rememberDemoFrame(gif)
    val clock = rememberClock()
    val apps by produceState<DemoApps?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { loadDemoApps(context) }.getOrNull() }
    }
    val metrics = context.resources.displayMetrics
    val phoneAspect = (min(metrics.widthPixels, metrics.heightPixels) / max(metrics.widthPixels, metrics.heightPixels).toFloat())
        .takeIf { it > 0.3f } ?: 0.46f
    val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
    val appLabel = apps?.label.orEmpty()
    val placeholder = listOf(Color(0xFF4CAF50), Color(0xFF2196F3), Color(0xFFFF9800), Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF00BCD4), Color(0xFFFFC107), Color(0xFF3F51B5))

    Canvas(Modifier.fillMaxSize()) {
        val t = clock.value
        val period = 8000L
        val u = (t % period) / period.toFloat()
        val H = size.height
        val W = size.width
        val icons = apps?.icons
        val count = icons?.size ?: placeholder.size
        val chosen = apps?.chosen ?: 3

        fun DrawScope.icon(index: Int, center: Offset, side: Float, alpha: Float = 1f) {
            val i = ((index % count) + count) % count
            val img = icons?.getOrNull(i)
            if (img != null) {
                drawImage(
                    img, dstOffset = IntOffset((center.x - side / 2).roundToInt(), (center.y - side / 2).roundToInt()),
                    dstSize = IntSize(side.roundToInt(), side.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium
                )
            } else {
                drawCircle(placeholder[i % placeholder.size].copy(alpha = alpha), side / 2, center)
            }
        }

        // Layout: widget + tray side by side and centered; once the tray is gone, the widget glides to the middle.
        val side = H * 0.78f
        val trayW = H * 0.22f
        val trayH = H * 0.94f
        val gap = H * 0.08f
        val groupLeft = (W - (side + gap + trayW)) / 2
        // The last part (0.9-1) undoes the setup so the loop starts again without a jump: the badge
        // goes, the tray comes back from the right and the widget makes room for it again.
        val back = ease(ramp(u, 0.9f, 1f))
        val glide = ease(ramp(u, 0.3f, 0.42f)) * (1f - back)
        val widgetLeft = groupLeft + ((W - side) / 2 - groupLeft) * glide
        val widget = Rect(Offset(widgetLeft, (H - side) / 2), Size(side, side))
        val corner = side * 0.08f
        val badge = side * 0.24f
        val badgeCenter = Offset(widget.right - badge * 0.7f, widget.bottom - badge * 0.7f)

        // The widget, with a small bounce when the app lands on it (0.35-0.5).
        val hit = ramp(u, 0.35f, 0.5f)
        val squash = if (hit > 0f && hit < 1f) sin(hit * PI.toFloat() * 3f) * kotlin.math.exp(-hit * 4f) * 0.06f else 0f
        val bottomCenter = Offset(widget.center.x, widget.bottom)
        // The tap opens the app (0.54-0.64), it stays (messages pop in), and closes back (0.84-0.9).
        val open = ease(ramp(u, 0.54f, 0.64f)) * (1f - ease(ramp(u, 0.84f, 0.9f)))
        // The tap itself: the widget dips a little under the finger.
        val dip = 1f - 0.04f * sin(PI.toFloat() * ramp(u, 0.48f, 0.56f))
        // The badge: on from the landing, gone during the outro.
        val badgeAlpha = if (u < 0.35f) 0f else 1f - ramp(u, 0.9f, 0.95f)
        if (open == 0f) withTransform({ scale(1f + squash * 0.6f, 1f - squash, bottomCenter); scale(dip, dip, widget.center) }) {
            clipPath(Path().apply { addRoundRect(RoundRect(widget, CornerRadius(corner))) }) {
                drawPicture(frame, widget, t, palette = 3)
            }
            // The badge, once landed: the app's icon on a white plate.
            if (badgeAlpha > 0f) withTransform({ scale(0.6f + 0.4f * badgeAlpha, 0.6f + 0.4f * badgeAlpha, badgeCenter) }) {
                drawCircle(Color.Black.copy(alpha = 0.25f * badgeAlpha), badge * 0.56f, badgeCenter + Offset(0f, 2.dp.toPx()))
                drawCircle(Color.White.copy(alpha = badgeAlpha), badge * 0.56f, badgeCenter)
                icon(chosen, badgeCenter, badge * 0.86f, badgeAlpha)
            }
        }

        // The tray: scrolls a few apps and stops on the chosen one (0-0.2), then leaves to the right (0.28-0.38).
        val trayAway = if (u < 0.9f) ease(ramp(u, 0.28f, 0.38f)) else 1f - back
        if (trayAway < 1f) {
            val tray = Rect(Offset(groupLeft + side + gap + trayAway * W * 0.3f, (H - trayH) / 2), Size(trayW, trayH))
            val trayAlpha = 1f - trayAway
            drawRoundRect(colors.surfaceContainerHighest.copy(alpha = trayAlpha), tray.topLeft, tray.size, CornerRadius(trayW / 2))
            val iconSide = trayW * 0.68f
            val spacing = iconSide * 1.28f
            // (In the outro it comes back showing where the next scroll starts.)
            val scrolled = if (u >= 0.9f) 0f else androidx.compose.animation.core.LinearOutSlowInEasing.transform(ramp(u, 0f, 0.2f))
            val position = chosen - 14f * (1f - scrolled)
            clipPath(Path().apply { addRoundRect(RoundRect(tray, CornerRadius(trayW / 2))) }) {
                val first = kotlin.math.floor(position).toInt() - 4
                for (k in first..first + 8) {
                    if (k == chosen && u >= 0.27f && u < 0.9f) continue // it has jumped out
                    val y = tray.center.y + (k - position) * spacing
                    val highlight = if (k == chosen) ease(ramp(u, 0.2f, 0.26f)) else 0f
                    if (highlight > 0f) drawCircle(colors.primary.copy(alpha = trayAlpha), iconSide * 0.5f * (1f + 0.25f * highlight) + 3.dp.toPx(), Offset(tray.center.x, y))
                    icon(k, Offset(tray.center.x, y), iconSide * (1f + 0.25f * highlight), trayAlpha)
                }
            }
        }

        // The jump: out of the tray in a quick arc that speeds up into the widget's corner and sticks (0.27-0.35).
        val jump = ramp(u, 0.27f, 0.35f)
        if (jump > 0f && jump < 1f) {
            val f = jump * jump * (0.6f + 0.4f * jump) // speeds up all the way: a hit, not a soft landing
            val trayCenter = Offset(groupLeft + side + gap + trayW / 2, H / 2)
            val from = trayCenter
            val to = badgeCenter
            val at = Offset(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f - sin(PI.toFloat() * f) * H * 0.38f)
            val startSide = trayW * 0.68f * 1.25f
            val s = startSide + (badge * 0.86f - startSide) * f
            withTransform({ rotate(-25f * sin(PI.toFloat() * f), at) }) { icon(chosen, at, s) }
        }

        // The finger taps the widget itself (0.44-0.58).
        val fingerAlpha = ramp(u, 0.44f, 0.48f) * (1f - ramp(u, 0.54f, 0.58f))
        if (fingerAlpha > 0f) {
            val r = 14.dp.toPx()
            val ring = ramp(u, 0.48f, 0.56f)
            val at = widget.center + Offset(-side * 0.08f, side * 0.06f)
            drawCircle(Color.White.copy(alpha = 0.7f * (1f - ring) * fingerAlpha), r * (1f + ring * 1.3f), at, style = Stroke(2.dp.toPx()))
            drawCircle(Color.Black.copy(alpha = 0.22f * fingerAlpha), r, at)
            drawCircle(Color.White.copy(alpha = 0.8f * fingerAlpha), r, at, style = Stroke(1.5.dp.toPx()))
        }

        // The widget BECOMES the app: its box stretches into a phone screen and the picture fades into the
        // app. The badge just fades where it is (the app has its own icon in its top bar). Closing plays it backwards.
        if (open > 0f) {
            val ph = H * 0.98f
            val pw = ph * phoneAspect
            val phone = Rect(Offset((W - pw) / 2, (H - ph) / 2), Size(pw, ph))
            fun lerp(a: Float, b: Float) = a + (b - a) * open
            val now = Rect(lerp(widget.left, phone.left), lerp(widget.top, phone.top), lerp(widget.right, phone.right), lerp(widget.bottom, phone.bottom))
            val nowRadius = CornerRadius(lerp(corner, pw * 0.12f))
            val k = now.height / ph
            val alpha = ramp(open, 0.2f, 0.75f) // the app showing through
            val barH = ph * 0.13f
            val iconC = Offset(phone.left + barH * 0.55f, phone.top + barH * 0.58f)
            val nowClip = Path().apply { addRoundRect(RoundRect(now, nowRadius)) }
            drawRoundRect(Color.Black.copy(alpha = 0.2f * open), now.topLeft + Offset(0f, 4.dp.toPx()), now.size, nowRadius)
            // The widget's picture, fading out as it turns into the app.
            clipPath(nowClip) {
                drawRect(colors.surface, now.topLeft, now.size)
                drawPicture(frame, now, t, palette = 3)
            }
            withTransform({
                translate(now.center.x - phone.center.x, now.center.y - phone.center.y)
                scale(k, k, phone.center)
            }) {
                val radius = CornerRadius(pw * 0.12f)
                // The morphing box, in the app's own coordinates (it's wider than the app while it's still square).
                val box = Rect(
                    phone.center.x - now.width / 2 / k, phone.top, phone.center.x + now.width / 2 / k, phone.bottom
                )
                clipPath(Path().apply { addRoundRect(RoundRect(box, CornerRadius(nowRadius.x / k))) }) {
                    drawRect(colors.surface.copy(alpha = alpha), box.topLeft, box.size)
                    // Top bar: the app's icon and name.
                    val barH = ph * 0.13f
                    drawRect(colors.primaryContainer.copy(alpha = alpha), box.topLeft, Size(box.width, barH))
                    icon(chosen, iconC, barH * 0.5f, alpha)
                    if (appLabel.isNotEmpty() && open > 0.9f) {
                        val layout = textMeasurer.measure(
                            appLabel, labelStyle, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            constraints = androidx.compose.ui.unit.Constraints(maxWidth = (pw - barH * 1.1f).roundToInt().coerceAtLeast(1))
                        )
                        drawText(layout, topLeft = Offset(iconC.x + barH * 0.4f, iconC.y - layout.size.height / 2f), alpha = alpha)
                    }
                    // Messages pop in one by one.
                    val pad = pw * 0.07f
                    val lineH = ph * 0.075f
                    var y = phone.top + barH + pad
                    val messages = listOf(false to 0.55f, true to 0.6f, true to -1f, false to 0.4f)
                    messages.forEachIndexed { i, (mine, width) ->
                        val pop = ease(ramp(u, 0.62f + i * 0.045f, 0.65f + i * 0.045f))
                        val picture = width < 0f
                        val bw = if (picture) pw * 0.58f else pw * width
                        val bh = if (picture) bw * 0.75f else lineH
                        val left = if (mine) phone.right - pad - bw else phone.left + pad
                        if (pop > 0f) {
                            val bubble = Rect(Offset(left, y), Size(bw, bh))
                            val pivot = if (mine) Offset(bubble.right, bubble.bottom) else Offset(bubble.left, bubble.bottom)
                            withTransform({ scale(pop, pop, pivot) }) {
                                val r = CornerRadius(min(bh, lineH) * 0.5f)
                                if (picture) {
                                    // On its own faded layer: a picture has no alpha of its own, and it must fade
                                    // with the rest of the app when it closes back into the widget.
                                    if (alpha > 0f) {
                                        drawContext.canvas.saveLayer(bubble.inflate(1f), Paint().apply { this.alpha = alpha })
                                        clipPath(Path().apply { addRoundRect(RoundRect(bubble, CornerRadius(lineH * 0.4f))) }) {
                                            drawPicture(frame, bubble, t, palette = 3)
                                        }
                                        drawContext.canvas.restore()
                                    }
                                } else {
                                    drawRoundRect((if (mine) colors.primary else colors.surfaceContainerHighest).copy(alpha = alpha), bubble.topLeft, bubble.size, r)
                                    // A line of "text" inside.
                                    val textColor = (if (mine) colors.onPrimary else colors.onSurfaceVariant).copy(alpha = 0.45f * alpha)
                                    drawRoundRect(textColor, Offset(bubble.left + bh * 0.4f, bubble.center.y - bh * 0.09f), Size(bw - bh * 0.8f, bh * 0.18f), CornerRadius(bh * 0.09f))
                                }
                            }
                        }
                        y += bh + pad * 0.6f
                    }
                    // The message box and send button at the bottom.
                    val inputH = ph * 0.08f
                    val inputY = phone.bottom - pad - inputH
                    drawRoundRect(colors.surfaceContainerHighest.copy(alpha = alpha), Offset(phone.left + pad, inputY), Size(pw - pad * 2 - inputH * 1.2f, inputH), CornerRadius(inputH / 2))
                    drawCircle(colors.primary.copy(alpha = alpha), inputH / 2, Offset(phone.right - pad - inputH / 2, inputY + inputH / 2))
                }
                drawRoundRect(colors.outlineVariant.copy(alpha = alpha), box.topLeft, box.size, CornerRadius(nowRadius.x / k), style = Stroke(1.dp.toPx()))
            }
            // The badge stays in the stretching box's corner and fades away quickly.
            val fade = 1f - ramp(open, 0f, 0.3f)
            if (fade > 0f) {
                val at = Offset(now.right - badge * 0.7f, now.bottom - badge * 0.7f)
                drawCircle(Color.White.copy(alpha = fade), badge * 0.56f, at)
                icon(chosen, at, badge * 0.86f, fade)
            }
        }
    }
}
