package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.WidgetConfig
import com.albatora.app.model.WidgetOpacity
import com.albatora.app.model.WidgetThemeStyle
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraSwitch
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll

@Composable
fun WidgetStudioScreen(
    state: AlbaToraDataState,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    confirmActionText: String? = null,
    onConfirmFinish: (() -> Unit)? = null
) {
    val colors = ToraTheme.colors
    val cfg = state.settings.widgetConfig

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "위젯 스튜디오",
            collapseFraction = 1f,
            navigationIcon = {
                ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .elasticOverscroll(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BasicText("위젯 스타일", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                        ToraSegmentedControl(
                            options = WidgetThemeStyle.entries.map { it.label.take(4) },
                            selectedIndex = WidgetThemeStyle.entries.indexOf(cfg.themeStyle).coerceAtLeast(0),
                            onSelect = { idx ->
                                onUpdateWidgetConfig { it.copy(themeStyle = WidgetThemeStyle.entries[idx]) }
                                onNotify("위젯 테마가 변경되었습니다")
                            }
                        )
                        BasicText("배경 투명도", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                        ToraSegmentedControl(
                            options = WidgetOpacity.entries.map { it.label },
                            selectedIndex = WidgetOpacity.entries.indexOf(cfg.opacity).coerceAtLeast(0),
                            onSelect = { idx ->
                                onUpdateWidgetConfig { it.copy(opacity = WidgetOpacity.entries[idx]) }
                            }
                        )
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        WidgetSwitchRow("체감 환산 표시", cfg.showTangibleConversion) { v ->
                            onUpdateWidgetConfig { it.copy(showTangibleConversion = v) }
                        }
                        ToraDivider()
                        WidgetSwitchRow("빠른 출퇴근 버튼 표시", cfg.showQuickActions) { v ->
                            onUpdateWidgetConfig { it.copy(showQuickActions = v) }
                        }
                        ToraDivider()
                        WidgetSwitchRow("주간 일정 과거 요일 숨김", cfg.weeklyHidePastDays) { v ->
                            onUpdateWidgetConfig { it.copy(weeklyHidePastDays = v) }
                        }
                        ToraDivider()
                        WidgetSwitchRow("월간 요약 미수금 배지", cfg.showMonthlyUnpaidBadge) { v ->
                            onUpdateWidgetConfig { it.copy(showMonthlyUnpaidBadge = v) }
                        }
                    }
                }
            }

            if (confirmActionText != null && onConfirmFinish != null) {
                item {
                    ToraButton(
                        text = confirmActionText,
                        onClick = onConfirmFinish,
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = ToraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicText(label, style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
        ToraSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
