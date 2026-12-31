package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.R
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.Job
import com.albatora.app.model.WidgetConfig
import com.albatora.app.model.WidgetOpacity
import com.albatora.app.model.WidgetThemeStyle
import com.albatora.app.ui.theme.AlbaColorPickerDialog
import com.albatora.app.ui.theme.JobAccentPalette
import com.albatora.app.ui.theme.iris.AlbaGroupedSurface
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import com.albatora.app.widget.AlbaToraWidgetUpdater
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisListItem
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisCardElevation
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.irisCardShadow
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSwitch
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import java.time.YearMonth
import java.util.Locale

@Composable
fun WidgetStudioScreen(
    state: AlbaToraDataState,
    onUpdateWidgetConfig: ((WidgetConfig) -> WidgetConfig) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    confirmActionText: String? = null,
    onConfirmFinish: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = IrisTheme.colors
    val cfg = state.settings.widgetConfig
    val listState = rememberLazyListState()
    val activeJobs = remember(state.jobs) { state.jobs.filter { !it.isArchived } }
    val selectedQuickJob = remember(activeJobs, cfg.defaultQuickJobId) {
        activeJobs.find { it.id == cfg.defaultQuickJobId }
    }
    val previewPalette = remember(context, state.settings) {
        AlbaToraWidgetUpdater.resolvePalette(context, state)
    }
    var showColorPicker by remember { mutableStateOf(false) }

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

            item(key = "ws_preview_header") {
                IrisSectionHeader(stringResource(R.string.ws_preview_title), topPadding = AlbaIris.spacing.sm)
            }
            item(key = "ws_preview_card") {
                WidgetLivePreviewCard(
                    state = state,
                    cfg = cfg,
                    palette = previewPalette,
                    selectedQuickJob = selectedQuickJob,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md)
                )
            }

            item(key = "ws_style_header") {
                IrisSectionHeader("테마 및 투명도", topPadding = AlbaIris.spacing.md)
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
                            options = WidgetThemeStyle.entries.map { style ->
                                when (style) {
                                    WidgetThemeStyle.AUTO -> stringResource(R.string.ws_style_auto)
                                    WidgetThemeStyle.LIGHT -> stringResource(R.string.ws_style_light)
                                    WidgetThemeStyle.DARK -> stringResource(R.string.ws_style_dark)
                                    WidgetThemeStyle.GLASS -> stringResource(R.string.ws_style_glass)
                                }
                            },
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

            item(key = "ws_accent_header") {
                IrisSectionHeader(stringResource(R.string.ws_accent_header))
            }
            item(key = "ws_accent_card") {
                val activeAccentHex = if (cfg.useAppAccent) 0xFF6038FFL else cfg.customAccentHex
                val activeColorName = JobAccentPalette.firstOrNull { it.second == activeAccentHex }?.first
                    ?: String.format(Locale.US, "#%06X", activeAccentHex and 0xFFFFFFL)
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                                IrisText(
                                    text = stringResource(R.string.ws_use_app_accent_title),
                                    style = IrisTheme.typography.headline,
                                    color = colors.content
                                )
                                IrisText(
                                    text = stringResource(R.string.ws_use_app_accent_desc),
                                    style = IrisTheme.typography.caption,
                                    color = colors.contentSecondary
                                )
                            }
                            IrisSwitch(
                                checked = cfg.useAppAccent,
                                onCheckedChange = { useApp ->
                                    onUpdateWidgetConfig { it.copy(useAppAccent = useApp) }
                                }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                            items(JobAccentPalette) { (label, hex) ->
                                val selected = !cfg.useAppAccent && cfg.customAccentHex == hex
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics {
                                            contentDescription = "$label${if (selected) ", 선택됨" else ""}"
                                        }
                                        .albaPressable(
                                            shape = AlbaIris.shapes.pill,
                                            pressedScale = 0.94f,
                                            haptic = IrisHaptic.Selection,
                                            highlightAlpha = 0f,
                                            onClick = {
                                                onUpdateWidgetConfig {
                                                    it.copy(useAppAccent = false, customAccentHex = hex)
                                                }
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(AlbaIris.shapes.pill)
                                            .background(Color(hex))
                                            .then(
                                                if (selected) Modifier.border(2.5.dp, colors.content, AlbaIris.shapes.pill)
                                                else Modifier
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            val checkTint = if (Color(hex).luminance() > 0.36f) Color(0xFF141222) else Color.White
                                            IrisIcon(IrisIcons.Check, null, tint = checkTint, size = 16.dp)
                                        }
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = stringResource(R.string.ws_custom_color_label, activeColorName),
                                style = IrisTheme.typography.caption,
                                color = colors.contentSecondary
                            )
                            IrisSecondaryButton(
                                text = stringResource(R.string.ws_custom_color_pick),
                                onClick = { showColorPicker = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }

            if (activeJobs.isNotEmpty()) {
                item(key = "ws_quick_job_header") {
                    IrisSectionHeader(stringResource(R.string.ws_quick_job_header))
                }
                item(key = "ws_quick_job_card") {
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        contentPadding = PaddingValues(AlbaIris.spacing.md)
                    ) {
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            item(key = "ws_job_auto") {
                                IrisChip(
                                    text = stringResource(R.string.ws_quick_job_auto),
                                    selected = cfg.defaultQuickJobId == null,
                                    onClick = { onUpdateWidgetConfig { it.copy(defaultQuickJobId = null) } }
                                )
                            }
                            items(activeJobs, key = { it.id }) { job ->
                                IrisChip(
                                    text = job.name,
                                    selected = cfg.defaultQuickJobId == job.id,
                                    onClick = { onUpdateWidgetConfig { it.copy(defaultQuickJobId = job.id) } }
                                )
                            }
                        }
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

    AlbaColorPickerDialog(
        visible = showColorPicker,
        title = stringResource(R.string.ws_custom_color_pick),
        initialColorHex = if (cfg.useAppAccent) 0xFF6038FFL else cfg.customAccentHex,
        onDismiss = { showColorPicker = false },
        onSelect = { hex ->
            onUpdateWidgetConfig { it.copy(useAppAccent = false, customAccentHex = hex) }
        }
    )
}

@Composable
private fun WidgetLivePreviewCard(
    state: AlbaToraDataState,
    cfg: WidgetConfig,
    palette: com.albatora.app.widget.WidgetVisualPalette,
    selectedQuickJob: Job?,
    modifier: Modifier = Modifier
) {
    val cardBg = Color(palette.cardBgColor).copy(alpha = palette.cardAlpha / 255f)
    val strokeColor = Color(palette.strokeColor).copy(alpha = palette.strokeAlpha / 255f)
    val textPrimary = Color(palette.textPrimary)
    val textSecondary = Color(palette.textSecondary)
    val accent = Color(palette.accent)
    val onAccent = Color(palette.onAccent)
    val pillBg = Color(palette.innerPillBg).copy(alpha = 0.92f)
    val month = remember { YearMonth.now() }
    val monthSummary = remember(state, month) {
        PayrollCalculator.calculateSettlementSummary(state, month.atDay(1), month.atEndOfMonth())
    }
    val selectedTangible = state.tangibleItems.find { it.id == state.settings.selectedTangibleItemId }
        ?: state.tangibleItems.firstOrNull()
    val tangibleSuffix = if (cfg.showTangibleConversion && selectedTangible != null && selectedTangible.unitPrice > 0L) {
        val qty = monthSummary.totalNetPay / selectedTangible.unitPrice.toDouble()
        " · ${selectedTangible.name} ${String.format(Locale.US, "%.1f", qty)}개"
    } else ""

    val darkCard = Color(palette.cardBgColor).luminance() < 0.5f
    Box(
        modifier = modifier
            .irisCardShadow(AlbaIris.shapes.xl, IrisCardElevation.Card)
            .clip(AlbaIris.shapes.xl)
            .background(if (darkCard) Color(0xFF181626) else Color(0xFFE5E2F2))
            .padding(AlbaIris.spacing.md)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(AlbaIris.shapes.lg)
                .background(cardBg)
                .border(1.dp, strokeColor, AlbaIris.shapes.lg)
                .padding(AlbaIris.spacing.md),
            verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(AlbaIris.shapes.pill)
                            .background(accent)
                    )
                    IrisText(
                        text = stringResource(R.string.ws_preview_standby),
                        style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(AlbaIris.shapes.pill)
                        .background(accent.copy(alpha = palette.accentSoftAlpha / 255f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    IrisText(
                        text = "${month.monthValue}월 ${monthSummary.shiftCount}건",
                        style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                        color = accent
                    )
                }
            }
            IrisText(
                text = PayrollCalculator.formatWon(monthSummary.totalNetPay),
                style = IrisTheme.typography.title.tnum(),
                color = textPrimary
            )
            IrisText(
                text = (if (selectedQuickJob != null) {
                    stringResource(R.string.ws_preview_sub_job, selectedQuickJob.name)
                } else {
                    stringResource(R.string.ws_preview_sub_default)
                }) + tangibleSuffix,
                style = IrisTheme.typography.caption.tnum(),
                color = textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (cfg.showMonthlyUnpaidBadge) {
                Box(
                    modifier = Modifier
                        .clip(AlbaIris.shapes.pill)
                        .background(Color(palette.red).copy(alpha = palette.accentSoftAlpha / 255f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    IrisText(
                        text = stringResource(R.string.ws_preview_unpaid_badge),
                        style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                        color = Color(palette.red)
                    )
                }
            }
            if (cfg.showQuickActions) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AlbaIris.shapes.pill)
                            .background(accent)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        IrisText(
                            text = if (selectedQuickJob != null) {
                                stringResource(R.string.ws_preview_btn_start_job, selectedQuickJob.name)
                            } else {
                                stringResource(R.string.ws_preview_btn_start)
                            },
                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = onAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(AlbaIris.shapes.pill)
                            .background(pillBg)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        IrisText(
                            text = stringResource(R.string.ws_preview_btn_calendar),
                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
