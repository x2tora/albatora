package com.albatora.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.DEFAULT_2026_MIN_WAGE
import com.albatora.app.model.UserPersona
import com.albatora.app.ui.theme.AlbaIcons
import com.albatora.app.ui.theme.AlbaStatusPill
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.tnum
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisCard
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisEasing
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.effects.irisClickable
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.inputs.IrisRadioButton
import dev.irisui.inputs.IrisSwitch
import dev.irisui.inputs.IrisTextField

@Composable
fun OnboardingScreen(
    initialPersona: UserPersona,
    initialDefaultMinWage: Long,
    onComplete: (persona: UserPersona, defaultMinWage: Long, loadSampleData: Boolean) -> Unit
) {
    val colors = IrisTheme.colors
    val semantic = AlbaTheme.semantic
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var selectedPersona by remember { mutableStateOf(initialPersona) }
    var minWageText by remember { mutableStateOf(initialDefaultMinWage.toString()) }
    var loadSampleData by remember { mutableStateOf(true) }

    var notificationGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationGranted = granted
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbaStatusPill(
                        text = if (step == 0) "STEP 1 / 2" else "STEP 2 / 2",
                        backgroundColor = semantic.infoSoft,
                        contentColor = colors.accentText
                    )
                    IrisText(
                        text = "알바토라",
                        style = IrisTheme.typography.caption,
                        color = colors.contentTertiary
                    )
                }
                IrisProgressBar(
                    progress = if (step == 0) 0.5f else 1f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(tween(260, easing = IrisEasing.Decelerate)) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(tween(200, easing = IrisEasing.Accelerate)) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(130)))
                },
                label = "ob_step"
            ) { s ->
                if (s == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IrisText(
                            text = "어떤 근무 스타일에\n가까우신가요?",
                            style = IrisTheme.typography.largeTitle,
                            color = colors.content
                        )
                        IrisText(
                            text = "선택한 스타일에 맞춰 기본 입력값과 홈 브리핑을 최적화합니다.",
                            style = IrisTheme.typography.subtitleSmall,
                            color = colors.contentSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        PersonaSelectCard(
                            persona = UserPersona.REGULAR_FOCUSED,
                            icon = AlbaIcons.Clock,
                            accent = colors.accent,
                            selected = selectedPersona == UserPersona.REGULAR_FOCUSED,
                            onClick = { selectedPersona = UserPersona.REGULAR_FOCUSED }
                        )
                        PersonaSelectCard(
                            persona = UserPersona.SHORT_TERM_FREELANCE,
                            icon = AlbaIcons.Store,
                            accent = semantic.success,
                            selected = selectedPersona == UserPersona.SHORT_TERM_FREELANCE,
                            onClick = { selectedPersona = UserPersona.SHORT_TERM_FREELANCE }
                        )
                        PersonaSelectCard(
                            persona = UserPersona.MULTI_JOB,
                            icon = AlbaIcons.Wallet,
                            accent = semantic.warning,
                            selected = selectedPersona == UserPersona.MULTI_JOB,
                            onClick = { selectedPersona = UserPersona.MULTI_JOB }
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        IrisText(
                            text = "${selectedPersona.label}으로\n준비를 마칠게요",
                            style = IrisTheme.typography.largeTitle,
                            color = colors.content
                        )
                        IrisText(
                            text = "언제든 설정에서 스타일과 기본 시급을 변경할 수 있습니다.",
                            style = IrisTheme.typography.subtitleSmall,
                            color = colors.contentSecondary
                        )

                        IrisCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                IrisTextField(
                                    value = minWageText,
                                    onValueChange = { minWageText = it.filter(Char::isDigit).take(7) },
                                    placeholder = DEFAULT_2026_MIN_WAGE.toString(),
                                    label = "기본 시급 (원)",
                                    textStyle = IrisTheme.typography.body.tnum(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IrisText(
                                        text = "2026 최저시급 ${PayrollCalculator.formatWon(DEFAULT_2026_MIN_WAGE)}",
                                        style = IrisTheme.typography.caption.tnum(),
                                        color = colors.contentTertiary
                                    )
                                    if (minWageText.toLongOrNull() != DEFAULT_2026_MIN_WAGE) {
                                        IrisText(
                                            text = "최저시급 적용",
                                            style = IrisTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.accentText,
                                            modifier = Modifier.irisClickable(onClick = {
                                                minWageText = DEFAULT_2026_MIN_WAGE.toString()
                                            })
                                        )
                                    }
                                }
                            }
                        }

                        IrisCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    IrisText(
                                        text = "예시 데이터로 먼저 둘러보기",
                                        style = IrisTheme.typography.headline,
                                        color = colors.content
                                    )
                                    IrisText(
                                        text = "언제든 삭제하거나 초기화할 수 있습니다",
                                        style = IrisTheme.typography.bodySmall,
                                        color = colors.contentSecondary
                                    )
                                }
                                IrisSwitch(
                                    checked = loadSampleData,
                                    onCheckedChange = { loadSampleData = it }
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            IrisCard(contentPadding = PaddingValues(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IrisIconTile(icon = IrisIcons.Bell, color = colors.accent, size = 40.dp)
                                        Column {
                                            IrisText(
                                                text = if (notificationGranted) "알림 권한 허용됨" else "실시간 알림 권한 (선택)",
                                                style = IrisTheme.typography.headline,
                                                color = colors.content
                                            )
                                            IrisText(
                                                text = "상태바 Live Updates 및 출퇴근 리마인더",
                                                style = IrisTheme.typography.bodySmall,
                                                color = colors.contentSecondary
                                            )
                                        }
                                    }
                                    if (!notificationGranted) {
                                        IrisPrimaryButton(
                                            text = "허용",
                                            onClick = { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                                        )
                                    } else {
                                        AlbaStatusPill(
                                            text = "허용됨",
                                            backgroundColor = semantic.successSoft,
                                            contentColor = semantic.onSuccessSoft
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (step == 1) {
                    IrisSecondaryButton(
                        text = "이전",
                        onClick = { step = 0 },
                        modifier = Modifier.weight(0.4f)
                    )
                }
                IrisPrimaryButton(
                    text = if (step == 0) "다음" else "알바토라 시작하기",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (step == 0) step = 1
                        else {
                            val wage = minWageText.toLongOrNull()?.coerceAtLeast(1L) ?: DEFAULT_2026_MIN_WAGE
                            onComplete(selectedPersona, wage, loadSampleData)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PersonaSelectCard(
    persona: UserPersona,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = IrisTheme.colors
    val shape = IrisTheme.shapes.card
    IrisCard(
        modifier = if (selected) {
            Modifier.border(1.5.dp, colors.accent, shape)
        } else {
            Modifier
        },
        color = colors.surface,
        shape = shape,
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IrisIconTile(icon = icon, color = accent, size = 44.dp, shape = IrisTheme.shapes.field)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IrisText(persona.label, style = IrisTheme.typography.headline, color = colors.content)
                    AlbaStatusPill(
                        text = persona.badge,
                        backgroundColor = accent.copy(alpha = 0.16f),
                        contentColor = accent
                    )
                }
                IrisText(persona.subtitle, style = IrisTheme.typography.bodySmall, color = colors.contentSecondary)
            }
            IrisRadioButton(selected = selected, onClick = onClick)
        }
    }
}
