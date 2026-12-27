package com.octorice.opengifwidget.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.octorice.opengifwidget.data.AppLanguage

/**
 * A screen in the language chosen in Settings. Android 13+ does this by itself; this is for older
 * phones (see [AppLanguage]). Every screen of the app extends it.
 */
abstract class LocalizedActivity : ComponentActivity() {

    private var shownLanguage: AppLanguage? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        AppLanguage.override(newBase)?.let { applyOverrideConfiguration(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownLanguage = AppLanguage.chosen(this)
    }

    override fun onStart() {
        super.onStart()
        // The language was changed in Settings while this screen waited behind it.
        // (On Android 13+ the system has already restarted the screen by now.)
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU &&
            shownLanguage != AppLanguage.chosen(this)
        ) recreate()
    }
}
