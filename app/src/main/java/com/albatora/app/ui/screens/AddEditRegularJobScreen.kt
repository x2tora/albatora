package com.albatora.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaydayHolidayRule
import com.albatora.app.model.ScheduleSlot
import com.albatora.app.model.SettlementPeriodMode
import com.albatora.app.model.TaxMode
import com.albatora.app.model.WeeklyHolidayRule
import com.albatora.app.ui.theme.AlbaColorPickerDialog
import com.albatora.app.ui.theme.AlbaDatePickerDialog
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaTimePickerDialog
import com.albatora.app.ui.theme.JobAccentPalette
import com.albatora.app.ui.theme.iris.AlbaIris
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
    onBack: () -> Unit,
    onSave: (Job) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onNotify: (String) -> Unit = {}
) {
    val colors = IrisTheme.colors
    val isEditing = existingJob != null
    val listState = rememberLazyListState()

    var name by remember { mutableStateOf(existingJob?.name ?: "") }
    var iconKey by remember { mutableStateOf(existingJob?.emoji?.ifBlank { "store" } ?: "store") }
    var colorHex by remember { mutableLongStateOf(existingJob?.colorHex ?: 0xFF6038FFL) }
    var payType by remember { mutableStateOf(existingJob?.payType ?: PayType.HOURLY) }
    var wageText by remember {
        mutableStateOf((existingJob?.baseAmount ?: prefillHourlyWage ?: defaultMinWage).toString())
    }
    var taxMode by remember { mutableStateOf(existingJob?.taxMode ?: TaxMode.NONE) }
    var nightEnabled by remember { mutableStateOf(existingJob?.allowance?.nightAllowanceEnabled ?: false) }
    var overtimeEnabled by remember { mutableStateOf(existingJob?.allowance?.overtimeAllowanceEnabled ?: false) }
    var holidayEnabled by remember { mutableStateOf(existingJob?.allowance?.holidayAllowanceEnabled ?: false) }
    var weeklyHolidayEnabled by remember { mutableStateOf(existingJob?.weeklyHoliday?.enabled ?: true) }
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
    var defaultStart by remember { mutableIntStateOf(existingJob?.schedules?.firstOrNull()?.startMinute ?: 9 * 60) }
    var defaultEnd by remember { mutableIntStateOf(existingJob?.schedules?.firstOrNull()?.endMinute ?: 15 * 60) }
    var memo by remember { mutableStateOf(existingJob?.memo ?: "") }

    var pickTimeMode by remember { mutableStateOf<String?>(null) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                        ScheduleSlot(
                            dayOfWeek = dow,
                            startMinute = defaultStart,
                            endMinute = defaultEnd,
                            autoRecommendBreak = true
                        )
                    }
                    val job = (existingJob ?: Job(id = "job_${UUID.randomUUID()}", name = safeName)).copy(
                        name = safeName,
                        emoji = iconKey,
                        kind = JobKind.REGULAR,
                        colorHex = colorHex,
                        payType = payType,
                        baseAmount = wage,
                        scheduleStartDate = scheduleStartDate,
                        schedules = slots,
                        taxMode = taxMode,
                        allowance = AllowanceSettings(nightEnabled, overtimeEnabled, holidayEnabled),
                        weeklyHoliday = WeeklyHolidayRule(enabled = weeklyHolidayEnabled),
                        settlementMode = existingJob?.settlementMode ?: SettlementPeriodMode.FIRST_TO_END,
                        paydayDay = (paydayText.toIntOrNull() ?: 10).coerceIn(1, 31),
                        paydayHolidayRule = paydayRule,
                        memo = memo.trim()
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
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)) {
                            items(AlbaIcons.WorkplaceCatalog) { spec ->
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
                                        .background(if (sel) Color(colorHex).copy(alpha = 0.2f) else colors.surfaceVariant)
                                        .then(
                                            if (sel) Modifier.border(1.5.dp, Color(colorHex), AlbaIris.shapes.xs)
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    IrisIcon(
                                        spec.icon,
                                        spec.label,
                                        tint = if (sel) Color(colorHex) else colors.contentSecondary,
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
                                                selectedDays = if (sel) selectedDays - dow else selectedDays + dow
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
                                modifier = Modifier.weight(1f)
                            )
                            IrisSecondaryButton(
                                text = "퇴근 ${PayrollCalculator.formatMinutes(defaultEnd)}",
                                onClick = { pickTimeMode = "end" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        IrisSecondaryButton(
                            text = "시작일 ${scheduleStartDate.ifBlank { "자동(최초 기록일 기준)" }}",
                            onClick = { showStartDatePicker = true },
                            modifier = Modifier.fillMaxWidth()
                        )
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
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            item { IrisChip("야간 1.5x", nightEnabled, { nightEnabled = !nightEnabled }) }
                            item { IrisChip("연장 1.5x", overtimeEnabled, { overtimeEnabled = !overtimeEnabled }) }
                            item { IrisChip("휴일 1.5x", holidayEnabled, { holidayEnabled = !holidayEnabled }) }
                        }
                        IrisText(
                            text = "세금 유형",
                            style = IrisTheme.typography.sectionHeader,
                            color = colors.contentSecondary,
                            modifier = Modifier.padding(top = AlbaIris.spacing.xxs)
                        )
                        IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                            items(listOf(TaxMode.NONE, TaxMode.FREELANCE_3_3, TaxMode.INSURANCE_4, TaxMode.DAILY_WORKER)) { mode ->
                                IrisChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
                            }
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

    AlbaTimePickerDialog(
        visible = pickTimeMode != null,
        title = if (pickTimeMode == "start") "출근 시각" else "퇴근 시각",
        initialMinuteOfDay = if (pickTimeMode == "start") defaultStart else defaultEnd,
        onDismiss = { pickTimeMode = null },
        onConfirm = {
            if (pickTimeMode == "start") defaultStart = it else defaultEnd = it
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
