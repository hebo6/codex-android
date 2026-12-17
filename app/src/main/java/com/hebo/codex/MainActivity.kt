package com.hebo.codex

import android.Manifest
import android.content.Intent
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.ContextCompat
import com.hebo.codex.ui.CodexApp
import com.hebo.codex.ui.theme.CodexTheme
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow

class MainActivity : AppCompatActivity() {
    private val displayConfig = mutableStateOf(Configuration())
    private val notificationTargets = Channel<ConversationTarget>(Channel.BUFFERED)
    private val notificationTargetFlow = notificationTargets.receiveAsFlow()
    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Preserve explicit choices on upgrade. AppCompat persists the first concrete
        // locale on older Android versions and delegates to the platform on API 33+.
        if (AppCompatDelegate.getApplicationLocales().isEmpty) {
            val tag = initialLanguage(resources.configuration.locales[0].language)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
        updateDisplayConfiguration()
        if (savedInstanceState == null) intent.conversationTarget()?.let(notificationTargets::trySend)
        val container = (application as CodexApplication).container
        setContent {
            // AppCompat can notify the Activity directly, bypassing Compose's view callback.
            CompositionLocalProvider(LocalConfiguration provides displayConfig.value) {
                CodexTheme {
                    CodexApp(
                        repository = container.repository,
                        draftRepository = container.draftRepository,
                        queueWithdrawalCoordinator = container.queueWithdrawalCoordinator,
                        quickPhraseRepository = container.quickPhraseRepository,
                        notificationTargets = notificationTargetFlow,
                    )
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateDisplayConfiguration()
    }

    private fun updateDisplayConfiguration() {
        displayConfig.value = Configuration(resources.configuration)
        val localized = applicationContext.createConfigurationContext(resources.configuration)
        textSource = AppTextSource { id, args -> localized.getString(id, *args) }
        enableEdgeToEdge()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.conversationTarget()?.let(notificationTargets::trySend)
    }

    override fun onStart() {
        super.onStart()
        (application as CodexApplication).container.notifications.setAppInForeground(true)
    }

    override fun onStop() {
        (application as CodexApplication).container.notifications.setAppInForeground(false)
        super.onStop()
    }
}

private fun Intent.conversationTarget(): ConversationTarget? {
    val serverId = getStringExtra(ConversationNotificationController.EXTRA_SERVER_ID) ?: return null
    val threadId = getStringExtra(ConversationNotificationController.EXTRA_THREAD_ID) ?: return null
    return ConversationTarget(serverId, threadId)
}
