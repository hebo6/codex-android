package com.hebo.codex

import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayPreferenceTest {
    @Test fun supportedLanguageOnFirstLaunch() {
        assertEquals("zh-CN", initialLanguage("zh"))
        assertEquals("en", initialLanguage("en"))
        assertEquals("en", initialLanguage("fr"))
    }

    @Test fun firstLaunchAndUpgradeFreezeCurrentSystemMode() {
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES,
            initialNightMode(AppCompatDelegate.MODE_NIGHT_UNSPECIFIED, Configuration.UI_MODE_NIGHT_YES or 1))
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO,
            initialNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM, Configuration.UI_MODE_NIGHT_NO))
    }

    @Test fun savedModeTakesPriorityOverSystem() {
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO,
            initialNightMode(AppCompatDelegate.MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES))
        assertEquals(AppCompatDelegate.MODE_NIGHT_YES,
            initialNightMode(AppCompatDelegate.MODE_NIGHT_YES, Configuration.UI_MODE_NIGHT_NO))
    }
}
