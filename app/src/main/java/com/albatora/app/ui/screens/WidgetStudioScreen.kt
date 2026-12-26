package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.WidgetConfig
import com.albatora.app.model.WidgetOpacity
import com.albatora.app.model.WidgetThemeStyle
import com.albatora.app.ui.theme.iris.AlbaGroupedSurface
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSwitch
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset

@Composable
fun WidgetStudioScreen(
    state: AlbaToraDataState,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    confirmActionText: String? = null,
    onConfirmFinish: (() -> Unit)? = null
) {
    val colors = IrisTheme.colors
    val cfg = state.settings.widgetConfig
    val listState = rememberLazyListState()

    IrisLargeTitleScaffold(
        title = "위젯 스튜디오",
        subtitle = "${cfg.themeStyle.label} · 투명도 ${cfg.opacity.label}",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
        bottomBar = if (confirmActionText != null && onConfirmFinish != null) {
            {
                IrisPrimaryButton(
                    text = confirmActionText,
                    onClick = onConfirmFinish,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else null
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding
        ) {
            item(key = "ws_large_title") { LargeTitle() }

            item(key = "ws_style_header") {
                IrisSectionHeader("테마 및 투명도", topPadding = AlbaIris.spacing.sm)
            }
            item(key = "ws_style_card") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText(
                            text = "위젯 스타일",
                            style = IrisTheme.typography.headline,
                            color = colors.content
                        )
                        IrisSegmentedTabs(
                            options = WidgetThemeStyle.entries.map { it.label.take(4) },
                            selectedIndex = WidgetThemeStyle.entries.indexOf(cfg.themeStyle).coerceAtLeast(0),
                            onSelectedChange = { idx ->
                                onUpdateWidgetConfig { it.copy(themeStyle = WidgetThemeStyle.entries[idx]) }
                                onNotify("위젯 테마가 변경되었습니다")
                            }
                        )
                        IrisText(
                            text = "배경 투명도",
                            style = IrisTheme.typography.headline,
                            color = colors.content
                        )
                        IrisSegmentedTabs(
                            options = WidgetOpacity.entries.map { it.label },
                            selectedIndex = WidgetOpacity.entries.indexOf(cfg.opacity).coerceAtLeast(0),
                            onSelectedChange = { idx ->
                                onUpdateWidgetConfig { it.copy(opacity = WidgetOpacity.entries[idx]) }
                            }
                        )
                    }
                }
            }

            item(key = "ws_options_header") {
                IrisSectionHeader("표시 항목")
            }
            item(key = "ws_options_group") {
                Box(modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)) {
                    AlbaGroupedSurface(dividerStart = AlbaIris.spacing.md) {
                        item {
                            IrisListItem(
                                headline = "체감 환산 표시",
                                trailing = {
                                    IrisSwitch(
                                        checked = cfg.showTangibleConversion,
                                        onCheckedChange = { v ->
                                            onUpdateWidgetConfig { it.copy(showTangibleConversion = v) }
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "빠른 출퇴근 버튼 표시",
                                trailing = {
                                    IrisSwitch(
                                        checked = cfg.showQuickActions,
                                        onCheckedChange = { v ->
                                            onUpdateWidgetConfig { it.copy(showQuickActions = v) }
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "주간 일정 과거 요일 숨김",
                                trailing = {
                                    IrisSwitch(
                                        checked = cfg.weeklyHidePastDays,
                                        onCheckedChange = { v ->
                                            onUpdateWidgetConfig { it.copy(weeklyHidePastDays = v) }
                                        }
                                    )
                                }
                            )
                        }
                        item {
                            IrisListItem(
                                headline = "월간 요약 미수금 배지",
                                trailing = {
                                    IrisSwitch(
                                        checked = cfg.showMonthlyUnpaidBadge,
                                        onCheckedChange = { v ->
                                            onUpdateWidgetConfig { it.copy(showMonthlyUnpaidBadge = v) }
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
