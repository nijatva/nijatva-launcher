package com.nijatva.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.core.content.ContextCompat
import com.nijatva.launcher.data.LauncherState
import com.nijatva.launcher.ui.HomeScreen
import com.nijatva.launcher.ui.NijatvaTheme
import com.nijatva.launcher.ui.SettingsScreen
import com.nijatva.signature.SignatureTheme

private const val SCREEN_HOME = 0
private const val SCREEN_SETTINGS = 1

/**
 * The home activity. It answers the HOME intent, so the system offers it as the default
 * home app; it also stays launchable from the app drawer.
 *
 * Everything lives in one activity: a launcher that spawns a second task when you open
 * its settings is a launcher that loses your place when you press Home.
 */
class MainActivity : ComponentActivity() {

    /** Bumped on every resume so the theme and the home-role check re-read the system. */
    private val epoch = mutableIntStateOf(0)

    /** Bumped on every HOME press while already running, so the settings screen closes. */
    private val homeRequests = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activity = this
        setContent {
            val context = LocalContext.current
            val state = remember { LauncherState(context.applicationContext) }
            var screen by rememberSaveable { mutableStateOf(SCREEN_HOME) }

            val tick = epoch.intValue
            val homeTick = homeRequests.intValue
            val dark = remember(tick) { SignatureTheme.isDark(activity) }
            val accent = remember(tick) { SignatureTheme.accent(activity) }
            val isDefaultHome = remember(tick) { state.isDefaultHome() }

            LaunchedEffect(Unit) { state.refresh() }
            PackageChanges(onChange = { state.refresh() })
            LaunchedEffect(homeTick) { screen = SCREEN_HOME }
            BackHandler(enabled = screen != SCREEN_HOME) { screen = SCREEN_HOME }

            NijatvaTheme(dark = dark, accent = accent) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    if (screen == SCREEN_SETTINGS) {
                        SettingsScreen(
                            state = state,
                            isDefaultHome = isDefaultHome,
                            onOpenHomeSettings = { context.startActivity(state.homeSettingsIntent()) },
                            onBack = { screen = SCREEN_HOME },
                        )
                    } else {
                        HomeScreen(
                            state = state,
                            isDefaultHome = isDefaultHome,
                            onOpenHomeSettings = { context.startActivity(state.homeSettingsIntent()) },
                            onOpenSettings = { screen = SCREEN_SETTINGS },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        SignatureTheme.applyTo(this)
        epoch.intValue++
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
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                latest.value()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }
}
