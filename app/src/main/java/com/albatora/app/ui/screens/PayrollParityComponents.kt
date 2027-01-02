package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.ShiftOverlapConflict
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.TaxMode
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.inputs.IrisCheckbox
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField

@Composable
internal fun TaxParityDetailsSection(
    taxMode: TaxMode,
    customTaxRateText: String,
    onCustomTaxRateChange: (String) -> Unit,
    dailyWorkerIncludeLocalTax: Boolean,
    onDailyWorkerLocalTaxChange: (Boolean) -> Unit,
    insuranceComponents: FourMajorInsuranceSelection,
    onInsuranceComponentsChange: (FourMajorInsuranceSelection) -> Unit
) {
    val colors = IrisTheme.colors
    when (taxMode) {
        TaxMode.CUSTOM -> {
            IrisTextField(
                value = customTaxRateText,
                onValueChange = { raw ->
                    onCustomTaxRateChange(raw.filter { it.isDigit() || it == '.' }.take(5))
                },
                placeholder = "예: 3.3",
                label = "직접 입력 세율 (%)",
                textStyle = IrisTheme.typography.body.tnum(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        TaxMode.DAILY_WORKER -> {
            AlbaMetricTile(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                        IrisText(
                            text = "지방소득세 포함 (2.97%)",
                            style = IrisTheme.typography.bodySmall,
                            color = colors.content
                        )
                        IrisText(
                            text = "일 15만원 비과세 · 소득세 1,000원 미만 소액부징수 자동 면제",
                            style = IrisTheme.typography.caption,
                            color = colors.contentSecondary
                        )
                    }
                    IrisSwitch(
                        checked = dailyWorkerIncludeLocalTax,
                        onCheckedChange = onDailyWorkerLocalTaxChange
                    )
                }
            }
        }
        TaxMode.INSURANCE_4 -> {
            AlbaMetricTile(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(AlbaIris.spacing.sm)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IrisText(
                            text = "4대보험 항목별 선택",
                            style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.content
                        )
                        IrisText(
                            text = "합계 ${insuranceComponents.effectivePercentLabel()}",
                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Bold).tnum(),
                            color = colors.accentText
                        )
                    }
                    InsuranceCheckRow(
                        label = "국민연금 (4.75%)",
                        checked = insuranceComponents.nationalPension,
                        onToggle = {
                            onInsuranceComponentsChange(insuranceComponents.copy(nationalPension = it))
                        }
                    )
                    InsuranceCheckRow(
                        label = "건강보험 (3.595%)",
                        checked = insuranceComponents.healthInsurance,
                        onToggle = { checked ->
                            onInsuranceComponentsChange(
                                insuranceComponents.copy(
                                    healthInsurance = checked,
                                    longTermCare = if (!checked) false else insuranceComponents.longTermCare
                                )
                            )
                        }
                    )
                    InsuranceCheckRow(
                        label = "장기요양보험 (0.475%)",
                        checked = insuranceComponents.healthInsurance && insuranceComponents.longTermCare,
                        enabled = insuranceComponents.healthInsurance,
                        onToggle = {
                            onInsuranceComponentsChange(insuranceComponents.copy(longTermCare = it))
                        }
                    )
                    InsuranceCheckRow(
                        label = "고용보험 (0.90%)",
                        checked = insuranceComponents.employmentInsurance,
                        onToggle = {
                            onInsuranceComponentsChange(insuranceComponents.copy(employmentInsurance = it))
                        }
                    )
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun InsuranceCheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onToggle: (Boolean) -> Unit
) {
    val colors = IrisTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .albaPressable(
                enabled = enabled,
                shape = AlbaIris.shapes.xs,
                pressedScale = 0.985f,
                haptic = IrisHaptic.Tick,
                onClick = { onToggle(!checked) }
            )
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IrisCheckbox(checked = checked, onCheckedChange = { if (enabled) onToggle(it) }, enabled = enabled)
        IrisText(
            text = label,
            style = IrisTheme.typography.bodySmall.tnum(),
            color = if (enabled) colors.content else colors.contentTertiary
        )
    }
}

@Composable
internal fun ShiftOverlapWarningBanner(
    conflicts: List<ShiftOverlapConflict>,
    modifier: Modifier = Modifier
) {
    if (conflicts.isEmpty()) return
    val semantic = AlbaTheme.semantic
    AlbaMetricTile(
        modifier = modifier.fillMaxWidth(),
        containerColor = semantic.warningSoft,
        contentPadding = PaddingValues(AlbaIris.spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
            verticalAlignment = Alignment.Top
        ) {
            IrisIcon(AlbaIcons.AlertTriangle, null, tint = semantic.onWarningSoft, size = 18.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                IrisText(
                    text = "시간 중복 경고 (${conflicts.size}건)",
                    style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = semantic.onWarningSoft
                )
                conflicts.take(3).forEach { c ->
                    IrisText(
                        text = "• ${c.otherTitle} (${c.otherDateOrDay} ${c.otherTimeRange}, ${c.overlapMinutes}분 겹침)",
                        style = IrisTheme.typography.caption.tnum(),
                        color = semantic.onWarningSoft
                    )
                }
            }
        }
    }
}
