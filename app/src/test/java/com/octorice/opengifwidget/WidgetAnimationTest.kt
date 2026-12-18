package com.octorice.opengifwidget

import com.octorice.opengifwidget.widget.WidgetAnimation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.ceil

class WidgetAnimationTest {

    private val refresh = 1000.0 / 60

    /** What HyperOS 4's home screen really shows: whole refreshes, rounded up. */
    private fun shownMs(durations: List<Int>) = durations.sumOf { ceil(it / refresh) * refresh }

    @Test
    fun loopKeepsItsRealLength() {
        for ((count, interval) in listOf(68 to 34, 30 to 33, 21 to 74, 26 to 100, 45 to 51, 5 to 5000)) {
            val durations = WidgetAnimation.durations(count, interval)
            assertEquals(count, durations.size)
            val real = count * interval
            // Within one refresh of the real loop, however long it is.
            assertTrue("$count x $interval ms: ${shownMs(durations)} vs $real", abs(shownMs(durations) - real) <= refresh)
        }
    }

    @Test
    fun everyFrameLeavesRoomForTheWobble() {
        for (d in WidgetAnimation.durations(68, 34)) {
            val ticks = ceil(d / refresh)
            // At least 3 ms under the refresh it should end on, so a slightly short refresh never adds one.
            assertTrue("$d ms", ticks * refresh - d >= 3)
        }
    }
}
