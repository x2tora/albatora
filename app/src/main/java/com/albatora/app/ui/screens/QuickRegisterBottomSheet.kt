package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ShiftTextParser
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.ToraBottomSheet
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.tnum
import java.time.LocalDate
import java.util.UUID

/**
 * Center '+' thumb-zone one-stop Quick Register bottom sheet.
 * Supports inline quick entry, paste-and-auto-parse, preset auto-guess, live stopwatch start, and full editor links.
 */
@Composable
fun QuickRegisterBottomSheet(
    show: Boolean,
    state: AlbaToraDataState,
    onDismiss: () -> Unit,
    onSaveRecord: (WorkRecord) -> Unit,
    onStartLiveStopwatch: (title: String, iconKey: String, kind: JobKind, payType: PayType, unitAmount: Long, jobId: String?, colorHex: Long) -> Unit,
    onOpenAddRegularJob: () -> Unit,
    onOpenFullShortTerm: (dateIso: String) -> Unit,
    onNotify: (String) -> Unit
) {
    val colors = ToraTheme.colors
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val today = remember { LocalDate.now() }
    var pasteText by remember(show) { mutableStateOf("") }
    var title by remember(show) { mutableStateOf("") }
    var date by remember(show) { mutableStateOf(today) }
    var startMin by remember(show) { mutableIntStateOf(9 * 60) }
    var endMin by remember(show) { mutableIntStateOf(18 * 60) }
    var payType by remember(show) { mutableStateOf(PayType.HOURLY) }
    var amountText by remember(show) { mutableStateOf(state.settings.defaultMinWage.toString()) }
    var tagsText by remember(show) { mutableStateOf("") }
    var selectedColor by remember(show) { mutableStateOf(0xFF2563EB) }
    var selectedIcon by remember(show) { mutableStateOf("store") }
    var paymentStatus by remember(show) { mutableStateOf(PaymentStatus.UNPAID) }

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

    ToraBottomSheet(show = show, onDismiss = onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicText(
                    text = "빠른 등록",
                    style = ToraTheme.typography.title2.copy(color = colors.textPrimary)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToraChip(
                        label = "정규 알바",
                        selected = false,
                        onClick = {
                            onDismiss()
                            onOpenAddRegularJob()
                        }
                    )
                    ToraChip(
                        label = "상세 입력",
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
                ToraTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = "예: 12/22 14:00~20:00 13만원",
                    leadingIcon = ToraIcons.Paste,
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = if (pasteText.isBlank()) "붙여넣기" else "분석",
                    style = ToraButtonStyle.SECONDARY,
                    height = 42.dp,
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(state.jobs.filter { !it.isArchived }) { job ->
                        ToraChip(
                            label = job.name,
                            selected = title == job.name,
                            onClick = {
                                title = job.name
                                payType = job.payType
                                amountText = PayrollCalculator.effectiveJobWage(job, date).toString()
                                selectedColor = job.colorHex
                                selectedIcon = job.emoji.ifBlank { "store" }
                            }
                        )
                    }
                    items(state.templates) { tpl ->
                        ToraChip(
                            label = tpl.name,
                            selected = title == tpl.name,
                            onClick = {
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

            ToraTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "근무지 이름 (비워두면 '단기 근무')",
                label = "근무지"
            )

            // Date + quick duration presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToraChip(
                    label = "오늘",
                    selected = date == today,
                    onClick = { date = today }
                )
                ToraChip(
                    label = "어제",
                    selected = date == today.minusDays(1),
                    onClick = { date = today.minusDays(1) }
                )
                Spacer(modifier = Modifier.weight(1f))
                listOf(4, 6, 8).forEach { hrs ->
                    val targetEnd = (startMin + hrs * 60) % (24 * 60)
                    ToraChip(
                        label = "${hrs}h",
                        selected = PayrollCalculator.rawDurationMinutes(startMin, endMin) == hrs * 60,
                        onClick = { endMin = targetEnd }
                    )
                }
            }

            // Pay type & amount
            ToraSegmentedControl(
                options = listOf("시급", "일급", "건당"),
                selectedIndex = when (payType) {
                    PayType.HOURLY -> 0
                    PayType.DAILY -> 1
                    PayType.PER_TASK -> 2
                },
                onSelect = { idx ->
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
                ToraTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit).take(7) },
                    placeholder = "금액",
                    label = "${payType.label} (원)",
                    useTnum = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                ToraTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    placeholder = "#대타 #야간",
                    label = "태그 (선택)",
                    modifier = Modifier.weight(1f)
                )
            }

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ToraButton(
                    text = "즉시 출근",
                    leadingIcon = ToraIcons.Play,
                    style = ToraButtonStyle.SECONDARY,
                    modifier = Modifier.weight(0.95f),
                    onClick = {
                        val safeTitle = title.trim().ifBlank { "실시간 근무" }
                        val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: state.settings.defaultMinWage
                        onStartLiveStopwatch(safeTitle, selectedIcon, JobKind.SHORT_TERM, payType, unit, null, selectedColor)
                        onDismiss()
                    }
                )
                ToraButton(
                    text = "기록 저장",
                    leadingIcon = ToraIcons.CheckCircle,
                    style = ToraButtonStyle.PRIMARY,
                    modifier = Modifier.weight(1.2f),
                    onClick = {
                        val safeTitle = title.trim().ifBlank { "단기 근무" }
                        val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: state.settings.defaultMinWage
                        val parsedTags = tagsText.split(Regex("""[\s,]+"""))
                            .map { it.trim().removePrefix("#") }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        val rawDur = PayrollCalculator.rawDurationMinutes(startMin, endMin)
                        val rec = WorkRecord(
                            id = "rec_${UUID.randomUUID()}",
                            jobId = state.jobs.find { it.name == safeTitle }?.id,
                            title = safeTitle,
                            emoji = selectedIcon,
                            kind = if (state.jobs.any { it.name == safeTitle }) JobKind.REGULAR else JobKind.SHORT_TERM,
                            colorHex = selectedColor,
                            date = PayrollCalculator.formatDate(date),
                            startMinute = startMin,
                            endMinute = endMin,
                            payType = payType,
                            unitAmount = unit,
                            breakMinutes = PayrollCalculator.recommendedBreakMinutes(rawDur),
                            breakPayType = BreakPayType.UNPAID,
                            taxMode = if (payType == PayType.DAILY) TaxMode.DAILY_WORKER else TaxMode.NONE,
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
}
