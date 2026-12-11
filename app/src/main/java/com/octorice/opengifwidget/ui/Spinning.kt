package com.octorice.opengifwidget.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Turns this round and round, one turn every [turnMs] (null = still). The shape around it stays put. */
@Composable
internal fun Modifier.spinning(turnMs: Int?): Modifier {
    if (turnMs == null) return this
    val angle = key(turnMs) {
        rememberInfiniteTransition(label = "spin").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(turnMs, easing = LinearEasing)),
            label = "spin"
        )
    }
    return this.graphicsLayer { rotationZ = angle.value }
}
