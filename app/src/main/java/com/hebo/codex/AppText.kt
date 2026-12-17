package com.hebo.codex

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.ServiceLoader

// Non-Compose producers (notifications, validation, protocol errors) also use app locales.
internal fun interface AppTextSource {
    fun resolve(@StringRes id: Int, args: Array<out Any?>): String
}

// Composables reading appText must also invalidate on an in-place language change.
internal var textSource: AppTextSource? by mutableStateOf(null)

private val standaloneSource by lazy { ServiceLoader.load(AppTextSource::class.java).first() }

internal fun appText(@StringRes id: Int, vararg args: Any?): String =
    (textSource ?: standaloneSource).resolve(id, args)
