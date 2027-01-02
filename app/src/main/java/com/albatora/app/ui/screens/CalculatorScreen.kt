package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.TaxMode
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaHeroCard
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import kotlin.math.roundToLong

@Composable
fun CalculatorScreen(
    defaultMinWage: Long,
    onCreateJobWithWage: (Long) -> Unit,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    header: (LazyListScope.() -> Unit)? = null
) {
    val content: @Composable (PaddingValues, (LazyListScope.() -> Unit)?) -> Unit = { pad, hdr ->
        CalculatorBody(
            defaultMinWage = defaultMinWage,
            onCreateJobWithWage = onCreateJobWithWage,
            listState = listState,
            contentPadding = pad,
            header = hdr
        )
    }

    if (onBack != null) {
        IrisLargeTitleScaffold(
            title = "급여 계산기",
            subtitle = "시급 · 주휴 · 퇴직금 · 세금",
            scrollOffset = listState.titleScrollOffset(),
            navigationIcon = { IrisBackButton(onBack) }
        ) { scaffoldPadding ->
            content(scaffoldPadding) { item(key = "calc_large_title") { LargeTitle() } }
        }
    } else {
        content(contentPadding, header)
    }
}

@Composable
private fun CalculatorBody(
    defaultMinWage: Long,
    onCreateJobWithWage: (Long) -> Unit,
    listState: LazyListState,
    contentPadding: PaddingValues,
    header: (LazyListScope.() -> Unit)?
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    var tab by remember { mutableIntStateOf(0) } // 0=시급, 1=주휴, 2=퇴직금, 3=세금
    var wageText by remember { mutableStateOf(defaultMinWage.toString()) }
    var dailyHoursText by remember { mutableStateOf("6") }
    var weeklyDaysText by remember { mutableStateOf("5") }
    var monthsWorkedText by remember { mutableStateOf("12") }
    var severanceWeeklyHoursText by remember { mutableStateOf("30") }
    var monthlyGrossText by remember { mutableStateOf("1800000") }
    var taxIndex by remember { mutableIntStateOf(1) } // 0=무공제, 1=3.3%, 2=4대보험, 3=일용직

    val wage = wageText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val dailyHours = dailyHoursText.toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0
    val weeklyDays = weeklyDaysText.toIntOrNull()?.coerceIn(0, 7) ?: 0
    val weeklyHours = dailyHours * weeklyDays
    val severanceWeeklyHours = severanceWeeklyHoursText.toDoubleOrNull()?.coerceIn(0.0, 168.0) ?: weeklyHours
    val monthsWorked = monthsWorkedText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val monthlyGross = monthlyGrossText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

    val weeklyBasePay = (wage * weeklyHours).roundToLong()
    val weeklyHolidayPay = if (weeklyHours >= 15.0) {
        ((weeklyHours.coerceAtMost(40.0) / 40.0) * 8.0 * wage).roundToLong()
    } else 0L
    val estimatedMonthlyPay = ((weeklyBasePay + weeklyHolidayPay) * 4.345).roundToLong()
    val severanceResult = remember(monthlyGross, monthsWorked, severanceWeeklyHours) {
        val workedDays = kotlin.math.round(monthsWorked * 365.0 / 12.0).toLong()
        PayrollCalculator.calculateSeverancePay(
            monthlyAvgWage = monthlyGross,
            workedDays = workedDays,
            weeklyAvgHours = severanceWeeklyHours
        )
    }
    val severancePay = severanceResult.third

    val selectedTaxMode = when (taxIndex) {
        0 -> TaxMode.NONE
        1 -> TaxMode.FREELANCE_3_3
        2 -> TaxMode.INSURANCE_4
        else -> TaxMode.DAILY_WORKER
    }
    val taxAmount = PayrollCalculator.computeTaxAmount(
        taxableGross = monthlyGross,
        taxMode = selectedTaxMode,
        customTaxRatePercent = 0.0,
        dailyWorkerIncludeLocalTax = true
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        flingBehavior = rememberIrisFlingBehavior(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        header?.invoke(this)

        item(key = "calc_tabs") {
            IrisSegmentedTabs(
                options = listOf("시급/월급", "주휴수당", "퇴직금", "세금/공제"),
                selectedIndex = tab,
                onSelectedChange = { tab = it },
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        item(key = "calc_body") {
            AlbaAnimatedState(targetState = tab, label = "calc_tab_body") { activeTab ->
                Column(
                    modifier = Modifier.padding(horizontal = AlbaIris.spacing.md),
                    verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
                ) {
                    when (activeTab) {
                        0, 1 -> {
                            AlbaSurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(AlbaIris.spacing.md)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisTextField(
                                        value = wageText,
                                        onValueChange = { wageText = it.filter(Char::isDigit).take(7) },
                                        placeholder = defaultMinWage.toString(),
                                        label = "시급 (원)",
                                        textStyle = IrisTheme.typography.body.tnum(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                                    ) {
                                        IrisTextField(
                                            value = dailyHoursText,
                                            onValueChange = { dailyHoursText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                                            placeholder = "6",
                                            label = "1일 근무 시간",
                                            textStyle = IrisTheme.typography.body.tnum(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IrisTextField(
                                            value = weeklyDaysText,
                                            onValueChange = { weeklyDaysText = it.filter(Char::isDigit).take(1) },
                                            placeholder = "5",
                                            label = "주 근무 일수",
                                            textStyle = IrisTheme.typography.body.tnum(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            AlbaHeroCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = colors.accent,
                                contentPadding = PaddingValues(AlbaIris.spacing.lg)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisText(
                                        text = if (activeTab == 0) "예상 월 급여 (주휴 포함)" else "예상 주휴수당 (주 단위)",
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                    OdometerText(
                                        text = PayrollCalculator.formatWon(if (activeTab == 0) estimatedMonthlyPay else weeklyHolidayPay),
                                        style = IrisTheme.typography.largeTitle,
                                        color = colors.accentText
                                    )
                                    AlbaMetricTile(modifier = Modifier.fillMaxWidth()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                                            CalcRow("주간 근무 시간", String.format("%.1f시간", weeklyHours))
                                            CalcRow("주간 기본급", PayrollCalculator.formatWon(weeklyBasePay))
                                            CalcRow("주휴수당 (주 15h+)", PayrollCalculator.formatWon(weeklyHolidayPay))
                                            CalcRow(
                                                "실효 시급",
                                                if (weeklyHours > 0) PayrollCalculator.formatWon(((weeklyBasePay + weeklyHolidayPay) / weeklyHours).roundToLong()) else "-"
                                            )
                                        }
                                    }
                                    IrisPrimaryButton(
                                        text = "이 시급으로 고정 근무 등록",
                                        onClick = { onCreateJobWithWage(wage.coerceAtLeast(1L)) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = AlbaIris.spacing.xxs)
                                    )
                                }
                            }
                        }
                        2 -> {
                            AlbaSurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(AlbaIris.spacing.md)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisTextField(
                                        value = monthlyGrossText,
                                        onValueChange = { monthlyGrossText = it.filter(Char::isDigit).take(9) },
                                        placeholder = "1800000",
                                        label = "최근 3개월 월 평균 급여 (원)",
                                        textStyle = IrisTheme.typography.body.tnum(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
                                    ) {
                                        IrisTextField(
                                            value = monthsWorkedText,
                                            onValueChange = { monthsWorkedText = it.filter(Char::isDigit).take(3) },
                                            placeholder = "12",
                                            label = "총 근무 개월 수",
                                            textStyle = IrisTheme.typography.body.tnum(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f)
                                        )
                                        IrisTextField(
                                            value = severanceWeeklyHoursText,
                                            onValueChange = { severanceWeeklyHoursText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(5) },
                                            placeholder = "30",
                                            label = "주 평균 근무시간",
                                            textStyle = IrisTheme.typography.body.tnum(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            AlbaHeroCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = if (severanceResult.first) semantic.success else null,
                                contentPadding = PaddingValues(AlbaIris.spacing.lg)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisText(
                                        text = "예상 퇴직금",
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                    OdometerText(
                                        text = PayrollCalculator.formatWon(severancePay),
                                        style = IrisTheme.typography.largeTitle,
                                        color = if (severanceResult.first) semantic.success else colors.contentTertiary
                                    )
                                    AlbaMetricTile(modifier = Modifier.fillMaxWidth()) {
                                        IrisText(
                                            text = severanceResult.second,
                                            style = IrisTheme.typography.bodySmall,
                                            color = colors.contentSecondary
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            AlbaSurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(AlbaIris.spacing.md)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisTextField(
                                        value = monthlyGrossText,
                                        onValueChange = { monthlyGrossText = it.filter(Char::isDigit).take(9) },
                                        placeholder = "1800000",
                                        label = "세전 금액 (원)",
                                        textStyle = IrisTheme.typography.body.tnum(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    IrisSegmentedTabs(
                                        options = listOf("무공제", "3.3%", "4대보험", "일용직"),
                                        selectedIndex = taxIndex,
                                        onSelectedChange = { taxIndex = it }
                                    )
                                }
                            }
                            AlbaHeroCard(
                                modifier = Modifier.fillMaxWidth(),
                                accentColor = colors.accent,
                                contentPadding = PaddingValues(AlbaIris.spacing.lg)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                                    IrisText(
                                        text = "예상 실수령액",
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                    OdometerText(
                                        text = PayrollCalculator.formatWon((monthlyGross - taxAmount).coerceAtLeast(0L)),
                                        style = IrisTheme.typography.largeTitle,
                                        color = colors.accentText
                                    )
                                    AlbaMetricTile(modifier = Modifier.fillMaxWidth()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                                            CalcRow("세전 금액", PayrollCalculator.formatWon(monthlyGross))
                                            CalcRow("공제 세액 (${selectedTaxMode.shortLabel})", "-${PayrollCalculator.formatWon(taxAmount)}")
                                            if (selectedTaxMode == TaxMode.DAILY_WORKER) {
                                                IrisText(
                                                    text = "※ 일용직 원천징수는 '1일 일당' 기준 15만원 비과세 후 2.97%(소득세 1,000원 미만 소액부징수 면제)가 적용됩니다.",
                                                    style = IrisTheme.typography.caption,
                                                    color = semantic.warning,
                                                    modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcRow(label: String, value: String) {
    val colors = IrisTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisText(label, style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
        IrisText(
            text = value,
            style = IrisTheme.typography.headline.copy(fontWeight = FontWeight.SemiBold).tnum(),
            color = colors.content
        )
    }
}
