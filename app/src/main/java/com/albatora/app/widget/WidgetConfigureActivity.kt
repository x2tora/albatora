package com.albatora.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.albatora.app.data.AlbaToraStateHolder
import com.albatora.app.ui.screens.WidgetStudioScreen
import com.albatora.app.ui.theme.AlbaGlassToastHost
import com.albatora.app.ui.theme.AlbaIrisApp
import com.albatora.app.ui.theme.rememberAlbaToastState

class WidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        setResult(Activity.RESULT_CANCELED)
        val stateHolder = AlbaToraStateHolder.getInstance(applicationContext)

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

            AlbaIrisApp(
                themeOption = state.settings.themeOption,
                amoledBlack = state.settings.amoledBlackEnabled
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    WidgetStudioScreen(
                        state = state,
                        onUpdateWidgetConfig = { transform ->
                            stateHolder.updateSettings { st ->
                                st.copy(widgetConfig = transform(st.widgetConfig))
                            }
                        },
                        onBack = { commitAndFinish() },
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
