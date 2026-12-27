package com.octorice.opengifwidget.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.octorice.opengifwidget.R
import java.util.Locale

/**
 * Picks "1 widget" / "2 widgets" with the plural rules of the language the app is SHOWN in.
 *
 * Android uses the phone's language for this. On a phone in a language the app doesn't have (Japanese),
 * the text is English but the rules are Japanese, which only know one form: "used by 1 widgets".
 * So each translation says which language it is (`language_tag`), and the rules follow that.
 * Use this one everywhere instead of `androidx.compose.ui.res.pluralStringResource`.
 */
@Composable
fun pluralStringResource(@PluralsRes id: Int, count: Int, vararg formatArgs: Any): String {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val tag = stringResource(R.string.language_tag)
    val texts = remember(context, configuration, tag) { resourcesIn(tag, context, configuration) }
    return if (formatArgs.isEmpty()) texts.getQuantityString(id, count)
    else texts.getQuantityString(id, count, *formatArgs)
}

private fun resourcesIn(tag: String, context: Context, configuration: Configuration): Resources {
    val shown = Configuration(configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
    return context.createConfigurationContext(shown).resources
}
