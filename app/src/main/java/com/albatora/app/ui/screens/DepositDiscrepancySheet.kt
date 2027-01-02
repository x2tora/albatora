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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.ExportManager
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.SettlementDiscrepancyAnalyzer
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.model.ActualSettlementRecord
import com.albatora.app.model.Job
import com.albatora.app.ui.theme.AlbaDatePickerDialog
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.OdometerText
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
import dev.irisui.popups.IrisBottomSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import kotlin.math.abs

@Composable
internal fun DepositDiscrepancySheet(
    visible: Boolean,
    title: String,
    jobIdKey: String,
    expectedSummary: SettlementSummary,
    job: Job?,
    savedRecords: List<ActualSettlementRecord>,
    onDismiss: () -> Unit,
    onSave: (ActualSettlementRecord) -> Unit,
    onDelete: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic

    val periodStartIso = remember(expectedSummary.periodStart) { PayrollCalculator.formatDate(expectedSummary.periodStart) }
    val periodEndIso = remember(expectedSummary.periodEnd) { PayrollCalculator.formatDate(expectedSummary.periodEnd) }
    val existingForPeriod = remember(visible, savedRecords, jobIdKey, periodStartIso, periodEndIso) {
        savedRecords.firstOrNull {
            it.jobId == jobIdKey && it.periodStartIso == periodStartIso && it.periodEndIso == periodEndIso
        }
    }

    var actualAmountText by remember(visible, existingForPeriod, expectedSummary.totalNetPay) {
        mutableStateOf((existingForPeriod?.actualDepositedWon ?: expectedSummary.totalNetPay).toString())
    }
    var depositedDateIso by remember(visible, existingForPeriod) {
        mutableStateOf(existingForPeriod?.depositedDateIso ?: PayrollCalculator.formatDate(LocalDate.now()))
    }
    var memo by remember(visible, existingForPeriod) {
        mutableStateOf(existingForPeriod?.memo.orEmpty())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val actualAmount = actualAmountText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
    val report = remember(title, expectedSummary, actualAmount, job) {
        SettlementDiscrepancyAnalyzer.analyze(
            title = title,
            expectedSummary = expectedSummary,
            actualDepositedWon = actualAmount,
            job = job
        )
    }

    val periodHistory = remember(savedRecords, jobIdKey) {
        savedRecords.filter { jobIdKey == "ALL" || it.jobId == jobIdKey }
            .sortedByDescending { it.depositedDateIso }
            .take(5)
    }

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
            IrisText("입금 대조 · 차액 분석", style = IrisTheme.typography.title, color = colors.content)
            IrisText(
                text = "$title · $periodStartIso ~ $periodEndIso",
                style = IrisTheme.typography.caption.tnum(),
                color = colors.contentSecondary
            )

            AlbaMetricTile(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(AlbaIris.spacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        IrisText("예상 실수령액", style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        IrisText(
                            text = PayrollCalculator.formatWon(expectedSummary.totalNetPay),
                            style = IrisTheme.typography.headline.tnum(),
                            color = colors.content
                        )
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        IrisText("차액 (실제 - 예상)", style = IrisTheme.typography.caption, color = colors.contentTertiary)
                        val diffColor = when {
                            abs(report.differenceWon) <= 10L -> semantic.success
                            report.differenceWon < 0L -> semantic.danger
                            else -> colors.accentText
                        }
                        val sign = if (report.differenceWon > 0L) "+" else ""
                        OdometerText(
                            text = "$sign${PayrollCalculator.formatWon(report.differenceWon)}",
                            style = IrisTheme.typography.headline,
                            color = diffColor
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                verticalAlignment = Alignment.Bottom
            ) {
                IrisTextField(
                    value = actualAmountText,
                    onValueChange = { actualAmountText = it.filter(Char::isDigit).take(10) },
                    placeholder = expectedSummary.totalNetPay.toString(),
                    label = "실제 입금액 (원)",
                    textStyle = IrisTheme.typography.body.tnum(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                IrisSecondaryButton(
                    text = depositedDateIso,
                    onClick = { showDatePicker = true },
                    compact = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
                )
            }

            IrisTextField(
                value = memo,
                onValueChange = { memo = it },
                placeholder = "예: 통장 입금 내역 메모",
                label = "메모 (선택)"
            )

            // Diagnosis card
            AlbaMetricTile(
                modifier = Modifier.fillMaxWidth(),
                containerColor = when {
                    abs(report.differenceWon) <= 10L -> semantic.successSoft
                    report.differenceWon < 0L -> semantic.warningSoft
                    else -> semantic.infoSoft
                },
                contentPadding = PaddingValues(AlbaIris.spacing.sm)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                    val textColor = when {
                        abs(report.differenceWon) <= 10L -> semantic.onSuccessSoft
                        report.differenceWon < 0L -> semantic.onWarningSoft
                        else -> colors.accentText
                    }
                    IrisText(
                        text = report.summary,
                        style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold).tnum(),
                        color = textColor
                    )
                    report.causes.forEach { cause ->
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            val sign = if (cause.estimatedAmountWon > 0L) "+" else ""
                            IrisText(
                                text = "• ${cause.kind.label} ($sign${PayrollCalculator.formatWon(cause.estimatedAmountWon)})",
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                color = textColor
                            )
                            IrisText(
                                text = cause.explanation,
                                style = IrisTheme.typography.caption,
                                color = colors.contentSecondary
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
            ) {
                IrisSecondaryButton(
                    text = "PNG 리포트",
                    leadingIcon = AlbaIcons.Share,
                    compact = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                ExportManager.renderDiscrepancyReportPngUri(context, report)
                            }
                            res.onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "입금 대조 리포트 공유") }
                                .onFailure { onNotify("리포트 PNG 생성 실패") }
                        }
                    }
                )
                IrisSecondaryButton(
                    text = "PDF 리포트",
                    leadingIcon = AlbaIcons.Download,
                    compact = true,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                ExportManager.renderDiscrepancyReportPdfUri(context, report)
                            }
                            res.onSuccess { uri -> ExportManager.shareUri(context, uri, "application/pdf", "입금 대조 리포트 PDF 공유") }
                                .onFailure { onNotify("리포트 PDF 생성 실패") }
                        }
                    }
                )
            }

            IrisPrimaryButton(
                text = if (existingForPeriod != null) "입금 대조 내역 업데이트" else "입금 대조 내역 저장",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val rec = ActualSettlementRecord(
                        id = existingForPeriod?.id ?: "stl_${UUID.randomUUID()}",
                        jobId = jobIdKey,
                        periodStartIso = periodStartIso,
                        periodEndIso = periodEndIso,
                        expectedNetPay = expectedSummary.totalNetPay,
                        actualDepositedWon = actualAmount,
                        depositedDateIso = depositedDateIso,
                        memo = memo.trim(),
                        createdAtMillis = existingForPeriod?.createdAtMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                    onSave(rec)
                    onNotify("입금 대조 내역을 저장했습니다")
                }
            )

            if (periodHistory.isNotEmpty()) {
                IrisText(
                    text = "최근 저장한 대조 기록",
                    style = IrisTheme.typography.sectionHeader,
                    color = colors.contentSecondary,
                    modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                )
                periodHistory.forEach { item ->
                    val diff = item.actualDepositedWon - item.expectedNetPay
                    val sign = if (diff > 0L) "+" else ""
                    AlbaMetricTile(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                IrisText(
                                    text = "${item.periodStartIso} ~ ${item.periodEndIso}",
                                    style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
                                    color = colors.content
                                )
                                IrisText(
                                    text = "실제 ${PayrollCalculator.formatWon(item.actualDepositedWon)} · 차액 $sign${PayrollCalculator.formatWon(diff)}",
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = if (diff < 0L) semantic.danger else colors.contentSecondary
                                )
                            }
                            AlbaStatusPill(
                                text = item.depositedDateIso.takeLast(5),
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.contentSecondary
                            )
                            IrisIconButton(
                                icon = IrisIcons.Trash,
                                onClick = {
                                    onDelete(item.id)
                                    onNotify("입금 대조 기록을 삭제했습니다")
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
        }
    }

    AlbaDatePickerDialog(
        visible = showDatePicker,
        title = "실제 입금일 선택",
        initialDate = PayrollCalculator.parseDate(depositedDateIso),
        onDismiss = { showDatePicker = false },
        onConfirm = {
            depositedDateIso = PayrollCalculator.formatDate(it)
            showDatePicker = false
        }
    )
}
