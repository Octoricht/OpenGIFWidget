package com.octorice.opengifwidget.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Picks "1 widget" / "2 widgets" with ENGLISH plural rules, whatever the phone's language.
 *
 * Android picks the plural form by the phone's language: Japanese, Chinese, Korean (and others)
 * only have one form, "other", so Compose's own `pluralStringResource` always showed the English
 * "other" text ("used by 1 widgets"). The app's text is English-only, so English rules are right.
 * Use this one everywhere instead of `androidx.compose.ui.res.pluralStringResource`.
 */
@Composable
fun pluralStringResource(@PluralsRes id: Int, count: Int, vararg formatArgs: Any): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val english = remember(context, configuration) { englishResources(context, configuration) }
    return if (formatArgs.isEmpty()) english.getQuantityString(id, count)
    else english.getQuantityString(id, count, *formatArgs)
}

private fun englishResources(context: Context, configuration: Configuration): Resources {
    val english = Configuration(configuration).apply { setLocale(Locale.ENGLISH) }
    return context.createConfigurationContext(english).resources
}
