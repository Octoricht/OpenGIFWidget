package com.octorice.opengifwidget.widget

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri

/**
 * HyperOS 4's home screen app ("System launcher", version 8). Xiaomi rewrote it: it no longer uses
 * Android's own widget views but copies of them, which behave a little differently. Measured on a
 * Xiaomi 2602EPTC0G (HyperOS 4.0.6, December 2026):
 * - Versions before [FIRST_WITH_SPEED] ignore a widget's speed: every GIF and slideshow changes picture
 *   once every 3 seconds. Nothing we send fixes it; updating the home screen app does.
 * - A flipper inside another view keeps its first speed when the widget is redrawn, and a flipper with a
 *   single child never plays its "in" animation (see GifWidgetProvider.addSpinningDisc).
 * - Resizing is behind "Adjust size", and never pushes icons out of the way (see ui/ResizeHelp).
 */
object XiaomiHome {
    private const val PACKAGE = "com.miui.home" // also declared in the manifest's <queries>
    private const val FIRST_REWRITTEN = 800_000_000L // 8.0; HyperOS 3 and older have 4.x to 6.x
    private const val FIRST_WITH_SPEED = 801_029_261L // 8.01.02.9261; 8.01.02.9248 still ignored it

    private fun version(context: Context): Long? = try {
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(PACKAGE, 0))
    } catch (_: PackageManager.NameNotFoundException) {
        null // not a Xiaomi phone
    }

    /** True with HyperOS 4's rewritten home screen. */
    fun isRewritten(context: Context): Boolean = version(context).let { it != null && it >= FIRST_REWRITTEN }

    /** True while this phone's home screen ignores the speed of widgets: it needs an update. */
    fun ignoresSpeed(context: Context): Boolean =
        version(context).let { it != null && it >= FIRST_REWRITTEN && it < FIRST_WITH_SPEED }

    /**
     * Opens the home screen app's own page in GetApps, Xiaomi's app store, where its update is. Always send
     * people there with this: searching GetApps for "System launcher" only finds other companies' launchers.
     * False if the store isn't on this phone.
     */
    fun openUpdatePage(context: Context): Boolean {
        // GetApps has one package name outside China and another inside.
        for (store in listOf("com.xiaomi.mipicks", "com.xiaomi.market")) {
            val page = Intent(Intent.ACTION_VIEW, "mimarket://details?id=$PACKAGE".toUri())
                .setPackage(store)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(page)
                return true
            } catch (_: ActivityNotFoundException) {
                // Not this one: try the next.
            }
        }
        return false
    }
}
