package com.octorice.opengifwidget.data

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import androidx.core.content.edit
import com.octorice.opengifwidget.R
import java.util.Locale

/**
 * The languages the app is translated into, and which one the user chose.
 *
 * Android 13+ has its own language setting for each app (phone Settings > Apps > Language). The app
 * reads and changes THAT setting, so the phone's page and the app's own Language row always agree,
 * and Android applies it everywhere by itself. Older phones have no such setting: the choice is
 * saved in the app, and [wrap] gives the screens and widgets texts in that language.
 *
 * Adding a language: a `values-xx/strings.xml` (with its own `language_tag`), one entry here, and its
 * name in `strings.xml`. The phone's own list is made from the `values-xx` folders when building.
 */
enum class AppLanguage(val tag: String, @StringRes val nameRes: Int) {
    ENGLISH("en", R.string.language_name_en),
    CHINESE_SIMPLIFIED("zh-CN", R.string.language_name_zh_cn);

    companion object {
        private const val KEY = "language"

        private fun prefs(context: Context) = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

        /** The chosen language, or null to follow the phone's language. */
        fun chosen(context: Context): AppLanguage? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
                if (locales.isEmpty) return null
                // The phone may write it a bit differently ("zh-Hans-CN"), so compare the language only.
                return entries.firstOrNull { Locale.forLanguageTag(it.tag).language == locales[0].language }
            }
            val saved = prefs(context).getString(KEY, null)
            return entries.firstOrNull { it.tag == saved }
        }

        /**
         * Changes the app's language (null = follow the phone). On Android 13+ the open screens restart
         * by themselves; on older phones the caller restarts its own screen.
         */
        fun choose(context: Context, language: AppLanguage?) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getSystemService(LocaleManager::class.java).applicationLocales =
                    if (language == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
            } else {
                prefs(context).edit { if (language == null) remove(KEY) else putString(KEY, language.tag) }
            }
        }

        /** Only the language to change, for phones older than Android 13 (null = nothing to change). */
        fun override(context: Context): Configuration? {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return null
            val language = chosen(context) ?: return null
            return Configuration().apply {
                fontScale = 0f // "not set": a new Configuration would reset the user's text size to normal
                setLocale(Locale.forLanguageTag(language.tag))
            }
        }

        /** [context] with texts in the chosen language, for code outside the screens (the widgets). */
        fun wrap(context: Context): Context = override(context)?.let { context.createConfigurationContext(it) } ?: context
    }
}
