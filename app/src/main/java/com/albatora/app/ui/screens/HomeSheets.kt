package com.albatora.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.ArchivedGoalAchievement
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.WishlistGoal
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaMetricTile
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisTextField
import dev.irisui.navigation.IrisChip
import dev.irisui.navigation.IrisChipRow
import dev.irisui.navigation.IrisSegmentedTabs
import dev.irisui.popups.IrisBottomSheet
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

@Composable
internal fun ManualStopwatchBottomSheet(
    visible: Boolean,
    jobs: List<Job>,
    defaultMinWage: Long,
    onDismiss: () -> Unit,
    onStart: (
        title: String,
        iconKey: String,
        kind: JobKind,
        payType: PayType,
        unitAmount: Long,
        jobId: String?,
        colorHex: Long,
        breakMinutes: Int,
        breakPayType: BreakPayType
    ) -> Unit
) {
    val colors = IrisTheme.colors
    var title by remember(visible) { mutableStateOf("") }
    var amountText by remember(visible) { mutableStateOf(defaultMinWage.toString()) }
    var payTypeIdx by remember(visible) { mutableIntStateOf(0) }
    var selectedJobId by remember(visible) { mutableStateOf<String?>(null) }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText("실시간 근무 시작", style = IrisTheme.typography.title, color = colors.content)
            if (jobs.isNotEmpty()) {
                IrisChipRow(contentPadding = PaddingValues(0.dp)) {
                    items(jobs, key = { it.id }) { job ->
                        IrisChip(
                            text = job.name,
                            selected = selectedJobId == job.id,
                            onClick = {
                                selectedJobId = job.id
                                title = job.name
                                amountText = PayrollCalculator.effectiveJobWage(job, LocalDate.now()).toString()
                                payTypeIdx = when (job.payType) {
                                    PayType.HOURLY -> 0
                                    PayType.DAILY -> 1
                                    PayType.PER_TASK -> 2
                                }
                            }
                        )
                    }
                }
            }
            IrisTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "예: 카페 대타, 물류 야간",
                label = "근무명"
            )
            IrisSegmentedTabs(
                options = listOf("시급", "일당", "건당"),
                selectedIndex = payTypeIdx,
                onSelectedChange = { payTypeIdx = it }
            )
            IrisTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(8) },
                placeholder = defaultMinWage.toString(),
                label = "금액 (원)",
                textStyle = IrisTheme.typography.body.tnum(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            IrisPrimaryButton(
                text = "지금 바로 출근",
                leadingIcon = AlbaIcons.Play,
                color = AlbaTheme.semantic.successButton,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val unit = amountText.toLongOrNull()?.coerceAtLeast(1L) ?: defaultMinWage
                    val job = jobs.find { it.id == selectedJobId }
                    val payType = when (payTypeIdx) {
                        1 -> PayType.DAILY
                        2 -> PayType.PER_TASK
                        else -> PayType.HOURLY
                    }
                    onStart(
                        title.trim().ifBlank { job?.name ?: "즉석 근무" },
                        job?.emoji ?: "store",
                        job?.kind ?: JobKind.SHORT_TERM,
                        payType,
                        unit,
                        job?.id,
                        job?.colorHex ?: 0xFF6038FF,
                        0,
                        BreakPayType.PAID
                    )
                }
            )
        }
    }
}

@Composable
internal fun TangibleItemsManagerSheet(
    visible: Boolean,
    items: List<TangibleItem>,
    selectedId: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onUpsert: (TangibleItem) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    var name by remember(visible) { mutableStateOf("") }
    var priceText by remember(visible) { mutableStateOf("") }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText("체감 환산 항목", style = IrisTheme.typography.title, color = colors.content)
            items.forEach { item ->
                val isSel = item.id == selectedId
                AlbaMetricTile(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = if (isSel) semantic.infoSoft else AlbaIris.colors.surfaceElevated,
                    borderColor = if (isSel) colors.accent.copy(alpha = 0.36f) else AlbaIris.colors.borderSubtle,
                    contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs),
                    onClick = { onSelect(item.id) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IrisIcon(
                                AlbaIcons.resolveWorkplace(item.emoji),
                                null,
                                tint = if (isSel) colors.accentText else colors.contentSecondary,
                                size = 18.dp
                            )
                            Column {
                                IrisText(
                                    text = item.name,
                                    style = IrisTheme.typography.headline,
                                    color = if (isSel) colors.accentText else colors.content
                                )
                                IrisText(
                                    text = PayrollCalculator.formatWon(item.unitPrice),
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary
                                )
                            }
                        }
                        IrisIconButton(
                            icon = IrisIcons.Trash,
                            onClick = { onDelete(item.id) },
                            contentDescription = "삭제",
                            style = IconButtonStyle.Plain,
                            tint = colors.destructive,
                            size = 34.dp
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AlbaIris.spacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
            ) {
                IrisTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = "아메리카노",
                    label = "항목명",
                    modifier = Modifier.weight(1f)
                )
                IrisTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit).take(8) },
                    placeholder = "4500",
                    label = "가격 (원)",
                    textStyle = IrisTheme.typography.body.tnum(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            IrisPrimaryButton(
                text = "항목 추가",
                enabled = name.isNotBlank() && (priceText.toLongOrNull() ?: 0L) > 0L,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val price = priceText.toLongOrNull() ?: return@IrisPrimaryButton
                    onUpsert(
                        TangibleItem(
                            id = "tan_${UUID.randomUUID()}",
                            name = name.trim(),
                            emoji = "coffee",
                            unitPrice = price
                        )
                    )
                    name = ""
                    priceText = ""
                }
            )
        }
    }
}

@Composable
internal fun WishlistGoalEditSheet(
    visible: Boolean,
    existingGoal: WishlistGoal?,
    onDismiss: () -> Unit,
    onSave: (WishlistGoal) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    var title by remember(visible, existingGoal) { mutableStateOf(existingGoal?.title ?: "") }
    var targetText by remember(visible, existingGoal) { mutableStateOf(existingGoal?.targetAmount?.toString() ?: "") }

    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisText(
                text = if (existingGoal == null) "위시리스트 목표 추가" else "위시리스트 목표 수정",
                style = IrisTheme.typography.title,
                color = colors.content
            )
            IrisTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = "예: 일본 여행 항공권",
                label = "목표명"
            )
            IrisTextField(
                value = targetText,
                onValueChange = { targetText = it.filter(Char::isDigit).take(9) },
                placeholder = "500000",
                label = "목표 금액 (원)",
                textStyle = IrisTheme.typography.body.tnum(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingGoal != null) {
                    IrisSecondaryButton(
                        text = "삭제",
                        contentColor = colors.destructive,
                        onClick = { onDelete(existingGoal.id) },
                        modifier = Modifier.weight(0.7f)
                    )
                }
                IrisPrimaryButton(
                    text = "저장",
                    enabled = title.isNotBlank() && (targetText.toLongOrNull() ?: 0L) > 0L,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val amount = targetText.toLongOrNull() ?: return@IrisPrimaryButton
                        onSave(
                            WishlistGoal(
                                id = existingGoal?.id ?: "goal_${UUID.randomUUID()}",
                                title = title.trim(),
                                emoji = existingGoal?.emoji?.ifBlank { "star" } ?: "star",
                                targetAmount = amount
                            )
                        )
                    }
                )
            }
        }
    }
}

@Composable
internal fun GoalArchiveBottomSheet(
    visible: Boolean,
    archives: List<ArchivedGoalAchievement>,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = IrisTheme.colors
    IrisBottomSheet(visible = visible, onDismissRequest = onDismiss, showHandle = true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IrisText("달성 목표 보관함", style = IrisTheme.typography.title, color = colors.content)
            if (archives.isEmpty()) {
                IrisText("아직 보관된 목표가 없습니다", style = IrisTheme.typography.bodySmall, color = colors.contentTertiary)
            } else {
                archives.forEach { arch ->
                    AlbaMetricTile(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                IrisText(arch.title, style = IrisTheme.typography.headline, color = colors.content)
                                val date = Instant.ofEpochMilli(arch.achievedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate()
                                IrisText(
                                    text = "${PayrollCalculator.formatWon(arch.targetAmount)} · $date 달성",
                                    style = IrisTheme.typography.caption.tnum(),
                                    color = colors.contentSecondary
                                )
                            }
                            IrisIconButton(
                                icon = IrisIcons.Trash,
                                onClick = { onDelete(arch.id) },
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
}
