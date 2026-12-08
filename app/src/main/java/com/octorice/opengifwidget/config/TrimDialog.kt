package com.octorice.opengifwidget.config

import com.octorice.opengifwidget.ui.rememberHaptics
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.octorice.opengifwidget.ui.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.octorice.opengifwidget.R
import com.octorice.opengifwidget.gif.VideoInfo
import com.octorice.opengifwidget.gif.VideoSource
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.min

private const val MIN_CLIP_MS = 500L
private const val DEFAULT_CLIP_MS = 3_000L

/**
 * Picks which part of a video becomes the widget (up to 10 s), on one timeline like a phone
 * gallery's video trimmer ([ClipTimeline]). The preview plays the chosen clip in a loop and the
 * timeline's playhead follows it; while you drag, it stops and shows the exact frame you're on
 * (the first frame for the start handle or a moved clip, the last frame for the end handle).
 * [loadFrame] gives a still frame: the filmstrip's pictures, and the preview if this phone
 * can't play the video live.
 */
@Composable
fun TrimDialog(
    uri: Uri,
    info: VideoInfo,
    fpsCap: Int,
    maxClipMs: Long, // longest clip allowed (10 s, see DeviceTier)
    loadFrame: suspend (timeMs: Long, maxSidePx: Int) -> Bitmap?,
    onCancel: () -> Unit,
    onConfirm: (startMs: Long, lengthMs: Long) -> Unit
) {
    val haptics = rememberHaptics()
    val duration = info.durationMs
    val minLength = min(MIN_CLIP_MS, duration)
    val maxLength = min(maxClipMs, duration)
    var startMs by remember { mutableLongStateOf(0L) }
    // Starts at 3 s (the old limit: smooth and light); drag for up to [maxClipMs].
    var endMs by remember { mutableLongStateOf(minOf(DEFAULT_CLIP_MS, maxClipMs, duration)) }
    var dragging by remember { mutableStateOf<TrimDrag?>(null) }
    var playheadMs by remember { mutableStateOf<Long?>(null) }
    // The frame to hold while dragging; slightly before the end so it's a real picture.
    val scrubMs = when (dragging) {
        TrimDrag.START, TrimDrag.MOVE -> startMs
        TrimDrag.END -> (endMs - 1).coerceAtLeast(startMs)
        null -> null
    }

    Dialog(onDismissRequest = onCancel) {
        Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(vertical = 24.dp)) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    // Only this part scrolls when the screen is short (e.g. landscape): the buttons
                    // under it always stay in view.
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp)
                ) {
                    Text(stringResource(R.string.trim_title), style = MaterialTheme.typography.headlineSmall)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .aspectRatio(info.width / info.height.toFloat(), matchHeightConstraintsFirst = info.height > info.width)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black)
                    ) {
                        ClipPreview(
                            uri = uri,
                            startMs = startMs,
                            endMs = endMs,
                            scrubMs = scrubMs,
                            fallbackFrame = { timeMs -> loadFrame(timeMs, 720) },
                            modifier = Modifier.fillMaxSize(),
                            onPosition = { playheadMs = it }
                        )
                        // While dragging, say which end of the clip this frame is.
                        dragging?.let { which ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.6f),
                                contentColor = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    stringResource(if (which == TrimDrag.END) R.string.trim_last_frame else R.string.trim_first_frame),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    ClipTimeline(
                        durationMs = duration,
                        startMs = startMs,
                        endMs = endMs,
                        minLengthMs = minLength,
                        maxLengthMs = maxLength,
                        playheadMs = if (dragging == null) playheadMs else null,
                        fps = fpsCap,
                        loadThumbnail = loadFrame,
                        onChange = { newStart, newEnd, drag ->
                            startMs = newStart
                            endMs = newEnd
                            dragging = drag
                        },
                        onDragEnd = { dragging = null }, // let go: play the clip again
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    val lengthMs = endMs - startMs
                    val frames = VideoSource.frameCount(lengthMs, fpsCap)
                    Text(
                        pluralStringResource(R.plurals.trim_clip_length, frames, formatSeconds(lengthMs), frames),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.End,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 12.dp)
                ) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.trim_cancel)) }
                    Button(onClick = {
                        haptics.confirm()
                        onConfirm(startMs, (endMs - startMs).coerceIn(minLength, maxLength))
                    }) { Text(stringResource(R.string.trim_use)) }
                }
            }
        }
    }
}

/** "1:05.3" (minutes:seconds.tenths), in the phone's number format. */
internal fun formatClipTime(ms: Long): String {
    val minutes = ms / 60_000
    val seconds = (ms % 60_000) / 1000.0
    val format = NumberFormat.getNumberInstance().apply {
        minimumIntegerDigits = 2
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return String.format(Locale.getDefault(), "%d:%s", minutes, format.format(seconds))
}

/** "4.0" (seconds), in the phone's number format. */
private fun formatSeconds(ms: Long): String {
    val format = NumberFormat.getNumberInstance().apply {
        minimumFractionDigits = 1
        maximumFractionDigits = 1
    }
    return format.format(ms / 1000.0)
}
