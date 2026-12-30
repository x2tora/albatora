package com.albatora.app

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.albatora.app.model.ThemeOption
import com.albatora.app.ui.screens.MainScaffoldScreen
import com.albatora.app.ui.theme.AlbaIrisApp
import com.albatora.app.util.AppLocaleHelper
import com.albatora.app.viewmodel.AlbaToraViewModel
import com.albatora.app.widget.AlbaToraWidgetUpdater

class MainActivity : ComponentActivity() {
    private var launchActionNonce by mutableIntStateOf(0)
    private var launchTargetTab by mutableIntStateOf(0)
    private var launchOpenStopwatch by mutableStateOf(false)
    private var currentEffectiveDark: Boolean = false

    private fun applySystemBarAppearance(dark: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else mask, mask)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBarAppearance(currentEffectiveDark)
        }
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val splashDeadlineMs = SystemClock.elapsedRealtime() + if (savedInstanceState == null) 450L else 0L
        splashScreen.setKeepOnScreenCondition {
            SystemClock.elapsedRealtime() < splashDeadlineMs
        }
        splashScreen.setOnExitAnimationListener { splashViewProvider ->
            val interpolator = DecelerateInterpolator(1.6f)
            val containerFade = ObjectAnimator.ofFloat(splashViewProvider.view, View.ALPHA, 1f, 0f).apply {
                duration = 280L
                this.interpolator = interpolator
            }
            val animators = mutableListOf<android.animation.Animator>(containerFade)
            runCatching { splashViewProvider.iconView }.getOrNull()?.let { icon ->
                animators += ObjectAnimator.ofFloat(icon, View.SCALE_X, 1f, 1.06f).apply {
                    duration = 280L
                    this.interpolator = interpolator
                }
                animators += ObjectAnimator.ofFloat(icon, View.SCALE_Y, 1f, 1.06f).apply {
                    duration = 280L
                    this.interpolator = interpolator
                }
            }
            AnimatorSet().apply {
                playTogether(animators)
                doOnEnd {
                    splashViewProvider.remove()
                    applySystemBarAppearance(currentEffectiveDark)
                    window.decorView.post { applySystemBarAppearance(currentEffectiveDark) }
                }
                start()
            }
        }
        enableEdgeToEdge()
        handleWidgetIntent(intent)

        setContent {
            val viewModel: AlbaToraViewModel = viewModel()
            val state by viewModel.state.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, viewModel) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_START -> viewModel.setForeground(true)
                        Lifecycle.Event.ON_RESUME -> viewModel.refreshTodayIfChanged()
                        Lifecycle.Event.ON_STOP -> viewModel.setForeground(false)
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = when (state.settings.themeOption) {
                ThemeOption.SYSTEM -> systemDark
                ThemeOption.LIGHT -> false
                ThemeOption.DARK -> true
            }

            LaunchedEffect(effectiveDark) {
                currentEffectiveDark = effectiveDark
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (effectiveDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    }
                )
                applySystemBarAppearance(effectiveDark)
                window.decorView.post { applySystemBarAppearance(effectiveDark) }
            }

            AlbaIrisApp(
                themeOption = state.settings.themeOption,
                amoledBlack = state.settings.amoledBlackEnabled,
                wideDualLayoutEnabled = state.settings.wideDualLayoutEnabled
            ) {
                MainScaffoldScreen(
                    viewModel = viewModel,
                    launchActionNonce = launchActionNonce,
                    launchTargetTab = launchTargetTab,
                    launchOpenStopwatch = launchOpenStopwatch
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_SHORTCUT_CLOCK_IN -> {
                launchTargetTab = 0
                launchOpenStopwatch = true
                launchActionNonce++
                return
            }
            ACTION_SHORTCUT_CALENDAR -> {
                launchTargetTab = 1
                launchOpenStopwatch = false
                launchActionNonce++
                return
            }
            ACTION_SHORTCUT_RECORDS -> {
                launchTargetTab = 2
                launchOpenStopwatch = false
                launchActionNonce++
                return
            }
        }
        val hasTab = intent.hasExtra(AlbaToraWidgetUpdater.EXTRA_OPEN_TAB)
        val hasStopwatch = intent.getBooleanExtra(AlbaToraWidgetUpdater.EXTRA_OPEN_STOPWATCH, false)
        if (hasTab || hasStopwatch) {
            val rawTab = intent.getIntExtra(AlbaToraWidgetUpdater.EXTRA_OPEN_TAB, 0)
            launchTargetTab = rawTab.coerceIn(0, 3)
            launchOpenStopwatch = hasStopwatch
            launchActionNonce++
        }
    }

    companion object {
        const val ACTION_SHORTCUT_CLOCK_IN = "com.albatora.app.SHORTCUT_CLOCK_IN"
        const val ACTION_SHORTCUT_CALENDAR = "com.albatora.app.SHORTCUT_CALENDAR"
        const val ACTION_SHORTCUT_RECORDS = "com.albatora.app.SHORTCUT_RECORDS"
    }
}
