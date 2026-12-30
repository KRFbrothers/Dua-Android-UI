package ai.duagenai.design.nav

import ai.duagenai.design.DuaGenAIApplication
import ai.duagenai.design.core.auth.TokenStore
import ai.duagenai.design.core.designsystem.DuaGenAITheme
import ai.duagenai.design.core.di.appSettingsStore
import ai.duagenai.design.core.model.ThemeMode
import ai.duagenai.design.core.notifications.DuaNotificationManager
import ai.duagenai.design.core.notifications.NotificationSyncWorker
import ai.duagenai.design.core.ui.RequestNotificationPermissionOnOpen
import ai.duagenai.design.core.ui.rememberNotificationPermission
import ai.duagenai.design.feature.onboarding.ui.OnboardingScreen
import ai.duagenai.design.feature.onboarding.ui.SplashContent
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The app's single launcher activity.
 *
 * It lives in its own file, next to [DuaGenAINavHost], because it is the entry
 * point `AndroidManifest.xml` names (`.nav.MainActivity`) — a launcher class
 * buried at the bottom of a 550-line nav file is not findable by anyone
 * searching for it.
 *
 * `enableEdgeToEdge()` is called before `setContent` so each screen's canvas
 * draws behind the transparent status bar, and [DuaGenAITheme] sets
 * `isAppearanceLightStatusBars = !darkTheme` for the icon colour.
 */
class MainActivity : ComponentActivity() {
    private var pendingNavTarget by mutableStateOf<DuaNavKey?>(null)
    private var notificationNavConsumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Restore the saved sign-in and keep it in sync (survives restarts).
        TokenStore.persistTo(applicationContext)
        notificationNavConsumed = savedInstanceState?.getBoolean(KEY_NOTIFICATION_NAV_CONSUMED) ?: false
        if (!notificationNavConsumed) {
            pendingNavTarget = DuaNotificationManager.parseNotificationNavKey(intent)
        }
        // Schedule periodic notification sync safely (WorkManager may not be initialized in tests).
        runCatching { NotificationSyncWorker.schedule(applicationContext) }
        var keepSplashOnScreen = true
        splashScreen.setKeepOnScreenCondition { keepSplashOnScreen }
        setContent {
            val context = LocalContext.current
            val appContainer =
                remember(context) {
                    (context.applicationContext as? DuaGenAIApplication)?.containerOrNull
                }
            val settings =
                remember(context, appContainer) {
                    appContainer?.settingsStore ?: context.appSettingsStore()
                }
            val lifecycleOwner = LocalLifecycleOwner.current
            LaunchedEffect(appContainer, lifecycleOwner) {
                val container = appContainer ?: return@LaunchedEffect
                var wentToBackground = false
                try {
                    lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        if (wentToBackground) {
                            wentToBackground = false
                            container.notifyForegroundResume()
                        }
                        try {
                            TokenStore.authState.collect { auth ->
                                container.syncRealtimeConnection(auth.token)
                            }
                        } finally {
                            wentToBackground = true
                            withContext(NonCancellable) {
                                container.syncRealtimeConnection(null)
                            }
                        }
                    }
                } finally {
                    withContext(NonCancellable) {
                        container.syncRealtimeConnection(null)
                    }
                }
            }
            val themeMode by settings.themeMode.collectAsStateWithLifecycle(ThemeMode.System)
            val isDark =
                when (themeMode) {
                    ThemeMode.Light -> false
                    ThemeMode.Dark -> true
                    ThemeMode.System -> isSystemInDarkTheme()
                }
            // The first-run tour shows once, before the app, until it is
            // finished or skipped. Keep the native splash up while DataStore
            // loads so returning users never see a blank frame flash.
            val onboardingDone by settings.onboardingDone.collectAsStateWithLifecycle(initialValue = null)
            val sessionKey by TokenStore.sessionKey.collectAsStateWithLifecycle()
            keepSplashOnScreen = onboardingDone == null
            val scope = rememberCoroutineScope()
            // The system splash can show only an icon. Follow it with a short
            // branded screen carrying the title and tagline, once per launch.
            var showSplash by rememberSaveable { mutableStateOf(true) }
            val settingsLoaded = onboardingDone != null
            LaunchedEffect(settingsLoaded) {
                if (settingsLoaded && showSplash) {
                    delay(SPLASH_DURATION_MS)
                    showSplash = false
                }
            }
            DuaGenAITheme(darkTheme = isDark) {
                if (showSplash) {
                    SplashContent()
                } else {
                    when (onboardingDone) {
                        null -> {
                            Unit
                        }

                        false -> {
                            OnboardingScreen(
                                isSignedIn = sessionKey != null,
                                onDone = { scope.launch { settings.setOnboardingDone() } },
                                onSignIn = {
                                    pendingNavTarget = DuaNavKey.Login
                                    scope.launch { settings.setOnboardingDone() }
                                },
                            )
                        }

                        true -> {
                            // Android 13+ gates notifications behind a runtime permission, and
                            // the switches default to ON: `defaultNotificationState` has Push
                            // and TaskUpdates true, so a fresh install shows them enabled while
                            // the system drops every notification. Asking after onboarding
                            // completes avoids showing a system dialog over the splash screen
                            // or OnboardingScreen while still reaching users who never visit
                            // Settings. The hook is a no-op below API 33 and asks at most once
                            // per process.
                            val notificationPermission = rememberNotificationPermission()
                            RequestNotificationPermissionOnOpen(notificationPermission)
                            DuaGenAINavHost(
                                pendingNavTarget = pendingNavTarget,
                                onConsumeNavTarget = {
                                    pendingNavTarget = null
                                    notificationNavConsumed = true
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_NOTIFICATION_NAV_CONSUMED, notificationNavConsumed)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationNavConsumed = false
        DuaNotificationManager.parseNotificationNavKey(intent)?.let { target ->
            pendingNavTarget = target
        }
    }

    companion object {
        private const val SPLASH_DURATION_MS = 1500L
        private const val KEY_NOTIFICATION_NAV_CONSUMED = "notification_nav_consumed"
    }
}
