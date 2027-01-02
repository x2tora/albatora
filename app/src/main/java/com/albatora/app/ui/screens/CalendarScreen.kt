package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.CalendarDayScheduleItem
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.domain.WeeklyHoursTier
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.ShiftStatus
import com.albatora.app.model.ShortTermTemplate
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.theme.AlbaEmptyState
import com.albatora.app.ui.theme.AlbaIconTile
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.iris.AlbaAnimatedState
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.iris.albaStaggeredEnter
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisSectionHeader
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.LocalColorOSHaptics
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.popups.IrisDialog
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private const val CALENDAR_PAGER_BASE_INDEX = 120
private const val CALENDAR_PAGER_COUNT = 240

@Composable
fun CalendarScreen(
    state: AlbaToraDataState,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(bottom = 16.dp),
    header: (LazyListScope.() -> Unit)? = null,
    today: LocalDate = LocalDate.now(),
    onOpenDetail: (recordId: String, dateIso: String) -> Unit,
    onAddShortTermOnDate: (String) -> Unit,
    onConfirmVirtual: (WorkRecord) -> Unit,
    onTogglePaymentStatus: (String) -> Unit,
    onExtendOneHour: (WorkRecord) -> Unit,
    onQuickAdjust: (WorkRecord, addOvertimeMinutes: Int, addLateMinutes: Int) -> Unit = { rec, _, _ -> onExtendOneHour(rec) },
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
    onStampTemplateOnDates: (ShortTermTemplate, Collection<LocalDate>) -> List<String> = { tpl, dates ->
        dates.map { onStampTemplateOnDate(tpl, it) }
    },
    onUndoStampRecord: (String) -> Unit,
    onUndoStampRecords: (Set<String>) -> Unit = { ids -> ids.forEach(onUndoStampRecord) },
    onUpsertTemplate: (ShortTermTemplate) -> Unit = {},
    onDeleteTemplate: (String) -> Unit = {},
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val haptics = LocalColorOSHaptics.current
    val scope = rememberCoroutineScope()
    val nowDt = remember(state, today) { LocalDateTime.now() }
    var baseMonth by remember { mutableStateOf(YearMonth.from(today)) }
    val pagerState = rememberPagerState(
        initialPage = CALENDAR_PAGER_BASE_INDEX,
        pageCount = { CALENDAR_PAGER_COUNT }
    )
    val visibleMonth = baseMonth.plusMonths((pagerState.currentPage - CALENDAR_PAGER_BASE_INDEX).toLong())
    var selectedDate by remember { mutableStateOf(today) }

    fun navigateToMonth(targetMonth: YearMonth, animate: Boolean = true) {
        val offset = ChronoUnit.MONTHS.between(baseMonth, targetMonth)
        val targetPage = CALENDAR_PAGER_BASE_INDEX + offset
        if (targetPage in 0 until CALENDAR_PAGER_COUNT) {
            scope.launch {
                if (animate) pagerState.animateScrollToPage(targetPage.toInt())
                else pagerState.scrollToPage(targetPage.toInt())
            }
        } else {
            baseMonth = targetMonth
            scope.launch { pagerState.scrollToPage(CALENDAR_PAGER_BASE_INDEX) }
        }
    }

    var showMonthJumpDialog by remember { mutableStateOf(false) }
    var showSubstituteDialog by remember { mutableStateOf(false) }
    var showTemplateManager by remember { mutableStateOf(false) }
    var confirmEarlyLeaveRec by remember { mutableStateOf<WorkRecord?>(null) }
    var lastEarlyLeaveRec by remember { mutableStateOf<WorkRecord?>(null) }
    var confirmAbsentRec by remember { mutableStateOf<WorkRecord?>(null) }
    var lastAbsentRec by remember { mutableStateOf<WorkRecord?>(null) }
    var activeStampTemplate by remember { mutableStateOf<ShortTermTemplate?>(null) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var multiSelectedDates by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }
    var lastStampedRecordIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    if (confirmEarlyLeaveRec != null) lastEarlyLeaveRec = confirmEarlyLeaveRec
    if (confirmAbsentRec != null) lastAbsentRec = confirmAbsentRec

    val activeJobs = remember(state.jobs) { state.jobs.filter { !it.isArchived } }
    val monthDayItems = remember(state, visibleMonth, nowDt) {
        (1..visibleMonth.lengthOfMonth()).associate { day ->
            val d = visibleMonth.atDay(day)
            d to PayrollCalculator.resolveCalendarDayItems(state, d, nowDt)
        }
    }
    val selectedDayItems = monthDayItems[selectedDate] ?: remember(state, selectedDate, nowDt) {
        PayrollCalculator.resolveCalendarDayItems(state, selectedDate, nowDt)
    }
    val selectedDayNet = selectedDayItems.filter { it.status != ShiftStatus.ABSENT }.sumOf { it.estimatedNetPay }
    val monthTotalNet = monthDayItems.values.flatten().filter { it.status != ShiftStatus.ABSENT }.sumOf { it.estimatedNetPay }
    val activeShiftCount = monthDayItems.values.sumOf { dayItems ->
        dayItems.count { it.status != ShiftStatus.ABSENT }
    }
    val selectedWeekMinutes = remember(state, selectedDate) {
        ShiftConflictDetector.totalWeeklyPaidMinutesAcrossJobs(state, selectedDate)
    }
    val selectedWeekTier = remember(selectedWeekMinutes) {
        ShiftConflictDetector.classifyWeeklyHours(selectedWeekMinutes)
    }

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
            allowance = job?.allowance ?: AllowanceSettings(),
            taxMode = job?.taxMode ?: TaxMode.NONE,
            customTaxRatePercent = job?.customTaxRatePercent ?: 0.0,
            dailyWorkerIncludeLocalTax = job?.dailyWorkerIncludeLocalTax ?: true,
            status = item.status,
            paymentStatus = item.paymentStatus ?: PaymentStatus.UNPAID,
            isScheduledOverride = false
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        flingBehavior = rememberIrisFlingBehavior(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        header?.invoke(this)

        item(key = "calendar_month_card") {
            CalendarMonthGridCard(
                visibleMonth = visibleMonth,
                today = today,
                selectedDate = selectedDate,
                multiSelectedDates = multiSelectedDates,
                multiSelectMode = multiSelectMode,
                pagerState = pagerState,
                baseMonth = baseMonth,
                basePageIndex = CALENDAR_PAGER_BASE_INDEX,
                monthTotalNet = monthTotalNet,
                activeShiftCount = activeShiftCount,
                monthDayItemsCacheKey = state to nowDt,
                monthDayItemsProvider = { pageMonth ->
                    (1..pageMonth.lengthOfMonth()).associate { day ->
                        val d = pageMonth.atDay(day)
                        d to PayrollCalculator.resolveCalendarDayItems(state, d, nowDt)
                    }
                },
                onPreviousMonth = {
                    val prevPage = (pagerState.currentPage - 1).coerceAtLeast(0)
                    scope.launch { pagerState.animateScrollToPage(prevPage) }
                },
                onNextMonth = {
                    val nextPage = (pagerState.currentPage + 1).coerceAtMost(CALENDAR_PAGER_COUNT - 1)
                    scope.launch { pagerState.animateScrollToPage(nextPage) }
                },
                onOpenMonthJump = { showMonthJumpDialog = true },
                onJumpToToday = {
                    navigateToMonth(YearMonth.from(today), animate = true)
                    selectedDate = today
                },
                onSelectDate = { cellDate ->
                    if (multiSelectMode) {
                        multiSelectedDates = if (cellDate in multiSelectedDates) {
                            multiSelectedDates - cellDate
                        } else {
                            multiSelectedDates + cellDate
                        }
                        haptics.perform(IrisHaptic.Tick)
                    } else {
                        val stamp = activeStampTemplate
                        if (stamp != null) {
                            val newId = onStampTemplateOnDate(stamp, cellDate)
                            if (newId.isNotBlank()) {
                                lastStampedRecordIds = setOf(newId)
                                haptics.perform(IrisHaptic.Tick)
                                onNotify("${cellDate.monthValue}/${cellDate.dayOfMonth} '${stamp.name}' 등록됨")
                            }
                        }
                        selectedDate = cellDate
                    }
                },
                modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)
            )
        }

        // Weekly 15h / 40h / 52h badge + Template Hub / Multi-Date Batch Stamp Bar
        item(key = "calendar_template_stamp", contentType = "template_stamp") {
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
                        val weekHoursLabel = String.format(java.util.Locale.US, "선택 주 %.1fh", selectedWeekMinutes / 60.0)
                        AlbaStatusPill(
                            text = "$weekHoursLabel · ${selectedWeekTier.label}",
                            backgroundColor = when (selectedWeekTier) {
                                WeeklyHoursTier.OVER_52 -> semantic.dangerSoft
                                WeeklyHoursTier.OVERTIME_40_52 -> semantic.warningSoft
                                WeeklyHoursTier.ELIGIBLE_15_40 -> semantic.successSoft
                                WeeklyHoursTier.UNDER_15 -> colors.surfaceVariant
                            },
                            contentColor = when (selectedWeekTier) {
                                WeeklyHoursTier.OVER_52 -> semantic.onDangerSoft
                                WeeklyHoursTier.OVERTIME_40_52 -> semantic.onWarningSoft
                                WeeklyHoursTier.ELIGIBLE_15_40 -> semantic.onSuccessSoft
                                WeeklyHoursTier.UNDER_15 -> colors.contentSecondary
                            }
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AlbaStatusPill(
                                text = "템플릿 관리",
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.content,
                                onClick = { showTemplateManager = true }
                            )
                            if (state.templates.isNotEmpty()) {
                                AlbaStatusPill(
                                    text = if (multiSelectMode) "선택 완료" else "여러 날 선택",
                                    backgroundColor = if (multiSelectMode) colors.accent else semantic.infoSoft,
                                    contentColor = if (multiSelectMode) colors.onAccent else colors.accentText,
                                    onClick = {
                                        multiSelectMode = !multiSelectMode
                                        if (!multiSelectMode) multiSelectedDates = emptySet()
                                    }
                                )
                            }
                        }
                    }

                    if (state.templates.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activeStamp = activeStampTemplate
                            IrisText(
                                text = when {
                                    multiSelectMode && activeStamp != null ->
                                        "${multiSelectedDates.size}일 선택됨 · '${activeStamp.name}' 일괄 적용 대기"
                                    multiSelectMode -> "날짜를 여러 개 선택한 뒤 템플릿을 고르세요"
                                    activeStamp != null -> "날짜를 탭하면 '${activeStamp.name}' 바로 등록"
                                    else -> "단기 템플릿 빠른 등록"
                                },
                                style = IrisTheme.typography.sectionHeader,
                                color = if (activeStamp != null || multiSelectMode) colors.accentText else colors.contentSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (lastStampedRecordIds.isNotEmpty()) {
                                AlbaStatusPill(
                                    text = if (lastStampedRecordIds.size > 1) "${lastStampedRecordIds.size}건 취소" else "방금 취소",
                                    backgroundColor = semantic.warningSoft,
                                    contentColor = semantic.onWarningSoft,
                                    onClick = {
                                        onUndoStampRecords(lastStampedRecordIds)
                                        lastStampedRecordIds = emptySet()
                                        onNotify("방금 등록한 근무를 취소했습니다")
                                    }
                                )
                            }
                        }
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(state.templates, key = { it.id }, contentType = { "tpl_chip" }) { tpl ->
                                val picked = activeStampTemplate?.id == tpl.id
                                IrisChip(
                                    text = tpl.name,
                                    selected = picked,
                                    onClick = { activeStampTemplate = if (picked) null else tpl }
                                )
                            }
                        }
                        if (multiSelectMode && multiSelectedDates.isNotEmpty() && activeStampTemplate != null) {
                            val tpl = activeStampTemplate!!
                            IrisSecondaryButton(
                                text = "선택한 ${multiSelectedDates.size}일에 '${tpl.name}' 적용",
                                containerColor = semantic.successSoft,
                                contentColor = semantic.onSuccessSoft,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val ids = onStampTemplateOnDates(tpl, multiSelectedDates)
                                    lastStampedRecordIds = ids.toSet()
                                    onNotify("${ids.size}개 날짜에 '${tpl.name}' 등록됨")
                                    multiSelectedDates = emptySet()
                                    multiSelectMode = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Selected Date Header + Quick Add / Substitute Buttons
        item(key = "calendar_selected_header") {
            IrisSectionHeader(
                text = "${selectedDate.monthValue}월 ${selectedDate.dayOfMonth}일 · ${PayrollCalculator.formatWon(selectedDayNet)}",
                topPadding = 8.dp,
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (activeJobs.isNotEmpty()) {
                            AlbaStatusPill(
                                text = "대타",
                                backgroundColor = colors.surfaceVariant,
                                contentColor = colors.content,
                                onClick = { showSubstituteDialog = true }
                            )
                        }
                        AlbaStatusPill(
                            text = "+ 추가",
                            backgroundColor = semantic.infoSoft,
                            contentColor = colors.accentText,
                            onClick = { onAddShortTermOnDate(PayrollCalculator.formatDate(selectedDate)) }
                        )
                    }
                }
            )
        }

        item(key = "calendar_selected_content") {
            AlbaAnimatedState(
                targetState = selectedDate,
                label = "calendar_selected_day"
            ) { date ->
                val dayItems = monthDayItems[date]
                    ?: PayrollCalculator.resolveCalendarDayItems(state, date, nowDt)
                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                    if (dayItems.isEmpty()) {
                        AlbaEmptyState(
                            icon = AlbaIcons.Calendar,
                            title = "등록된 근무가 없습니다",
                            subtitle = "이 날짜에 단기 근무나 대타 근무를 추가해 보세요.",
                            actionLabel = "이 날짜에 추가",
                            onAction = { onAddShortTermOnDate(PayrollCalculator.formatDate(date)) },
                            modifier = Modifier.padding(horizontal = AlbaIris.spacing.md)
                        )
                    } else {
                        dayItems.forEachIndexed { idx, item ->
                            val targetRec = toWorkRecord(item, date)
                            val isVirtual = item.isVirtualSchedule
                            val isOverdue = if (isVirtual) {
                                false
                            } else {
                                item.record?.let { PayrollCalculator.isUnpaidRecordDue(state, it, today) } ?: false
                            }
                            CalendarDayShiftCard(
                                item = item,
                                isVirtual = isVirtual,
                                isOverdue = isOverdue,
                                modifier = Modifier
                                    .padding(horizontal = AlbaIris.spacing.md)
                                    .albaStaggeredEnter(idx),
                                onClick = { onOpenDetail(targetRec.id, targetRec.date) },
                                onConfirmVirtual = { onConfirmVirtual(targetRec) },
                                onExtend = {
                                    onQuickAdjust(targetRec, 60, 0)
                                    onNotify("${targetRec.title} +1시간 연장을 반영했습니다")
                                },
                                onExtendHalfHour = {
                                    onQuickAdjust(targetRec, 30, 0)
                                    onNotify("${targetRec.title} +30분 연장을 반영했습니다")
                                },
                                onLate = {
                                    onQuickAdjust(targetRec, 0, 15)
                                    onNotify("${targetRec.title} 지각 15분 차감을 반영했습니다")
                                },
                                onEarlyLeave = { confirmEarlyLeaveRec = targetRec },
                                onAbsent = { confirmAbsentRec = targetRec },
                                onTogglePayment = {
                                    if (!isVirtual) {
                                        item.record?.let {
                                            onTogglePaymentStatus(it.id)
                                            onNotify("입금 상태를 변경했습니다")
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    YearMonthJumpDialog(
        visible = showMonthJumpDialog,
        current = visibleMonth,
        onDismiss = { showMonthJumpDialog = false },
        onSelect = { ym ->
            navigateToMonth(ym, animate = true)
            selectedDate = ym.atDay(1)
            showMonthJumpDialog = false
        }
    )

    TemplateManagerSheet(
        visible = showTemplateManager,
        templates = state.templates,
        defaultMinWage = state.settings.defaultMinWage,
        onDismiss = { showTemplateManager = false },
        onUpsertTemplate = onUpsertTemplate,
        onDeleteTemplate = onDeleteTemplate,
        onNotify = onNotify
    )

    SubstituteQuickDialog(
        visible = showSubstituteDialog,
        jobs = activeJobs,
        date = selectedDate,
        onDismiss = { showSubstituteDialog = false },
        onConfirm = { job, sMin, eMin, brkMins ->
            onAddSubstituteFromJob(job, selectedDate, sMin, eMin, brkMins, BreakPayType.UNPAID)
            showSubstituteDialog = false
            onNotify("${job.name} 대타 근무가 추가되었습니다")
        }
    )

    val earlyRec = confirmEarlyLeaveRec ?: lastEarlyLeaveRec
    IrisDialog(
        visible = confirmEarlyLeaveRec != null,
        onDismissRequest = { confirmEarlyLeaveRec = null },
        title = "조퇴 처리",
        message = "${earlyRec?.title.orEmpty()} 근무를 조퇴(1시간 차감)로 기록할까요?",
        confirmText = "조퇴 처리",
        dismissText = "취소",
        confirmColor = semantic.warning,
        onConfirm = {
            confirmEarlyLeaveRec = null
            if (earlyRec != null) {
                onMarkEarlyLeave(earlyRec)
                onNotify("${earlyRec.title} 조퇴 처리했습니다")
            }
        }
    )

    val absentRec = confirmAbsentRec ?: lastAbsentRec
    IrisDialog(
        visible = confirmAbsentRec != null,
        onDismissRequest = { confirmAbsentRec = null },
        title = "결근 처리",
        message = "${absentRec?.title.orEmpty()} 근무를 결근 처리할까요?",
        confirmText = "결근 처리",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            confirmAbsentRec = null
            if (absentRec != null) {
                onMarkAbsent(absentRec)
                onNotify("${absentRec.title} 결근 처리했습니다")
            }
        }
    )
}

@Composable
private fun CalendarDayShiftCard(
    item: CalendarDayScheduleItem,
    isVirtual: Boolean,
    isOverdue: Boolean,
    onClick: () -> Unit,
    onConfirmVirtual: () -> Unit,
    onExtend: () -> Unit,
    onExtendHalfHour: () -> Unit = {},
    onLate: () -> Unit = {},
    onEarlyLeave: () -> Unit,
    onAbsent: () -> Unit,
    onTogglePayment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val accent = Color(item.colorHex)
    val isAbsent = item.status == ShiftStatus.ABSENT
    val isPaid = item.paymentStatus == PaymentStatus.PAID

    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
        contentPadding = PaddingValues(AlbaIris.spacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbaIconTile(
                    iconKey = item.emoji,
                    accentColor = if (isAbsent) AlbaIris.colors.categorySlate else accent,
                    size = 40.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IrisText(
                            text = item.title,
                            style = IrisTheme.typography.headline,
                            color = if (isAbsent) colors.contentTertiary else colors.content,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isVirtual) {
                            AlbaStatusPill("예정", colors.surfaceVariant, colors.contentSecondary)
                        } else if (isAbsent) {
                            AlbaStatusPill("결근", semantic.dangerSoft, semantic.onDangerSoft)
                        } else if (item.status == ShiftStatus.EARLY_LEAVE) {
                            AlbaStatusPill("조퇴", semantic.warningSoft, semantic.onWarningSoft)
                        }
                    }
                    val otLabel = item.record?.overtimeMinutes?.takeIf { it > 0 }?.let { " · 연장 +${it}분" }.orEmpty()
                    val lateLabel = item.record?.lateMinutes?.takeIf { it > 0 }?.let { " · 지각 -${it}분" }.orEmpty()
                    IrisText(
                        text = "${PayrollCalculator.formatMinutes(item.startMinute)} - ${PayrollCalculator.formatMinutes(item.endMinute)}$otLabel$lateLabel",
                        style = IrisTheme.typography.caption.tnum(),
                        color = colors.contentSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    IrisText(
                        text = if (isAbsent) "0원" else PayrollCalculator.formatWon(item.estimatedNetPay),
                        style = IrisTheme.typography.headline.tnum(),
                        color = if (isAbsent) colors.contentTertiary else colors.content
                    )
                    if (!isVirtual && !isAbsent) {
                        AlbaStatusPill(
                            text = when {
                                isPaid -> "입금 완료"
                                isOverdue -> "미수금"
                                else -> "입금 대기"
                            },
                            backgroundColor = when {
                                isPaid -> semantic.successSoft
                                isOverdue -> semantic.dangerSoft
                                else -> semantic.warningSoft
                            },
                            contentColor = when {
                                isPaid -> semantic.onSuccessSoft
                                isOverdue -> semantic.onDangerSoft
                                else -> semantic.onWarningSoft
                            },
                            onClick = onTogglePayment
                        )
                    }
                }
            }
            if (!isAbsent) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                    if (isVirtual) {
                        item {
                            AlbaStatusPill("근무 확정", semantic.infoSoft, colors.accentText, onClick = onConfirmVirtual)
                        }
                    }
                    item { AlbaStatusPill("+30분", semantic.successSoft, semantic.onSuccessSoft, onClick = onExtendHalfHour) }
                    item { AlbaStatusPill("+1시간 연장", semantic.successSoft, semantic.onSuccessSoft, onClick = onExtend) }
                    item { AlbaStatusPill("지각 -15분", semantic.warningSoft, semantic.onWarningSoft, onClick = onLate) }
                    item { AlbaStatusPill("조퇴", semantic.warningSoft, semantic.onWarningSoft, onClick = onEarlyLeave) }
                    item { AlbaStatusPill("결근", semantic.dangerSoft, semantic.onDangerSoft, onClick = onAbsent) }
                }
            }
        }
    }
}

@Composable
private fun YearMonthJumpDialog(
    visible: Boolean,
    current: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit
) {
    val colors = IrisTheme.colors
    var year by remember(visible, current) { mutableIntStateOf(current.year) }
    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "년 · 월 이동",
        confirmText = "닫기",
        dismissText = null,
        onConfirm = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIconButton(AlbaIcons.ChevronLeft, { year -= 1 }, contentDescription = "이전 연도", style = IconButtonStyle.Plain, size = 36.dp)
                    IrisText("${year}년", style = IrisTheme.typography.headline.tnum(), color = colors.content)
                    IrisIconButton(IrisIcons.ChevronRight, { year += 1 }, contentDescription = "다음 연도", style = IconButtonStyle.Plain, size = 36.dp)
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
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.96f,
                                            haptic = IrisHaptic.Tick,
                                            onClick = { onSelect(ym) }
                                        )
                                        .background(if (sel) colors.accent else colors.surfaceElevated),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IrisText(
                                        text = "${m}월",
                                        style = IrisTheme.typography.bodySmall.copy(
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                        ).tnum(),
                                        color = if (sel) colors.onAccent else colors.content
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun SubstituteQuickDialog(
    visible: Boolean,
    jobs: List<Job>,
    date: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (Job, Int, Int, Int) -> Unit
) {
    val colors = IrisTheme.colors
    var selectedJobId by remember(visible, jobs) { mutableStateOf(jobs.firstOrNull()?.id) }
    var startMin by remember(visible) { mutableIntStateOf(9 * 60) }
    var endMin by remember(visible) { mutableIntStateOf(15 * 60) }
    var breakText by remember(visible) { mutableStateOf("30") }
    var pickMode by remember { mutableStateOf<String?>(null) }

    val selectedJob = jobs.find { it.id == selectedJobId } ?: jobs.firstOrNull()
    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "${date.monthValue}/${date.dayOfMonth} 대타 근무 추가",
        confirmText = if (selectedJob != null) "추가" else "닫기",
        dismissText = if (selectedJob != null) "취소" else null,
        onConfirm = {
            if (selectedJob != null) {
                onConfirm(selectedJob, startMin, endMin, breakText.toIntOrNull()?.coerceAtLeast(0) ?: 0)
            } else {
                onDismiss()
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (selectedJob == null) {
                    IrisText("등록된 고정 근무지가 없습니다", style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
                } else {
                    IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                        items(jobs, key = { it.id }) { job ->
                            IrisChip(
                                text = job.name,
                                selected = job.id == selectedJob.id,
                                onClick = { selectedJobId = job.id }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IrisSecondaryButton(
                            text = "시작 ${PayrollCalculator.formatMinutes(startMin)}",
                            onClick = { pickMode = "s" },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                        )
                        IrisSecondaryButton(
                            text = "종료 ${PayrollCalculator.formatMinutes(endMin)}",
                            onClick = { pickMode = "e" },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                    IrisTextField(
                        value = breakText,
                        onValueChange = { breakText = it.filter(Char::isDigit).take(3) },
                        placeholder = "30",
                        label = "무급 휴게시간 (분)",
                        textStyle = IrisTheme.typography.body.tnum(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        }
    )

    AlbaTimePickerDialog(
        visible = pickMode != null,
        title = if (pickMode == "s") "시작 시각" else "종료 시각",
        initialMinuteOfDay = if (pickMode == "s") startMin else endMin,
        onDismiss = { pickMode = null },
        onConfirm = {
            if (pickMode == "s") startMin = it else endMin = it
            pickMode = null
        }
    )
}
