package com.octorice.opengifwidget.config

import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.content.Context
import android.text.format.Formatter
import com.octorice.opengifwidget.ui.LocalizedActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import com.octorice.opengifwidget.ui.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.data.AppSettings
import com.octorice.opengifwidget.data.DeviceProfile
import com.octorice.opengifwidget.data.GifStorage
import com.octorice.opengifwidget.data.ImportedFile
import com.octorice.opengifwidget.data.ImportException
import com.octorice.opengifwidget.data.WidgetBackground
import com.octorice.opengifwidget.data.friendlyErrors
import com.octorice.opengifwidget.ui.BackgroundPicker
import com.octorice.opengifwidget.data.TapAction
import com.octorice.opengifwidget.data.WidgetTap
import com.octorice.opengifwidget.data.WidgetTaps
import com.octorice.opengifwidget.ui.ShapePicker
import com.octorice.opengifwidget.ui.SliderLabel
import com.octorice.opengifwidget.ui.Haptics
import com.octorice.opengifwidget.ui.rememberHaptics
import com.octorice.opengifwidget.ui.AddShapeDialogs
import com.octorice.opengifwidget.ui.rememberShapeLibrary
import com.octorice.opengifwidget.gif.Zoom
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.max
import kotlin.math.exp
import kotlin.math.ln
import com.octorice.opengifwidget.ui.ShapedBox
import com.octorice.opengifwidget.ui.spinning
import com.octorice.opengifwidget.ui.ResizeHelpLink
import com.octorice.opengifwidget.ui.ResizeHelpSheet
import com.octorice.opengifwidget.shape.WidgetShape
import com.octorice.opengifwidget.shape.ShapeStyle
import com.octorice.opengifwidget.shape.PixelSize
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.asComposePath
import com.octorice.opengifwidget.ui.friendlyMessage
import com.octorice.opengifwidget.ui.toComposeColor
import com.octorice.opengifwidget.data.ScaleMode
import com.octorice.opengifwidget.data.Slide
import com.octorice.opengifwidget.data.SlideTiming
import com.octorice.opengifwidget.data.Transition
import com.octorice.opengifwidget.gif.FrameFiles
import com.octorice.opengifwidget.data.StoredGif
import com.octorice.opengifwidget.data.WidgetStore
import com.octorice.opengifwidget.gif.FrameExtractor
import com.octorice.opengifwidget.gif.FrameLimits
import com.octorice.opengifwidget.gif.FrameSet
import com.octorice.opengifwidget.gif.VideoSource
import com.octorice.opengifwidget.widget.Playback
import com.octorice.opengifwidget.ui.FrameImage
import com.octorice.opengifwidget.ui.fillPlacement
import com.octorice.opengifwidget.ui.rememberPlayedFrame
import com.octorice.opengifwidget.ui.SlideTransition
import com.octorice.opengifwidget.ui.theme.OpenGIFWidgetTheme
import com.octorice.opengifwidget.widget.GifWidgetProvider
import com.octorice.opengifwidget.widget.SlowSlideshow
import com.octorice.opengifwidget.widget.WidgetFrames
import com.octorice.opengifwidget.widget.WidgetSizes
import com.octorice.opengifwidget.home.UsageHealth
import com.octorice.opengifwidget.gif.Crop
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.Switch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.NumberFormat
import kotlin.math.roundToInt

/**
 * Opens when a widget is added (the launcher starts it because of android:configure),
 * when you tap an existing widget, and from the app's home screen.
 *
 * It works like an editor:
 * 1. Pick a file: it's decoded once into master frames (uncropped), which the preview plays.
 * 2. Choose Fit or Fill (and, for Fill, "Reposition" to choose what stays in view).
 * 3. Save: the widget's own frames are made from the master frames and the widget updates.
 */
class GifConfigActivity : LocalizedActivity() {

    companion object {
        /**
         * Set when the widget is already on the home screen (opened by tapping it, or from the app's list).
         * Not set when the launcher opens this while you're adding a widget.
         */
        const val EXTRA_ON_HOME_SCREEN = "com.octorice.opengifwidget.ON_HOME_SCREEN"

        /** Set when the app opens this right after its own "Add widget" placed the widget. */
        const val EXTRA_NEW_FROM_APP = "com.octorice.opengifwidget.NEW_FROM_APP"
    }

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var savedSuccessfully = false // true once Save / "Add to home screen" succeeded
    // Already placed (e.g. Pixel places pinned widgets without opening this): the button says "Save".
    private var onHomeScreen = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        onHomeScreen = intent?.getBooleanExtra(EXTRA_ON_HOME_SCREEN, false) == true

        // Default answer is "cancelled": if you press back, the launcher won't add the widget.
        setResult(RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        // If the launcher opened this itself for a widget added from the app, the main screen
        // mustn't open a second editor for it.
        com.octorice.opengifwidget.home.PinnedWidget.editorOpenedFor = appWidgetId
        // Frames prepared last time but never saved are no longer wanted.
        if (savedInstanceState == null) discardUnsavedFrames()

        val (cropX, cropY) = WidgetStore.getCropCenter(this, appWidgetId)
        val gif = WidgetStore.getGif(this, appWidgetId)
        val saved = SavedSettings(
            gif = gif,
            settings = EditorSettings(
                name = WidgetStore.displayName(this, appWidgetId, gif),
                scaleMode = WidgetStore.getScaleMode(this, appWidgetId),
                cropCenter = Offset(cropX, cropY),
                roundCorners = WidgetStore.getRoundCorners(this, appWidgetId),
                shape = WidgetStore.getShape(this, appWidgetId),
                zoom = WidgetStore.getZoom(this, appWidgetId),
                spin = WidgetStore.getSpin(this, appWidgetId),
                style = WidgetStore.getShapeStyle(this, appWidgetId),
                background = WidgetStore.getBackground(
                    this,
                    appWidgetId,
                    if (GifWidgetProvider.isSlideshow(this, appWidgetId)) WidgetBackground.SLIDESHOW_DEFAULT else WidgetBackground.DEFAULT
                ),
                speed = WidgetStore.getSpeed(this, appWidgetId),
                // What a tap really does now (an uninstalled app shows as Edit, which Save then keeps).
                tap = WidgetTaps.usable(this, appWidgetId, GifWidgetProvider.isSlideshow(this, appWidgetId))
            ),
            slides = WidgetStore.getSlides(this, appWidgetId),
            playback = SlideshowPlayback(
                shuffle = WidgetStore.getShuffle(this, appWidgetId),
                seconds = WidgetStore.getSlideSeconds(this, appWidgetId),
                transition = WidgetStore.getTransition(this, appWidgetId)
            )
        )

        enableEdgeToEdge()
        // Android 8.0/8.1 give a new screen's first focusable thing the focus, even on touch, and
        // Compose then scrolls the editor down to it (it opened at "Rounded corners"). Let the
        // empty page container take that first focus instead; Android 9+ no longer does this.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            findViewById<android.view.ViewGroup>(android.R.id.content).apply {
                isFocusableInTouchMode = true
                descendantFocusability = android.view.ViewGroup.FOCUS_BEFORE_DESCENDANTS
            }
        }
        setContent {
            OpenGIFWidgetTheme {
                EditorScreen(
                    saved = saved,
                    // Which of the two widgets this is (the launcher remembers). For now only the title
                    // differs; the slideshow's own controls come in the next steps.
                    slideshow = GifWidgetProvider.isSlideshow(this, appWidgetId),
                    onHomeScreen = onHomeScreen,
                    widgetAspectRatio = WidgetSizes.aspectRatio(this, appWidgetId),
                    fpsCap = AppSettings.getFpsCap(this),
                    outputSidePx = ::outputSidePx,
                    shapeForWidget = { shape, style -> WidgetSizes.shapeFor(this, appWidgetId, shape, style) },
                    framesDir = { version -> GifStorage.framesDir(this, appWidgetId, version) },
                    prepare = ::prepare,
                    openVideo = ::openVideo,
                    videoThumbnail = ::videoThumbnail,
                    prepareVideo = ::prepareVideo,
                    save = ::save,
                    prepareSlides = ::prepareSlides,
                    saveSlideshow = ::saveSlideshow,
                    onClose = {
                        // Delete an unsaved pick right away, so the app's list never counts it
                        // (onDestroy also does this, but only after the list has already reloaded).
                        discardUnsavedFrames()
                        finish()
                    },
                    onSaved = ::finishWithSuccess
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing && appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            discardUnsavedFrames()
            // Setup cancelled before the widget ever got a picture: the launcher should now delete
            // this widget, but some (e.g. OnePlus) keep it as an invisible leftover. Hide it from
            // the app's list; saving a picture for it later shows it again.
            // (A widget that's already on the home screen is real, so it stays in the list.)
            if (!savedSuccessfully && !onHomeScreen && WidgetStore.getGif(this, appWidgetId)?.frames == null) {
                WidgetStore.setHidden(this, appWidgetId, true)
            }
        }
    }

    /** Deletes frame folders the widget doesn't use (e.g. from a file picked but not saved). */
    private fun discardUnsavedFrames(keepVersion: Long? = null) {
        val keep = WidgetStore.usedFrameVersions(this, appWidgetId) + setOfNotNull(keepVersion)
        GifStorage.deleteFramesExcept(this, appWidgetId, keep)
        GifStorage.importCopyFile(this, appWidgetId).delete()
    }

    /**
     * Copies a picked file and decodes it once into master frames, for the preview and for Save.
     * The copy is deleted right after: the master frames replace it.
     */
    /** Checks and opens a picked video for the trim dialog. Close it when done. */
    private suspend fun openVideo(uri: Uri): OpenedVideo = withContext(Dispatchers.IO) {
        friendlyErrors {
            val file = GifStorage.checkVideo(applicationContext, uri)
            OpenedVideo(VideoSource(applicationContext, uri), uri, file)
        }
    }

    /** The video's frame at [timeMs], small, for the trim dialog's thumbnail (null if none). */
    private suspend fun videoThumbnail(video: OpenedVideo, timeMs: Long, maxSidePx: Int = 720): Bitmap? =
        withContext(Dispatchers.IO) {
            video.lock.withLock {
                try {
                    video.source.frameAt(timeMs, maxSidePx)
                } catch (e: Exception) {
                    null // A thumbnail is just nice to have.
                }
            }
        }

    /**
     * Takes frames from the chosen clip into master frames, at the FPS cap. Can be cancelled:
     * then (or on any error) the frames made so far are deleted.
     */
    private suspend fun prepareVideo(
        video: OpenedVideo,
        startMs: Long,
        lengthMs: Long,
        onProgress: (Int, Int) -> Unit
    ): StoredGif = withContext(Dispatchers.IO) {
        val context = applicationContext
        val version = System.currentTimeMillis()
        val outDir = GifStorage.framesDir(context, appWidgetId, version)
        // The trim dialog's reader isn't needed anymore; the workers open their own.
        video.lock.withLock { video.source.close() }
        friendlyErrors(cleanUp = { outDir.deleteRecursively() }) {
            val master = FrameExtractor.extractMasterFromVideo(
                openVideo = { VideoSource(context, video.uri) },
                outDir = outDir,
                version = version,
                startMs = startMs,
                lengthMs = lengthMs,
                fps = AppSettings.getFpsCap(context),
                limits = FrameLimits.forDevice(context),
                onProgress = onProgress
            )
            discardUnsavedFrames(keepVersion = version)
            StoredGif(video.file.name, video.file.sizeBytes, master = master)
        }
    }

    private suspend fun prepare(uri: Uri, onProgress: (Int, Int) -> Unit): StoredGif =
        withContext(Dispatchers.IO) {
            val context = applicationContext
            val copy = GifStorage.importCopyFile(context, appWidgetId)
            val version = System.currentTimeMillis()
            val outDir = GifStorage.framesDir(context, appWidgetId, version)
            try {
                // Any failure (damaged file, full storage, ...) becomes a friendly message,
                // and half-finished frames are deleted.
                friendlyErrors(cleanUp = { outDir.deleteRecursively() }) {
                    val imported = GifStorage.importFile(context, uri, appWidgetId)
                    val master = if (imported.isGif) {
                        FrameExtractor.extractMasterFromGif(copy, outDir, version, FrameLimits.forDevice(context), onProgress)
                    } else {
                        FrameExtractor.extractMasterFromImage(copy, outDir, version)
                    }
                    // Only one unsaved pick is kept: drop frames from an earlier pick.
                    discardUnsavedFrames(keepVersion = version)
                    StoredGif(imported.name, imported.sizeBytes, master = master)
                }
            } finally {
                copy.delete() // The master frames replace the original.
            }
        }

    /**
     * Slideshow: copies and decodes each picked picture into its own master frame (one still each,
     * in its own folder), one after another. A picture that can't be read is skipped; the first
     * problem is reported in [SlideImport.error] (null if all went fine). Unlike [prepare], earlier
     * unsaved picks are kept: they're the other pictures of the slideshow being made.
     * (A GIF becomes a still picture: its first frame.)
     */
    private suspend fun prepareSlides(uris: List<Uri>, onProgress: (Int, Int) -> Unit): SlideImport =
        withContext(Dispatchers.IO) {
            val context = applicationContext
            val copy = GifStorage.importCopyFile(context, appWidgetId)
            val slides = mutableListOf<Slide>()
            var error: IOException? = null
            var failedName: String? = null
            var failedCount = 0
            onProgress(0, uris.size)
            for ((index, uri) in uris.withIndex()) {
                val version = GifStorage.newVersion()
                val outDir = GifStorage.framesDir(context, appWidgetId, version)
                try {
                    friendlyErrors(cleanUp = { outDir.deleteRecursively() }) {
                        val imported = GifStorage.importFile(context, uri, appWidgetId)
                        // A slideshow only shows still pictures, so a GIF would never move: GIFs go in a
                        // normal widget instead (the photo picker can't hide them, so they're refused here).
                        if (imported.isGif) throw ImportException(R.string.error_slideshow_gif)
                        val master = FrameExtractor.extractMasterFromImage(copy, outDir, version)
                        slides += Slide(master, imported.name, imported.sizeBytes)
                    }
                } catch (e: IOException) {
                    if (error == null) {
                        error = e
                        // Say which one: its file name, or "Picture 3" when the photo picker only gives a number.
                        val fileName = GifStorage.fileName(context, uri)
                        failedName = if (fileName.substringBeforeLast('.').all { it.isDigit() }) {
                            context.getString(R.string.slide_number_name, index + 1)
                        } else {
                            fileName
                        }
                    }
                    failedCount++
                } finally {
                    copy.delete()
                }
                onProgress(index + 1, uris.size)
            }
            SlideImport(slides, error, failedName, failedCount)
        }

    /**
     * Saves a slideshow: makes its widget frames from [slides] (unless only the background, name or
     * timing changed), remembers everything and refreshes the widget. Like [save], a save that
     * would overload the home screen's RAM is refused and leaves everything as it was.
     */
    private suspend fun saveSlideshow(
        slides: List<Slide>,
        settings: EditorSettings,
        playback: SlideshowPlayback,
        remakeFrames: Boolean,
        onProgress: (Int, Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val context = applicationContext
        if (slides.size < MIN_SLIDES) throw ImportException(R.string.error_frames_missing)
        val old = WidgetStore.getGif(context, appWidgetId)
        var frames = old?.frames
        // A slow slideshow only ever shows one picture, so it costs the launcher much less RAM.
        val onePicture = SlideTiming.isSlow(playback.seconds)
        val oldPlayback = SlideshowPlayback(
            WidgetStore.getShuffle(context, appWidgetId),
            WidgetStore.getSlideSeconds(context, appWidgetId),
            WidgetStore.getTransition(context, appWidgetId)
        )
        if (remakeFrames || frames == null) {
            if (GifStorage.freeStorageBytes(context) < UsageHealth.VERY_LOW_STORAGE_BYTES) {
                throw ImportException(R.string.error_no_space)
            }
            val oldFit = WidgetStore.getFramesFit(context, appWidgetId)
            val oldRounded = WidgetStore.getFramesRounded(context, appWidgetId)
            val oldShapeId = WidgetStore.getFramesShapeId(context, appWidgetId)
            val made = WidgetFrames.makeSlideshow(
                context, appWidgetId, slides, settings.scaleMode, settings.roundCorners, settings.shape, settings.style, onProgress
            )
            try {
                checkMemoryLimit(context, made, 1f, onePicture)
            } catch (e: ImportException) {
                GifStorage.framesDir(context, appWidgetId, made.version).deleteRecursively()
                WidgetStore.saveFramesFit(context, appWidgetId, oldFit.first, oldFit.second, oldRounded, oldShapeId, null, null)
                throw e
            }
            frames = made
        } else {
            checkMemoryLimit(context, frames, 1f, onePicture) // e.g. slow -> fast shows every picture again
        }

        val defaultName = context.getString(R.string.slideshow_default_name)
        WidgetStore.saveSlides(context, appWidgetId, slides)
        WidgetStore.saveGif(context, appWidgetId, StoredGif(defaultName, slides.sumOf { it.sizeBytes }, frames = frames))
        WidgetStore.saveShuffle(context, appWidgetId, playback.shuffle)
        WidgetStore.saveSlideSeconds(context, appWidgetId, playback.seconds)
        WidgetStore.saveTransition(context, appWidgetId, playback.transition)
        WidgetStore.saveScaleMode(context, appWidgetId, settings.scaleMode)
        WidgetStore.saveRoundCorners(context, appWidgetId, settings.roundCorners)
        WidgetStore.saveShape(context, appWidgetId, settings.shape)
        WidgetStore.saveZoom(context, appWidgetId, null)
        WidgetStore.saveSpin(context, appWidgetId, null)
        WidgetStore.saveShapeStyle(context, appWidgetId, settings.style)
        WidgetStore.saveBackground(context, appWidgetId, settings.background)
        WidgetStore.saveName(context, appWidgetId, settings.name.trim().ifEmpty { defaultName })
        WidgetTaps.save(context, appWidgetId, settings.tap)
        WidgetStore.setHidden(context, appWidgetId, false)
        // New pictures, order or timing: a slow slideshow starts again from its first picture, with a full wait.
        if (remakeFrames || playback != oldPlayback) {
            SlowSlideshow.restart(context, appWidgetId, frames.frameCount, playback.shuffle)
        }
        // Pictures you removed in the editor (and old frames) are deleted here.
        GifStorage.deleteFramesExcept(context, appWidgetId, slides.map { it.id }.toSet() + frames.version)
        GifWidgetProvider.updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
    }

    /**
     * Makes the widget's frames from the master frames (cropped for Fill), remembers
     * everything, and refreshes the widget. [gif] is the newly picked file or the current one.
     */
    private suspend fun save(
        gif: StoredGif,
        settings: EditorSettings,
        remakeFrames: Boolean,
        aspectRatio: Float,
        onProgress: (Int, Int) -> Unit
    ) = withContext(Dispatchers.IO) {
        val context = applicationContext
        val master = gif.master ?: throw ImportException(R.string.error_frames_missing)
        var frames = gif.frames
        if (remakeFrames || frames == null) {
            // Never fill the device's storage to the brim with new frames.
            if (GifStorage.freeStorageBytes(context) < UsageHealth.VERY_LOW_STORAGE_BYTES) {
                throw ImportException(R.string.error_no_space)
            }
            // Remembered so a rejected save (below) leaves everything as it was.
            val oldFit = WidgetStore.getFramesFit(context, appWidgetId)
            val oldRounded = WidgetStore.getFramesRounded(context, appWidgetId)
            val oldShapeId = WidgetStore.getFramesShapeId(context, appWidgetId)
            val oldZoom = WidgetStore.getFramesZoom(context, appWidgetId)
            val oldSpin = WidgetStore.getFramesSpin(context, appWidgetId)
            // Sized and shaped for the widget as it is on the home screen right now.
            val made = WidgetFrames.make(
                context, appWidgetId, master, settings.scaleMode,
                settings.cropCenter.x to settings.cropCenter.y, settings.roundCorners, settings.shape, settings.zoom, settings.spin, onProgress,
                style = settings.style, speed = settings.speed
            )
            try {
                checkMemoryLimit(context, made, settings.speed)
            } catch (e: ImportException) {
                GifStorage.framesDir(context, appWidgetId, made.version).deleteRecursively()
                WidgetStore.saveFramesFit(context, appWidgetId, oldFit.first, oldFit.second, oldRounded, oldShapeId, oldZoom, oldSpin)
                throw e
            }
            frames = made
        } else {
            checkMemoryLimit(context, frames, settings.speed) // e.g. a slower speed shows more frames
        }

        WidgetStore.saveGif(context, appWidgetId, gif.copy(frames = frames, master = master))
        WidgetStore.saveScaleMode(context, appWidgetId, settings.scaleMode)
        WidgetStore.saveCropCenter(context, appWidgetId, settings.cropCenter.x, settings.cropCenter.y)
        WidgetStore.saveRoundCorners(context, appWidgetId, settings.roundCorners)
        WidgetStore.saveShape(context, appWidgetId, settings.shape)
        WidgetStore.saveZoom(context, appWidgetId, settings.zoom)
        WidgetStore.saveSpin(context, appWidgetId, settings.spin)
        WidgetStore.saveShapeStyle(context, appWidgetId, settings.style)
        WidgetStore.saveBackground(context, appWidgetId, settings.background)
        WidgetStore.saveSpeed(context, appWidgetId, settings.speed)
        // An empty name falls back to the file's name.
        WidgetStore.saveName(context, appWidgetId, settings.name.trim().ifEmpty { WidgetStore.defaultName(context, gif.name) })
        WidgetTaps.save(context, appWidgetId, settings.tap)
        WidgetStore.setHidden(context, appWidgetId, false) // set up again: show it in the app's list
        GifStorage.deleteFramesExcept(context, appWidgetId, setOf(master.version, frames.version))
        GifWidgetProvider.updateWidget(context, AppWidgetManager.getInstance(context), appWidgetId)
    }

    /**
     * Refuses a save that would push the home screen past the memory limit ([UsageHealth.memoryLimitBytes]).
     * A change that makes this widget lighter (or no heavier) is always allowed, even when already over:
     * widgets you have are never blocked from getting lighter.
     */
    private fun checkMemoryLimit(context: Context, frames: FrameSet, speed: Float, onePicture: Boolean = false) {
        val fpsCap = AppSettings.getFpsCap(context)
        val newCost = UsageHealth.widgetCost(context, frames, speed, fpsCap, onePicture).first
        val oldCost = WidgetStore.getGif(context, appWidgetId)?.frames
            ?.let {
                UsageHealth.widgetCost(
                    context, it, WidgetStore.getSpeed(context, appWidgetId), fpsCap, SlowSlideshow.isSlow(context, appWidgetId)
                ).first
            } ?: 0L
        if (newCost <= oldCost) return
        val limit = UsageHealth.memoryLimitBytes(context)
        val total = UsageHealth.memoryOfOthers(context, appWidgetId) + newCost
        if (total > limit) {
            throw ImportException(
                R.string.error_home_screen_full,
                Formatter.formatShortFileSize(context, total),
                Formatter.formatShortFileSize(context, limit)
            )
        }
    }

    /**
     * About how big (longest side, px) this widget's frames will really be, for the zoom-in limit:
     * the widget's (or shape box's) size on screen, at most the phone's frame size limit, and
     * smaller again when there are many frames (the RAM budget shares its pixels between them,
     * the same way deriveWidgetFrames does).
     */
    private fun outputSidePx(shape: WidgetShape?, frameCount: Int, boxAspect: Float): Int {
        val limits = FrameLimits.forDevice(this)
        val limit = if (frameCount == 1) limits.stillMaxSidePx else limits.animationMaxSidePx
        val widget = if (shape != null) {
            WidgetSizes.shapeMaxSidePx(this, appWidgetId, shape.aspect)
        } else {
            WidgetSizes.maxSidePx(this, appWidgetId)
        }
        val layers = frameCount + (if (shape != null) 1 else 0) // a shape's background counts as a frame
        val shortToLong = kotlin.math.min(boxAspect, 1f / boxAspect)
        val budget = kotlin.math.sqrt(limits.maxTotalPixels / layers.coerceAtLeast(1).toDouble() / shortToLong).toInt()
        return minOf(if (widget != null && widget > 0) minOf(limit, widget) else limit, budget)
    }

    private fun finishWithSuccess() {
        savedSuccessfully = true
        // Just added with the app's "Add widget": the main screen scrolls to its card and makes it glow.
        if (intent?.getBooleanExtra(EXTRA_NEW_FROM_APP, false) == true) {
            com.octorice.opengifwidget.home.PinnedWidget.highlight = appWidgetId
        }
        setResult(RESULT_OK, resultIntent())
        finish()
    }

    private fun resultIntent() =
        Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}

/** Everything you can change on this screen besides the picture itself. */
private data class EditorSettings(
    val name: String,
    val scaleMode: ScaleMode,
    val cropCenter: Offset,
    val roundCorners: Boolean, // Android 8-11 only: cut rounded corners into Fill pictures
    val shape: WidgetShape?,   // cookie-cutter shape, null = none
    val zoom: Float?,          // custom zoom (1 = Fill), null = the Fit / Fill preset in scaleMode
    val spin: Float?,          // "Make the CD spin": seconds per turn, null = off (only for shapes that spin)
    val style: ShapeStyle,     // shape tools: Pixelify size, Reverse (only apply with a shape)
    val background: WidgetBackground,
    val speed: Float,
    val tap: WidgetTap = WidgetTap.EDIT // When tapped: what a tap on the home screen does
)

/** What the widget uses right now, to know whether anything changed. */
private data class SavedSettings(
    val gif: StoredGif?,
    val settings: EditorSettings,
    val slides: List<Slide> = emptyList(), // a slideshow's pictures, in order
    val playback: SlideshowPlayback = SlideshowPlayback()
)

/**
 * How a slideshow plays. Applied when the widget is drawn, so changing it never remakes frames.
 */
internal data class SlideshowPlayback(
    val shuffle: Boolean = false,
    val seconds: Int = SlideTiming.DEFAULT, // time per picture
    val transition: Transition = Transition.FADE
)

/** Pictures added to a slideshow, and the first problem (if some couldn't be read). */
private class SlideImport(
    val slides: List<Slide>,
    val error: IOException?, // the first problem
    val failedName: String? = null, // which picture had it
    val failedCount: Int = 0 // how many pictures couldn't be added
)

/** Long enough for a real name, short enough to show on a card. */
private const val MAX_NAME_LENGTH = 40

/** What the screen is busy with, if anything (done/total frames, 0/0 = just started). */
private sealed interface Busy {
    data object OpeningVideo : Busy
    data class Preparing(val done: Int, val total: Int, val video: Boolean = false) : Busy
    data class Saving(val done: Int, val total: Int) : Busy
}

/** A picked video, open while you choose a clip. [lock]: the reader handles one request at a time. */
private class OpenedVideo(val source: VideoSource, val uri: Uri, val file: ImportedFile) {
    val lock = Mutex()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(
    saved: SavedSettings,
    slideshow: Boolean,
    onHomeScreen: Boolean,
    widgetAspectRatio: Float,
    fpsCap: Int,
    outputSidePx: (shape: WidgetShape?, frameCount: Int, boxAspect: Float) -> Int,
    shapeForWidget: (WidgetShape?, ShapeStyle) -> WidgetShape?,
    framesDir: (version: Long) -> File,
    prepare: suspend (Uri, (Int, Int) -> Unit) -> StoredGif,
    openVideo: suspend (Uri) -> OpenedVideo,
    videoThumbnail: suspend (OpenedVideo, Long, Int) -> Bitmap?,
    prepareVideo: suspend (OpenedVideo, Long, Long, (Int, Int) -> Unit) -> StoredGif,
    save: suspend (StoredGif, EditorSettings, Boolean, Float, (Int, Int) -> Unit) -> Unit,
    prepareSlides: suspend (List<Uri>, (Int, Int) -> Unit) -> SlideImport,
    saveSlideshow: suspend (List<Slide>, EditorSettings, SlideshowPlayback, Boolean, (Int, Int) -> Unit) -> Unit,
    onClose: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<StoredGif?>(null) } // newly picked, not saved yet
    var scaleMode by remember { mutableStateOf(saved.settings.scaleMode) }
    var cropCenter by remember { mutableStateOf(saved.settings.cropCenter) }
    var roundCorners by remember { mutableStateOf(saved.settings.roundCorners) }
    var shape by remember { mutableStateOf(saved.settings.shape) }
    // The first time you pick a shape here, Reposition opens by itself (only once per visit).
    var shapeRepositionShown by remember { mutableStateOf(false) }
    // Opens Reposition on the next frame, once the preview knows the new shape's box.
    var openRepositionSoon by remember { mutableStateOf(false) }
    // Your shapes (shown in the Shape row) and the "Add new shape" steps.
    var addingShape by remember { mutableStateOf(false) }
    val library = rememberShapeLibrary()
    // Fill: the picture is locked until you tap "Reposition" (no accidental moves). Cancel goes back here.
    var repositioning by remember { mutableStateOf(false) }
    // Slideshow: the picture being repositioned, and a Fit / Fill for all waiting for "Reset repositioned pictures?".
    var repositioningSlideId by remember { mutableStateOf<Long?>(null) }
    var presetForAll by remember { mutableStateOf<ScaleMode?>(null) }
    var cropBeforeReposition by remember { mutableStateOf(cropCenter) }
    // Your own zoom (1 = Fill), or null while a Fit / Fill preset is used. Cancel goes back to these.
    var customZoom by remember { mutableStateOf(saved.settings.zoom) }
    var spin by remember { mutableStateOf(saved.settings.spin) }
    // Shape tools. They keep their state when you switch shapes (and the edge size is remembered).
    // One edge style at a time: Pixel edges or Halftone edges.
    var pixelOn by remember { mutableStateOf(saved.settings.style.pixel != null) }
    var halftoneOn by remember { mutableStateOf(saved.settings.style.halftone != null) }
    var pixelSize by remember {
        mutableStateOf(saved.settings.style.pixel ?: saved.settings.style.halftone ?: PixelSize.MEDIUM)
    }
    var reverse by remember { mutableStateOf(saved.settings.style.reverse) }
    fun currentStyle() = ShapeStyle(
        pixel = if (pixelOn) pixelSize else null,
        reverse = reverse,
        halftone = if (halftoneOn) pixelSize else null
    )
    var zoomBeforeReposition by remember { mutableStateOf(customZoom) }
    var modeBeforeReposition by remember { mutableStateOf(scaleMode) }
    var background by remember { mutableStateOf(saved.settings.background) }
    var name by remember { mutableStateOf(saved.settings.name) }
    var speed by remember { mutableFloatStateOf(saved.settings.speed) }
    // When tapped. [tapApp] stays remembered while you try other choices, so App comes back with it.
    var tapAction by remember { mutableStateOf(saved.settings.tap.action) }
    var tapApp by remember { mutableStateOf(saved.settings.tap.app) }
    var pickingApp by remember { mutableStateOf(false) }
    // What to go back to when the app picker is closed without picking one.
    var actionBeforePicking by remember { mutableStateOf(tapAction) }
    // The last choice other than Next: a slideshow set to a fast time goes back to it (Next is slow-only).
    var tapBeforeNext by remember { mutableStateOf(if (tapAction == TapAction.NEXT) TapAction.EDIT else tapAction) }
    fun currentTap() = if (tapAction == TapAction.APP) WidgetTap(TapAction.APP, tapApp) else WidgetTap(tapAction)
    // Once you type your own name, picking another file doesn't overwrite it.
    var nameEdited by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<Busy?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val haptics = rememberHaptics()
    val scrollState = rememberScrollState()
    // Errors are shown right under the pick buttons (so trying another file is one tap away):
    // a short buzz, and scroll just enough to show them, so they're never missed.
    val errorInView = remember { BringIntoViewRequester() }
    LaunchedEffect(error) {
        if (error != null) {
            haptics.reject()
            withFrameNanos { } // wait until the message is on the page
            errorInView.bringIntoView()
        }
    }
    var trimming by remember { mutableStateOf<OpenedVideo?>(null) } // video waiting for its clip
    var videoJob by remember { mutableStateOf<Job?>(null) } // running frame extraction (cancellable)

    // Slideshow: its pictures in order, the one shown in the preview, and Shuffle.
    var slides by remember { mutableStateOf(saved.slides) }
    var selectedSlideId by remember { mutableStateOf(saved.slides.firstOrNull()?.id) }
    var shuffle by remember { mutableStateOf(saved.playback.shuffle) }
    var slideSeconds by remember { mutableIntStateOf(saved.playback.seconds) }
    var transition by remember { mutableStateOf(saved.playback.transition) }
    fun currentPlayback() = SlideshowPlayback(shuffle, slideSeconds, transition)
    val selectedSlide = slides.firstOrNull { it.id == selectedSlideId } ?: slides.firstOrNull()
    // Slideshow: plays by itself in the preview while the screen isn't touched. Null = not playing.
    val idlePreview = remember { IdlePreviewState() }
    val windowInfo = LocalWindowInfo.current
    if (slideshow) {
        IdlePreview(
            state = idlePreview,
            slideIds = slides.map { it.id },
            selectedId = selectedSlide?.id,
            playback = currentPlayback(),
            // (Dialogs, sheets and the pickers take the focus away from this window.)
            allowed = busy == null && !repositioning && windowInfo.isWindowFocused,
            activity = name // typing counts as being busy too
        )
    }

    // The preview plays the master frames: of the new pick, or of what the widget uses now.
    // A slideshow shows the picture picked in its grid.
    val shownGif = if (slideshow) null else picked ?: saved.gif
    val master = if (slideshow) selectedSlide?.master else shownGif?.master
    // (A slideshow keeps the old picture until the tapped one is ready, so it goes straight from one to
    // the other with its transition.)
    val playedMaster = slides.firstOrNull { it.id == idlePreview.slideId }?.master ?: master
    val played = rememberPlayedFrame(
        playedMaster?.let { framesDir(it.version) }, playedMaster, maxSidePx = 1080, if (slideshow) 1f else speed, fpsCap,
        reuseBitmaps = !slideshow, keepWhileLoading = slideshow
    )
    val image = played.image
    // Slideshow: which picture each shown image is, so the old one keeps its own crop while it goes away.
    // (Only the last few: they're big pictures, and the idle preview goes through them endlessly.)
    val imageSlides = remember { LinkedHashMap<ImageBitmap, Long>() }
    if (slideshow && image != null) {
        slides.firstOrNull { framesDir(it.id) == played.dir }?.let {
            imageSlides[image] = it.id
            while (imageSlides.size > 4) imageSlides.remove(imageSlides.keys.first())
        }
    }

    // Zoom: the box is the shape's box, or the whole widget without a shape. Fit and Fill are two
    // points on the same scale (Fill = 1), so the preview always uses the zoom math (Zoom.box).
    // The picked shape as drawn at this widget's size (Dots: as many dots as fit). Previews,
    // Reposition and the zoom limits use this one; the picked shape is what gets saved.
    val drawnShape = shapeForWidget(shape, currentStyle())
    val boxAspect = drawnShape?.aspect ?: widgetAspectRatio
    val fitZoom = master?.let { Zoom.fitZoom(it.width.toFloat(), it.height.toFloat(), boxAspect) } ?: 1f
    val minZoom = fitZoom * Zoom.MIN_OF_FIT
    val maxZoom = master?.let {
        // (A slideshow's pictures share the RAM budget like an animation's frames.)
        val frameCount = if (slideshow) slides.size else it.frameCount
        Zoom.maxZoom(it.width.toFloat(), it.height.toFloat(), boxAspect, outputSidePx(drawnShape, frameCount, boxAspect))
    } ?: 1f
    // (A slideshow picture with its own Reposition shows that; while repositioning, customZoom is used.)
    val slideCrop = if (slideshow) selectedSlide?.takeIf { it.custom } else null
    val zoom = customZoom ?: slideCrop?.zoom ?: if (scaleMode == ScaleMode.FIT) fitZoom else 1f
    // A Fit preset is always centered (as before zoom existed).
    val shownCenter = when {
        customZoom != null -> cropCenter
        slideCrop != null -> Offset(slideCrop.centerX, slideCrop.centerY)
        slideshow || scaleMode == ScaleMode.FIT -> Offset(0.5f, 0.5f)
        else -> cropCenter
    }
    val centered = kotlin.math.abs(shownCenter.x - 0.5f) < 0.002f && kotlin.math.abs(shownCenter.y - 0.5f) < 0.002f
    // Which preset button is lit: none when the zoom is anywhere else.
    val preset = when {
        customZoom == null -> scaleMode
        customZoom == 1f -> ScaleMode.FILL
        customZoom == fitZoom && centered -> ScaleMode.FIT
        else -> null
    }

    // Frames only need remaking for a new picture, Fit/Fill or the crop; not for the background.
    // These are functions (not values worked out while drawing), so the Save button always gets the
    // live answer: it once kept an old "nothing changed" and closed without saving a new zoom.
    fun remakeFrames() = picked != null ||
        (slideshow && slides != saved.slides) ||
        saved.gif?.frames == null ||
        customZoom != saved.settings.zoom ||
        (shape != null && currentStyle() != saved.settings.style) ||
        WidgetFrames.framesSpin(context, shapeForWidget(shape, currentStyle()), spin, speed) !=
            WidgetFrames.framesSpin(context, shapeForWidget(saved.settings.shape, saved.settings.style), saved.settings.spin, saved.settings.speed) ||
        (customZoom == null && scaleMode != saved.settings.scaleMode) ||
        ((scaleMode == ScaleMode.FILL || customZoom != null) && cropCenter != saved.settings.cropCenter) ||
        shape != saved.settings.shape ||
        (shape == null && WidgetFrames.cutsCorners(scaleMode, roundCorners, customZoom) !=
            (saved.settings.shape == null &&
                WidgetFrames.cutsCorners(saved.settings.scaleMode, saved.settings.roundCorners, saved.settings.zoom)))
    // Speed (a plain CD's spin speed too), name and background are just settings: saving them doesn't remake frames.
    fun hasChanges() = remakeFrames() ||
        background != saved.settings.background ||
        name != saved.settings.name ||
        speed != saved.settings.speed ||
        spin != saved.settings.spin ||
        currentTap() != saved.settings.tap ||
        (slideshow && currentPlayback() != saved.playback)

    // Don't leave halfway through preparing or saving. While taking frames from a video,
    // Back cancels instead (like the Cancel button).
    BackHandler(enabled = busy != null) { videoJob?.cancel() }

    // Buttons can hold on to an older copy of these two functions, so they never use values worked out
    // while drawing the screen (those can be old): they read the live state, plus the newest fitZoom.
    val latestFitZoom by rememberUpdatedState(fitZoom)

    fun startReposition() {
        val fit = latestFitZoom
        if (slideshow) {
            // Slideshow: Reposition moves only the picture shown (the one tapped in the grid). Its own
            // crop, or the slideshow's Fit / Fill, becomes the starting point.
            val slide = slides.firstOrNull { it.id == selectedSlideId } ?: slides.firstOrNull() ?: return
            repositioningSlideId = slide.id
            customZoom = slide.zoom ?: if (scaleMode == ScaleMode.FIT) fit else 1f
            cropCenter = if (slide.custom) Offset(slide.centerX, slide.centerY) else Offset(0.5f, 0.5f)
            repositioning = true
            return
        }
        val usesFitPreset = customZoom == null && scaleMode == ScaleMode.FIT
        cropBeforeReposition = cropCenter
        zoomBeforeReposition = customZoom
        modeBeforeReposition = scaleMode
        // While repositioning the zoom is always a number; Done turns it back into a preset if it is one.
        if (usesFitPreset) cropCenter = Offset(0.5f, 0.5f) // a Fit preset is always centered
        customZoom = customZoom ?: if (usesFitPreset) fit else 1f
        repositioning = true
    }

    fun endReposition(keep: Boolean) {
        if (slideshow) {
            val id = repositioningSlideId
            val z = customZoom
            if (keep && id != null && z != null) {
                // Exactly the slideshow's own Fit / Fill (centered)? Then it just follows it again.
                val isCentered = kotlin.math.abs(cropCenter.x - 0.5f) < 0.002f && kotlin.math.abs(cropCenter.y - 0.5f) < 0.002f
                val presetZoom = if (scaleMode == ScaleMode.FIT) latestFitZoom else 1f
                val center = cropCenter
                slides = slides.map { slide ->
                    when {
                        slide.id != id -> slide
                        z == presetZoom && isCentered -> slide.reset()
                        else -> slide.copy(zoom = z, centerX = center.x, centerY = center.y)
                    }
                }
            }
            // Cancel: the picture keeps what it had. Either way the working values go back to neutral.
            customZoom = null
            cropCenter = Offset(0.5f, 0.5f)
            repositioningSlideId = null
            repositioning = false
            return
        }
        if (keep) {
            val fit = latestFitZoom
            val isCentered = kotlin.math.abs(cropCenter.x - 0.5f) < 0.002f && kotlin.math.abs(cropCenter.y - 0.5f) < 0.002f
            when {
                customZoom == 1f -> { scaleMode = ScaleMode.FILL; customZoom = null }
                customZoom == fit && isCentered -> { scaleMode = ScaleMode.FIT; customZoom = null }
                else -> Unit // your own zoom: kept as a number
            }
        } else {
            cropCenter = cropBeforeReposition
            customZoom = zoomBeforeReposition
            scaleMode = modeBeforeReposition
        }
        repositioning = false
    }
    LaunchedEffect(openRepositionSoon) {
        if (openRepositionSoon) {
            openRepositionSoon = false
            startReposition()
        }
    }
    // Back while repositioning = Cancel.
    BackHandler(enabled = repositioning && busy == null) { endReposition(keep = false) }

    // A new pick is shown with a fresh, centered crop and (unless you typed one) its own name.
    fun usePicked(newGif: StoredGif) {
        picked = newGif
        repositioning = false
        cropCenter = Offset(0.5f, 0.5f)
        customZoom = null // a new picture starts from the Fit / Fill preset
        if (!nameEdited) name = WidgetStore.defaultName(context, newGif.name)
    }

    fun onVideoPicked(uri: Uri) {
        scope.launch {
            busy = Busy.OpeningVideo
            error = null
            try {
                trimming = openVideo(uri)
            } catch (e: IOException) {
                error = e.friendlyMessage(context)
            } finally {
                busy = null
            }
        }
    }

    fun onClipChosen(video: OpenedVideo, startMs: Long, lengthMs: Long) {
        trimming = null
        videoJob = scope.launch {
            busy = Busy.Preparing(0, 0, video = true)
            error = null
            try {
                usePicked(prepareVideo(video, startMs, lengthMs) { done, total ->
                    busy = Busy.Preparing(done, total, video = true)
                })
            } catch (e: IOException) {
                error = e.friendlyMessage(context)
            } finally {
                // Cancelled or not, the video isn't needed anymore.
                video.source.close()
                busy = null
                videoJob = null
            }
        }
    }

    fun onPicked(uri: Uri?) {
        if (uri == null) return // You closed the picker without choosing.
        if (GifStorage.isVideo(context, uri)) {
            onVideoPicked(uri)
            return
        }
        scope.launch {
            busy = Busy.Preparing(0, 0)
            error = null
            try {
                usePicked(prepare(uri) { done, total -> busy = Busy.Preparing(done, total) })
            } catch (e: IOException) {
                error = e.friendlyMessage(context)
            } finally {
                busy = null
            }
        }
    }

    // Slideshow: pictures picked in the gallery or Files are added at the end (up to MAX_SLIDES).
    val tooManyMessage = stringResource(R.string.slideshow_too_many, MAX_SLIDES)
    val resources = LocalResources.current
    fun onSlidesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return // You closed the picker without choosing.
        val room = MAX_SLIDES - slides.size
        val wanted = uris.take(room)
        if (wanted.isEmpty()) return
        scope.launch {
            busy = Busy.Preparing(0, wanted.size)
            error = null
            try {
                val result = prepareSlides(wanted) { done, total -> busy = Busy.Preparing(done, total) }
                slides = slides + result.slides
                result.slides.firstOrNull()?.let { selectedSlideId = it.id } // show the first new one
                error = result.error?.let { e ->
                    val message = e.friendlyMessage(context)
                    when {
                        wanted.size == 1 -> message // only one picked: it's clear which
                        result.failedCount == 1 -> resources.getString(R.string.error_slide_skipped, result.failedName, message)
                        else -> resources.getString(R.string.error_slides_skipped, result.failedName, result.failedCount - 1, message)
                    }
                } ?: if (uris.size > room) tooManyMessage else null
            } finally {
                busy = null
            }
        }
    }

    fun removeSlide(id: Long) {
        val index = slides.indexOfFirst { it.id == id }
        if (index < 0) return
        slides = slides.filterNot { it.id == id }
        // The preview moves to the picture that took its place (or the new last one).
        if (selectedSlideId == id) selectedSlideId = slides.getOrNull(index.coerceAtMost(slides.lastIndex))?.id
    }

    fun onSaveSlideshow() {
        if (slides.size < MIN_SLIDES) return
        if (!hasChanges()) {
            haptics.confirm()
            onSaved()
            return
        }
        scope.launch {
            busy = Busy.Saving(0, 0)
            error = null
            try {
                val settings = EditorSettings(
                    name, scaleMode, Offset(0.5f, 0.5f), roundCorners, shape, null, null, currentStyle(), background, 1f,
                    currentTap()
                )
                saveSlideshow(slides, settings, currentPlayback(), remakeFrames()) { done, total ->
                    busy = Busy.Saving(done, total)
                }
                haptics.confirm()
                onSaved()
            } catch (e: IOException) {
                error = e.friendlyMessage(context)
                busy = null
            }
        }
    }

    fun onSave() {
        if (slideshow) {
            onSaveSlideshow()
            return
        }
        val gif = picked ?: saved.gif ?: return
        if (!hasChanges()) {
            haptics.confirm()
            onSaved()
            return
        }
        scope.launch {
            busy = Busy.Saving(0, 0)
            error = null
            try {
                val settings = EditorSettings(
                    name, scaleMode, cropCenter, roundCorners, shape, customZoom, spin, currentStyle(), background, speed, currentTap()
                )
                save(gif, settings, remakeFrames(), widgetAspectRatio) { done, total ->
                    busy = Busy.Saving(done, total)
                }
                haptics.confirm()
                onSaved()
            } catch (e: IOException) {
                error = e.friendlyMessage(context)
                busy = null
            }
        }
    }

    // The system photo picker, showing pictures, GIFs and videos.
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { onPicked(it) }
    // The system file browser, for files that aren't in the gallery (e.g. Downloads, Drive).
    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { onPicked(it) }
    // Slideshow: the same two, picking several pictures at once (pictures only, no videos).
    val slidePhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_SLIDES)
    ) { onSlidesPicked(it) }
    val slideFilePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { onSlidesPicked(it) }

    // A shape was picked (built-in, or from the library). Only the preview changes until Save.
    val pickShape: (WidgetShape?) -> Unit = { picked ->
        // (A custom zoom keeps its number; Fit / Fill presets follow the new shape's box.)
        val first = shape == null && picked != null && !shapeRepositionShown
        shape = picked
        // Picking a shape changes what fits, so show where the shape sits right away.
        if (first && image != null && !repositioning && !slideshow) {
            shapeRepositionShown = true
            openRepositionSoon = true
        }
    }

    // "Add to home screen" only while adding a widget; once it's placed, it's "Save".
    // (The Save button and the tutorial's last step both use it, so they always name the same button.)
    val saveLabel = stringResource(if (saved.gif == null && !onHomeScreen) R.string.editor_add else R.string.editor_save)

    // "+" at the end of the Shape row: add a new shape to your library, then use it here.
    AddShapeDialogs(
        open = addingShape,
        tutorialDoneText = stringResource(R.string.tutorial_done_editor, saveLabel),
        onClose = { addingShape = false },
        onAdded = { added ->
            library.reload()
            pickShape(added)
        }
    )

    if (pickingApp) {
        AppPickerSheet(
            selected = tapApp.takeIf { tapAction == TapAction.APP },
            onPick = { app ->
                tapApp = app
                tapAction = TapAction.APP
                tapBeforeNext = TapAction.APP
                pickingApp = false
            },
            onDismiss = {
                // Closed without picking: back to what it was (App only if an app is already chosen).
                tapAction = if (actionBeforePicking == TapAction.APP && tapApp == null) TapAction.EDIT else actionBeforePicking
                if (tapAction != TapAction.NEXT) tapBeforeNext = tapAction
                pickingApp = false
            }
        )
    }

    // Fit / Fill for all, with pictures repositioned by hand: confirm before undoing them.
    presetForAll?.let { mode ->
        ResetCropsDialog(
            count = slides.count { it.custom },
            fit = mode == ScaleMode.FIT,
            onReset = {
                slides = slides.map { it.reset() }
                scaleMode = mode
                customZoom = null
                presetForAll = null
            },
            onDismiss = { presetForAll = null }
        )
    }

    trimming?.let { video ->
        TrimDialog(
            uri = video.uri,
            info = video.source.info,
            fpsCap = fpsCap,
            maxClipMs = remember { DeviceProfile.tier(context).maxClipMs },
            loadFrame = { timeMs, maxSidePx -> videoThumbnail(video, timeMs, maxSidePx) },
            onCancel = {
                trimming = null
                // Wait for a thumbnail that may still be loading before closing the video.
                scope.launch(Dispatchers.IO) { video.lock.withLock { video.source.close() } }
            },
            onConfirm = { startMs, lengthMs -> onClipChosen(video, startMs, lengthMs) }
        )
    }

    Scaffold(
        modifier = if (slideshow) Modifier.wakesIdlePreview(idlePreview) else Modifier,
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        slideshow && saved.gif == null -> R.string.editor_title_new_slideshow
                        slideshow -> R.string.editor_title_edit_slideshow
                        saved.gif == null -> R.string.editor_title_new
                        else -> R.string.editor_title_edit
                    }
                    Text(stringResource(title))
                },
                navigationIcon = {
                    IconButton(onClick = onClose, enabled = busy == null) {
                        Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.editor_close))
                    }
                },
                actions = {
                    // Only where the preview can play: never while repositioning, or with one picture.
                    AnimatedVisibility(
                        visible = slideshow && slides.size >= MIN_SLIDES && !repositioning && busy == null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        IdlePreviewRing(idlePreview, Modifier.padding(end = 16.dp))
                    }
                },
                // Shorter than the usual 64dp: more room for the settings under the pinned preview.
                expandedHeight = 48.dp
            )
        },
        bottomBar = {
            SaveBar(
                busy = busy,
                // Finish repositioning first (Done or Cancel), so a half-done move is never saved.
                // (A slideshow needs at least MIN_SLIDES pictures.)
                enabled = master != null && busy == null && !repositioning && (!slideshow || slides.size >= MIN_SLIDES),
                label = saveLabel,
                onSave = { onSave() },
                onCancel = { videoJob?.cancel() }
            )
        }
    ) { innerPadding ->
        // The preview stays pinned at the top (always visible); the settings scroll underneath it.
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            // At most 40% of the screen's height (and 380dp), so the settings keep room, even in landscape.
            val previewMaxHeight = min(380.dp, maxHeight * 0.4f)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // On tablets and in landscape, keep a readable width in the middle.
                    .wrapContentWidth()
                    .widthIn(max = 640.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 4.dp)) {
                    Preview(
                        maxPreviewHeight = previewMaxHeight,
                        image = image,
                        background = background,
                        scaleMode = scaleMode,
                        shape = drawnShape,
                        aspectRatio = widgetAspectRatio,
                        cropCenter = { shownCenter },
                        zoom = { zoom },
                        fitZoom = fitZoom,
                        minZoom = minZoom,
                        maxZoom = maxZoom,
                        onZoomChange = { newZoom, newCenter ->
                            customZoom = newZoom
                            cropCenter = newCenter
                        },
                        repositioning = repositioning,
                        canReposition = image != null && busy == null && idlePreview.slideId == null,
                        // (Right after the idle preview, its last picture can still be the one on screen.)
                        onStartReposition = { if (!slideshow || played.dir == master?.let { framesDir(it.version) }) startReposition() },
                        onEndReposition = { keep -> endReposition(keep) },
                        // Shows the corners the widget will really have (square on Android 8-11 when switched off).
                        squareCorners = shape == null && WidgetSizes.needsRoundedFrames &&
                            (scaleMode == ScaleMode.FILL || customZoom != null) && !roundCorners,
                        // The CD spins in the preview too, as fast as on the widget (with pixel or halftone
                        // edges, the turns are part of the frames, so Speed speeds them up too).
                        spinMs = if (slideshow) null else WidgetFrames.spinFor(drawnShape, spin)?.let {
                            (it * 1000 / (if (drawnShape?.turnsWhole == true) 1f else speed)).roundToInt()
                        },
                        // Slideshow: tapping another picture changes it like the widget does (slow ones just switch).
                        // Coming back from the idle preview is always a fade.
                        transition = when {
                            idlePreview.fadingBack -> Transition.FADE
                            SlideTiming.isSlow(slideSeconds) -> Transition.NONE
                            else -> transition
                        },
                        slideCrop = if (!slideshow) null else { shown ->
                            // How this picture is placed: its own Reposition, or the slideshow's Fit / Fill, centered.
                            slides.firstOrNull { it.id == imageSlides[shown] }?.let { slide ->
                                val z = slide.zoom ?: if (scaleMode == ScaleMode.FIT) {
                                    Zoom.fitZoom(slide.master.width.toFloat(), slide.master.height.toFloat(), boxAspect)
                                } else {
                                    1f
                                }
                                z to Offset(slide.centerX, slide.centerY)
                            }
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Every section sits on its own card ("island"), so the editor doesn't feel cluttered.
                    EditorCard {
                    if (slideshow) {
                        SlideshowSection(
                            slides = slides,
                            selectedId = selectedSlide?.id,
                            name = name,
                            // (Finish repositioning first: Done or Cancel.)
                            enabled = busy == null && !repositioning,
                            thumbnailFile = { slide -> File(framesDir(slide.id), FrameFiles.frameFileName(0)) },
                            onName = {
                                name = it.take(MAX_NAME_LENGTH)
                                nameEdited = true
                            },
                            onDoneTyping = { focusManager.clearFocus() },
                            onSelect = { selectedSlideId = it },
                            onRemove = { removeSlide(it) },
                            onMove = { from, to ->
                                slides = slides.toMutableList().apply { add(to, removeAt(from)) }
                            },
                            onGallery = {
                                slidePhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            // Still pictures only: GIFs are hidden here (they'd never move in a slideshow).
                            onFiles = { slideFilePicker.launch(SLIDE_FILE_TYPES) }
                        )
                    } else {
                        Text(
                            text = when {
                                shownGif == null -> stringResource(R.string.editor_nothing_picked)
                                master == null -> shownGif.name
                                master.frameCount == 1 -> stringResource(
                                    R.string.editor_info_still,
                                    shownGif.name, master.width, master.height,
                                    Formatter.formatShortFileSize(context, shownGif.sizeBytes)
                                )
                                else -> pluralStringResource(
                                    R.plurals.editor_info_frames,
                                    master.frameCount,
                                    shownGif.name, master.frameCount,
                                    Formatter.formatShortFileSize(context, shownGif.sizeBytes)
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (shownGif != null) {
                            Spacer(Modifier.height(16.dp))
                            OutlinedTextField(
                                value = name,
                                onValueChange = {
                                    name = it.take(MAX_NAME_LENGTH)
                                    nameEdited = true
                                },
                                label = { Text(stringResource(R.string.editor_name)) },
                                placeholder = { Text(WidgetStore.defaultName(context, shownGif.name)) },
                                singleLine = true,
                                enabled = busy == null,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Spacer(Modifier.height(20.dp))
                        SectionTitle(stringResource(if (shownGif == null) R.string.editor_pick else R.string.editor_change))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                            FilledTonalButton(
                                onClick = {
                                    haptics.press()
                                    photoPicker.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageAndVideo // pictures, GIFs, videos
                                        )
                                    )
                                },
                                enabled = busy == null,
                                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(painterResource(R.drawable.ic_photo_library), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.editor_gallery))
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics.press()
                                    filePicker.launch(arrayOf("image/*", "video/*"))
                                },
                                enabled = busy == null,
                                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(painterResource(R.drawable.ic_folder), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.editor_files))
                            }
                        }
                    }
                    }

                    error?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(top = 12.dp)
                                .bringIntoViewRequester(errorInView)
                        )
                    }

                    Spacer(Modifier.height(CARD_GAP))
                    EditorCard {
                    SectionTitle(stringResource(R.string.editor_display), R.drawable.ic_display)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ScaleMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                // Presets: they snap the zoom. Neither is lit when the zoom is anywhere else.
                                selected = preset == mode,
                                onClick = {
                                    if (preset != mode) haptics.pick()
                                    if (repositioning) {
                                        // Keep repositioning, just jump to the preset's zoom (Fit is centered).
                                        customZoom = if (mode == ScaleMode.FIT) fitZoom else 1f
                                        if (mode == ScaleMode.FIT) cropCenter = Offset(0.5f, 0.5f)
                                    } else if (slideshow && slides.any { it.custom }) {
                                        // Fit / Fill for all would undo pictures you repositioned: ask first.
                                        presetForAll = mode
                                    } else {
                                        scaleMode = mode
                                        customZoom = null
                                    }
                                },
                                enabled = busy == null,
                                shape = SegmentedButtonDefaults.itemShape(index, ScaleMode.entries.size),
                                // A picture of Fit / Fill replaces the checkmark (the color shows the pick).
                                icon = {
                                    Icon(
                                        painterResource(if (mode == ScaleMode.FIT) R.drawable.ic_fit else R.drawable.ic_fill),
                                        contentDescription = null,
                                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                                    )
                                }
                            ) {
                                Text(stringResource(if (mode == ScaleMode.FIT) R.string.mode_fit else R.string.mode_fill))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            stringResource(
                                when (preset) {
                                    ScaleMode.FIT -> if (slideshow) R.string.slideshow_fit_description else R.string.editor_fit_description
                                    ScaleMode.FILL -> if (slideshow) R.string.slideshow_fill_description else R.string.editor_fill_description
                                    null -> R.string.editor_zoom_description
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        AnimatedVisibility(visible = !repositioning && preset != ScaleMode.FIT && !centered && !slideshow) {
                            TextButton(onClick = { cropCenter = Offset(0.5f, 0.5f) }, enabled = busy == null) {
                                Icon(painterResource(R.drawable.ic_recenter), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.editor_recenter))
                            }
                        }
                    }
                    }

                    Spacer(Modifier.height(CARD_GAP))
                    EditorCard {
                    SectionTitle(stringResource(R.string.editor_shape), R.drawable.ic_shape)
                    ShapePicker(
                        shape,
                        customShapes = library.shapes,
                        enabled = busy == null,
                        onAdd = { addingShape = true },
                        onChange = pickShape
                    )

                    // Shape tools, only with a shape: Pixelify (+ its size) and Reverse.
                    AnimatedVisibility(visible = shape != null) {
                        ShapeTools(
                            pixelOn = pixelOn,
                            halftoneOn = halftoneOn,
                            size = pixelSize,
                            reverse = reverse,
                            enabled = busy == null,
                            onPixelOn = { on -> pixelOn = on; if (on) halftoneOn = false },
                            onHalftoneOn = { on -> halftoneOn = on; if (on) pixelOn = false },
                            onSize = { pixelSize = it },
                            onReverse = { reverse = it }
                        )
                    }

                    // Only for the CD (and not reversed): one small switch, and the speed only once it's on.
                    AnimatedVisibility(visible = drawnShape?.spins == true && !slideshow) {
                        SpinControls(spin, enabled = busy == null, onChange = { spin = it })
                    }

                    // Android 8-11 don't round widget corners, so a Fill picture's corners are square there.
                    // Newer versions never see this switch. A shape replaces it.
                    AnimatedVisibility(
                        visible = WidgetSizes.needsRoundedFrames && (scaleMode == ScaleMode.FILL || customZoom != null) && shape == null
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.editor_round_corners), style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    stringResource(R.string.editor_round_corners_description),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(checked = roundCorners, onCheckedChange = { haptics.toggle(it); roundCorners = it }, enabled = busy == null)
                        }
                    }
                    }

                    // Playback: after Shape in both editors. Slideshows: time per picture, transition, Shuffle.
                    if (slideshow) {
                        SlideshowPlayback(
                            slideCount = slides.size,
                            seconds = slideSeconds,
                            transition = transition,
                            shuffle = shuffle,
                            // (Finish repositioning first: Done or Cancel.)
                            enabled = busy == null && !repositioning,
                            onSeconds = {
                                slideSeconds = it
                                // Fast again: Next isn't possible there, so go back to the last other choice.
                                if (!SlideTiming.isSlow(it) && tapAction == TapAction.NEXT) tapAction = tapBeforeNext
                            },
                            onTransition = {
                                transition = it
                                idlePreview.fadingBack = false // show the new transition, not the fade back
                                // Show it: the preview moves on to the next picture with the new transition.
                                if (it != Transition.NONE && slides.size > 1) {
                                    val index = slides.indexOfFirst { slide -> slide.id == selectedSlide?.id }
                                    selectedSlideId = slides[(index + 1) % slides.size].id
                                }
                            },
                            onShuffle = { shuffle = it }
                        )
                    }
                    // Speed only matters for animations, not still pictures.
                    if (!slideshow && master != null && master.frameCount > 1) {
                        Spacer(Modifier.height(CARD_GAP))
                        EditorCard {
                            // "Playback", like the slideshow's section (Speed is the slider's own label).
                            SectionTitle(stringResource(R.string.slideshow_playback), R.drawable.ic_playback)
                            SpeedPicker(speed, master, fpsCap, enabled = busy == null, onChange = { speed = it })
                        }
                    }

                    Spacer(Modifier.height(CARD_GAP))
                    EditorCard {
                        SectionTitle(stringResource(R.string.editor_background), R.drawable.ic_background)
                        BackgroundPicker(background, enabled = busy == null, onChange = { background = it })
                    }

                    // When tapped: the very last section.
                    Spacer(Modifier.height(CARD_GAP))
                    EditorCard {
                    TapSection(
                        action = tapAction,
                        app = tapApp,
                        showNext = slideshow && SlideTiming.isSlow(slideSeconds),
                        enabled = busy == null,
                        onAction = { choice ->
                            if (choice != TapAction.NEXT) tapBeforeNext = choice
                            if (choice == TapAction.APP && tapApp == null) {
                                // No app yet: choose one right away (closing the picker goes back).
                                actionBeforePicking = tapAction
                                tapAction = TapAction.APP
                                pickingApp = true
                            } else {
                                tapAction = choice
                            }
                        },
                        onPickApp = {
                            actionBeforePicking = tapAction
                            pickingApp = true
                        }
                    )
                    }

                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

/** Space between two editor cards. */
internal val CARD_GAP = 12.dp

/**
 * One editor section's "island": a softly tinted rounded card (a step lighter than the page in
 * dark mode, a step darker in light mode), so each section stands on its own.
 */
@Composable
internal fun EditorCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

/** A section's bold title, with an optional small [icon] (theme color) before it. */
@Composable
internal fun SectionTitle(text: String, icon: Int? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
    ) {
        if (icon != null) {
            RowIcon(icon, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

/** The small theme-colored icon at the start of a title or row (decorative: the text says it). */
@Composable
internal fun RowIcon(icon: Int, modifier: Modifier = Modifier.size(24.dp)) {
    Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = modifier)
}

/**
 * The widget-shaped preview. The picture is locked, so a stray swipe can't move it:
 * the "Reposition" button switches to [ZoomView], where you zoom and move it.
 */
@Composable
private fun Preview(
    maxPreviewHeight: androidx.compose.ui.unit.Dp,
    image: ImageBitmap?,
    background: WidgetBackground,
    scaleMode: ScaleMode,
    shape: WidgetShape?,
    aspectRatio: Float,
    cropCenter: () -> Offset,
    zoom: () -> Float,
    fitZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomChange: (Float, Offset) -> Unit,
    squareCorners: Boolean,
    spinMs: Int?,
    repositioning: Boolean,
    canReposition: Boolean,
    onStartReposition: () -> Unit,
    onEndReposition: (keep: Boolean) -> Unit,
    transition: Transition = Transition.NONE,
    // Slideshow: each picture's zoom and center (null = use [zoom] / [cropCenter]); null = not a slideshow.
    slideCrop: ((ImageBitmap) -> Pair<Float, Offset>?)? = null
) {
    val haptics = rememberHaptics()
    val cornerRadius by animateDpAsState(if (squareCorners) 0.dp else 24.dp, label = "corners")
    var showResizeHelp by remember { mutableStateOf(false) }
    if (showResizeHelp) ResizeHelpSheet(onClose = { showResizeHelp = false })

    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // As wide as the screen allows, but never taller than [maxPreviewHeight] (for tall widgets).
        val width = min(maxWidth, maxPreviewHeight * aspectRatio)
        val height = width / aspectRatio
        val fullWidth = maxWidth
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = repositioning && image != null,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "reposition"
            ) { cropping ->
                if (cropping && image != null) {
                    // The full width (room around the window to see the rest of the picture), at least 260dp tall.
                    // With a shape, the window has the shape's box shape (e.g. square), with the shape drawn in it.
                    ZoomView(
                        image, shape?.aspect ?: aspectRatio, shape, background, cropCenter, zoom,
                        fitZoom, minZoom, maxZoom, onZoomChange,
                        Modifier.size(fullWidth, max(height, maxPreviewHeight))
                    )
                } else {
                    val widgetShape = RoundedCornerShape(cornerRadius)
                    Box(
                        modifier = Modifier
                            .width(width)
                            .aspectRatio(aspectRatio)
                            .clip(widgetShape)
                            .then(
                                // With a shape, the background takes the shape (drawn by ShapedBox);
                                // a thin outline shows where the widget's edges are.
                                if (shape == null) {
                                    Modifier.background(background.toComposeColor())
                                } else {
                                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, widgetShape)
                                }
                            )
                    ) {
                        val picture: @Composable () -> Unit = {
                            // Fades in when the first frame is ready; frames then simply replace each other.
                            AnimatedContent(
                                targetState = image != null,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "preview"
                            ) { hasImage ->
                                if (hasImage && image != null) {
                                    FrameImage(image, scaleMode, cropCenter, Modifier.fillMaxSize().spinning(spinMs), zoom = zoom)
                                } else {
                                    // Light or dark text, whichever shows on the background as it really looks
                                    // (a transparent one shows the page under it: white in light mode).
                                    val behind = background.toComposeColor().compositeOver(MaterialTheme.colorScheme.surface)
                                    val ink = (if (behind.luminance() > 0.4f) Color.Black else Color.White).copy(alpha = 0.7f)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)
                                    ) {
                                        Image(
                                            painterResource(R.drawable.widget_placeholder), null, Modifier.size(56.dp),
                                            colorFilter = ColorFilter.tint(ink)
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(stringResource(R.string.editor_preview_empty), color = ink, textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                        if (slideCrop != null && image != null) {
                            // Slideshow: the pictures change with the transition. With a shape, each picture is
                            // cut on its own and the shaped background stays still, exactly like the widget.
                            if (shape != null) ShapedBox(shape, background, Modifier.fillMaxSize()) {}
                            SlideTransition(image, transition, Modifier.fillMaxSize()) { shown ->
                                val (z, c) = slideCrop(shown) ?: (zoom() to cropCenter())
                                val drawn: @Composable () -> Unit = {
                                    FrameImage(shown, scaleMode, { c }, Modifier.fillMaxSize(), zoom = { z })
                                }
                                if (shape == null) {
                                    drawn()
                                } else {
                                    ShapedBox(shape, background.copy(alpha = 0), Modifier.fillMaxSize()) { drawn() }
                                }
                            }
                        } else if (shape == null) {
                            picture()
                        } else {
                            ShapedBox(shape, background, Modifier.fillMaxSize()) { picture() }
                        }

                        // The button that unlocks zooming and moving the picture.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = canReposition,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                        ) {
                            Surface(
                                onClick = onStartReposition,
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.6f),
                                contentColor = Color.White
                            ) {
                                Text(
                                    stringResource(R.string.editor_reposition),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Resizing happens on the home screen: this link explains how (hidden while repositioning).
            AnimatedVisibility(visible = !repositioning) {
                ResizeHelpLink(onClick = { showResizeHelp = true }, modifier = Modifier.padding(top = 2.dp))
            }

            // While repositioning: a zoom slider (one-hand use), then keep the new spot or go back.
            AnimatedVisibility(visible = repositioning && image != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.editor_reposition_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
                if (image != null) {
                    ZoomSlider(zoom, fitZoom, minZoom, maxZoom, cropCenter, image, shape?.aspect ?: aspectRatio, onZoomChange)
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    OutlinedButton(onClick = { onEndReposition(false) }) {
                        Text(stringResource(R.string.editor_reposition_cancel))
                    }
                    Button(onClick = { haptics.confirm(); onEndReposition(true) }) {
                        Text(stringResource(R.string.editor_reposition_done))
                    }
                }
                }
            }
        }
    }
}

/** The widget-shaped window in the middle of the zoom view (24dp margin all round). */
private fun zoomWindow(viewWidth: Float, viewHeight: Float, aspect: Float, margin: Float): Rect {
    val width = kotlin.math.min(viewWidth - 2 * margin, (viewHeight - 2 * margin) * aspect)
    val height = width / aspect
    val left = (viewWidth - width) / 2
    val top = (viewHeight - height) / 2
    return Rect(left, top, left + width, top + height)
}

/** Clamps a zoom, snaps it onto Fit / Fill, and gives a small tick when it lands on one. */
private class ZoomSnapper(val haptics: Haptics) {
    fun apply(raw: Float, old: Float, fit: Float, min: Float, max: Float): Float {
        val snapped = Zoom.snap(raw.coerceIn(min, max), fit).coerceIn(min, max)
        if (snapped != old && (snapped == 1f || snapped == fit)) haptics.tick()
        return snapped
    }
}

/** The new zoom's center: [center] slid so the box stays where it's allowed to be (see Zoom.box). */
private fun clampedCenter(image: ImageBitmap, aspect: Float, zoom: Float, center: Offset): Offset {
    val box = Zoom.box(image.width.toFloat(), image.height.toFloat(), aspect, zoom, center.x, center.y)
    val (x, y) = Zoom.centerOf(box, image.width.toFloat(), image.height.toFloat())
    return Offset(x, y)
}

/**
 * Reposition: a widget-shaped window stays still, and the picture moves under it. Pinch to zoom,
 * drag to move. Outside the window (or the shape) is dimmed: that's what the widget won't show.
 * Empty space inside the window shows the background, like the widget.
 */
@Composable
private fun ZoomView(
    image: ImageBitmap,
    aspectRatio: Float,
    shape: WidgetShape?,
    background: WidgetBackground,
    cropCenter: () -> Offset,
    zoom: () -> Float,
    fitZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomChange: (Float, Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapper = ZoomSnapper(rememberHaptics())
    // The gesture below keeps running while the GIF plays (it only restarts if the picture's size or
    // the zoom range changes), so it reads the newest values through these.
    val latestCenter by rememberUpdatedState(cropCenter)
    val latestZoom by rememberUpdatedState(zoom)
    val latestOnChange by rememberUpdatedState(onZoomChange)
    // The pinch's own zoom, before snapping, so snapping onto Fit / Fill doesn't hold your fingers there.
    var rawZoom by remember { mutableFloatStateOf(zoom()) }
    // Shapes made from a picture have no outline: their mask, sized to the window, dims what's cut away.
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val marginPx = with(androidx.compose.ui.platform.LocalDensity.current) { 24.dp.toPx() }
    // Made in the background (a custom shape is read from its file).
    val windowMask = com.octorice.opengifwidget.ui.rememberInBackground(shape, viewSize, aspectRatio) {
        if (shape == null || shape.hasOutline || viewSize.width <= 0) {
            null
        } else {
            val window = zoomWindow(viewSize.width.toFloat(), viewSize.height.toFloat(), aspectRatio, marginPx)
            com.octorice.opengifwidget.shape.ShapeMask.render(
                shape, window.width.roundToInt().coerceAtLeast(1), window.height.roundToInt().coerceAtLeast(1)
            ).asImageBitmap()
        }
    }
    val bgColor = background.toComposeColor()

    Canvas(
        modifier
            .clipToBounds()
            .onSizeChanged { viewSize = it }
            .pointerInput(image.width, image.height, aspectRatio, fitZoom, minZoom, maxZoom) {
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val oldZoom = latestZoom()
                    // The zoom was changed elsewhere (slider, Fit / Fill buttons): continue from there.
                    if (Zoom.snap(rawZoom.coerceIn(minZoom, maxZoom), fitZoom).coerceIn(minZoom, maxZoom) != oldZoom) rawZoom = oldZoom
                    rawZoom = (rawZoom * gestureZoom).coerceIn(minZoom, maxZoom)
                    val newZoom = snapper.apply(rawZoom, oldZoom, fitZoom, minZoom, maxZoom)
                    // The picture follows your finger: moving right shows more of the left side.
                    val window = zoomWindow(size.width.toFloat(), size.height.toFloat(), aspectRatio, 24.dp.toPx())
                    val c = latestCenter()
                    val box = Zoom.box(image.width.toFloat(), image.height.toFloat(), aspectRatio, newZoom, c.x, c.y)
                    val k = window.width / box.width() // screen pixels per picture pixel
                    val moved = Offset(c.x - pan.x / k / image.width, c.y - pan.y / k / image.height)
                    latestOnChange(newZoom, clampedCenter(image, aspectRatio, newZoom, moved))
                }
            }
    ) {
        val window = zoomWindow(size.width, size.height, aspectRatio, 24.dp.toPx())
        val c = cropCenter()
        val box = Zoom.box(image.width.toFloat(), image.height.toFloat(), aspectRatio, zoom(), c.x, c.y)
        val k = window.width / box.width()

        val corner = CornerRadius(12.dp.toPx())
        // What stays visible: the window, or with a shape, the shape inside the window.
        val kept = if (shape != null) {
            shape.path(window.width, window.height).asComposePath().apply { translate(window.topLeft) }
        } else {
            Path().apply { addRoundRect(RoundRect(window, corner)) }
        }
        // The background first (seen where the picture doesn't reach), then the picture.
        drawPath(kept, bgColor)
        drawImage(
            image = image,
            dstOffset = IntOffset((window.left - box.left * k).roundToInt(), (window.top - box.top * k).roundToInt()),
            dstSize = IntSize((image.width * k).roundToInt(), (image.height * k).roundToInt()),
            filterQuality = FilterQuality.Medium
        )
        // Dim everything outside the window / shape.
        val outside = Path().apply {
            addRect(Rect(0f, 0f, size.width, size.height))
            op(this, kept, PathOperation.Difference)
        }
        drawPath(outside, Color.Black.copy(alpha = 0.6f))
        if (windowMask != null) {
            // Inside the window: dim everything, then take the dimming away where the mask keeps the picture.
            drawContext.canvas.saveLayer(window, androidx.compose.ui.graphics.Paint())
            drawRect(Color.Black.copy(alpha = 0.6f), window.topLeft, window.size)
            drawImage(
                windowMask,
                dstOffset = IntOffset(window.left.roundToInt(), window.top.roundToInt()),
                dstSize = IntSize(window.width.roundToInt().coerceAtLeast(1), window.height.roundToInt().coerceAtLeast(1)),
                blendMode = androidx.compose.ui.graphics.BlendMode.DstOut
            )
            drawContext.canvas.restore()
            drawRect(Color.White.copy(alpha = 0.5f), window.topLeft, window.size, style = Stroke(1.dp.toPx()))
        } else if (shape != null) {
            drawRect(Color.White.copy(alpha = 0.5f), window.topLeft, window.size, style = Stroke(1.dp.toPx()))
            drawPath(kept, Color.White, style = Stroke(2.dp.toPx()))
        } else {
            drawRoundRect(Color.White, window.topLeft, window.size, corner, style = Stroke(2.dp.toPx()))
        }
        // Rule-of-thirds grid inside the window, like a photo crop tool.
        val gridColor = Color.White.copy(alpha = 0.5f)
        for (i in 1..2) {
            val x = window.left + window.width * i / 3
            val y = window.top + window.height * i / 3
            drawLine(gridColor, Offset(x, window.top), Offset(x, window.bottom), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(window.left, y), Offset(window.right, y), strokeWidth = 1.dp.toPx())
        }
    }
}

/**
 * The zoom slider, for one hand. Logarithmic (each step zooms by the same factor), snapping onto
 * Fit and Fill with a small tick. Says "Fit" / "Fill" when it's on one of them.
 */
@Composable
private fun ZoomSlider(
    zoom: () -> Float,
    fitZoom: Float,
    minZoom: Float,
    maxZoom: Float,
    cropCenter: () -> Offset,
    image: ImageBitmap,
    aspectRatio: Float,
    onZoomChange: (Float, Offset) -> Unit
) {
    val snapper = ZoomSnapper(rememberHaptics())
    val range = ln(maxZoom / minZoom).coerceAtLeast(0.0001f)
    val current = zoom()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        Text(
            stringResource(
                when (current) {
                    1f -> R.string.mode_fill
                    fitZoom -> R.string.mode_fit
                    else -> R.string.editor_zoom_label
                }
            ),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(48.dp)
        )
        Slider(
            value = (ln(current / minZoom) / range).coerceIn(0f, 1f),
            onValueChange = { t ->
                val newZoom = snapper.apply(minZoom * exp(t * range), current, fitZoom, minZoom, maxZoom)
                onZoomChange(newZoom, clampedCenter(image, aspectRatio, newZoom, cropCenter()))
            },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Speed slider (0.25x to 3x, in steps of 0.05) with a Reset button, and how fast the widget
 * will really flip with this speed and the FPS cap.
 */
@Composable
private fun SpeedPicker(speed: Float, frames: FrameSet, fpsCap: Int, enabled: Boolean, onChange: (Float) -> Unit) {
    val plan = remember(speed, frames, fpsCap) { Playback.plan(frames.frameCount, frames.intervalMs, speed, fpsCap) }
    val fps = (1000f / plan.intervalMs).roundToInt()
    // "1.25" or "1,25" depending on the phone's language.
    val speedText = remember(speed) {
        NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(speed)
    }
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxWidth()) {
        SliderLabel(stringResource(R.string.editor_speed), stringResource(R.string.editor_speed_value, speedText)) {
            AnimatedVisibility(visible = speed != 1f) {
                TextButton(onClick = { haptics.press(); onChange(1f) }, enabled = enabled) {
                    Text(stringResource(R.string.editor_speed_reset))
                }
            }
        }
        Slider(
            value = speed,
            onValueChange = {
                val new = ((it * 20).roundToInt() / 20f).coerceIn(WidgetStore.MIN_SPEED, WidgetStore.MAX_SPEED)
                // A faint tick for every 0.05x, a clearer one on 1x (the normal speed).
                if (new != speed) if (new == 1f) haptics.tick() else haptics.smallTick()
                onChange(new)
            },
            valueRange = WidgetStore.MIN_SPEED..WidgetStore.MAX_SPEED,
            enabled = enabled
        )
        Text(
            stringResource(R.string.editor_speed_fps, fps, fpsCap),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** The bottom bar: the Save button, or progress while preparing/saving. */
@Composable
private fun SaveBar(busy: Busy?, enabled: Boolean, label: String, onSave: () -> Unit, onCancel: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        // Only animate when switching between button and progress, not on every progress tick.
        AnimatedContent(
            targetState = busy,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentKey = { it?.javaClass },
            label = "save bar",
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                // On tablets and in landscape, the same readable width as the rest of the screen.
                .wrapContentWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) { state ->
            when (state) {
                null -> Button(
                    onClick = onSave,
                    enabled = enabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) { Text(label, style = MaterialTheme.typography.titleSmall) }

                Busy.OpeningVideo -> Progress(stringResource(R.string.progress_opening_video), 0, 0)
                is Busy.Preparing -> if (state.video) {
                    Progress(stringResource(R.string.progress_reading_video), state.done, state.total, onCancel)
                } else {
                    Progress(stringResource(R.string.progress_reading_file), state.done, state.total)
                }
                is Busy.Saving -> Progress(stringResource(R.string.progress_saving), state.done, state.total)
            }
        }
    }
}

@Composable
private fun Progress(text: String, done: Int, total: Int, onCancel: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
    ) {
        Column(verticalArrangement = Arrangement.Center, modifier = Modifier.weight(1f)) {
            Text(
                if (total == 0) text else stringResource(R.string.progress_count, text, done, total),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            if (total == 0) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            } else {
                LinearProgressIndicator(progress = { done / total.toFloat() }, modifier = Modifier.fillMaxWidth())
            }
        }
        if (onCancel != null) {
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onCancel) { Text(stringResource(R.string.progress_cancel)) }
        }
    }
}

/**
 * "Make the CD spin": a switch, and once it's on, one slider from slow to fast. Kept small on
 * purpose (it's a fun extra). [spin] = seconds per turn, null = off.
 */
@Composable
private fun SpinControls(spin: Float?, enabled: Boolean, onChange: (Float?) -> Unit) {
    val choices = com.octorice.opengifwidget.gif.Spin.SECONDS_PER_TURN
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RowIcon(R.drawable.ic_spin)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.editor_spin), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(
                checked = spin != null,
                onCheckedChange = { on -> haptics.toggle(on); onChange(if (on) com.octorice.opengifwidget.gif.Spin.DEFAULT_SECONDS_PER_TURN else null) },
                enabled = enabled
            )
        }
        AnimatedVisibility(visible = spin != null) {
            val current = spin ?: com.octorice.opengifwidget.gif.Spin.DEFAULT_SECONDS_PER_TURN
            val index = choices.indexOfFirst { it == current }.takeIf { it >= 0 }
                ?: choices.indices.minBy { kotlin.math.abs(choices[it] - current) }
            Column {
                SliderLabel(
                    stringResource(R.string.editor_spin_speed),
                    stringResource(R.string.editor_spin_speed_value, NumberFormat.getInstance().format(current))
                )
                Slider(
                    value = index.toFloat(),
                    onValueChange = {
                        val new = choices[it.roundToInt().coerceIn(0, choices.lastIndex)]
                        haptics.step(current, new)
                        onChange(new)
                    },
                    valueRange = 0f..choices.lastIndex.toFloat(),
                    steps = (choices.size - 2).coerceAtLeast(0),
                    enabled = enabled
                )
            }
        }
    }
}

/**
 * The shape tools, kept small: three chips, Pixel edges, Halftone edges (one edge style at a time)
 * and Reverse; they wrap onto a second line on narrow screens (room for "Brush" later).
 * With an edge style on, its three sizes show underneath.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ShapeTools(
    pixelOn: Boolean,
    halftoneOn: Boolean,
    size: PixelSize,
    reverse: Boolean,
    enabled: Boolean,
    onPixelOn: (Boolean) -> Unit,
    onHalftoneOn: (Boolean) -> Unit,
    onSize: (PixelSize) -> Unit,
    onReverse: (Boolean) -> Unit
) {
    val haptics = rememberHaptics()
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = pixelOn,
                onClick = { haptics.toggle(!pixelOn); onPixelOn(!pixelOn) },
                label = { Text(stringResource(R.string.editor_pixelify)) },
                // A tiny picture of the effect (the label already says it, so no description).
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_pixel_edges), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
                },
                enabled = enabled
            )
            FilterChip(
                selected = halftoneOn,
                onClick = { haptics.toggle(!halftoneOn); onHalftoneOn(!halftoneOn) },
                label = { Text(stringResource(R.string.editor_halftone)) },
                // A tiny picture of the effect (the label already says it, so no description).
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_halftone_edges), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
                },
                enabled = enabled
            )
            FilterChip(
                selected = reverse,
                onClick = { haptics.toggle(!reverse); onReverse(!reverse) },
                label = { Text(stringResource(R.string.editor_reverse)) },
                // A tiny picture of the effect (the label already says it, so no description).
                leadingIcon = {
                    Icon(painterResource(R.drawable.ic_reverse), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
                },
                enabled = enabled
            )
        }
        AnimatedVisibility(visible = pixelOn || halftoneOn) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                PixelSize.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = size == option,
                        onClick = { if (size != option) haptics.pick(); onSize(option) },
                        enabled = enabled,
                        shape = SegmentedButtonDefaults.itemShape(index, PixelSize.entries.size),
                        // A corner drawn with small / medium / big steps replaces the checkmark.
                        icon = {
                            Icon(
                                painterResource(
                                    when (option) {
                                        PixelSize.SMALL -> R.drawable.ic_size_small
                                        PixelSize.MEDIUM -> R.drawable.ic_size_medium
                                        PixelSize.CHONKY -> R.drawable.ic_size_chonky
                                    }
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                            )
                        }
                    ) { Text(stringResource(option.nameRes)) }
                }
            }
        }
    }
}
