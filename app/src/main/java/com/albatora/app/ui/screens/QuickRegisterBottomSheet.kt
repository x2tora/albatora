package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.domain.ShiftTextParser
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import java.time.LocalDate
import java.util.UUID

/**
 * One-stop Quick Register bottom sheet in ColorOS 17 Iris glass styling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRegisterBottomSheet(
    show: Boolean,
    state: AlbaToraDataState,
    today: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onSaveRecord: (WorkRecord) -> Unit,
    onStartLiveStopwatch: (title: String, iconKey: String, kind: JobKind, payType: PayType, unitAmount: Long, jobId: String?, colorHex: Long) -> Unit,
    onOpenAddRegularJob: () -> Unit,
    onOpenFullShortTerm: (dateIso: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var pasteText by remember(show) { mutableStateOf("") }
    var title by remember(show) { mutableStateOf("") }
    var date by remember(show, today) { mutableStateOf(today) }
    var startMin by remember(show) { mutableIntStateOf(9 * 60) }
    var endMin by remember(show) { mutableIntStateOf(18 * 60) }
    var payType by remember(show) { mutableStateOf(PayType.HOURLY) }
    var amountText by remember(show) { mutableStateOf(state.settings.defaultMinWage.toString()) }
    var tagsText by remember(show) { mutableStateOf("") }
    var selectedColor by remember(show) { mutableStateOf(0xFF6038FFL) }
    var selectedIcon by remember(show) { mutableStateOf("store") }
    var selectedJobId by remember(show) { mutableStateOf<String?>(null) }
    var paymentStatus by remember(show) { mutableStateOf(PaymentStatus.UNPAID) }
    var pickTimeMode by remember { mutableStateOf<String?>(null) }

    val selectedJob = remember(state.jobs, selectedJobId) {
        selectedJobId?.let { id -> state.jobs.find { it.id == id } }
    }
    val draftConflicts = remember(state, date, startMin, endMin, selectedJobId) {
        if (!show || (state.jobs.isEmpty() && state.records.isEmpty())) emptyList()
        else ShiftConflictDetector.findConflictsForRecord(
            state = state,
            candidate = WorkRecord(
                id = "__qr_draft__",
                jobId = selectedJobId,
                title = title,
                date = PayrollCalculator.formatDate(date),
                startMinute = startMin,
                endMinute = endMin
            )
        )
    }

    fun applyParsed(raw: String) {
        val parsed = ShiftTextParser.parse(raw, today)
        parsed.title?.let { title = it }
        parsed.date?.let { date = it }
        parsed.startMinute?.let { startMin = it }
        parsed.endMinute?.let { endMin = it }
        parsed.payType?.let { payType = it }
        parsed.amount?.let { amountText = it.toString() }
        if (parsed.tags.isNotEmpty()) {
            tagsText = parsed.tags.joinToString(" ") { "#$it" }
        }
        onNotify("문장에서 근무 정보를 자동으로 채웠습니다")
    }

    IrisBottomSheet(
        visible = show,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisText(
                    text = "빠른 등록",
                    style = IrisTheme.typography.title,
                    color = colors.content
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IrisChip(
                        text = "고정 근무",
                        selected = false,
                        onClick = {
                            onDismiss()
                            onOpenAddRegularJob()
                        }
                    )
                    IrisChip(
                        text = "상세 입력",
                        selected = false,
                        onClick = {
                            onDismiss()
                            onOpenFullShortTerm(PayrollCalculator.formatDate(date))
                        }
                    )
                }
            }

            // Smart paste & auto-parse bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IrisTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = "예: 12/22 14:00~20:00 13만원",
                    leadingIcon = AlbaIcons.Paste,
                    modifier = Modifier.weight(1f)
                )
                IrisSecondaryButton(
                    text = if (pasteText.isBlank()) "붙여넣기" else "분석",
                    onClick = {
                        val src = if (pasteText.isBlank()) {
                            clipboard.getText()?.text.orEmpty()
                        } else {
                            pasteText
                        }
                        if (src.isBlank()) {
                            onNotify("붙여넣을 문자가 없습니다")
                        } else {
                            pasteText = src
                            applyParsed(src)
                        }
                    }
                )
            }

            // Existing jobs/templates auto-suggest strip
            if (state.jobs.isNotEmpty() || state.templates.isNotEmpty()) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(state.jobs.filter { !it.isArchived }, key = { "qr_job_${it.id}" }) { job ->
                        IrisChip(
                            text = job.name,
                            selected = selectedJobId == job.id,
                            onClick = {
                                selectedJobId = job.id
                                title = job.name
                                payType = job.payType
                                amountText = PayrollCalculator.effectiveJobWage(job, date).toString()
                                selectedColor = job.colorHex
                                selectedIcon = job.emoji.ifBlank { "store" }
                                job.schedules.firstOrNull { it.dayOfWeek == date.dayOfWeek.value }?.let { slot ->
                                    startMin = slot.startMinute
                                    endMin = slot.endMinute
                                }
                            }
                        )
                    }
                    items(state.templates, key = { "qr_tpl_${it.id}" }) { tpl ->
                        IrisChip(
                            text = tpl.name,
                            selected = title == tpl.name,
                            onClick = {
                                selectedJobId = null
                                title = tpl.name
                                payType = tpl.payType
                                amountText = tpl.unitAmount.toString()
                                startMin = tpl.startMinute
                                endMin = tpl.endMinute
                                selectedColor = tpl.colorHex
                                selectedIcon = tpl.emoji.ifBlank { "store" }
                            }
                        )
                    }
                }
            }

            IrisTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "근무지 이름 (비워두면 '단기 근무')",
                label = "근무지"
            )

            // Date + quick duration presets
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IrisChip(
                    text = "오늘",
                    selected = date == today,
                    onClick = { date = today }
                )
                IrisChip(
                    text = "어제",
                    selected = date == today.minusDays(1),
                    onClick = { date = today.minusDays(1) }
                )
                listOf(4, 6, 8).forEach { hrs ->
                    val targetEnd = (startMin + hrs * 60) % (24 * 60)
                    IrisChip(
                        text = "${hrs}h",
                        selected = PayrollCalculator.rawDurationMinutes(startMin, endMin) == hrs * 60,
                        onClick = { endMin = targetEnd }
                    )
                }
            }

            // Time pickers + payment status toggle
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IrisSecondaryButton(
                    text = "출근 ${PayrollCalculator.formatMinutes(startMin)}",
                    onClick = { pickTimeMode = "start" },
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                IrisSecondaryButton(
                    text = "퇴근 ${PayrollCalculator.formatMinutes(endMin)}",
                    onClick = { pickTimeMode = "end" },
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
            }
            IrisSegmentedTabs(
                options = listOf("입금 대기", "입금 완료"),
                selectedIndex = if (paymentStatus == PaymentStatus.UNPAID) 0 else 1,
                onSelectedChange = { paymentStatus = if (it == 0) PaymentStatus.UNPAID else PaymentStatus.PAID }
            )
            ShiftOverlapWarningBanner(conflicts = draftConflicts)

            // Pay type & amount
            IrisSegmentedTabs(
                options = listOf("시급", "일당", "건당"),
                selectedIndex = when (payType) {
                    PayType.HOURLY -> 0
                    PayType.DAILY -> 1
                    PayType.PER_TASK -> 2
                },
                onSelectedChange = { idx ->
                    payType = when (idx) {
                        0 -> PayType.HOURLY
                        1 -> PayType.DAILY
                        else -> PayType.PER_TASK
                    }
                    if (payType == PayType.HOURLY && (amountText.toLongOrNull() ?: 0L) > 50_000L) {
                        amountText = state.settings.defaultMinWage.toString()
                    } else if (payType == PayType.DAILY && (amountText.toLongOrNull() ?: 0L) < 30_000L) {
                        amountText = "130000"
                    }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IrisTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(7) },
                    placeholder = "금액",
                    label = "${payType.label} (원)",
                    textStyle = IrisTheme.typography.body.tnum(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                IrisTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    placeholder = "#대타 #야간",
                    label = "태그 (선택)",
                    modifier = Modifier.weight(1f)
                )
            }

            // Primary action buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IrisSecondaryButton(
                    text = "즉시 출근",
                    leadingIcon = AlbaIcons.Play,
                    containerColor = semantic.successSoft,
                    contentColor = semantic.onSuccessSoft,
                    modifier = Modifier.weight(0.95f),
                    onClick = {
                        val safeTitle = title.trim().ifBlank { "실시간 근무" }
                        val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: state.settings.defaultMinWage
                        val matchedJob = selectedJobId?.let { id -> state.jobs.find { it.id == id } }
                            ?: state.jobs.find { !it.isArchived && it.name == safeTitle }
                        onStartLiveStopwatch(
                            safeTitle,
                            selectedIcon,
                            matchedJob?.kind ?: JobKind.SHORT_TERM,
                            payType,
                            unit,
                            matchedJob?.id,
                            selectedColor
                        )
                        onDismiss()
                    }
                )
                IrisPrimaryButton(
                    text = "기록 저장",
                    leadingIcon = AlbaIcons.CheckCircle,
                    modifier = Modifier.weight(1.2f),
                    onClick = {
                        val safeTitle = title.trim().ifBlank { "단기 근무" }
                        val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: state.settings.defaultMinWage
                        val parsedTags = tagsText.split(Regex("""[\s,]+"""))
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        val rawDur = PayrollCalculator.rawDurationMinutes(startMin, endMin)
                        val matchedJob = selectedJob ?: state.jobs.find { !it.isArchived && it.name == safeTitle }
                        val nonTaxable = matchedJob?.let {
                            (it.employerNonTaxableMealPerShift + it.employerNonTaxableTransportPerShift).coerceAtLeast(0L)
                        } ?: 0L
                        val rec = WorkRecord(
                            id = "rec_${UUID.randomUUID()}",
                            jobId = matchedJob?.id,
                            title = safeTitle,
                            emoji = selectedIcon,
                            kind = matchedJob?.kind ?: JobKind.SHORT_TERM,
                            colorHex = selectedColor,
                            date = PayrollCalculator.formatDate(date),
                            startMinute = startMin,
                            endMinute = endMin,
                            payType = payType,
                            unitAmount = unit,
                            breakMinutes = PayrollCalculator.recommendedBreakMinutes(rawDur),
                            breakPayType = BreakPayType.UNPAID,
                            employerNonTaxableAllowance = nonTaxable,
                            taxMode = matchedJob?.taxMode ?: if (payType == PayType.DAILY) TaxMode.DAILY_WORKER else TaxMode.NONE,
                            customTaxRatePercent = matchedJob?.customTaxRatePercent ?: 0.0,
                            dailyWorkerIncludeLocalTax = matchedJob?.dailyWorkerIncludeLocalTax ?: true,
                            insuranceComponents = matchedJob?.insuranceComponents ?: FourMajorInsuranceSelection(),
                            allowance = matchedJob?.allowance ?: AllowanceSettings(),
                            paymentStatus = paymentStatus,
                            tags = parsedTags
                        )
                        onSaveRecord(rec)
                        onNotify("$safeTitle 기록이 저장되었습니다")
                        onDismiss()
                    }
                )
            }
        }
    }

    AlbaTimePickerDialog(
        visible = pickTimeMode != null,
        title = if (pickTimeMode == "start") "출근 시각" else "퇴근 시각",
        initialMinuteOfDay = if (pickTimeMode == "start") startMin else endMin,
        onDismiss = { pickTimeMode = null },
        onConfirm = { picked ->
            if (pickTimeMode == "start") startMin = picked else endMin = picked
            pickTimeMode = null
        }
    )
}
