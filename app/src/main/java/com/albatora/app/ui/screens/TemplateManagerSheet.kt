package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FeeType
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.PayType
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TaxMode
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import java.util.UUID

@Composable
internal fun TemplateManagerSheet(
    visible: Boolean,
    templates: List<ShortTermTemplate>,
    defaultMinWage: Long,
    onDismiss: () -> Unit,
    onUpsertTemplate: (ShortTermTemplate) -> Unit,
    onDeleteTemplate: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    var editing by remember(visible) { mutableStateOf<ShortTermTemplate?>(null) }
    var creating by remember(visible) { mutableStateOf(false) }

    val showEditor = creating || editing != null

    IrisBottomSheet(
        visible = visible,
        onDismissRequest = onDismiss,
        showHandle = true,
        floatingCard = true
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AlbaIris.spacing.lg)
                .padding(top = AlbaIris.spacing.xs, bottom = AlbaIris.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
        ) {
            if (!showEditor) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisText("단기 템플릿 관리", style = IrisTheme.typography.title, color = colors.content)
                    AlbaStatusPill(
                        text = "+ 새 템플릿",
                        backgroundColor = semantic.infoSoft,
                        contentColor = colors.accentText,
                        onClick = { creating = true }
                    )
                }
                if (templates.isEmpty()) {
                    IrisText(
                        text = "저장된 단기 템플릿이 없습니다. 자주 나가는 단기 근무를 등록하면 달력에서 원탭으로 찍을 수 있어요.",
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                } else {
                    templates.forEach { tpl ->
                        AlbaMetricTile(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(AlbaIris.spacing.sm),
                            onClick = { editing = tpl }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AlbaIconTile(tpl.emoji.ifBlank { "store" }, Color(tpl.colorHex), size = 38.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IrisText(tpl.name, style = IrisTheme.typography.headline, color = colors.content)
                                    IrisText(
                                        text = "${PayrollCalculator.formatMinutes(tpl.startMinute)}-${PayrollCalculator.formatMinutes(tpl.endMinute)} · ${tpl.payType.label} ${PayrollCalculator.formatWon(tpl.unitAmount)} · ${tpl.taxMode.shortLabel}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentSecondary
                                    )
                                }
                                IrisIconButton(
                                    icon = AlbaIcons.Copy,
                                    onClick = {
                                        onUpsertTemplate(
                                            tpl.copy(
                                                id = "tpl_${UUID.randomUUID()}",
                                                name = "${tpl.name} (복사)"
                                            )
                                        )
                                        onNotify("'${tpl.name}' 템플릿을 복제했습니다")
                                    },
                                    contentDescription = "복제",
                                    style = IconButtonStyle.Plain,
                                    size = 34.dp
                                )
                                IrisIconButton(
                                    icon = IrisIcons.Trash,
                                    onClick = {
                                        onDeleteTemplate(tpl.id)
                                        onNotify("'${tpl.name}' 템플릿을 삭제했습니다")
                                    },
                                    contentDescription = "삭제",
                                    style = IconButtonStyle.Plain,
                                    tint = colors.destructive,
                                    size = 34.dp
                                )
                            }
                        }
                    }
                }
            } else {
                TemplateEditorForm(
                    existing = editing,
                    defaultMinWage = defaultMinWage,
                    onCancel = {
                        creating = false
                        editing = null
                    },
                    onSave = { saved ->
                        onUpsertTemplate(saved)
                        onNotify("'${saved.name}' 템플릿을 저장했습니다")
                        creating = false
                        editing = null
                    }
                )
            }
        }
    }
}

@Composable
private fun TemplateEditorForm(
    existing: ShortTermTemplate?,
    defaultMinWage: Long,
    onCancel: () -> Unit,
    onSave: (ShortTermTemplate) -> Unit
) {
    val colors = IrisTheme.colors
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var startMin by remember(existing) { mutableIntStateOf(existing?.startMinute ?: 9 * 60) }
    var endMin by remember(existing) { mutableIntStateOf(existing?.endMinute ?: 18 * 60) }
    var payType by remember(existing) { mutableStateOf(existing?.payType ?: PayType.DAILY) }
    var amountText by remember(existing) { mutableStateOf((existing?.unitAmount ?: if (payType == PayType.HOURLY) defaultMinWage else 130_000L).toString()) }
    var breakText by remember(existing) { mutableStateOf((existing?.breakMinutes ?: 60).toString()) }
    var breakPayType by remember(existing) { mutableStateOf(existing?.breakPayType ?: BreakPayType.UNPAID) }
    var taxMode by remember(existing) { mutableStateOf(existing?.taxMode ?: TaxMode.DAILY_WORKER) }
    var customTaxRateText by remember(existing) { mutableStateOf(existing?.customTaxRatePercent?.takeIf { it > 0.0 }?.toString().orEmpty()) }
    var dailyLocalTax by remember(existing) { mutableStateOf(existing?.dailyWorkerIncludeLocalTax ?: true) }
    var insuranceComponents by remember(existing) { mutableStateOf(existing?.insuranceComponents ?: FourMajorInsuranceSelection()) }
    var agencyFeeText by remember(existing) { mutableStateOf(existing?.agencyFeeValue?.takeIf { it > 0.0 }?.toString().orEmpty()) }
    var agencyFeeType by remember(existing) { mutableStateOf(existing?.agencyFeeType ?: FeeType.PERCENT) }
    var nonTaxableText by remember(existing) { mutableStateOf(existing?.employerNonTaxableAllowance?.takeIf { it > 0L }?.toString().orEmpty()) }
    var memo by remember(existing) { mutableStateOf(existing?.memo.orEmpty()) }
    var pickTimeMode by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
        IrisText(
            text = if (existing == null) "새 단기 템플릿" else "템플릿 수정",
            style = IrisTheme.typography.title,
            color = colors.content
        )
        IrisTextField(name, { name = it }, placeholder = "예: 주말 물류센터", label = "템플릿 이름")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IrisSecondaryButton("시작 ${PayrollCalculator.formatMinutes(startMin)}", { pickTimeMode = "s" }, compact = true, modifier = Modifier.weight(1f))
            IrisSecondaryButton("종료 ${PayrollCalculator.formatMinutes(endMin)}", { pickTimeMode = "e" }, compact = true, modifier = Modifier.weight(1f))
        }
        IrisSegmentedTabs(
            options = listOf("시급", "일당", "건당"),
            selectedIndex = payType.ordinal,
            onSelectedChange = { payType = PayType.entries[it] }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IrisTextField(amountText, { amountText = it.filter(Char::isDigit).take(7) }, placeholder = "130000", label = "${payType.label} (원)", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
            IrisTextField(breakText, { breakText = it.filter(Char::isDigit).take(3) }, placeholder = "60", label = "휴게 (분)", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.75f))
        }
        IrisSegmentedTabs(
            options = listOf("무급 휴게", "유급 휴게"),
            selectedIndex = if (breakPayType == BreakPayType.UNPAID) 0 else 1,
            onSelectedChange = { breakPayType = if (it == 0) BreakPayType.UNPAID else BreakPayType.PAID }
        )
        IrisText("기본 세금 · 수수료 · 비과세", style = IrisTheme.typography.sectionHeader, color = colors.contentSecondary)
        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
            items(TaxMode.entries.size) { idx ->
                val mode = TaxMode.entries[idx]
                IrisChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
            }
        }
        TaxParityDetailsSection(
            taxMode = taxMode,
            customTaxRateText = customTaxRateText,
            onCustomTaxRateChange = { customTaxRateText = it },
            dailyWorkerIncludeLocalTax = dailyLocalTax,
            onDailyWorkerLocalTaxChange = { dailyLocalTax = it },
            insuranceComponents = insuranceComponents,
            onInsuranceComponentsChange = { insuranceComponents = it }
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IrisTextField(agencyFeeText, { agencyFeeText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(8) }, placeholder = "0", label = "소개수수료 (${agencyFeeType.label})", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            IrisSegmentedTabs(
                options = listOf("%", "원"),
                selectedIndex = if (agencyFeeType == FeeType.PERCENT) 0 else 1,
                onSelectedChange = { agencyFeeType = if (it == 0) FeeType.PERCENT else FeeType.FIXED },
                modifier = Modifier.weight(0.65f)
            )
        }
        IrisTextField(nonTaxableText, { nonTaxableText = it.filter(Char::isDigit).take(7) }, placeholder = "0", label = "비과세 식대·교통비 (지급)", textStyle = IrisTheme.typography.body.tnum(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        IrisTextField(memo, { memo = it }, placeholder = "메모 (선택)", label = "메모")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IrisSecondaryButton("취소", onCancel, modifier = Modifier.weight(0.7f))
            IrisPrimaryButton(
                text = "저장",
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1f),
                onClick = {
                    onSave(
                        (existing ?: ShortTermTemplate(id = "tpl_${UUID.randomUUID()}", name = name.trim())).copy(
                            name = name.trim(),
                            startMinute = startMin,
                            endMinute = endMin,
                            payType = payType,
                            unitAmount = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: defaultMinWage,
                            breakMinutes = breakText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                            breakPayType = breakPayType,
                            taxMode = taxMode,
                            customTaxRatePercent = customTaxRateText.toDoubleOrNull()?.coerceIn(0.0, 99.0) ?: 0.0,
                            dailyWorkerIncludeLocalTax = dailyLocalTax,
                            insuranceComponents = insuranceComponents,
                            agencyFeeValue = agencyFeeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            agencyFeeType = agencyFeeType,
                            employerNonTaxableAllowance = nonTaxableText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                            memo = memo.trim()
                        )
                    )
                }
            )
        }
    }

    AlbaTimePickerDialog(
        visible = pickTimeMode != null,
        title = if (pickTimeMode == "s") "시작 시각" else "종료 시각",
        initialMinuteOfDay = if (pickTimeMode == "s") startMin else endMin,
        onDismiss = { pickTimeMode = null },
        onConfirm = {
            if (pickTimeMode == "s") startMin = it else endMin = it
            pickTimeMode = null
        }
    )
}
