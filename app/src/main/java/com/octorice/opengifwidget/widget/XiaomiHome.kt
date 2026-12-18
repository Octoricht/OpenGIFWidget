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

    private fun info(context: Context) = try {
        context.packageManager.getPackageInfo(PACKAGE, 0)
    } catch (_: PackageManager.NameNotFoundException) {
        null // not a Xiaomi phone
    }

    private fun version(context: Context): Long? = info(context)?.let { PackageInfoCompat.getLongVersionCode(it) }

    /**
     * True with HyperOS 4's rewritten home screen: version 8 or newer. Read two ways, so a build that numbers
     * itself differently (China ROMs have their own builds) still counts: the version code (8.01.02.9261 =
     * 801029261), or the first number of the version name ("RELEASE-8.01.02.9261-...").
     */
    fun isRewritten(context: Context): Boolean {
        val info = info(context) ?: return false
        if (PackageInfoCompat.getLongVersionCode(info) >= FIRST_REWRITTEN) return true
        val major = info.versionName?.let { Regex("""(\d+)\.""").find(it) }?.groupValues?.get(1)?.toIntOrNull()
        return major != null && major in 8..99
    }

    /**
     * True when HyperOS 4's stock home screen is the one in use (it could be installed while the person uses
     * another home screen app). It plays animated pictures by itself, so widgets there get one animated WebP
     * instead of a flipper (see WidgetAnimation): that also gets around [ignoresSpeed]'s 3-second flips.
     * Forgiving on purpose: when Android doesn't name one default home screen (none chosen yet), the stock one
     * counts, since that's what a Xiaomi shows then. Only another home screen app chosen as default says no.
     * (Never for older home screens: a plain picture view there would only show the first frame.)
     */
    fun playsAnimatedPictures(context: Context): Boolean {
        if (!isRewritten(context)) return false
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val current = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName ?: return true
        // "android" = the chooser: no default picked. Settings' FallbackHome only shows while the phone starts.
        return current == PACKAGE || current == "android" || current == "com.android.settings"
    }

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
