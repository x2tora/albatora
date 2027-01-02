package com.albatora.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.R
import com.albatora.app.domain.AnalyticsCalculator
import com.albatora.app.domain.AnalyticsDashboardSnapshot
import com.albatora.app.domain.MonthlyTrendPoint
import com.albatora.app.domain.PayrollCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.albatora.app.model.ActualSettlementRecord
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.ui.theme.AlbaEmptyState
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.inputs.IrisUnderlineTextField
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import java.time.YearMonth
import java.util.Locale

@Composable
fun AnalyticsScreen(
    state: AlbaToraDataState,
    analyticsSummaryOverride: AnalyticsDashboardSnapshot? = null,
    onBack: () -> Unit,
    onUpdateMonthlyGoal: (Long) -> Unit,
    onUpdateAnnualThreshold: (Long) -> Unit,
    onUpsertActualSettlement: (ActualSettlementRecord) -> Unit = {},
    onDeleteActualSettlement: (String) -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val listState = rememberLazyListState()
    var rangeIndex by remember { mutableIntStateOf(0) } // 0 = 6개월, 1 = 12개월
    var showDiscrepancySheet by remember { mutableStateOf(false) }
    val monthCount = if (rangeIndex == 0) 6 else 12
    val fallbackSnapshot = remember(state, analyticsSummaryOverride) {
        analyticsSummaryOverride ?: AnalyticsCalculator.evaluate(state, YearMonth.now(), 6)
    }
    val asyncSnapshot by produceState(
        initialValue = fallbackSnapshot,
        key1 = state,
        key2 = monthCount,
        key3 = analyticsSummaryOverride
    ) {
        value = if (monthCount == 6 && analyticsSummaryOverride != null) {
            analyticsSummaryOverride
        } else {
            withContext(Dispatchers.Default) {
                AnalyticsCalculator.evaluate(state, YearMonth.now(), monthCount)
            }
        }
    }
    val snapshot = asyncSnapshot
    val hasNoRecords = snapshot.totalWorkMinutes == 0 &&
        snapshot.totalNetWon == 0L &&
        snapshot.workplaceShares.isEmpty() &&
        snapshot.goalInsight.annualFreelanceGrossWon == 0L
    var selectedBarIndex by remember(monthCount) { mutableIntStateOf(monthCount - 1) }
    var showGoalDialog by remember { mutableStateOf(false) }

    val currentMonthYm = remember { YearMonth.now() }
    val currentMonthExpected = remember(state, currentMonthYm) {
        PayrollCalculator.calculateSettlementSummary(state, currentMonthYm.atDay(1), currentMonthYm.atEndOfMonth())
    }

    IrisLargeTitleScaffold(
        title = "수입 · 근무 통계",
        subtitle = "최근 ${monthCount}개월 누적 분석",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
        actions = {
            AlbaStatusPill(
                text = "입금 대조",
                backgroundColor = semantic.infoSoft,
                contentColor = colors.accentText,
                onClick = { showDiscrepancySheet = true }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "analytics_large_title") { LargeTitle() }

            item(key = "analytics_range") {
                IrisSegmentedTabs(
                    options = listOf("최근 6개월", "최근 12개월"),
                    selectedIndex = rangeIndex,
                    onSelectedChange = { rangeIndex = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (hasNoRecords) {
                item(key = "analytics_empty") {
                    AlbaEmptyState(
                        icon = AlbaIcons.Report,
                        title = stringResource(R.string.analytics_empty_title),
                        subtitle = stringResource(R.string.analytics_empty_desc),
                        actionLabel = stringResource(R.string.analytics_empty_action),
                        onAction = onBack,
                        modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)
                    )
                }
            } else {
            // KPI Summary Card (Tier 1 Hero)
            item(key = "analytics_kpi") {
                AlbaHeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    accentColor = colors.accent,
                    contentPadding = PaddingValues(AlbaIris.spacing.lg)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText("기간 총 실수령액", style = IrisTheme.typography.caption, color = colors.contentSecondary)
                        OdometerText(
                            text = PayrollCalculator.formatWon(snapshot.totalNetWon),
                            style = IrisTheme.typography.largeTitle,
                            color = colors.accentText
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                            AlbaMetricTile(modifier = Modifier.weight(1f)) {
                                MetricColumn("총 근무시간", PayrollCalculator.formatDurationKorean(snapshot.totalWorkMinutes), Modifier.fillMaxWidth())
                            }
                            AlbaMetricTile(modifier = Modifier.weight(1f)) {
                                MetricColumn("평균 실질 시급", PayrollCalculator.formatWon(snapshot.averageEffectiveHourlyWon), Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            // Monthly Bar Chart
            item(key = "analytics_chart") {
                val activePoint = snapshot.months.getOrNull(selectedBarIndex.coerceIn(0, (snapshot.months.size - 1).coerceAtLeast(0)))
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
                            IrisText("월별 실수령 추이", style = IrisTheme.typography.headline, color = colors.content)
                            if (activePoint != null) {
                                AlbaStatusPill(
                                    text = "${activePoint.month.monthValue}월 · ${PayrollCalculator.formatWon(activePoint.netPay)}",
                                    backgroundColor = semantic.infoSoft,
                                    contentColor = colors.accentText
                                )
                            }
                        }
                        MonthlyBarChart(
                            points = snapshot.months,
                            selectedIndex = selectedBarIndex,
                            onSelect = { selectedBarIndex = it }
                        )
                    }
                }
            }

            // Goal & Annual Threshold Tracker
            item(key = "analytics_goals") {
                val g = snapshot.goalInsight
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
                            IrisText("목표 · 연간 기준 관리", style = IrisTheme.typography.headline, color = colors.content)
                            AlbaStatusPill(
                                text = "설정",
                                backgroundColor = semantic.infoSoft,
                                contentColor = colors.accentText,
                                onClick = { showGoalDialog = true }
                            )
                        }
                        AlbaMetricTile(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                                ProgressGaugeRow(
                                    title = "이번 달 수입 목표",
                                    currentLabel = PayrollCalculator.formatWon(g.monthCurrentWon),
                                    targetLabel = if (g.monthTargetWon > 0L) PayrollCalculator.formatWon(g.monthTargetWon) else "미설정",
                                    fraction = g.monthProgressFraction,
                                    color = colors.accent
                                )
                                g.estimatedRemainingHours?.let { hrs ->
                                    IrisText(
                                        text = "목표 달성까지 약 ${String.format(Locale.US, "%.1f", hrs)}시간 근무 필요",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentSecondary
                                    )
                                }
                            }
                        }
                        AlbaMetricTile(modifier = Modifier.fillMaxWidth()) {
                            ProgressGaugeRow(
                                title = "올해 누적 실수령 기준선",
                                currentLabel = PayrollCalculator.formatWon(g.annualNetWon),
                                targetLabel = if (g.annualThresholdWon > 0L) PayrollCalculator.formatWon(g.annualThresholdWon) else "미설정",
                                fraction = g.annualThresholdFraction,
                                color = if (g.annualThresholdFraction >= 0.85f) semantic.warning else semantic.success
                            )
                        }
                        if (g.annualFreelanceGrossWon > 0L) {
                            AlbaMetricTile(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = semantic.infoSoft
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IrisText(
                                            text = stringResource(R.string.analytics_freelance_gross_title),
                                            style = IrisTheme.typography.bodySmall,
                                            color = colors.contentSecondary
                                        )
                                        IrisText(
                                            text = PayrollCalculator.formatWon(g.annualFreelanceGrossWon),
                                            style = IrisTheme.typography.headline.tnum(),
                                            color = colors.accentText
                                        )
                                    }
                                    IrisText(
                                        text = stringResource(R.string.analytics_freelance_gross_desc),
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentTertiary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Workplace Shares
            if (snapshot.workplaceShares.isNotEmpty()) {
                item(key = "analytics_shares_header") {
                    IrisSectionHeader("근무지별 수입 비중", topPadding = AlbaIris.spacing.xs)
                }
                item(key = "analytics_shares") {
                    AlbaSurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AlbaIris.spacing.md),
                        contentPadding = PaddingValues(AlbaIris.spacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                            snapshot.workplaceShares.forEach { share ->
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        IrisText(share.title, style = IrisTheme.typography.headline, color = colors.content)
                                        IrisText(
                                            text = "${PayrollCalculator.formatWon(share.netPay)} (${(share.shareFraction * 100).toInt()}%)",
                                            style = IrisTheme.typography.caption.tnum(),
                                            color = colors.contentSecondary
                                        )
                                    }
                                    IrisProgressBar(
                                        progress = share.shareFraction.coerceIn(0f, 1f),
                                        color = Color(share.colorHex),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Pay Breakdown
            item(key = "analytics_breakdown_header") {
                IrisSectionHeader("급여 구성 상세", topPadding = AlbaIris.spacing.xs)
            }
            item(key = "analytics_breakdown") {
                val br = snapshot.payBreakdown
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                        BreakdownLine("기본급", PayrollCalculator.formatWon(br.basePay), colors.content)
                        BreakdownLine("주휴수당", "+${PayrollCalculator.formatWon(br.weeklyHolidayPay)}", semantic.success)
                        BreakdownLine("가산수당", "+${PayrollCalculator.formatWon(br.allowancePay)}", semantic.success)
                        BreakdownLine("보너스/지원금", "+${PayrollCalculator.formatWon(br.siteBonus)}", semantic.success)
                        if (br.nonTaxableAllowance > 0L) {
                            BreakdownLine("비과세 식대·교통비", "+${PayrollCalculator.formatWon(br.nonTaxableAllowance)}", semantic.success)
                        }
                        BreakdownLine("세금·수수료", "-${PayrollCalculator.formatWon(br.taxAndFeeDeductions)}", semantic.danger)
                        BreakdownLine("교통·식비 경비", "-${PayrollCalculator.formatWon(br.expenses)}", colors.contentSecondary)
                        if (br.extraDeductions > 0L) {
                            BreakdownLine("추가 공제·가불", "-${PayrollCalculator.formatWon(br.extraDeductions)}", semantic.danger)
                        }
                        AlbaMetricTile(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = AlbaIris.spacing.xxs),
                            containerColor = semantic.infoSoft,
                            contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                        ) {
                            BreakdownLine("총 실수령액", PayrollCalculator.formatWon(br.netPay), colors.accentText)
                        }
                    }
                }
            }
            }
        }
    }

    GoalThresholdEditDialog(
        visible = showGoalDialog,
        initialMonthGoal = state.settings.monthlyIncomeGoalWon,
        initialAnnualThreshold = state.settings.annualIncomeThresholdWon,
        onDismiss = { showGoalDialog = false },
        onSave = { mGoal, aThresh ->
            onUpdateMonthlyGoal(mGoal)
            onUpdateAnnualThreshold(aThresh)
            showGoalDialog = false
            onNotify("목표 · 기준선을 저장했습니다")
        }
    )

    DepositDiscrepancySheet(
        visible = showDiscrepancySheet,
        title = "전체 근무지 (${currentMonthYm.year}년 ${currentMonthYm.monthValue}월)",
        jobIdKey = "ALL",
        expectedSummary = currentMonthExpected,
        job = null,
        savedRecords = state.actualSettlements,
        onDismiss = { showDiscrepancySheet = false },
        onSave = onUpsertActualSettlement,
        onDelete = onDeleteActualSettlement,
        onNotify = onNotify
    )
}

@Composable
private fun MonthlyBarChart(
    points: List<MonthlyTrendPoint>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = IrisTheme.colors
    val maxVal = (points.maxOfOrNull { it.netPay } ?: 0L).coerceAtLeast(1L)
    val shouldScroll = points.size > 6
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(144.dp)
    ) {
        val rowModifier = if (shouldScroll) {
            Modifier
                .fillMaxHeight()
                .horizontalScroll(rememberScrollState())
        } else {
            Modifier.fillMaxSize()
        }
        Row(
            modifier = rowModifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            points.forEachIndexed { idx, pt ->
                val rawFrac = (pt.netPay.toFloat() / maxVal.toFloat()).coerceIn(0.04f, 1f)
                val animatedFrac by animateFloatAsState(
                    targetValue = rawFrac,
                    animationSpec = AlbaIris.motion.smoothSpring,
                    label = "bar_frac_$idx"
                )
                val isSel = idx == selectedIndex
                val barColor = if (isSel) colors.accent else colors.accent.copy(alpha = if (AlbaTheme.isDark) 0.44f else 0.36f)
                val sizeModifier = if (shouldScroll) {
                    Modifier.width(48.dp)
                } else {
                    Modifier.weight(1f)
                }
                Column(
                    modifier = sizeModifier
                        .fillMaxHeight()
                        .sizeIn(minHeight = 48.dp)
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${pt.month.monthValue}월 ${PayrollCalculator.formatWon(pt.netPay)}${if (isSel) ", 선택됨" else ""}"
                        }
                        .albaPressable(
                            shape = AlbaIris.shapes.xs,
                            pressedScale = 0.96f,
                            haptic = IrisHaptic.Tick,
                            highlightAlpha = 0f,
                            onClick = { onSelect(idx) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth(0.68f)
                            .fillMaxHeight((animatedFrac * 0.84f).coerceIn(0.02f, 0.92f))
                    ) {
                        val radiusPx = 6.dp.toPx()
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset.Zero,
                            size = Size(size.width, size.height),
                            cornerRadius = CornerRadius(radiusPx, radiusPx)
                        )
                    }
                    IrisText(
                        text = "${pt.month.monthValue}",
                        style = IrisTheme.typography.caption.copy(
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        ).tnum(),
                        color = if (isSel) colors.accentText else colors.contentTertiary,
                        modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = IrisTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        IrisText(label, style = IrisTheme.typography.caption, color = colors.contentTertiary)
        IrisText(value, style = IrisTheme.typography.headline.tnum(), color = colors.content)
    }
}

@Composable
private fun ProgressGaugeRow(
    title: String,
    currentLabel: String,
    targetLabel: String,
    fraction: Float,
    color: Color
) {
    val colors = IrisTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IrisText(title, style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
            IrisText(
                text = "$currentLabel / $targetLabel",
                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                color = colors.content
            )
        }
        IrisProgressBar(
            progress = fraction.coerceIn(0f, 1f),
            color = color,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun BreakdownLine(label: String, value: String, valueColor: Color) {
    val colors = IrisTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        IrisText(label, style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
        IrisText(value, style = IrisTheme.typography.headline.tnum(), color = valueColor)
    }
}

@Composable
private fun GoalThresholdEditDialog(
    visible: Boolean,
    initialMonthGoal: Long,
    initialAnnualThreshold: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit
) {
    var monthText by remember(visible, initialMonthGoal) {
        mutableStateOf(if (initialMonthGoal > 0L) initialMonthGoal.toString() else "")
    }
    var annualText by remember(visible, initialAnnualThreshold) {
        mutableStateOf(if (initialAnnualThreshold > 0L) initialAnnualThreshold.toString() else "")
    }

    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "목표 · 기준선 설정",
        confirmText = "저장",
        dismissText = "취소",
        onConfirm = { onSave(monthText.toLongOrNull() ?: 0L, annualText.toLongOrNull() ?: 0L) },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IrisText("이번 달 수입 목표 (원)", style = IrisTheme.typography.sectionHeader, color = IrisTheme.colors.contentSecondary)
                IrisUnderlineTextField(
                    value = monthText,
                    onValueChange = { monthText = it.filter(Char::isDigit).take(9) },
                    placeholder = "1500000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                IrisText("연간 누적 기준선 (원)", style = IrisTheme.typography.sectionHeader, color = IrisTheme.colors.contentSecondary)
                IrisUnderlineTextField(
                    value = annualText,
                    onValueChange = { annualText = it.filter(Char::isDigit).take(10) },
                    placeholder = "20000000",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }
    )
}
