package com.hebo.codex

import android.app.Application
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate

class CodexApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val settings = getSharedPreferences("appearance", MODE_PRIVATE)
        val savedMode = settings.getInt("mode", AppCompatDelegate.MODE_NIGHT_UNSPECIFIED)
        val mode = initialNightMode(savedMode, resources.configuration.uiMode)
        if (savedMode != mode) settings.edit().putInt("mode", mode).apply()
        AppCompatDelegate.setDefaultNightMode(mode)
        textSource = AppTextSource { id, args ->
            androidx.core.content.ContextCompat.getContextForLanguage(this).getString(id, *args)
        }
    }

    val container: AppContainer by lazy(LazyThreadSafetyMode.NONE) { AppContainer(this) }
}


internal fun initialNightMode(saved: Int, uiMode: Int): Int = when (saved) {
    AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.MODE_NIGHT_YES -> saved
    else -> if (uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) {
        AppCompatDelegate.MODE_NIGHT_YES
    } else {
        AppCompatDelegate.MODE_NIGHT_NO
    }
}

internal fun initialLanguage(language: String): String = if (language == "zh") "zh-CN" else "en"
