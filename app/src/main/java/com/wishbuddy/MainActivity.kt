package com.wishbuddy

import android.content.Context
import android.content.Intent
import com.wishbuddy.data.buddy.EXTRA_BUDDY
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wishbuddy.data.repository.AppLanguage
import com.wishbuddy.data.repository.SettingsRepository
import com.wishbuddy.data.repository.ThemeChoice
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Locale
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.wishbuddy.core.designsystem.WishBuddyTheme
import com.wishbuddy.core.navigation.MainScreen
import com.wishbuddy.feature.SplashScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay

/** This context in the app's chosen language; shared by the app and its keyboard. */
fun Context.localised(): Context {
    // Read once, before any resources load; the file holds two short values.
    val language = runBlocking { SettingsRepository(applicationContext ?: this@localised).settings.first().language }
    if (language == AppLanguage.SYSTEM) return this
    val config = Configuration(resources.configuration)
    config.setLocale(Locale.forLanguageTag(language.tag))
    return createConfigurationContext(config)
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Set when a reminder notification opened the app. */
    private var openBuddy by mutableStateOf(0L)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openBuddy = intent.getLongExtra(EXTRA_BUDDY, 0)
    }

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.localised())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Only on a fresh start: a recreated activity would otherwise reopen the same reminder.
        if (savedInstanceState == null) openBuddy = intent.getLongExtra(EXTRA_BUDDY, 0)
        setContent {
            val settings by remember { SettingsRepository(applicationContext).settings }.collectAsStateWithLifecycle(null)
            val choice = settings?.theme ?: ThemeChoice.LIGHT
            val dark = if (choice == ThemeChoice.SYSTEM) isSystemInDarkTheme() else choice == ThemeChoice.DARK
            WishBuddyTheme(dark) {
                var splashDone by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (!splashDone) delay(SPLASH_MILLIS)
                    splashDone = true
                }
                // The splash art is dark at the top whatever the theme, so it needs light status icons.
                LaunchedEffect(splashDone, dark) {
                    // Status icons follow the app's theme, not the phone's; the splash is always dark.
                    val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    if (splashDone) enableEdgeToEdge(bars, bars)
                    else enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
                }
                Crossfade(splashDone, label = "splash") { done ->
                    if (done) MainScreen(openBuddy, { openBuddy = 0 }) else SplashScreen()
                }
            }
        }
    }

    private companion object {
        const val SPLASH_MILLIS = 1800L
    }
}
