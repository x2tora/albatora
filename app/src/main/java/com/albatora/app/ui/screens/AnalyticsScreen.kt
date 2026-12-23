package com.albatora.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.AnalyticsCalculator
import com.albatora.app.domain.MonthlyTrendPoint
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSectionHeader
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.time.YearMonth
import java.util.Locale

/**
 * Restored v2.1.1 Analytics screen in pure ToraDS 2.0:
 * - 6 / 12 month toggle
 * - Total net pay, total hours, average effective hourly wage KPIs
 * - Monthly Canvas bar chart with tap-to-inspect tooltip
 * - Workplace share bars
 * - Pay breakdown summary
 * - Monthly goal & annual threshold tracker
 */
@Composable
fun AnalyticsScreen(
    state: AlbaToraDataState,
    onBack: () -> Unit,
    onUpdateMonthlyGoal: (Long) -> Unit,
    onUpdateAnnualThreshold: (Long) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val colors = ToraTheme.colors
    var rangeIndex by remember { mutableIntStateOf(0) } // 0 = 6개월, 1 = 12개월
    val monthCount = if (rangeIndex == 0) 6 else 12
    val snapshot = remember(state, monthCount) {
        AnalyticsCalculator.evaluate(state, YearMonth.now(), monthCount)
    }
    var selectedBarIndex by remember(monthCount) { mutableIntStateOf(monthCount - 1) }
    var showGoalDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = "수입 · 근무 통계",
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
            item(key = "analytics_range") {
                ToraSegmentedControl(
                    options = listOf("최근 6개월", "최근 12개월"),
                    selectedIndex = rangeIndex,
                    onSelect = { rangeIndex = it }
                )
            }

            // KPI Summary Card
            item(key = "analytics_kpi") {
                ToraCard(contentPadding = PaddingValues(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BasicText("기간 총 실수령액", style = ToraTheme.typography.caption.copy(color = colors.textSecondary))
                        OdometerText(
                            text = PayrollCalculator.formatWon(snapshot.totalNetWon),
                            style = ToraTheme.typography.display,
                            color = colors.brand
                        )
                        ToraDivider()
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            MetricColumn("총 근무시간", PayrollCalculator.formatDurationKorean(snapshot.totalWorkMinutes), Modifier.weight(1f))
                            MetricColumn("평균 실질 시급", PayrollCalculator.formatWon(snapshot.averageEffectiveHourlyWon), Modifier.weight(1f))
                        }
                    }
                }
            }

            // Monthly Bar Chart
            item(key = "analytics_chart") {
                val activePoint = snapshot.months.getOrNull(selectedBarIndex.coerceIn(0, (snapshot.months.size - 1).coerceAtLeast(0)))
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText("월별 실수령 추이", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                            if (activePoint != null) {
                                ToraBadge(
                                    text = "${activePoint.month.monthValue}월 · ${PayrollCalculator.formatWon(activePoint.netPay)}",
                                    backgroundColor = colors.brandSoft,
                                    contentColor = colors.onBrandSoft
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
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText("목표 · 연간 기준 관리", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                            ToraBadge("설정", colors.brandSoft, colors.onBrandSoft, onClick = { showGoalDialog = true })
                        }
                        ProgressGaugeRow(
                            title = "이번 달 수입 목표",
                            currentLabel = PayrollCalculator.formatWon(g.monthCurrentWon),
                            targetLabel = if (g.monthTargetWon > 0L) PayrollCalculator.formatWon(g.monthTargetWon) else "미설정",
                            fraction = g.monthProgressFraction,
                            color = colors.brand
                        )
                        g.estimatedRemainingHours?.let { hrs ->
                            BasicText(
                                text = "목표 달성까지 약 ${String.format(Locale.US, "%.1f", hrs)}시간 근무 필요",
                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                            )
                        }
                        ToraDivider()
                        ProgressGaugeRow(
                            title = "올해 누적 실수령 기준선",
                            currentLabel = PayrollCalculator.formatWon(g.annualNetWon),
                            targetLabel = if (g.annualThresholdWon > 0L) PayrollCalculator.formatWon(g.annualThresholdWon) else "미설정",
                            fraction = g.annualThresholdFraction,
                            color = if (g.annualThresholdFraction >= 0.85f) colors.warning else colors.success
                        )
                    }
                }
            }

            // Workplace Shares
            if (snapshot.workplaceShares.isNotEmpty()) {
                item(key = "analytics_shares") {
                    ToraCard(contentPadding = PaddingValues(16.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ToraSectionHeader(title = "근무지별 수입 비중")
                            snapshot.workplaceShares.forEach { share ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        BasicText(share.title, style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
                                        BasicText(
                                            text = "${PayrollCalculator.formatWon(share.netPay)} (${(share.shareFraction * 100).toInt()}%)",
                                            style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceSecondary)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(share.shareFraction.coerceIn(0f, 1f))
                                                .fillMaxHeight()
                                                .clip(CircleShape)
                                                .background(Color(share.colorHex))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pay Breakdown
            item(key = "analytics_breakdown") {
                val br = snapshot.payBreakdown
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToraSectionHeader(title = "급여 구성 상세")
                        BreakdownLine("기본급", PayrollCalculator.formatWon(br.basePay), colors.textPrimary)
                        BreakdownLine("주휴수당", "+${PayrollCalculator.formatWon(br.weeklyHolidayPay)}", colors.success)
                        BreakdownLine("가산수당", "+${PayrollCalculator.formatWon(br.allowancePay)}", colors.success)
                        BreakdownLine("보너스/지원금", "+${PayrollCalculator.formatWon(br.siteBonus)}", colors.success)
                        BreakdownLine("세금·수수료", "-${PayrollCalculator.formatWon(br.taxAndFeeDeductions)}", colors.danger)
                        BreakdownLine("교통·식비 경비", "-${PayrollCalculator.formatWon(br.expenses)}", colors.textSecondary)
                        ToraDivider()
                        BreakdownLine("총 실수령액", PayrollCalculator.formatWon(br.netPay), colors.brand)
                    }
                }
            }
        }
    }

    GoalThresholdEditDialog(
        show = showGoalDialog,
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
}

@Composable
private fun MonthlyBarChart(
    points: List<MonthlyTrendPoint>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = ToraTheme.colors
    val maxVal = (points.maxOfOrNull { it.netPay } ?: 0L).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEachIndexed { idx, pt ->
                    val frac = (pt.netPay.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
                    val isSel = idx == selectedIndex
                    val barColor = if (isSel) colors.brand else colors.brand.copy(alpha = 0.28f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(idx) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.7f)
                                .fillMaxHeight(frac * 0.85f)
                        ) {
                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset.Zero,
                                size = Size(size.width, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                        BasicText(
                            text = "${pt.month.monthValue}",
                            style = ToraTheme.typography.label.copy(
                                color = if (isSel) colors.brand else colors.textTertiary,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                            ).tnum(),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricColumn(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = ToraTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BasicText(label, style = ToraTheme.typography.caption.copy(color = colors.textTertiary))
        BasicText(value, style = ToraTheme.typography.headline.copy(color = colors.textPrimary).tnum())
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
    val colors = ToraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BasicText(title, style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
            BasicText(
                text = "$currentLabel / $targetLabel",
                style = ToraTheme.typography.caption.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold).tnum()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape)
                .background(colors.surfaceSecondary)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
private fun BreakdownLine(label: String, value: String, valueColor: Color) {
    val colors = ToraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText(label, style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
        BasicText(value, style = ToraTheme.typography.bodyMedium.copy(color = valueColor, fontWeight = FontWeight.SemiBold).tnum())
    }
}

@Composable
private fun GoalThresholdEditDialog(
    show: Boolean,
    initialMonthGoal: Long,
    initialAnnualThreshold: Long,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit
) {
    var monthText by remember(show, initialMonthGoal) { mutableStateOf(if (initialMonthGoal > 0L) initialMonthGoal.toString() else "") }
    var annualText by remember(show, initialAnnualThreshold) { mutableStateOf(if (initialAnnualThreshold > 0L) initialAnnualThreshold.toString() else "") }

    ToraDialog(show = show, title = "목표 · 기준선 설정", onDismiss = onDismiss) {
        ToraTextField(
            value = monthText,
            onValueChange = { monthText = it.filter(Char::isDigit).take(9) },
            placeholder = "1500000",
            label = "이번 달 수입 목표 (원)",
            useTnum = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        ToraTextField(
            value = annualText,
            onValueChange = { annualText = it.filter(Char::isDigit).take(10) },
            placeholder = "20000000",
            label = "연간 누적 기준선 (원)",
            useTnum = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToraButton("취소", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
            ToraButton(
                "저장",
                { onSave(monthText.toLongOrNull() ?: 0L, annualText.toLongOrNull() ?: 0L) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
