package com.albatora.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albatora.app.domain.ExportManager
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisEasing
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.OverlayPortal
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.TouchDragAxes
import dev.irisui.effects.glass
import dev.irisui.effects.irisClickable
import dev.irisui.effects.softShadow
import dev.irisui.effects.touchMotion
import dev.irisui.inputs.IrisNumberPicker
import dev.irisui.popups.IrisDialog
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * Pill badge/chip for compact status labels (e.g. 입금 완료, 미수금, D-3, +1h 연장).
 */
@Composable
fun AlbaStatusPill(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = IrisTheme.shapes.pill
    val mod = if (onClick != null) {
        modifier
            .touchMotion(
                shape = shape,
                dragAxes = TouchDragAxes.None,
                claimAxes = TouchDragAxes.None,
                highlightAlpha = 0f
            )
            .clip(shape)
            .background(backgroundColor)
            .irisClickable(onClick = onClick)
    } else {
        modifier
            .clip(shape)
            .background(backgroundColor)
    }
    Box(
        modifier = mod.padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        IrisText(
            text = text,
            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp).tnum(),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Rolling odometer counter using tabular numerals and ColorOS Decelerate easing.
 */
@Composable
fun OdometerText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tnumStyle = style.tnum()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    modifier = Modifier.clipToBounds(),
                    transitionSpec = {
                        val up = targetState >= initialState
                        (slideInVertically(tween(180, easing = IrisEasing.Decelerate)) { h ->
                            if (up) h / 2 else -h / 2
                        } + fadeIn(tween(120))) togetherWith
                            (slideOutVertically(tween(140, easing = IrisEasing.Decelerate)) { h ->
                                if (up) -h / 2 else h / 2
                            } + fadeOut(tween(100)))
                    },
                    label = "odo_$index"
                ) { digit ->
                    IrisText(text = digit.toString(), style = tnumStyle, color = color)
                }
            } else {
                IrisText(text = ch.toString(), style = tnumStyle, color = color)
            }
        }
    }
}

@Composable
fun AlbaEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    accentColor: Color = IrisTheme.colors.accent
) {
    IrisCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IrisIconTile(
                icon = icon,
                color = accentColor,
                size = 52.dp,
                shape = IrisTheme.shapes.field
            )
            IrisText(
                text = title,
                style = IrisTheme.typography.headline,
                color = IrisTheme.colors.content,
                textAlign = TextAlign.Center
            )
            IrisText(
                text = subtitle,
                style = IrisTheme.typography.bodySmall,
                color = IrisTheme.colors.contentSecondary,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(6.dp))
                IrisPrimaryButton(
                    text = actionLabel,
                    onClick = onAction
                )
            }
        }
    }
}

@Stable
class AlbaToastState {
    var message by mutableStateOf<String?>(null)
        private set
    var nonce by mutableIntStateOf(0)
        private set

    fun show(text: String) {
        message = text
        nonce++
    }

    fun dismiss() {
        message = null
    }
}

@Composable
fun rememberAlbaToastState(): AlbaToastState = remember { AlbaToastState() }

/**
 * Pure ColorOS 17 glass floating toast pill drawn inside OverlayPortal (replaces Material3 SnackbarHost).
 */
@Composable
fun AlbaGlassToastHost(
    state: AlbaToastState,
    bottomInsetPadding: androidx.compose.ui.unit.Dp = 96.dp
) {
    val activeMessage = state.message
    LaunchedEffect(state.nonce) {
        if (state.message != null) {
            delay(2400L)
            state.dismiss()
        }
    }

    var lastMessage by remember { mutableStateOf("") }
    if (activeMessage != null) lastMessage = activeMessage

    OverlayPortal {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomInsetPadding),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = activeMessage != null,
                enter = slideInVertically(IrisTheme.motion.soft.let { tween(220, easing = IrisEasing.Decelerate) }) { it / 2 } +
                    scaleIn(tween(200, easing = IrisEasing.Decelerate), initialScale = 0.92f) +
                    fadeIn(tween(180)),
                exit = slideOutVertically(tween(180, easing = IrisEasing.Accelerate)) { it / 3 } +
                    scaleOut(tween(160), targetScale = 0.95f) +
                    fadeOut(tween(150))
            ) {
                val shape = IrisTheme.shapes.pill
                Row(
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .softShadow(shape = shape, blur = 20.dp, offsetY = 6.dp, color = Color.Black.copy(alpha = 0.25f))
                        .glass(shape, GlassDefaults.popup())
                        .clip(shape)
                        .irisClickable(onClick = { state.dismiss() }, role = null)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIcon(
                        imageVector = AlbaIcons.CheckCircle,
                        contentDescription = null,
                        tint = IrisTheme.colors.accentText,
                        size = 18.dp
                    )
                    IrisText(
                        text = lastMessage,
                        style = IrisTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = IrisTheme.colors.content,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * ColorOS 17 clock-style dual wheel time picker using IrisDialog + IrisNumberPicker.
 */
@Composable
fun AlbaTimePickerDialog(
    visible: Boolean,
    title: String,
    initialMinuteOfDay: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var selectedHour by remember(visible, initialMinuteOfDay) {
        mutableIntStateOf((initialMinuteOfDay / 60).coerceIn(0, 23))
    }
    var selectedStep by remember(visible, initialMinuteOfDay) {
        mutableIntStateOf(((initialMinuteOfDay % 60) / 5).coerceIn(0, 11))
    }

    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        confirmText = "확인",
        dismissText = "취소",
        onConfirm = { onConfirm(selectedHour * 60 + selectedStep * 5) },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IrisText(
                    text = String.format(Locale.US, "%02d:%02d", selectedHour, selectedStep * 5),
                    style = IrisTheme.typography.numeric.tnum(),
                    color = IrisTheme.colors.accentText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisNumberPicker(
                        value = selectedHour,
                        onValueChange = { selectedHour = it },
                        range = 0..23,
                        wrap = true,
                        format = { String.format(Locale.US, "%02d시", it) },
                        columnWidth = 96.dp
                    )
                    IrisText(
                        text = ":",
                        style = IrisTheme.typography.title.tnum(),
                        color = IrisTheme.colors.contentSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    IrisNumberPicker(
                        value = selectedStep,
                        onValueChange = { selectedStep = it },
                        range = 0..11,
                        wrap = true,
                        format = { String.format(Locale.US, "%02d분", it * 5) },
                        columnWidth = 96.dp
                    )
                }
            }
        }
    )
}

@Composable
fun AlbaDatePickerDialog(
    visible: Boolean,
    title: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    var viewMonth by remember(visible, initialDate) { mutableStateOf(YearMonth.from(initialDate)) }
    var selectedDate by remember(visible, initialDate) { mutableStateOf(initialDate) }

    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        confirmText = "선택",
        dismissText = "취소",
        onConfirm = { onConfirm(selectedDate) },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisIconButton(
                        icon = AlbaIcons.ChevronLeft,
                        onClick = { viewMonth = viewMonth.minusMonths(1) },
                        contentDescription = "이전 달",
                        style = IconButtonStyle.Plain,
                        size = 36.dp
                    )
                    IrisText(
                        text = "${viewMonth.year}년 ${viewMonth.monthValue}월",
                        style = IrisTheme.typography.headline.tnum(),
                        color = colors.content
                    )
                    IrisIconButton(
                        icon = IrisIcons.ChevronRight,
                        onClick = { viewMonth = viewMonth.plusMonths(1) },
                        contentDescription = "다음 달",
                        style = IconButtonStyle.Plain,
                        size = 36.dp
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("일", "월", "화", "수", "목", "금", "토").forEachIndexed { idx, dow ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            IrisText(
                                text = dow,
                                style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                                color = when (idx) {
                                    0 -> semantic.danger
                                    6 -> colors.accentText
                                    else -> colors.contentTertiary
                                }
                            )
                        }
                    }
                }
                val firstDay = viewMonth.atDay(1)
                val leadingEmpty = firstDay.dayOfWeek.value % 7
                val cells = List<LocalDate?>(leadingEmpty) { null } +
                    (1..viewMonth.lengthOfMonth()).map { viewMonth.atDay(it) }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    cells.chunked(7).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (i in 0 until 7) {
                                val date = row.getOrNull(i)
                                val isSel = date == selectedDate
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(38.dp)
                                        .clip(IrisTheme.shapes.small)
                                        .background(if (isSel) colors.accent else Color.Transparent)
                                        .then(
                                            if (date != null) Modifier.irisClickable(onClick = { selectedDate = date })
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (date != null) {
                                        IrisText(
                                            text = date.dayOfMonth.toString(),
                                            style = IrisTheme.typography.bodySmall.copy(
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                                            ).tnum(),
                                            color = if (isSel) colors.onAccent else colors.content
                                        )
                                    }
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
fun AlbaColorPickerDialog(
    visible: Boolean,
    title: String,
    initialColorHex: Long,
    onDismiss: () -> Unit,
    onSelect: (Long) -> Unit
) {
    val colors = IrisTheme.colors
    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = title,
        confirmText = "닫기",
        dismissText = null,
        onConfirm = onDismiss,
        content = {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(JobAccentPalette) { (name, hex) ->
                    val selected = hex == initialColorHex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .touchMotion(
                                shape = IrisTheme.shapes.small,
                                dragAxes = TouchDragAxes.None,
                                claimAxes = TouchDragAxes.None,
                                highlightAlpha = 0f
                            )
                            .irisClickable(onClick = {
                                onSelect(hex)
                                onDismiss()
                            })
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, colors.content, CircleShape)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                IrisIcon(IrisIcons.Check, null, tint = Color.White, size = 18.dp)
                            }
                        }
                        IrisText(
                            text = name,
                            style = IrisTheme.typography.caption,
                            color = colors.contentSecondary
                        )
                    }
                }
            }
        }
    )
}

@Composable
fun AlbaQrShareDialog(
    visible: Boolean,
    title: String,
    payload: String,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val qrBitmap = remember(visible, payload) {
        if (visible && payload.isNotEmpty()) {
            runCatching { ExportManager.generateQrBitmap(payload, 560) }.getOrNull()
        } else null
    }
    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "$title · QR 명세",
        message = "스캔하여 근무 및 정산 요약 정보를 확인할 수 있습니다.",
        confirmText = "이미지 공유",
        dismissText = "닫기",
        onConfirm = {
            ExportManager.renderQrPngUri(context, title, payload)
                .onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "QR 명세 카드 공유") }
                .onFailure { onNotify("QR 이미지 생성 실패") }
        },
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clip(IrisTheme.shapes.field)
                    .background(Color.White)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                if (qrBitmap != null) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "QR 코드",
                        modifier = Modifier.size(204.dp)
                    )
                }
            }
        }
    )
}
