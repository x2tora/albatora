package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.R
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ShiftConflictDetector
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.FourMajorInsuranceSelection
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaydayHolidayRule
import com.albatora.app.model.ScheduleSlot
import com.albatora.app.model.SettlementPeriodMode
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WageRevision
import com.albatora.app.model.WeeklyHolidayRule
import com.albatora.app.ui.theme.AlbaColorPickerDialog
import com.albatora.app.ui.theme.AlbaDatePickerDialog
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.JobAccentPalette
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.rememberIrisFlingBehavior
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisBackButton
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisLargeTitleScaffold
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.navigation.titleScrollOffset
import dev.irisui.popups.IrisDialog
import java.time.LocalDate
import java.util.UUID

@Composable
fun AddEditRegularJobScreen(
    existingJob: Job?,
    defaultMinWage: Long,
    prefillHourlyWage: Long? = null,
    allState: AlbaToraDataState = AlbaToraDataState(),
    onBack: () -> Unit,
    onSave: (Job) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val isEditing = existingJob != null
    val listState = rememberLazyListState()

    val existingSlotsByDay = remember(existingJob) {
        existingJob?.schedules?.associateBy { it.dayOfWeek } ?: emptyMap()
    }
    val initialSlot = existingJob?.schedules?.firstOrNull()
    val hasPerDayDifferences = remember(existingJob) {
        val slots = existingJob?.schedules.orEmpty()
        if (slots.size <= 1) false
        else {
            val first = slots.first()
            slots.any {
                it.startMinute != first.startMinute ||
                    it.endMinute != first.endMinute ||
                    it.breakMinutes != first.breakMinutes ||
                    it.breakPayType != first.breakPayType ||
                    it.autoRecommendBreak != first.autoRecommendBreak ||
                    it.fixedBreakStartMinute != first.fixedBreakStartMinute ||
                    it.fixedBreakEndMinute != first.fixedBreakEndMinute
            }
        }
    }

    var name by remember { mutableStateOf(existingJob?.name ?: "") }
    var iconKey by remember { mutableStateOf(existingJob?.emoji?.ifBlank { "store" } ?: "store") }
    var colorHex by remember { mutableLongStateOf(existingJob?.colorHex ?: 0xFF6038FFL) }
    var payType by remember { mutableStateOf(existingJob?.payType ?: PayType.HOURLY) }
    var wageText by remember {
        mutableStateOf((existingJob?.baseAmount ?: prefillHourlyWage ?: defaultMinWage).toString())
    }
    var taxMode by remember { mutableStateOf(existingJob?.taxMode ?: TaxMode.NONE) }
    var customTaxRateText by remember { mutableStateOf(existingJob?.customTaxRatePercent?.takeIf { it > 0.0 }?.toString().orEmpty()) }
    var dailyWorkerLocalTax by remember { mutableStateOf(existingJob?.dailyWorkerIncludeLocalTax ?: true) }
    var insuranceComponents by remember { mutableStateOf(existingJob?.insuranceComponents ?: FourMajorInsuranceSelection()) }
    var nonTaxableMealText by remember { mutableStateOf(existingJob?.employerNonTaxableMealPerShift?.takeIf { it > 0L }?.toString().orEmpty()) }
    var nonTaxableTransportText by remember { mutableStateOf(existingJob?.employerNonTaxableTransportPerShift?.takeIf { it > 0L }?.toString().orEmpty()) }
    var nightEnabled by remember { mutableStateOf(existingJob?.allowance?.nightAllowanceEnabled ?: false) }
    var overtimeEnabled by remember { mutableStateOf(existingJob?.allowance?.overtimeAllowanceEnabled ?: false) }
    var holidayEnabled by remember { mutableStateOf(existingJob?.allowance?.holidayAllowanceEnabled ?: false) }
    var holidayIncludesWeekends by remember { mutableStateOf(existingJob?.allowance?.holidayIncludesWeekends ?: true) }
    var weeklyHolidayEnabled by remember { mutableStateOf(existingJob?.weeklyHoliday?.enabled ?: true) }
    var excludeOnAbsence by remember { mutableStateOf(existingJob?.weeklyHoliday?.excludeOnAbsenceOrEarlyLeave ?: true) }
    var forceIncludeUnder15h by remember { mutableStateOf(existingJob?.weeklyHoliday?.forceIncludeUnder15h ?: false) }
    var settlementMode by remember { mutableStateOf(existingJob?.settlementMode ?: SettlementPeriodMode.FIRST_TO_END) }
    var settlementCutoffText by remember { mutableStateOf((existingJob?.settlementCutoffDay ?: 25).toString()) }
    var settlementCustomStartText by remember { mutableStateOf((existingJob?.settlementCustomStartDay ?: 1).toString()) }
    var settlementCustomEndText by remember { mutableStateOf((existingJob?.settlementCustomEndDay ?: 31).toString()) }
    var settlementPrevMonthCycle by remember { mutableStateOf(existingJob?.settlementPrevMonthCycle ?: true) }
    var wageHistory by remember { mutableStateOf(existingJob?.wageHistory.orEmpty()) }
    var showAddWageRevision by remember { mutableStateOf(false) }
    var revDateIso by remember { mutableStateOf(PayrollCalculator.formatDate(LocalDate.now())) }
    var revAmountText by remember { mutableStateOf(defaultMinWage.toString()) }
    var showRevDatePicker by remember { mutableStateOf(false) }
    var paydayText by remember { mutableStateOf((existingJob?.paydayDay ?: 10).toString()) }
    var paydayRule by remember { mutableStateOf(existingJob?.paydayHolidayRule ?: PaydayHolidayRule.PREV_BUSINESS_DAY) }
    var selectedDays by remember {
        mutableStateOf(existingJob?.schedules?.map { it.dayOfWeek }?.toSet() ?: setOf(1, 3, 5))
    }
    var scheduleStartDate by remember {
        mutableStateOf(
            if (existingJob != null) existingJob.scheduleStartDate
            else PayrollCalculator.formatDate(LocalDate.now())
        )
    }
    var defaultStart by remember { mutableIntStateOf(initialSlot?.startMinute ?: 9 * 60) }
    var defaultEnd by remember { mutableIntStateOf(initialSlot?.endMinute ?: 15 * 60) }
    var defaultFixedBreakEnabled by remember {
        mutableStateOf(initialSlot?.fixedBreakStartMinute != null && initialSlot.fixedBreakEndMinute != null)
    }
    var defaultFixedBreakStart by remember { mutableIntStateOf(initialSlot?.fixedBreakStartMinute ?: 12 * 60) }
    var defaultFixedBreakEnd by remember { mutableIntStateOf(initialSlot?.fixedBreakEndMinute ?: 13 * 60) }
    var defaultBreakPayType by remember { mutableStateOf(initialSlot?.breakPayType ?: BreakPayType.UNPAID) }
    var defaultAutoBreak by remember { mutableStateOf(initialSlot?.autoRecommendBreak ?: true) }
    var defaultBreakMinutesText by remember { mutableStateOf((initialSlot?.breakMinutes ?: 30).toString()) }
    var perDayScheduleEnabled by remember { mutableStateOf(hasPerDayDifferences) }
    var daySlots by remember { mutableStateOf(existingSlotsByDay) }
    var isArchived by remember { mutableStateOf(existingJob?.isArchived ?: false) }
    var memo by remember { mutableStateOf(existingJob?.memo ?: "") }

    // Format: "start" | "end" | "break_start" | "break_end" | "day_{dow}_{start|end|break_start|break_end}"
    var pickTimeMode by remember { mutableStateOf<String?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val dayLabels = remember {
        mapOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 7 to "일")
    }

    fun buildDefaultSlot(dow: Int): ScheduleSlot = ScheduleSlot(
        dayOfWeek = dow,
        startMinute = defaultStart,
        endMinute = defaultEnd,
        autoRecommendBreak = if (defaultFixedBreakEnabled) false else defaultAutoBreak,
        breakMinutes = if (defaultFixedBreakEnabled) {
            PayrollCalculator.rawDurationMinutes(defaultFixedBreakStart, defaultFixedBreakEnd)
        } else {
            defaultBreakMinutesText.toIntOrNull()?.coerceAtLeast(0) ?: 0
        },
        breakPayType = defaultBreakPayType,
        fixedBreakStartMinute = if (defaultFixedBreakEnabled) defaultFixedBreakStart else null,
        fixedBreakEndMinute = if (defaultFixedBreakEnabled) defaultFixedBreakEnd else null
    )

    fun updateDaySlot(dow: Int, transform: (ScheduleSlot) -> ScheduleSlot) {
        val current = daySlots[dow] ?: buildDefaultSlot(dow)
        daySlots = daySlots + (dow to transform(current))
    }

    val draftSlots = remember(selectedDays, perDayScheduleEnabled, daySlots, defaultStart, defaultEnd, defaultFixedBreakEnabled, defaultFixedBreakStart, defaultFixedBreakEnd, defaultAutoBreak, defaultBreakMinutesText, defaultBreakPayType) {
        selectedDays.sorted().map { dow ->
            if (perDayScheduleEnabled) (daySlots[dow] ?: buildDefaultSlot(dow)).copy(dayOfWeek = dow)
            else buildDefaultSlot(dow)
        }
    }
    val overlapConflicts = remember(allState.jobs, existingJob, isArchived, draftSlots) {
        if (allState.jobs.isEmpty() || isArchived || draftSlots.isEmpty()) emptyList()
        else ShiftConflictDetector.findConflictsForJob(
            state = allState,
            candidate = (existingJob ?: Job(id = "__draft__", name = name)).copy(
                schedules = draftSlots,
                isArchived = isArchived
            )
        )
    }

    IrisLargeTitleScaffold(
        title = if (isEditing) "고정 근무 수정" else "고정 근무 등록",
        scrollOffset = listState.titleScrollOffset(),
        navigationIcon = { IrisBackButton(onBack) },
        imeAwareBottomBar = true,
        actions = {
            if (isEditing && onDelete != null) {
                IrisIconButton(
                    icon = IrisIcons.Trash,
                    onClick = { showDeleteConfirm = true },
                    contentDescription = "삭제",
                    tint = colors.destructive
                )
            }
        },
        bottomBar = {
            IrisPrimaryButton(
                text = if (isEditing) "수정 저장" else "근무지 등록",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val safeName = name.trim()
                    if (safeName.isEmpty()) {
                        onNotify("근무지 이름을 입력해 주세요")
                        return@IrisPrimaryButton
                    }
                    val wage = wageText.toLongOrNull()?.coerceAtLeast(1L) ?: defaultMinWage
                    val slots = selectedDays.sorted().map { dow ->
                        if (perDayScheduleEnabled) {
                            (daySlots[dow] ?: buildDefaultSlot(dow)).copy(dayOfWeek = dow)
                        } else {
                            buildDefaultSlot(dow)
                        }
                    }
                    val job = (existingJob ?: Job(id = "job_${UUID.randomUUID()}", name = safeName)).copy(
                        name = safeName,
                        emoji = iconKey,
                        kind = JobKind.REGULAR,
                        colorHex = colorHex,
                        payType = payType,
                        baseAmount = wage,
                        wageHistory = wageHistory.sortedBy { it.effectiveFromDate },
                        scheduleStartDate = scheduleStartDate,
                        schedules = slots,
                        taxMode = taxMode,
                        customTaxRatePercent = customTaxRateText.toDoubleOrNull()?.coerceIn(0.0, 99.0) ?: 0.0,
                        dailyWorkerIncludeLocalTax = dailyWorkerLocalTax,
                        insuranceComponents = insuranceComponents,
                        employerNonTaxableMealPerShift = nonTaxableMealText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                        employerNonTaxableTransportPerShift = nonTaxableTransportText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                        allowance = (existingJob?.allowance ?: AllowanceSettings()).copy(
                            nightAllowanceEnabled = nightEnabled,
                            overtimeAllowanceEnabled = overtimeEnabled,
                            holidayAllowanceEnabled = holidayEnabled,
                            holidayIncludesWeekends = holidayIncludesWeekends
                        ),
                        weeklyHoliday = (existingJob?.weeklyHoliday ?: WeeklyHolidayRule()).copy(
                            enabled = weeklyHolidayEnabled,
                            excludeOnAbsenceOrEarlyLeave = excludeOnAbsence,
                            forceIncludeUnder15h = forceIncludeUnder15h
                        ),
                        settlementMode = settlementMode,
                        settlementCutoffDay = (settlementCutoffText.toIntOrNull() ?: 25).coerceIn(1, 28),
                        settlementCustomStartDay = (settlementCustomStartText.toIntOrNull() ?: 1).coerceIn(1, 31),
                        settlementCustomEndDay = (settlementCustomEndText.toIntOrNull() ?: 31).coerceIn(1, 31),
                        settlementPrevMonthCycle = settlementPrevMonthCycle,
                        paydayDay = (paydayText.toIntOrNull() ?: 10).coerceIn(1, 31),
                        paydayHolidayRule = paydayRule,
                        memo = memo.trim(),
                        isArchived = isArchived
                    )
                    onSave(job)
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            flingBehavior = rememberIrisFlingBehavior(),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "reg_large_title") { LargeTitle() }

            item(key = "reg_basic") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisTextField(
                            value = name,
                            onValueChange = { name = it },
                            placeholder = "예: 동네 카페",
                            label = "근무지 이름"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items(AlbaIcons.WorkplaceCatalog, key = { it.id }, contentType = { "workplace_icon" }) { spec ->
                                val sel = iconKey == spec.id
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            haptic = IrisHaptic.Selection,
                                            onClick = { iconKey = spec.id }
                                        )
                                        .background(if (sel) Color(colorHex) else colors.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val selectedTint = if (Color(colorHex).luminance() > 0.36f) Color(0xFF141222) else Color.White
                                    IrisIcon(
                                        spec.icon,
                                        spec.label,
                                        tint = if (sel) selectedTint else colors.contentSecondary,
                                        size = 20.dp
                                    )
                                }
                            }
                            item {
                                val selectedColorName = JobAccentPalette.firstOrNull { it.second == colorHex }?.first ?: "사용자 지정"
                                Box(
                                    modifier = Modifier
                                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                        .semantics { contentDescription = "근무지 색상 선택 ($selectedColorName)" }
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            haptic = IrisHaptic.Selection,
                                            onClick = { showColorPicker = true }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .background(Color(colorHex), AlbaIris.shapes.xs)
                                    )
                                }
                            }
                        }
                        IrisSegmentedTabs(
                            options = listOf("시급", "일당", "건당"),
                            selectedIndex = payType.ordinal,
                            onSelectedChange = { payType = PayType.entries[it] }
                        )
                        IrisTextField(
                            value = wageText,
                            onValueChange = { wageText = it.filter(Char::isDigit).take(7) },
                            placeholder = defaultMinWage.toString(),
                            label = "${payType.label} (원)",
                            textStyle = IrisTheme.typography.body.tnum(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = "시급 변동 이력 (${wageHistory.size}건)",
                                style = IrisTheme.typography.sectionHeader,
                                color = colors.contentSecondary
                            )
                            AlbaStatusPill(
                                text = "+ 이력 추가",
                                backgroundColor = semantic.infoSoft,
                                contentColor = colors.accentText,
                                onClick = {
                                    revAmountText = wageText.ifBlank { defaultMinWage.toString() }
                                    showAddWageRevision = true
                                }
                            )
                        }
                        wageHistory.sortedBy { it.effectiveFromDate }.forEach { rev ->
                            AlbaMetricTile(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IrisText(
                                        text = "${rev.effectiveFromDate} ~  ${PayrollCalculator.formatWon(rev.hourlyOrBaseAmount)}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.content
                                    )
                                    AlbaStatusPill(
                                        text = "삭제",
                                        backgroundColor = semantic.dangerSoft,
                                        contentColor = semantic.onDangerSoft,
                                        onClick = { wageHistory = wageHistory.filterNot { it == rev } }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "reg_schedule") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText(
                            text = "고정 근무 요일 · 시간",
                            style = IrisTheme.typography.headline,
                            color = colors.content
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)
                        ) {
                            listOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 7 to "일").forEach { (dow, label) ->
                                val sel = dow in selectedDays
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.95f,
                                            haptic = IrisHaptic.Selection,
                                            onClick = {
                                                if (sel) {
                                                    selectedDays = selectedDays - dow
                                                } else {
                                                    selectedDays = selectedDays + dow
                                                    if (dow !in daySlots) {
                                                        daySlots = daySlots + (dow to buildDefaultSlot(dow))
                                                    }
                                                }
                                            }
                                        )
                                        .background(if (sel) colors.accent else colors.surfaceVariant)
                                        .padding(vertical = AlbaIris.spacing.sm),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IrisText(
                                        text = label,
                                        style = IrisTheme.typography.caption.copy(
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (sel) colors.onAccent else colors.contentSecondary
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IrisSecondaryButton(
                                text = "출근 ${PayrollCalculator.formatMinutes(defaultStart)}",
                                onClick = { pickTimeMode = "start" },
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                            IrisSecondaryButton(
                                text = "퇴근 ${PayrollCalculator.formatMinutes(defaultEnd)}",
                                onClick = { pickTimeMode = "end" },
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IrisSegmentedTabs(
                            options = listOf("무급 휴게", "유급 휴게"),
                            selectedIndex = if (defaultBreakPayType == BreakPayType.UNPAID) 0 else 1,
                            onSelectedChange = { idx ->
                                val nextType = if (idx == 0) BreakPayType.UNPAID else BreakPayType.PAID
                                defaultBreakPayType = nextType
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                                IrisText(
                                    text = stringResource(R.string.reg_fixed_break_title),
                                    style = IrisTheme.typography.body,
                                    color = colors.content
                                )
                                IrisText(
                                    text = stringResource(R.string.reg_fixed_break_desc),
                                    style = IrisTheme.typography.caption,
                                    color = colors.contentSecondary
                                )
                            }
                            IrisSwitch(
                                checked = defaultFixedBreakEnabled,
                                onCheckedChange = { defaultFixedBreakEnabled = it }
                            )
                        }
                        if (defaultFixedBreakEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                IrisSecondaryButton(
                                    text = stringResource(R.string.reg_break_start, PayrollCalculator.formatMinutes(defaultFixedBreakStart)),
                                    onClick = { pickTimeMode = "break_start" },
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                )
                                IrisSecondaryButton(
                                    text = stringResource(R.string.reg_break_end, PayrollCalculator.formatMinutes(defaultFixedBreakEnd)),
                                    onClick = { pickTimeMode = "break_end" },
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IrisText(
                                    text = stringResource(R.string.reg_break_auto),
                                    style = IrisTheme.typography.bodySmall,
                                    color = colors.contentSecondary
                                )
                                IrisSwitch(
                                    checked = defaultAutoBreak,
                                    onCheckedChange = { defaultAutoBreak = it }
                                )
                            }
                            if (!defaultAutoBreak) {
                                IrisTextField(
                                    value = defaultBreakMinutesText,
                                    onValueChange = { defaultBreakMinutesText = it.filter(Char::isDigit).take(3) },
                                    placeholder = "30",
                                    label = stringResource(R.string.reg_break_manual_label),
                                    textStyle = IrisTheme.typography.body.tnum(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                        }
                        if (selectedDays.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                                    IrisText(
                                        text = stringResource(R.string.reg_per_day_toggle),
                                        style = IrisTheme.typography.body,
                                        color = colors.content
                                    )
                                    IrisText(
                                        text = stringResource(R.string.reg_per_day_desc),
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                }
                                IrisSwitch(
                                    checked = perDayScheduleEnabled,
                                    onCheckedChange = { enabled ->
                                        perDayScheduleEnabled = enabled
                                        if (enabled) {
                                            daySlots = selectedDays.associateWith { dow ->
                                                daySlots[dow] ?: buildDefaultSlot(dow)
                                            }
                                        }
                                    }
                                )
                            }
                            if (perDayScheduleEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    AlbaStatusPill(
                                        text = stringResource(R.string.reg_apply_all_times),
                                        backgroundColor = semantic.infoSoft,
                                        contentColor = colors.accentText,
                                        onClick = {
                                            daySlots = selectedDays.associateWith { dow -> buildDefaultSlot(dow) }
                                        }
                                    )
                                }
                                selectedDays.sorted().forEach { dow ->
                                    val slot = daySlots[dow] ?: buildDefaultSlot(dow)
                                    val fbStart = slot.fixedBreakStartMinute
                                    val fbEnd = slot.fixedBreakEndMinute
                                    val hasSlotFixedBreak = fbStart != null && fbEnd != null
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
                                                    text = "${dayLabels[dow] ?: dow}요일",
                                                    style = IrisTheme.typography.headline,
                                                    color = colors.content
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    AlbaStatusPill(
                                                        text = slot.breakPayType.label,
                                                        backgroundColor = colors.surfaceVariant,
                                                        contentColor = colors.contentSecondary,
                                                        onClick = {
                                                            updateDaySlot(dow) { s ->
                                                                s.copy(
                                                                    breakPayType = if (s.breakPayType == BreakPayType.UNPAID) {
                                                                        BreakPayType.PAID
                                                                    } else {
                                                                        BreakPayType.UNPAID
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    )
                                                    AlbaStatusPill(
                                                        text = if (fbStart != null && fbEnd != null) {
                                                            "${PayrollCalculator.formatMinutes(fbStart)}~${PayrollCalculator.formatMinutes(fbEnd)}"
                                                        } else {
                                                            "고정휴게"
                                                        },
                                                        backgroundColor = if (hasSlotFixedBreak) semantic.infoSoft else colors.surfaceVariant,
                                                        contentColor = if (hasSlotFixedBreak) colors.accentText else colors.contentSecondary,
                                                        onClick = {
                                                            updateDaySlot(dow) { s ->
                                                                if (s.fixedBreakStartMinute != null && s.fixedBreakEndMinute != null) {
                                                                    s.copy(
                                                                        fixedBreakStartMinute = null,
                                                                        fixedBreakEndMinute = null,
                                                                        autoRecommendBreak = true
                                                                    )
                                                                } else {
                                                                    s.copy(
                                                                        fixedBreakStartMinute = defaultFixedBreakStart,
                                                                        fixedBreakEndMinute = defaultFixedBreakEnd,
                                                                        autoRecommendBreak = false,
                                                                        breakMinutes = PayrollCalculator.rawDurationMinutes(
                                                                            defaultFixedBreakStart,
                                                                            defaultFixedBreakEnd
                                                                        )
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                IrisSecondaryButton(
                                                    text = PayrollCalculator.formatMinutes(slot.startMinute),
                                                    onClick = { pickTimeMode = "day_${dow}_start" },
                                                    compact = true,
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                                )
                                                IrisSecondaryButton(
                                                    text = PayrollCalculator.formatMinutes(slot.endMinute),
                                                    onClick = { pickTimeMode = "day_${dow}_end" },
                                                    compact = true,
                                                    modifier = Modifier.weight(1f),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                                                )
                                            }
                                            if (fbStart != null && fbEnd != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    IrisSecondaryButton(
                                                        text = stringResource(R.string.reg_break_start, PayrollCalculator.formatMinutes(fbStart)),
                                                        onClick = { pickTimeMode = "day_${dow}_break_start" },
                                                        compact = true,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                                    )
                                                    IrisSecondaryButton(
                                                        text = stringResource(R.string.reg_break_end, PayrollCalculator.formatMinutes(fbEnd)),
                                                        onClick = { pickTimeMode = "day_${dow}_break_end" },
                                                        compact = true,
                                                        modifier = Modifier.weight(1f),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        IrisSecondaryButton(
                            text = "시작일 ${scheduleStartDate.ifBlank { "자동(최초 기록일 기준)" }}",
                            onClick = { showStartDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        ShiftOverlapWarningBanner(conflicts = overlapConflicts)
                    }
                }
            }

            item(key = "reg_allowance") {
                AlbaSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.md),
                    contentPadding = PaddingValues(AlbaIris.spacing.md)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)) {
                        IrisText(
                            text = "수당 · 세금 · 월급날",
                            style = IrisTheme.typography.headline,
                            color = colors.content
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = "주휴수당 자동 계산 (주 15h+)",
                                style = IrisTheme.typography.body,
                                color = colors.content
                            )
                            IrisSwitch(weeklyHolidayEnabled, { weeklyHolidayEnabled = it })
                        }
                        if (weeklyHolidayEnabled) {
                            IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                                item { IrisChip("결근 시 제외", excludeOnAbsence, { excludeOnAbsence = !excludeOnAbsence }) }
                                item { IrisChip("15h 미만 강제 포함", forceIncludeUnder15h, { forceIncludeUnder15h = !forceIncludeUnder15h }) }
                            }
                        }
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            item { IrisChip("야간 1.5x", nightEnabled, { nightEnabled = !nightEnabled }) }
                            item { IrisChip("연장 1.5x", overtimeEnabled, { overtimeEnabled = !overtimeEnabled }) }
                            item { IrisChip("휴일 1.5x", holidayEnabled, { holidayEnabled = !holidayEnabled }) }
                            if (holidayEnabled) {
                                item { IrisChip("주말 포함", holidayIncludesWeekends, { holidayIncludesWeekends = !holidayIncludesWeekends }) }
                            }
                        }
                        IrisText(
                            text = "비과세 식대 · 교통비 (회당 지급, 과세 제외)",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IrisTextField(
                                value = nonTaxableMealText,
                                onValueChange = { nonTaxableMealText = it.filter(Char::isDigit).take(7) },
                                placeholder = "0",
                                label = "비과세 식대 (원)",
                                textStyle = IrisTheme.typography.body.tnum(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            IrisTextField(
                                value = nonTaxableTransportText,
                                onValueChange = { nonTaxableTransportText = it.filter(Char::isDigit).take(7) },
                                placeholder = "0",
                                label = "비과세 교통비 (원)",
                                textStyle = IrisTheme.typography.body.tnum(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IrisText(
                            text = "세금 유형",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                        )
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(TaxMode.entries, key = { it.name }) { mode ->
                                IrisChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
                            }
                        }
                        TaxParityDetailsSection(
                            taxMode = taxMode,
                            customTaxRateText = customTaxRateText,
                            onCustomTaxRateChange = { customTaxRateText = it },
                            dailyWorkerIncludeLocalTax = dailyWorkerLocalTax,
                            onDailyWorkerLocalTaxChange = { dailyWorkerLocalTax = it },
                            insuranceComponents = insuranceComponents,
                            onInsuranceComponentsChange = { insuranceComponents = it }
                        )
                        IrisText(
                            text = "정산 기간 기준",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                        )
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(SettlementPeriodMode.entries, key = { it.name }) { mode ->
                                IrisChip(
                                    text = when (mode) {
                                        SettlementPeriodMode.FIRST_TO_END -> "1일~말일"
                                        SettlementPeriodMode.PREV_N_PLUS_1_TO_N -> "N+1일~N일"
                                        SettlementPeriodMode.CUSTOM_RANGE -> "직접 구간"
                                    },
                                    selected = settlementMode == mode,
                                    onClick = { settlementMode = mode }
                                )
                            }
                        }
                        when (settlementMode) {
                            SettlementPeriodMode.PREV_N_PLUS_1_TO_N -> {
                                IrisTextField(
                                    value = settlementCutoffText,
                                    onValueChange = { settlementCutoffText = it.filter(Char::isDigit).take(2) },
                                    placeholder = "25",
                                    label = "정산 마감일 N (1~28)",
                                    textStyle = IrisTheme.typography.body.tnum(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                            }
                            SettlementPeriodMode.CUSTOM_RANGE -> {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IrisTextField(
                                        value = settlementCustomStartText,
                                        onValueChange = { settlementCustomStartText = it.filter(Char::isDigit).take(2) },
                                        placeholder = "1",
                                        label = "시작일 (1~31)",
                                        textStyle = IrisTheme.typography.body.tnum(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IrisTextField(
                                        value = settlementCustomEndText,
                                        onValueChange = { settlementCustomEndText = it.filter(Char::isDigit).take(2) },
                                        placeholder = "31",
                                        label = "종료일 (1~31)",
                                        textStyle = IrisTheme.typography.body.tnum(),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            SettlementPeriodMode.FIRST_TO_END -> Unit
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisText(
                                text = "전월 근무분 → 익월 월급날 정산",
                                style = IrisTheme.typography.bodySmall,
                                color = colors.contentSecondary
                            )
                            IrisSwitch(settlementPrevMonthCycle, { settlementPrevMonthCycle = it })
                        }
                        IrisTextField(
                            value = paydayText,
                            onValueChange = { paydayText = it.filter(Char::isDigit).take(2) },
                            placeholder = "10",
                            label = "월급날 (1~31, 31=말일)",
                            textStyle = IrisTheme.typography.body.tnum(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(PaydayHolidayRule.entries) { rule ->
                                IrisChip(
                                    text = when (rule) {
                                        PaydayHolidayRule.PREV_BUSINESS_DAY -> "휴일 전 평일"
                                        PaydayHolidayRule.NEXT_BUSINESS_DAY -> "휴일 다음 평일"
                                        PaydayHolidayRule.EXACT_DAY -> "당일 그대로"
                                    },
                                    selected = paydayRule == rule,
                                    onClick = { paydayRule = rule }
                                )
                            }
                        }
                        if (isEditing) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = AlbaIris.spacing.sm)) {
                                    IrisText(
                                        text = stringResource(R.string.reg_archive_title),
                                        style = IrisTheme.typography.body,
                                        color = colors.content
                                    )
                                    IrisText(
                                        text = stringResource(R.string.reg_archive_desc),
                                        style = IrisTheme.typography.caption,
                                        color = colors.contentSecondary
                                    )
                                }
                                IrisSwitch(
                                    checked = isArchived,
                                    onCheckedChange = { isArchived = it }
                                )
                            }
                        }
                        IrisTextField(
                            value = memo,
                            onValueChange = { memo = it },
                            placeholder = "메모 (선택)",
                            label = "메모",
                            singleLine = false,
                            maxLines = 3
                        )
                    }
                }
            }
        }
    }

    val activePickMode = pickTimeMode
    val activePickTitle = when {
        activePickMode == "start" -> "출근 시각"
        activePickMode == "end" -> "퇴근 시각"
        activePickMode == "break_start" -> "고정 휴게 시작"
        activePickMode == "break_end" -> "고정 휴게 종료"
        activePickMode?.endsWith("_break_start") == true -> "요일 고정 휴게 시작"
        activePickMode?.endsWith("_break_end") == true -> "요일 고정 휴게 종료"
        activePickMode?.endsWith("_start") == true -> "요일 출근 시각"
        activePickMode?.endsWith("_end") == true -> "요일 퇴근 시각"
        else -> "시각 선택"
    }
    val activePickInitial = when {
        activePickMode == "start" -> defaultStart
        activePickMode == "end" -> defaultEnd
        activePickMode == "break_start" -> defaultFixedBreakStart
        activePickMode == "break_end" -> defaultFixedBreakEnd
        activePickMode?.startsWith("day_") == true -> {
            val dow = activePickMode.removePrefix("day_").substringBefore('_').toIntOrNull() ?: 1
            val slot = daySlots[dow] ?: buildDefaultSlot(dow)
            when {
                activePickMode.endsWith("_break_start") -> slot.fixedBreakStartMinute ?: defaultFixedBreakStart
                activePickMode.endsWith("_break_end") -> slot.fixedBreakEndMinute ?: defaultFixedBreakEnd
                activePickMode.endsWith("_start") -> slot.startMinute
                else -> slot.endMinute
            }
        }
        else -> defaultStart
    }
    AlbaTimePickerDialog(
        visible = activePickMode != null,
        title = activePickTitle,
        initialMinuteOfDay = activePickInitial,
        onDismiss = { pickTimeMode = null },
        onConfirm = { pickedMinute ->
            when {
                activePickMode == "start" -> defaultStart = pickedMinute
                activePickMode == "end" -> defaultEnd = pickedMinute
                activePickMode == "break_start" -> defaultFixedBreakStart = pickedMinute
                activePickMode == "break_end" -> defaultFixedBreakEnd = pickedMinute
                activePickMode?.startsWith("day_") == true -> {
                    val dow = activePickMode.removePrefix("day_").substringBefore('_').toIntOrNull()
                    if (dow != null) {
                        updateDaySlot(dow) { s ->
                            when {
                                activePickMode.endsWith("_break_start") -> {
                                    val end = s.fixedBreakEndMinute ?: defaultFixedBreakEnd
                                    s.copy(
                                        fixedBreakStartMinute = pickedMinute,
                                        fixedBreakEndMinute = end,
                                        autoRecommendBreak = false,
                                        breakMinutes = PayrollCalculator.rawDurationMinutes(pickedMinute, end)
                                    )
                                }
                                activePickMode.endsWith("_break_end") -> {
                                    val start = s.fixedBreakStartMinute ?: defaultFixedBreakStart
                                    s.copy(
                                        fixedBreakStartMinute = start,
                                        fixedBreakEndMinute = pickedMinute,
                                        autoRecommendBreak = false,
                                        breakMinutes = PayrollCalculator.rawDurationMinutes(start, pickedMinute)
                                    )
                                }
                                activePickMode.endsWith("_start") -> s.copy(startMinute = pickedMinute)
                                else -> s.copy(endMinute = pickedMinute)
                            }
                        }
                    }
                }
            }
            pickTimeMode = null
        }
    )

    AlbaDatePickerDialog(
        visible = showStartDatePicker,
        title = "고정 근무 시작일",
        initialDate = if (scheduleStartDate.isNotBlank()) PayrollCalculator.parseDate(scheduleStartDate) else LocalDate.now(),
        onDismiss = { showStartDatePicker = false },
        onConfirm = { picked ->
            scheduleStartDate = PayrollCalculator.formatDate(picked)
            showStartDatePicker = false
        }
    )

    AlbaColorPickerDialog(
        visible = showColorPicker,
        title = "근무지 색상 선택",
        initialColorHex = colorHex,
        onDismiss = { showColorPicker = false },
        onSelect = { colorHex = it }
    )

    IrisDialog(
        visible = showAddWageRevision,
        onDismissRequest = { showAddWageRevision = false },
        title = "시급 변동 이력 추가",
        confirmText = "추가",
        dismissText = "취소",
        onConfirm = {
            val amount = revAmountText.toLongOrNull()?.coerceAtLeast(1L)
            if (amount != null) {
                wageHistory = (wageHistory.filterNot { it.effectiveFromDate == revDateIso } +
                    WageRevision(effectiveFromDate = revDateIso, hourlyOrBaseAmount = amount))
                    .sortedBy { it.effectiveFromDate }
            }
            showAddWageRevision = false
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IrisSecondaryButton(
                    text = "적용 시작일: $revDateIso",
                    onClick = { showRevDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
                IrisTextField(
                    value = revAmountText,
                    onValueChange = { revAmountText = it.filter(Char::isDigit).take(7) },
                    placeholder = defaultMinWage.toString(),
                    label = "적용 금액 (원)",
                    textStyle = IrisTheme.typography.body.tnum(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        }
    )

    AlbaDatePickerDialog(
        visible = showRevDatePicker,
        title = "시급 적용 시작일",
        initialDate = PayrollCalculator.parseDate(revDateIso),
        onDismiss = { showRevDatePicker = false },
        onConfirm = { picked ->
            revDateIso = PayrollCalculator.formatDate(picked)
            showRevDatePicker = false
        }
    )

    IrisDialog(
        visible = showDeleteConfirm,
        onDismissRequest = { showDeleteConfirm = false },
        title = "고정 근무 삭제",
        message = "${existingJob?.name.orEmpty()} 근무지를 삭제할까요? 기존 근무 기록은 유지됩니다.",
        confirmText = "삭제",
        dismissText = "취소",
        destructive = true,
        onConfirm = {
            showDeleteConfirm = false
            existingJob?.let { onDelete?.invoke(it.id) }
        }
    )
}
