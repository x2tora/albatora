package com.albatora.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowInsetsController
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.model.ThemeOption
import com.albatora.app.ui.screens.WidgetStudioScreen
import com.albatora.app.ui.theme.AlbaGlassToastHost
import com.albatora.app.ui.theme.AlbaIrisApp
import com.albatora.app.ui.theme.rememberAlbaToastState

class WidgetConfigureActivity : ComponentActivity() {
    private var currentEffectiveDark: Boolean = false

    private fun applySystemBarAppearance(dark: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (dark) 0 else mask, mask)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBarAppearance(currentEffectiveDark)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(Activity.RESULT_CANCELED)
        val stateHolder = AlbaToraStateHolder.getInstance(applicationContext)
        val initialWidgetConfig = stateHolder.loadStateSync().settings.widgetConfig

        fun cancelAndFinish() {
            stateHolder.updateSettings { st ->
                st.copy(widgetConfig = initialWidgetConfig)
            }
            setResult(Activity.RESULT_CANCELED)
            finish()
        }

        fun commitAndFinish() {
            AlbaToraWidgetUpdater.updateAll(applicationContext)
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val resultValue = Intent().apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                setResult(Activity.RESULT_OK, resultValue)
            } else {
                setResult(Activity.RESULT_OK)
            }
            finish()
        }

        setContent {
            val state by stateHolder.state.collectAsStateWithLifecycle()
            val toastState = rememberAlbaToastState()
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
                amoledBlack = state.settings.amoledBlackEnabled
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    BackHandler { cancelAndFinish() }
                    WidgetStudioScreen(
                        state = state,
                        onUpdateWidgetConfig = { transform ->
                            stateHolder.updateSettings { st ->
                                st.copy(widgetConfig = transform(st.widgetConfig))
                            }
                        },
                        onBack = { cancelAndFinish() },
                        onNotify = { msg -> toastState.show(msg) },
                        confirmActionText = "적용",
                        onConfirmFinish = { commitAndFinish() }
                    )
                    AlbaGlassToastHost(state = toastState, bottomInsetPadding = 92.dp)
                }
            }
        }
    }
}
