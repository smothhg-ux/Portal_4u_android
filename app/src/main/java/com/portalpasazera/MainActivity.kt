package com.portalpasazera

import com.portalpasazera.ui.components.PortalBackground
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.portalpasazera.data.SettingsRepository
import com.portalpasazera.data.ThemeMode
import com.portalpasazera.ui.AppViewModel
import com.portalpasazera.ui.navigation.PortalApp
import com.portalpasazera.ui.theme.PortalPasazeraTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var settings: SettingsRepository

    /**
     * Applies the language chosen in Settings before any resource is inflated.
     */
    override fun attachBaseContext(newBase: Context) {
        // Runs before any UI is built, so a repeated Liquid Glass crash can
        // fall back to the classic design on this launch.
        super.attachBaseContext(SettingsRepository.localizedContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = SettingsRepository(this)
        enableEdgeToEdge()
        setContent {
            com.portalpasazera.ui.VisionRoot {
                val themeMode by settings.themeMode.collectAsStateWithLifecycle()
                val designStyle by settings.designStyle.collectAsStateWithLifecycle()
                val accent by settings.accent.collectAsStateWithLifecycle()
                val darkTheme = when (themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                }
                // Keep status/navigation bar icons in sync with the in-app theme,
                // not just the system one.
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                }
                PortalPasazeraTheme(darkTheme = darkTheme, dynamicColor = false, designStyle = designStyle, accent = accent) {
                    PortalBackground(modifier = Modifier.fillMaxSize()) {
                        // Single source of truth for default text/icon colors.
                        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
                            val viewModel: AppViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    AppViewModel(this@MainActivity.application, settings)
                                }
                            }
                        )
                            val language by settings.language.collectAsStateWithLifecycle()
                            val config = android.content.res.Configuration(androidx.compose.ui.platform.LocalConfiguration.current)
                            config.setLocale(java.util.Locale.forLanguageTag(language.tag))
                            val localized = androidx.compose.runtime.remember(config) { android.view.ContextThemeWrapper(this@MainActivity, 0).apply { applyOverrideConfiguration(config) } }
                            CompositionLocalProvider(
                                androidx.compose.ui.platform.LocalConfiguration provides config,
                                androidx.compose.ui.platform.LocalContext provides localized
                            ) {
                            PortalApp(widgetBoard = intent.getBooleanExtra("widget_board", false), viewModel = viewModel, settings = settings, widgetTripId = intent.getStringExtra("widget_trip_id"))
                            }
                        }
                    }
                }
            }
        }
        // Surviving the first seconds means the glass render path is healthy.
    }
}


