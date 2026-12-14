package com.nijatva.launcher

import android.appwidget.AppWidgetHost
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.nijatva.launcher.data.LauncherState
import com.nijatva.launcher.ui.AppDrawer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.nijatva.launcher.ui.OnboardingScreen
import com.nijatva.launcher.ui.HomeScreen
import com.nijatva.launcher.ui.LocalIconRadius
import com.nijatva.launcher.ui.NijatvaTheme
import com.nijatva.launcher.ui.SearchScreen
import com.nijatva.launcher.ui.SettingsScreen
import com.nijatva.signature.SignatureTheme

private const val SCREEN_HOME = 0
private const val SCREEN_DRAWER = 1
private const val SCREEN_SEARCH = 2
private const val SCREEN_SETTINGS = 3

/** Any stable int will do; it only has to stay the same across restarts. */
private const val WIDGET_HOST_ID = 1024

/**
 * The home activity. It answers the HOME intent, so the system offers it as the default
 * home app; it also stays launchable from the app drawer.
 *
 * Every screen lives in this one activity: a launcher that spawns a second task when you
 * open its settings is a launcher that loses your place when you press Home.
 */
class MainActivity : ComponentActivity() {

    private lateinit var widgetHost: AppWidgetHost

    /** Bumped on every resume so the theme and the home-role check re-read the system. */
    private val epoch = mutableIntStateOf(0)

    /** Bumped on every HOME press while already running, so any screen returns home. */
    private val homeRequests = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(this, WIDGET_HOST_ID)
        val activity = this

        setContent {
            val context = LocalContext.current
            val state = remember { LauncherState(context.applicationContext) }
            var screen by rememberSaveable { mutableStateOf(SCREEN_HOME) }

            val tick = epoch.intValue
            val homeTick = homeRequests.intValue
            val dark = remember(tick) { SignatureTheme.isDark(activity) }
            val systemAccent = remember(tick) { SignatureTheme.accent(activity) }
            val accent = remember(tick, state.prefs.accentPalette) {
                val palette = com.nijatva.launcher.ui.AccentPalettes.forIndex(state.prefs.accentPalette)
                palette ?: systemAccent
            }
            val isDefaultHome = remember(tick) { state.isDefaultHome() }

            LaunchedEffect(Unit) { state.refresh() }

            // The status bar can be hidden while the launcher is in front, and comes back
            // the moment the user turns the switch off.
            // Rotation is the activity's own setting, so it is applied here rather than in
            // the theme. Portrait-only until the user asks otherwise.
            LaunchedEffect(state.prefs.allowRotation) {
                activity.requestedOrientation = if (state.prefs.allowRotation) {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER
                } else {
                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }

            LaunchedEffect(state.prefs.hideStatusBar) {
                val controller = androidx.core.view.WindowCompat.getInsetsController(
                    activity.window,
                    activity.window.decorView,
                )
                val bars = androidx.core.view.WindowInsetsCompat.Type.statusBars()
                if (state.prefs.hideStatusBar) controller.hide(bars) else controller.show(bars)
            }
            PackageChanges(onChange = { state.refresh() })
            LaunchedEffect(homeTick) { screen = SCREEN_HOME }
            BackHandler(enabled = screen != SCREEN_HOME) { screen = SCREEN_HOME }

            // The welcome screen sits in front of everything until it is dismissed.
            if (!state.prefs.onboarded) {
                val restore = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                                state.prefs.restore(it.readText())
                            }
                        }
                    }
                    state.prefs.setWelcomed(true)
                    if (uri != null) activity.recreate()
                }
                NijatvaTheme(dark = dark, accent = accent, taste = state.prefs.nijatvaTaste) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        OnboardingScreen(
                            onGetStarted = { state.prefs.setWelcomed(true) },
                            onRestore = { restore.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            onSkip = { state.prefs.setWelcomed(true) },
                        )
                    }
                }
                return@setContent
            }

            NijatvaTheme(dark = dark, accent = accent, taste = state.prefs.nijatvaTaste) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalIconRadius provides state.prefs.iconRadius,
                ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    // Home lets the wallpaper through, with a light tint so text stays readable.
                    color = if (screen == SCREEN_HOME || screen == SCREEN_DRAWER) {
                        MaterialTheme.colorScheme.background.copy(alpha = 0.25f)
                    } else {
                        MaterialTheme.colorScheme.background
                    },
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    when (screen) {
                        SCREEN_DRAWER -> AppDrawer(
                            state = state,
                            onBack = { screen = SCREEN_HOME },
                            onOpenSearch = { screen = SCREEN_SEARCH },
                        )

                        SCREEN_SEARCH -> SearchScreen(
                            state = state,
                            onBack = { screen = SCREEN_HOME },
                        )

                        SCREEN_SETTINGS -> SettingsScreen(
                            state = state,
                            widgetHost = widgetHost,
                            isDefaultHome = isDefaultHome,
                            onOpenHomeSettings = { context.startActivity(state.homeSettingsIntent()) },
                            onBack = { screen = SCREEN_HOME },
                        )

                        else -> HomeScreen(
                            state = state,
                            widgetHost = widgetHost,
                            isDefaultHome = isDefaultHome,
                            onOpenHomeSettings = { context.startActivity(state.homeSettingsIntent()) },
                            onOpenSettings = { screen = SCREEN_SETTINGS },
                            onOpenDrawer = { screen = SCREEN_DRAWER },
                            onOpenSearch = { screen = SCREEN_SEARCH },
                        )
                    }
                }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SignatureTheme.applyTo(this)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
        window.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT),
        )
        epoch.intValue++
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
    }

    override fun onStop() {
        widgetHost.stopListening()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            homeRequests.intValue++
        }
    }
}

/** Re-reads the app list when anything is installed, removed, replaced or changed. */
@Composable
private fun PackageChanges(onChange: () -> Unit) {
    val context = LocalContext.current
    val latest = rememberUpdatedState(onChange)
    DisposableEffect(context) {
        // LauncherApps reports changes in every profile, including the work profile.
        val launcherApps = context.getSystemService(LauncherApps::class.java)
        val callback = object : LauncherApps.Callback() {
            override fun onPackageAdded(packageName: String, user: UserHandle) = latest.value()
            override fun onPackageRemoved(packageName: String, user: UserHandle) = latest.value()
            override fun onPackageChanged(packageName: String, user: UserHandle) = latest.value()
            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = latest.value()

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean,
            ) = latest.value()
        }
        launcherApps?.registerCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { launcherApps?.unregisterCallback(callback) }
    }
}
