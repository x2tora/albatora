package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.TaxMode
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.OdometerText
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import kotlin.math.roundToLong

@Composable
fun CalculatorScreen(
    defaultMinWage: Long,
    onCreateJobWithWage: (Long) -> Unit,
    onBack: (() -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: androidx.compose.ui.unit.Dp = 16.dp
) {
    val colors = ToraTheme.colors
    var tab by remember { mutableIntStateOf(0) } // 0=시급, 1=주휴, 2=퇴직금, 3=세금
    var wageText by remember { mutableStateOf(defaultMinWage.toString()) }
    var dailyHoursText by remember { mutableStateOf("6") }
    var weeklyDaysText by remember { mutableStateOf("5") }
    var monthsWorkedText by remember { mutableStateOf("12") }
    var monthlyGrossText by remember { mutableStateOf("1800000") }
    var taxIndex by remember { mutableIntStateOf(1) } // 0=무공제, 1=3.3%, 2=4대보험, 3=일용직

    val wage = wageText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val dailyHours = dailyHoursText.toDoubleOrNull()?.coerceIn(0.0, 24.0) ?: 0.0
    val weeklyDays = weeklyDaysText.toIntOrNull()?.coerceIn(0, 7) ?: 0
    val weeklyHours = dailyHours * weeklyDays
    val monthsWorked = monthsWorkedText.toIntOrNull()?.coerceAtLeast(0) ?: 0
    val monthlyGross = monthlyGrossText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L

    val weeklyBasePay = (wage * weeklyHours).roundToLong()
    val weeklyHolidayPay = if (weeklyHours >= 15.0) {
        ((weeklyHours.coerceAtMost(40.0) / 40.0) * 8.0 * wage).roundToLong()
    } else 0L
    val estimatedMonthlyPay = ((weeklyBasePay + weeklyHolidayPay) * 4.345).roundToLong()
    val severanceResult = remember(monthlyGross, monthsWorked, weeklyHours) {
        PayrollCalculator.calculateSeverancePay(
            monthlyAvgWage = monthlyGross,
            workedDays = monthsWorked * 30L,
            weeklyAvgHours = weeklyHours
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        if (onBack != null) {
            CollapsingTopBar(
                title = "급여 계산기",
                collapseFraction = 1f,
                navigationIcon = {
                    ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
                }
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .elasticOverscroll(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToraSegmentedControl(
                    options = listOf("시급/월급", "주휴수당", "퇴직금", "세금/공제"),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )
            }

            when (tab) {
                0, 1 -> {
                    item {
                        ToraCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ToraTextField(
                                    value = wageText,
                                    onValueChange = { wageText = it.filter(Char::isDigit).take(7) },
                                    placeholder = defaultMinWage.toString(),
                                    label = "시급 (원)",
                                    useTnum = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ToraTextField(
                                        value = dailyHoursText,
                                        onValueChange = { dailyHoursText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(4) },
                                        placeholder = "6",
                                        label = "1일 근무 시간",
                                        useTnum = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    ToraTextField(
                                        value = weeklyDaysText,
                                        onValueChange = { weeklyDaysText = it.filter(Char::isDigit).take(1) },
                                        placeholder = "5",
                                        label = "주 근무 일수",
                                        useTnum = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    item {
                        ToraCard(contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                BasicText(
                                    if (tab == 0) "예상 월 급여 (주휴 포함)" else "예상 주휴수당 (주 단위)",
                                    style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                                )
                                OdometerText(
                                    text = PayrollCalculator.formatWon(if (tab == 0) estimatedMonthlyPay else weeklyHolidayPay),
                                    style = ToraTheme.typography.display,
                                    color = colors.brand
                                )
                                ToraDivider()
                                CalcRow("주간 근무 시간", String.format("%.1f시간", weeklyHours))
                                CalcRow("주간 기본급", PayrollCalculator.formatWon(weeklyBasePay))
                                CalcRow("주휴수당 (주 15h+)", PayrollCalculator.formatWon(weeklyHolidayPay))
                                CalcRow("실효 시급", if (weeklyHours > 0) PayrollCalculator.formatWon(((weeklyBasePay + weeklyHolidayPay) / weeklyHours).roundToLong()) else "-")
                                ToraButton(
                                    text = "이 시급으로 정규 알바 등록",
                                    onClick = { onCreateJobWithWage(wage.coerceAtLeast(1L)) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
                2 -> {
                    item {
                        ToraCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ToraTextField(
                                    value = monthlyGrossText,
                                    onValueChange = { monthlyGrossText = it.filter(Char::isDigit).take(9) },
                                    placeholder = "1800000",
                                    label = "최근 3개월 월 평균 급여 (원)",
                                    useTnum = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                ToraTextField(
                                    value = monthsWorkedText,
                                    onValueChange = { monthsWorkedText = it.filter(Char::isDigit).take(3) },
                                    placeholder = "12",
                                    label = "총 근무 개월 수",
                                    useTnum = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                    }
                    item {
                        ToraCard(contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                BasicText("예상 퇴직금", style = ToraTheme.typography.caption.copy(color = colors.textTertiary))
                                OdometerText(
                                    text = PayrollCalculator.formatWon(severancePay),
                                    style = ToraTheme.typography.display,
                                    color = if (monthsWorked >= 12) colors.success else colors.textTertiary
                                )
                                BasicText(
                                    if (monthsWorked >= 12) "계속근로 1년 이상 기준 추정액입니다 (주 15시간 이상 조건)." else "퇴직금은 계속근로 12개월 이상부터 발생합니다.",
                                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                                )
                            }
                        }
                    }
                }
                else -> {
                    item {
                        ToraCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                ToraTextField(
                                    value = monthlyGrossText,
                                    onValueChange = { monthlyGrossText = it.filter(Char::isDigit).take(9) },
                                    placeholder = "1800000",
                                    label = "세전 금액 (원)",
                                    useTnum = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                ToraSegmentedControl(
                                    options = listOf("무공제", "3.3%", "4대보험", "일용직"),
                                    selectedIndex = taxIndex,
                                    onSelect = { taxIndex = it }
                                )
                            }
                        }
                    }
                    item {
                        ToraCard(contentPadding = PaddingValues(18.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                BasicText("예상 실수령액", style = ToraTheme.typography.caption.copy(color = colors.textTertiary))
                                OdometerText(
                                    text = PayrollCalculator.formatWon((monthlyGross - taxAmount).coerceAtLeast(0L)),
                                    style = ToraTheme.typography.display,
                                    color = colors.brand
                                )
                                ToraDivider()
                                CalcRow("세전 금액", PayrollCalculator.formatWon(monthlyGross))
                                CalcRow("공제 세액 (${selectedTaxMode.shortLabel})", "-${PayrollCalculator.formatWon(taxAmount)}")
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
    val colors = ToraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        BasicText(label, style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
        BasicText(value, style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold).tnum())
    }
}
