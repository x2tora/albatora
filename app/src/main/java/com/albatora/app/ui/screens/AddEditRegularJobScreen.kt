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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.albatora.app.ui.ds.CollapsingTopBar
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraChip
import com.albatora.app.ui.ds.ToraColorPickerDialog
import com.albatora.app.ui.ds.ToraConfirmDialog
import com.albatora.app.ui.ds.ToraDivider
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconButton
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraSegmentedControl
import com.albatora.app.ui.ds.ToraSwitch
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.ToraTimePickerDialog
import com.albatora.app.ui.ds.elasticOverscroll
import com.albatora.app.ui.ds.tnum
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
    val colors = ToraTheme.colors
    val isEditing = existingJob != null

    var name by remember { mutableStateOf(existingJob?.name ?: "") }
    var iconKey by remember { mutableStateOf(existingJob?.emoji?.ifBlank { "store" } ?: "store") }
    var colorHex by remember { mutableLongStateOf(existingJob?.colorHex ?: 0xFF2563EBL) }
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
    var defaultStart by remember { mutableIntStateOf(existingJob?.schedules?.firstOrNull()?.startMinute ?: 9 * 60) }
    var defaultEnd by remember { mutableIntStateOf(existingJob?.schedules?.firstOrNull()?.endMinute ?: 15 * 60) }
    var memo by remember { mutableStateOf(existingJob?.memo ?: "") }

    var pickTimeMode by remember { mutableStateOf<String?>(null) }
    var showColorPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        CollapsingTopBar(
            title = if (isEditing) "정규 알바 수정" else "정규 알바 등록",
            collapseFraction = 1f,
            navigationIcon = {
                ToraIconButton(ToraIcons.Back, "뒤로", onBack, size = 44.dp)
            },
            actions = {
                if (isEditing && onDelete != null) {
                    ToraIconButton(ToraIcons.Trash, "삭제", { showDeleteConfirm = true }, tint = colors.danger, size = 44.dp)
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .elasticOverscroll(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ToraTextField(name, { name = it }, "예: 동네 카페", label = "근무지 이름")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ToraIcons.WorkplaceCatalog) { spec ->
                                val sel = iconKey == spec.id
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(if (sel) Color(colorHex).copy(alpha = 0.16f) else colors.surfaceSecondary)
                                        .border(1.dp, if (sel) Color(colorHex) else colors.border, RoundedCornerShape(11.dp))
                                        .clickable { iconKey = spec.id },
                                    contentAlignment = Alignment.Center
                                ) {
                                    ToraDuotoneIcon(spec, if (sel) Color(colorHex) else colors.textSecondary, size = 20.dp)
                                }
                            }
                            item {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(Color(colorHex))
                                        .clickable { showColorPicker = true }
                                )
                            }
                        }
                        ToraSegmentedControl(
                            options = listOf("시급", "일급", "건당"),
                            selectedIndex = payType.ordinal,
                            onSelect = { payType = PayType.entries[it] }
                        )
                        ToraTextField(
                            value = wageText,
                            onValueChange = { wageText = it.filter(Char::isDigit).take(7) },
                            placeholder = defaultMinWage.toString(),
                            label = "${payType.label} (원)",
                            useTnum = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BasicText("고정 근무 요일 · 시간", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(1 to "월", 2 to "화", 3 to "수", 4 to "목", 5 to "금", 6 to "토", 7 to "일").forEach { (dow, label) ->
                                val sel = dow in selectedDays
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (sel) colors.brand else colors.surfaceSecondary)
                                        .clickable {
                                            selectedDays = if (sel) selectedDays - dow else selectedDays + dow
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    BasicText(
                                        label,
                                        style = ToraTheme.typography.caption.copy(
                                            color = if (sel) Color.White else colors.textSecondary,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ToraButton("출근 ${PayrollCalculator.formatMinutes(defaultStart)}", { pickTimeMode = "start" }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                            ToraButton("퇴근 ${PayrollCalculator.formatMinutes(defaultEnd)}", { pickTimeMode = "end" }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                ToraCard(contentPadding = PaddingValues(16.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BasicText("수당 · 세금 · 월급날", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            BasicText("주휴수당 자동 계산 (주 15h+)", style = ToraTheme.typography.bodyMedium.copy(color = colors.textPrimary))
                            ToraSwitch(weeklyHolidayEnabled, { weeklyHolidayEnabled = it })
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item { ToraChip("야간 1.5x", nightEnabled, { nightEnabled = !nightEnabled }) }
                            item { ToraChip("연장 1.5x", overtimeEnabled, { overtimeEnabled = !overtimeEnabled }) }
                            item { ToraChip("휴일 1.5x", holidayEnabled, { holidayEnabled = !holidayEnabled }) }
                        }
                        ToraDivider()
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf(TaxMode.NONE, TaxMode.FREELANCE_3_3, TaxMode.INSURANCE_4, TaxMode.DAILY_WORKER)) { mode ->
                                ToraChip(mode.shortLabel, taxMode == mode, { taxMode = mode })
                            }
                        }
                        ToraTextField(
                            value = paydayText,
                            onValueChange = { paydayText = it.filter(Char::isDigit).take(2) },
                            placeholder = "10",
                            label = "월급날 (1~31, 31=말일)",
                            useTnum = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(PaydayHolidayRule.entries) { rule ->
                                ToraChip(
                                    label = when (rule) {
                                        PaydayHolidayRule.PREV_BUSINESS_DAY -> "휴일 전 평일"
                                        PaydayHolidayRule.NEXT_BUSINESS_DAY -> "휴일 다음 평일"
                                        PaydayHolidayRule.EXACT_DAY -> "당일 그대로"
                                    },
                                    selected = paydayRule == rule,
                                    onClick = { paydayRule = rule }
                                )
                            }
                        }
                        ToraTextField(memo, { memo = it }, "메모 (선택)", label = "메모", singleLine = false, maxLines = 3)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .navigationBarsPadding()
        ) {
            ToraDivider()
            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                ToraButton(
                    text = if (isEditing) "수정 저장" else "근무지 등록",
                    modifier = Modifier.fillMaxWidth(),
                    height = 48.dp,
                    onClick = {
                        val safeName = name.trim()
                        if (safeName.isEmpty()) {
                            onNotify("근무지 이름을 입력해 주세요")
                            return@ToraButton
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
        }
    }

    ToraTimePickerDialog(
        show = pickTimeMode != null,
        title = if (pickTimeMode == "start") "출근 시각" else "퇴근 시각",
        initialMinuteOfDay = if (pickTimeMode == "start") defaultStart else defaultEnd,
        onDismiss = { pickTimeMode = null },
        onConfirm = {
            if (pickTimeMode == "start") defaultStart = it else defaultEnd = it
            pickTimeMode = null
        }
    )

    ToraColorPickerDialog(
        show = showColorPicker,
        title = "근무지 색상 선택",
        initialColorHex = colorHex,
        onDismiss = { showColorPicker = false },
        onSelect = { colorHex = it }
    )

    ToraConfirmDialog(
        show = showDeleteConfirm,
        title = "정규 알바 삭제",
        summary = "${existingJob?.name.orEmpty()} 근무지를 삭제할까요? 기존 근무 기록은 유지됩니다.",
        confirmText = "삭제",
        isDestructive = true,
        onDismiss = { showDeleteConfirm = false },
        onConfirm = {
            showDeleteConfirm = false
            existingJob?.let { onDelete?.invoke(it.id) }
        }
    )
}
