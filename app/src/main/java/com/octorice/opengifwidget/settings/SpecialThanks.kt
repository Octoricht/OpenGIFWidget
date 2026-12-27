package com.octorice.opengifwidget.settings

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.octorice.opengifwidget.R
import kotlinx.coroutines.delay

/** "Special thanks" in About: a dancing kaomoji, then one tile per person who helped (add the next ones here). */
@Composable
internal fun SpecialThanks() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        DancingKaomoji()
        Text(
            stringResource(R.string.about_special_thanks),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        ThanksTile(
            icon = R.drawable.ic_language,
            name = stringResource(R.string.about_credit_zh_cn_name),
            what = stringResource(R.string.about_credit_zh_cn),
            github = stringResource(R.string.about_credit_zh_cn_github)
        )
    }
}

/** One person: who, what they did, and their GitHub name. Tapping it opens their profile in the browser. */
@Composable
private fun ThanksTile(icon: Int, name: String, what: String, github: String) {
    val uriHandler = LocalUriHandler.current
    val url = stringResource(R.string.about_github_profile_url, github)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .clickable {
                    try {
                        uriHandler.openUri(url)
                    } catch (_: Exception) {
                        // No browser on this phone: nothing to open the link with.
                    }
                }
                .padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(
                    painterResource(icon),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    what,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.about_on_github, github),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

// The dance: one pose per beat, with the stars on each side. All three lists have the same length.
// Only plain characters: ＾ and ▽ spread apart in Chinese, and ┌ ┘ are too thin on some phones.
private val DANCER = listOf("(〜・o・)〜", "〜(・o・〜)", "(〜・o・)〜", "〜(・o・〜)", "ヽ(^o^)ノ", "\\(^o^)/")
private val STARS_LEFT = listOf("✧ ⋆", "⋆ ✦", "✧ ⋆", "⋆ ✦", "☆ ✧", "✦ ⋆")
private val STARS_RIGHT = listOf("⋆ ✦", "✧ ⋆", "⋆ ✦", "✧ ⋆", "✧ ☆", "⋆ ✦")
private const val HOP = 4 // the pose with its arms up is a little jump
private const val BEAT_MS = 420L

/**
 * A little text dancer with twinkling stars. Only decoration: screen readers skip it.
 * Every pose is laid out once, on top of the others, and a beat only changes which one is visible:
 * nothing is measured again, so nothing around it can move.
 */
@Composable
private fun DancingKaomoji() {
    val context = LocalContext.current
    // "Remove animations" in the phone's accessibility settings: it stands still, arms up.
    val still = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var beat by remember { mutableIntStateOf(if (still) HOP else 0) }
    if (!still) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(BEAT_MS)
                // Waits for a screen refresh, so the dance pauses while the app isn't on screen.
                withFrameMillis { beat = (beat + 1) % DANCER.size }
            }
        }
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.clearAndSetSemantics {}
    ) {
        val stars = MaterialTheme.colorScheme.tertiary
        Poses(STARS_LEFT, { beat }, MaterialTheme.typography.titleMedium, stars)
        Poses(
            DANCER, { beat }, MaterialTheme.typography.headlineSmall, MaterialTheme.colorScheme.primary,
            Modifier.graphicsLayer { translationY = if (beat == HOP && !still) -5.dp.toPx() else 0f }
        )
        Poses(STARS_RIGHT, { beat }, MaterialTheme.typography.titleMedium, stars)
    }
}

/** All [poses] stacked in one place, only the one for the current beat visible. */
@Composable
private fun Poses(poses: List<String>, beat: () -> Int, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        poses.forEachIndexed { index, pose ->
            Text(
                pose,
                style = style,
                color = color,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer { alpha = if (beat() == index) 1f else 0f }
            )
        }
    }
}
