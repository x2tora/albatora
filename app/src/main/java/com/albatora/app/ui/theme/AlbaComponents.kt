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
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.ExportManager
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.iris.AlbaSquircleShimmer
import com.albatora.app.ui.theme.iris.AlbaSurfaceCard
import com.albatora.app.ui.theme.iris.albaPressable
import dev.irisui.buttons.IconButtonStyle
import dev.irisui.buttons.IrisIconButton
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisIcon
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.core.OverlayPortal
import dev.irisui.effects.GlassDefaults
import dev.irisui.effects.IrisCardElevation
import dev.irisui.effects.IrisHaptic
import dev.irisui.effects.glass
import dev.irisui.effects.irisCardShadow
import dev.irisui.effects.irisClickable
import dev.irisui.inputs.IrisNumberPicker
import dev.irisui.popups.IrisDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val shape = AlbaIris.shapes.pill
    val mod = if (onClick != null) {
        modifier
            .albaPressable(
                shape = shape,
                pressedScale = 0.96f,
                haptic = IrisHaptic.Tap,
                highlightAlpha = 0f,
                onClick = onClick
            )
            .background(backgroundColor, shape)
    } else {
        modifier
            .clip(shape)
            .background(backgroundColor)
    }
    Box(
        modifier = mod.padding(horizontal = AlbaIris.spacing.sm, vertical = AlbaIris.spacing.xxs),
        contentAlignment = Alignment.Center
    ) {
        IrisText(
            text = text,
            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold).tnum(),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Rolling odometer counter using tabular numerals and snappy spring physics.
 */
@Composable
fun OdometerText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val tnumStyle = style.tnum()
    val motion = AlbaIris.motion
    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = text
        },
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, ch ->
            if (ch.isDigit()) {
                AnimatedContent(
                    targetState = ch,
                    modifier = Modifier.clipToBounds(),
                    transitionSpec = {
                        val up = targetState >= initialState
                        (slideInVertically(motion.snappyOffset()) { h ->
                            if (up) h / 2 else -h / 2
                        } + fadeIn(motion.snappySpring)) togetherWith
                            (slideOutVertically(motion.snappyOffset()) { h ->
                                if (up) -h / 2 else h / 2
                            } + fadeOut(motion.snappySpring))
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
    AlbaSurfaceCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = AlbaIris.spacing.xl, vertical = AlbaIris.spacing.xl)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
        ) {
            IrisIconTile(
                icon = icon,
                color = accentColor,
                size = 52.dp,
                shape = AlbaIris.shapes.md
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
                Spacer(modifier = Modifier.height(AlbaIris.spacing.xxs))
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
    bottomInsetPadding: Dp = 96.dp
) {
    val activeMessage = state.message
    val motion = AlbaIris.motion
    val irisColors = AlbaIris.colors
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
                .padding(horizontal = AlbaIris.spacing.lg)
                .padding(bottom = bottomInsetPadding),
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = activeMessage != null,
                enter = slideInVertically(motion.smoothOffset()) { it / 2 } +
                    scaleIn(motion.bouncySpring, initialScale = 0.92f) +
                    fadeIn(motion.smoothSpring),
                exit = slideOutVertically(motion.snappyOffset()) { it / 3 } +
                    scaleOut(motion.snappySpring, targetScale = 0.95f) +
                    fadeOut(motion.snappySpring)
            ) {
                val shape = AlbaIris.shapes.pill
                Row(
                    modifier = Modifier
                        .widthIn(max = 400.dp)
                        .irisCardShadow(shape = shape, elevation = IrisCardElevation.Overlay)
                        .glass(shape, GlassDefaults.popup())
                        .clip(shape)
                        .irisClickable(onClick = { state.dismiss() }, haptic = IrisHaptic.Tick, role = null)
                        .padding(horizontal = AlbaIris.spacing.md, vertical = AlbaIris.spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs),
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
                    .padding(top = AlbaIris.spacing.xs),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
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
                        modifier = Modifier.padding(horizontal = AlbaIris.spacing.xs)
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
                    .padding(top = AlbaIris.spacing.xs),
                verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xs)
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
                Column(verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs)) {
                    cells.chunked(7).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            for (i in 0 until 7) {
                                val date = row.getOrNull(i)
                                val isSel = date == selectedDate
                                val cellMod = if (date != null) {
                                    Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .albaPressable(
                                            shape = AlbaIris.shapes.xs,
                                            pressedScale = 0.96f,
                                            haptic = IrisHaptic.Tick,
                                            onClick = { selectedDate = date }
                                        )
                                        .background(if (isSel) colors.accent else Color.Transparent)
                                } else {
                                    Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                }
                                Box(
                                    modifier = cellMod,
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
                    .padding(top = AlbaIris.spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm)
            ) {
                items(JobAccentPalette, key = { it.second }, contentType = { "color_swatch" }) { (name, hex) ->
                    val selected = hex == initialColorHex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.xxs),
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .semantics(mergeDescendants = true) {
                                contentDescription = "${name} 색상${if (selected) ", 선택됨" else ""}"
                            }
                            .albaPressable(
                                shape = AlbaIris.shapes.sm,
                                pressedScale = 0.95f,
                                haptic = IrisHaptic.Selection,
                                highlightAlpha = 0f,
                                onClick = {
                                    onSelect(hex)
                                    onDismiss()
                                }
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(AlbaIris.shapes.pill)
                                .background(Color(hex))
                                .then(
                                    if (selected) Modifier.border(2.dp, colors.content, AlbaIris.shapes.pill)
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                val checkTint = if (Color(hex).luminance() > 0.36f) Color(0xFF141222) else Color.White
                                IrisIcon(IrisIcons.Check, null, tint = checkTint, size = 18.dp)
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
    val scope = rememberCoroutineScope()
    val qrBitmap by produceState<android.graphics.Bitmap?>(initialValue = null, visible, payload) {
        value = if (visible && payload.isNotEmpty()) {
            withContext(Dispatchers.Default) {
                runCatching { ExportManager.generateQrBitmap(payload, 560) }.getOrNull()
            }
        } else {
            null
        }
    }
    IrisDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        title = "$title · QR 명세",
        message = "스캔하여 근무 및 정산 요약 정보를 확인할 수 있습니다.",
        confirmText = "이미지 공유",
        dismissText = "닫기",
        onConfirm = {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ExportManager.renderQrPngUri(context, title, payload)
                }
                res.onSuccess { uri -> ExportManager.shareUri(context, uri, "image/png", "QR 명세 카드 공유") }
                    .onFailure { onNotify("QR 이미지 생성 실패") }
            }
        },
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AlbaIris.spacing.sm)
                    .clip(AlbaIris.shapes.md)
                    .background(AlbaIris.colors.qrCanvas)
                    .padding(AlbaIris.spacing.md),
                contentAlignment = Alignment.Center
            ) {
                val bmp = qrBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "QR 코드",
                        modifier = Modifier.size(204.dp)
                    )
                } else {
                    AlbaSquircleShimmer(
                        modifier = Modifier.size(204.dp),
                        shape = AlbaIris.shapes.md
                    )
                }
            }
        }
    )
}
