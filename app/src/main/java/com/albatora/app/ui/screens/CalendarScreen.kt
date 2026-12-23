package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albatora.app.domain.CalendarDayScheduleItem
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.ds.ToraAvatarBadge
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraConfirmDialog
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraEmptyState
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSectionHeader
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.ToraTimePickerDialog
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.util.Locale
import java.util.UUID

/**
 * Restored v2.1.1 Calendar tab in pure ToraDS 2.0:
 * - Month navigator with tap-to-jump dialog & "오늘" button
 * - 1-tap short-term template stamp bar
 * - 7-column calendar grid with job color dots & compact daily earnings
 * - Selected day schedule list with quick actions (+1h 연장, 조퇴, 결근, 입금 토글, 확정)
 * - Quick add & substitute shift dialogs
 */
@Composable
fun CalendarScreen(
    state: AlbaToraDataState,
    listState: LazyListState = rememberLazyListState(),
    bottomPadding: Dp = 16.dp,
    onSelectedDateChanged: (LocalDate) -> Unit = {},
    onOpenDetail: (recordId: String, dateIso: String) -> Unit,
    onAddShortTermOnDate: (String) -> Unit,
    onConfirmVirtual: (WorkRecord) -> Unit,
    onTogglePaymentStatus: (String) -> Unit,
    onExtendOneHour: (WorkRecord) -> Unit,
    onMarkEarlyLeave: (WorkRecord) -> Unit,
    onMarkAbsent: (WorkRecord) -> Unit,
    onAddSubstituteFromJob: (
        job: Job,
        date: LocalDate,
        startMinute: Int,
        endMinute: Int,
        breakMinutes: Int,
        breakPayType: BreakPayType
    ) -> Unit,
    onStampTemplateOnDate: (ShortTermTemplate, LocalDate) -> String,
    onUndoStampRecord: (String) -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val colors = ToraTheme.colors
    val haptic = LocalHapticFeedback.current
    val today = remember { LocalDate.now() }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }
    var showMonthJumpDialog by remember { mutableStateOf(false) }
    var showSubstituteDialog by remember { mutableStateOf(false) }
    var confirmEarlyLeaveRec by remember { mutableStateOf<WorkRecord?>(null) }
    var confirmAbsentRec by remember { mutableStateOf<WorkRecord?>(null) }
    var activeStampTemplate by remember { mutableStateOf<ShortTermTemplate?>(null) }
    var lastStampedRecordId by remember { mutableStateOf<String?>(null) }

    val nowDt = remember { LocalDateTime.now() }
    val gridDates = remember(visibleMonth) { buildMonthGridDates(visibleMonth) }
    val monthDayItems = remember(state, visibleMonth) {
        (1..visibleMonth.lengthOfMonth()).associate { day ->
            val d = visibleMonth.atDay(day)
            d to PayrollCalculator.resolveCalendarDayItems(state, d, nowDt)
        }
    }
    val selectedDayItems = monthDayItems[selectedDate] ?: remember(state, selectedDate) {
        PayrollCalculator.resolveCalendarDayItems(state, selectedDate, nowDt)
    }
    val selectedDayNet = selectedDayItems.filter { it.status != ShiftStatus.ABSENT }.sumOf { it.estimatedNetPay }
    val monthTotalNet = monthDayItems.values.flatten().filter { it.status != ShiftStatus.ABSENT }.sumOf { it.estimatedNetPay }

    fun toWorkRecord(item: CalendarDayScheduleItem, date: LocalDate): WorkRecord {
        item.record?.let { return it }
        val slot = item.scheduleSlot
        val job = state.jobs.find { it.id == item.jobId }
        val wage = job?.let { PayrollCalculator.effectiveJobWage(it, date) } ?: state.settings.defaultMinWage
        return WorkRecord(
            id = "virt_${item.jobId ?: item.title}_${date}_${item.startMinute}",
            jobId = item.jobId,
            title = item.title,
            emoji = item.emoji.ifBlank { job?.emoji ?: "store" },
            kind = job?.kind ?: JobKind.SHORT_TERM,
            colorHex = item.colorHex,
            date = PayrollCalculator.formatDate(date),
            startMinute = item.startMinute,
            endMinute = item.endMinute,
            payType = job?.payType ?: PayType.HOURLY,
            unitAmount = wage,
            breakMinutes = slot?.breakMinutes ?: 0,
            breakPayType = slot?.breakPayType ?: BreakPayType.UNPAID,
            allowance = job?.allowance ?: com.albatora.app.model.AllowanceSettings(),
            taxMode = job?.taxMode ?: com.albatora.app.model.TaxMode.NONE,
            customTaxRatePercent = job?.customTaxRatePercent ?: 0.0,
            dailyWorkerIncludeLocalTax = job?.dailyWorkerIncludeLocalTax ?: true,
            status = item.status,
            paymentStatus = item.paymentStatus ?: PaymentStatus.UNPAID,
            isScheduledOverride = false
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .elasticOverscroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Month Navigator Card
        item(key = "calendar_month_card") {
            ToraCard(contentPadding = PaddingValues(14.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToraIconButton(ToraIcons.ChevronLeft, "이전 달", { visibleMonth = visibleMonth.minusMonths(1) }, size = 36.dp)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showMonthJumpDialog = true }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            BasicText(
                                text = "${visibleMonth.year}년 ${visibleMonth.monthValue}월",
                                style = ToraTheme.typography.title3.copy(color = colors.textPrimary).tnum()
                            )
                            BasicText(
                                text = "합계 ${PayrollCalculator.formatWon(monthTotalNet)}",
                                style = ToraTheme.typography.caption.copy(color = colors.brand, fontWeight = FontWeight.SemiBold).tnum()
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (visibleMonth != YearMonth.from(today) || selectedDate != today) {
                                ToraBadge(
                                    text = "오늘",
                                    backgroundColor = colors.brandSoft,
                                    contentColor = colors.onBrandSoft,
                                    onClick = {
                                        visibleMonth = YearMonth.from(today)
                                        selectedDate = today
                                        onSelectedDateChanged(today)
                                    }
                                )
                            }
                            ToraIconButton(ToraIcons.ChevronRight, "다음 달", { visibleMonth = visibleMonth.plusMonths(1) }, size = 36.dp)
                        }
                    }

                    // Weekday headers
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { idx, dow ->
                            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                BasicText(
                                    text = dow,
                                    style = ToraTheme.typography.label.copy(
                                        color = when (idx) {
                                            0 -> colors.danger
                                            6 -> colors.brand
                                            else -> colors.textTertiary
                                        }
                                    )
                                )
                            }
                        }
                    }

                    // Grid rows
                    val rows = gridDates.chunked(7)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEach { week ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                for (i in 0 until 7) {
                                    val cellDate = week.getOrNull(i)
                                    if (cellDate == null) {
                                        Box(modifier = Modifier.weight(1f).height(52.dp))
                                    } else {
                                        val isSelected = cellDate == selectedDate
                                        val isToday = cellDate == today
                                        val items = monthDayItems[cellDate].orEmpty().filter { it.status != ShiftStatus.ABSENT }
                                        val dayNet = items.sumOf { it.estimatedNetPay }
                                        val hasUnpaid = items.any { it.paymentStatus == PaymentStatus.UNPAID && !it.isVirtualFuture }
                                        val dowColor = when (i) {
                                            0 -> colors.danger
                                            6 -> colors.brand
                                            else -> colors.textPrimary
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(52.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    when {
                                                        isSelected -> colors.brandSoft
                                                        isToday -> colors.surfaceSecondary
                                                        else -> Color.Transparent
                                                    }
                                                )
                                                .border(
                                                    width = if (isSelected) 1.5.dp else if (isToday) 1.dp else 0.dp,
                                                    color = if (isSelected) colors.brand else if (isToday) colors.border else Color.Transparent,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable {
                                                    val stamp = activeStampTemplate
                                                    if (stamp != null) {
                                                        val newId = onStampTemplateOnDate(stamp, cellDate)
                                                        if (newId.isNotBlank()) {
                                                            lastStampedRecordId = newId
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onNotify("${cellDate.monthValue}/${cellDate.dayOfMonth} '${stamp.name}' 등록됨")
                                                        }
                                                    }
                                                    selectedDate = cellDate
                                                    onSelectedDateChanged(cellDate)
                                                }
                                                .padding(vertical = 4.dp, horizontal = 2.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                BasicText(
                                                    text = cellDate.dayOfMonth.toString(),
                                                    style = ToraTheme.typography.caption.copy(
                                                        color = if (isSelected) colors.onBrandSoft else dowColor,
                                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
                                                    ).tnum()
                                                )
                                                if (items.isNotEmpty()) {
                                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                                        items.take(3).forEach { item ->
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(5.dp)
                                                                    .clip(CircleShape)
                                                                    .background(Color(item.colorHex))
                                                            )
                                                        }
                                                    }
                                                    BasicText(
                                                        text = compactManWon(dayNet, hasUnpaid),
                                                        style = ToraTheme.typography.label.copy(
                                                            fontSize = 9.sp,
                                                            lineHeight = 11.sp,
                                                            color = if (hasUnpaid) colors.warning else colors.textSecondary
                                                        ).tnum(),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Clip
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

        // 1-tap Short-term Template Stamp Bar
        if (state.templates.isNotEmpty()) {
            item(key = "calendar_template_stamp") {
                ToraCard(contentPadding = PaddingValues(12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicText(
                                text = if (activeStampTemplate != null) {
                                    "날짜를 탭하면 '${activeStampTemplate!!.name}' 바로 등록"
                                } else {
                                    "단기 템플릿 원탭 스탬프"
                                },
                                style = ToraTheme.typography.caption.copy(
                                    color = if (activeStampTemplate != null) colors.brand else colors.textSecondary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            val undoId = lastStampedRecordId
                            if (undoId != null) {
                                ToraBadge(
                                    text = "방금 취소",
                                    backgroundColor = colors.warningSoft,
                                    contentColor = colors.onWarningSoft,
                                    onClick = {
                                        onUndoStampRecord(undoId)
                                        lastStampedRecordId = null
                                        onNotify("방금 등록한 스탬프를 취소했습니다")
                                    }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.templates, key = { it.id }) { tpl ->
                                val picked = activeStampTemplate?.id == tpl.id
                                ToraChip(
                                    label = tpl.name,
                                    selected = picked,
                                    leadingIcon = ToraIcons.Layers,
                                    onClick = { activeStampTemplate = if (picked) null else tpl }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Date Header + Quick Add / Substitute Buttons
        item(key = "calendar_selected_header") {
            ToraSectionHeader(
                title = "${selectedDate.monthValue}월 ${selectedDate.dayOfMonth}일 · ${PayrollCalculator.formatWon(selectedDayNet)}",
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (state.jobs.isNotEmpty()) {
                            ToraBadge(
                                text = "대타",
                                backgroundColor = colors.surfaceSecondary,
                                contentColor = colors.textPrimary,
                                onClick = { showSubstituteDialog = true }
                            )
                        }
                        ToraBadge(
                            text = "+ 추가",
                            backgroundColor = colors.brandSoft,
                            contentColor = colors.onBrandSoft,
                            onClick = { onAddShortTermOnDate(PayrollCalculator.formatDate(selectedDate)) }
                        )
                    }
                }
            )
        }

        if (selectedDayItems.isEmpty()) {
            item(key = "calendar_day_empty") {
                ToraEmptyState(
                    icon = ToraIcons.Calendar,
                    title = "등록된 근무가 없습니다",
                    subtitle = "이 날짜에 단기 알바나 대타 근무를 추가해 보세요.",
                    actionLabel = "이 날짜에 추가",
                    onAction = { onAddShortTermOnDate(PayrollCalculator.formatDate(selectedDate)) }
                )
            }
        } else {
            items(
                items = selectedDayItems,
                key = { item -> "day_${item.record?.id ?: "${item.jobId}_${item.startMinute}"}" }
            ) { item ->
                val targetRec = toWorkRecord(item, selectedDate)
                val isVirtual = item.record == null
                CalendarDayShiftCard(
                    item = item,
                    isVirtual = isVirtual,
                    onClick = {
                        if (item.record != null) {
                            onOpenDetail(item.record.id, item.record.date)
                        } else {
                            onConfirmVirtual(targetRec)
                        }
                    },
                    onConfirmVirtual = { onConfirmVirtual(targetRec) },
                    onExtend = {
                        onExtendOneHour(targetRec)
                        onNotify("${targetRec.title} +1시간 연장 반영")
                    },
                    onEarlyLeave = { confirmEarlyLeaveRec = targetRec },
                    onAbsent = { confirmAbsentRec = targetRec },
                    onTogglePayment = {
                        item.record?.let {
                            onTogglePaymentStatus(it.id)
                            onNotify("입금 상태를 변경했습니다")
                        }
                    }
                )
            }
        }
    }

    YearMonthJumpDialog(
        show = showMonthJumpDialog,
        current = visibleMonth,
        onDismiss = { showMonthJumpDialog = false },
        onSelect = { ym ->
            visibleMonth = ym
            selectedDate = ym.atDay(1)
            onSelectedDateChanged(selectedDate)
            showMonthJumpDialog = false
        }
    )

    SubstituteQuickDialog(
        show = showSubstituteDialog,
        jobs = state.jobs,
        date = selectedDate,
        onDismiss = { showSubstituteDialog = false },
        onConfirm = { job, sMin, eMin, brkMins ->
            onAddSubstituteFromJob(job, selectedDate, sMin, eMin, brkMins, BreakPayType.UNPAID)
            showSubstituteDialog = false
            onNotify("${job.name} 대타 근무가 추가되었습니다")
        }
    )

    val earlyRec = confirmEarlyLeaveRec
    ToraConfirmDialog(
        show = earlyRec != null,
        title = "조퇴 처리",
        summary = "${earlyRec?.title.orEmpty()} 근무를 조퇴(1시간 차감)로 기록할까요?",
        confirmText = "조퇴 반영",
        onDismiss = { confirmEarlyLeaveRec = null },
        onConfirm = {
            if (earlyRec != null) {
                onMarkEarlyLeave(earlyRec)
                onNotify("${earlyRec.title} 조퇴 반영됨")
            }
            confirmEarlyLeaveRec = null
        }
    )

    val absentRec = confirmAbsentRec
    ToraConfirmDialog(
        show = absentRec != null,
        title = "결근 처리",
        summary = "${absentRec?.title.orEmpty()} 근무를 결근 처리할까요?",
        confirmText = "결근 처리",
        isDestructive = true,
        onDismiss = { confirmAbsentRec = null },
        onConfirm = {
            if (absentRec != null) {
                onMarkAbsent(absentRec)
                onNotify("${absentRec.title} 결근 처리됨")
            }
            confirmAbsentRec = null
        }
    )
}

@Composable
private fun CalendarDayShiftCard(
    item: CalendarDayScheduleItem,
    isVirtual: Boolean,
    onClick: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onExtend: () -> Unit,
    onEarlyLeave: () -> Unit,
    onAbsent: () -> Unit,
    onTogglePayment: () -> Unit
) {
    val colors = ToraTheme.colors
    val accent = Color(item.colorHex)
    val isAbsent = item.status == ShiftStatus.ABSENT
    val isPaid = item.paymentStatus == PaymentStatus.PAID

    ToraCard(onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToraAvatarBadge(iconKey = item.emoji, accentColor = if (isAbsent) colors.textTertiary else accent, size = 40.dp)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(
                            text = item.title,
                            style = ToraTheme.typography.headline.copy(color = if (isAbsent) colors.textTertiary else colors.textPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isVirtual) {
                            ToraBadge("예정", colors.surfaceSecondary, colors.textSecondary)
                        } else if (isAbsent) {
                            ToraBadge("결근", colors.dangerSoft, colors.onDangerSoft)
                        } else if (item.status == ShiftStatus.EARLY_LEAVE) {
                            ToraBadge("조퇴", colors.warningSoft, colors.onWarningSoft)
                        }
                    }
                    BasicText(
                        text = "${PayrollCalculator.formatMinutes(item.startMinute)} - ${PayrollCalculator.formatMinutes(item.endMinute)}",
                        style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BasicText(
                        text = if (isAbsent) "0원" else PayrollCalculator.formatWon(item.estimatedNetPay),
                        style = ToraTheme.typography.headline.copy(color = if (isAbsent) colors.textTertiary else colors.textPrimary).tnum()
                    )
                    if (!isVirtual && !isAbsent) {
                        ToraBadge(
                            text = if (isPaid) "입금 완료" else "미수금",
                            backgroundColor = if (isPaid) colors.successSoft else colors.warningSoft,
                            contentColor = if (isPaid) colors.onSuccessSoft else colors.onWarningSoft,
                            onClick = onTogglePayment
                        )
                    }
                }
            }
            if (!isAbsent) {
                ToraDivider()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (isVirtual) {
                        item {
                            ToraBadge("근무 확정", colors.brandSoft, colors.onBrandSoft, onClick = onConfirmVirtual)
                        }
                    }
                    item { ToraBadge("+1h 연장", colors.surfaceSecondary, colors.textPrimary, onClick = onExtend) }
                    item { ToraBadge("조퇴", colors.surfaceSecondary, colors.textPrimary, onClick = onEarlyLeave) }
                    item { ToraBadge("결근", colors.dangerSoft, colors.onDangerSoft, onClick = onAbsent) }
                }
            }
        }
    }
}

@Composable
private fun YearMonthJumpDialog(
    show: Boolean,
    current: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit
) {
    val colors = ToraTheme.colors
    var year by remember(show, current) { mutableIntStateOf(current.year) }
    ToraDialog(show = show, title = "년 · 월 이동", onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToraIconButton(ToraIcons.ChevronLeft, "이전 연도", { year -= 1 }, size = 36.dp)
            BasicText("${year}년", style = ToraTheme.typography.title3.copy(color = colors.textPrimary).tnum())
            ToraIconButton(ToraIcons.ChevronRight, "다음 연도", { year += 1 }, size = 36.dp)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..12).chunked(4).forEach { rowMonths ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rowMonths.forEach { m ->
                        val ym = YearMonth.of(year, m)
                        val sel = ym == current
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) colors.brand else colors.surfaceSecondary)
                                .clickable { onSelect(ym) },
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                text = "${m}월",
                                style = ToraTheme.typography.bodySmall.copy(
                                    color = if (sel) Color.White else colors.textPrimary,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                ).tnum()
                            )
                        }
                    }
                }
            }
        }
        ToraButton("닫기", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun SubstituteQuickDialog(
    show: Boolean,
    jobs: List<Job>,
    date: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (Job, Int, Int, Int) -> Unit
) {
    val colors = ToraTheme.colors
    var selectedJobId by remember(show, jobs) { mutableStateOf(jobs.firstOrNull()?.id) }
    var startMin by remember(show) { mutableIntStateOf(9 * 60) }
    var endMin by remember(show) { mutableIntStateOf(15 * 60) }
    var breakText by remember(show) { mutableStateOf("30") }
    var pickMode by remember { mutableStateOf<String?>(null) }

    val selectedJob = jobs.find { it.id == selectedJobId } ?: jobs.firstOrNull()
    ToraDialog(show = show, title = "${date.monthValue}/${date.dayOfMonth} 대타 근무 추가", onDismiss = onDismiss) {
        if (selectedJob == null) {
            BasicText("등록된 고정 근무지가 없습니다", style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
            ToraButton("닫기", onDismiss, modifier = Modifier.fillMaxWidth())
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(jobs, key = { it.id }) { job ->
                    ToraChip(
                        label = job.name,
                        selected = job.id == selectedJob.id,
                        onClick = { selectedJobId = job.id }
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToraButton(
                    text = "시작 ${PayrollCalculator.formatMinutes(startMin)}",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = { pickMode = "s" },
                    modifier = Modifier.weight(1f)
                )
                ToraButton(
                    text = "종료 ${PayrollCalculator.formatMinutes(endMin)}",
                    style = ToraButtonStyle.SECONDARY,
                    onClick = { pickMode = "e" },
                    modifier = Modifier.weight(1f)
                )
            }
            ToraTextField(
                value = breakText,
                onValueChange = { breakText = it.filter(Char::isDigit).take(3) },
                placeholder = "30",
                label = "무급 휴게시간 (분)",
                useTnum = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToraButton("취소", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                ToraButton(
                    "추가",
                    { onConfirm(selectedJob, startMin, endMin, breakText.toIntOrNull()?.coerceAtLeast(0) ?: 0) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val mode = pickMode
    if (mode != null) {
        ToraTimePickerDialog(
            show = true,
            title = if (mode == "s") "시작 시각" else "종료 시각",
            initialMinuteOfDay = if (mode == "s") startMin else endMin,
            onDismiss = { pickMode = null },
            onConfirm = {
                if (mode == "s") startMin = it else endMin = it
                pickMode = null
            }
        )
    }
}

private fun buildMonthGridDates(month: YearMonth): List<LocalDate?> {
    val firstDay = month.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value % 7
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
    val cells = List<LocalDate?>(leadingEmpty) { null } + days
    val remainder = cells.size % 7
    return if (remainder == 0) cells else cells + List(7 - remainder) { null }
}

private fun compactManWon(won: Long, unpaid: Boolean): String {
    if (won <= 0L) return "0"
    val suffix = if (unpaid) "*" else ""
    return when {
        won >= 10_000L -> String.format(Locale.US, "%.1f만%s", won / 10_000.0, suffix).replace(".0만", "만")
        won >= 1_000L -> "${won / 1_000L}천$suffix"
        else -> "$won$suffix"
    }
}
