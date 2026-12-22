package com.albatora.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.model.DEFAULT_2026_MIN_WAGE
import com.albatora.app.model.UserPersona
import com.albatora.app.ui.ds.ToraBadge
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraCard
import com.albatora.app.ui.ds.ToraDuotoneIcon
import com.albatora.app.ui.ds.ToraIconSpec
import com.albatora.app.ui.ds.ToraIcons
import com.albatora.app.ui.ds.ToraMotion
import com.albatora.app.ui.ds.ToraSwitch
import com.albatora.app.ui.ds.ToraTextField
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.tnum

@Composable
fun OnboardingScreen(
    initialPersona: UserPersona,
    initialDefaultMinWage: Long,
    onComplete: (persona: UserPersona, defaultMinWage: Long, loadSampleData: Boolean) -> Unit
) {
    val colors = ToraTheme.colors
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
            .background(colors.canvas)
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
                    ToraBadge(
                        text = if (step == 0) "STEP 1 / 2" else "STEP 2 / 2",
                        backgroundColor = colors.brandSoft,
                        contentColor = colors.onBrandSoft
                    )
                    BasicText(
                        text = "알바토라 3.0",
                        style = ToraTheme.typography.caption.copy(color = colors.textTertiary)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(2) { idx ->
                        val active = idx <= step
                        val barColor by animateColorAsState(
                            if (active) colors.brand else colors.surfacePressed,
                            tween(200),
                            label = "ob_bar_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(barColor)
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                transitionSpec = {
                    val forward = targetState > initialState
                    (slideInHorizontally(ToraMotion.OffsetSpring) { if (forward) it / 3 else -it / 3 } + fadeIn(tween(180))) togetherWith
                        (slideOutHorizontally(ToraMotion.OffsetSpring) { if (forward) -it / 3 else it / 3 } + fadeOut(tween(130)))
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
                        BasicText(
                            text = "어떤 근무 스타일에\n가까우신가요?",
                            style = ToraTheme.typography.display.copy(
                                fontSize = 26.sp,
                                lineHeight = 33.sp,
                                color = colors.textPrimary
                            )
                        )
                        BasicText(
                            text = "선택한 스타일에 맞춰 기본 입력값과 홈 브리핑을 최적화합니다.",
                            style = ToraTheme.typography.body.copy(color = colors.textSecondary)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        PersonaSelectCard(
                            persona = UserPersona.REGULAR_FOCUSED,
                            icon = ToraIcons.Clock,
                            accent = Color(0xFF2563EB),
                            selected = selectedPersona == UserPersona.REGULAR_FOCUSED,
                            onClick = { selectedPersona = UserPersona.REGULAR_FOCUSED }
                        )
                        PersonaSelectCard(
                            persona = UserPersona.SHORT_TERM_FREELANCE,
                            icon = ToraIcons.Store,
                            accent = Color(0xFF059669),
                            selected = selectedPersona == UserPersona.SHORT_TERM_FREELANCE,
                            onClick = { selectedPersona = UserPersona.SHORT_TERM_FREELANCE }
                        )
                        PersonaSelectCard(
                            persona = UserPersona.MULTI_JOB,
                            icon = ToraIcons.Wallet,
                            accent = Color(0xFFD97706),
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
                        BasicText(
                            text = "${selectedPersona.label}으로\n준비를 마칠게요",
                            style = ToraTheme.typography.display.copy(
                                fontSize = 26.sp,
                                lineHeight = 33.sp,
                                color = colors.textPrimary
                            )
                        )
                        BasicText(
                            text = "언제든 설정에서 스타일과 기본 시급을 변경할 수 있습니다.",
                            style = ToraTheme.typography.body.copy(color = colors.textSecondary)
                        )

                        ToraCard(contentPadding = PaddingValues(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ToraTextField(
                                    value = minWageText,
                                    onValueChange = { minWageText = it.filter(Char::isDigit).take(7) },
                                    placeholder = DEFAULT_2026_MIN_WAGE.toString(),
                                    label = "기본 시급 (원)",
                                    useTnum = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BasicText(
                                        text = "2026 최저시급 ${PayrollCalculator.formatWon(DEFAULT_2026_MIN_WAGE)}",
                                        style = ToraTheme.typography.caption.copy(color = colors.textTertiary).tnum()
                                    )
                                    if (minWageText.toLongOrNull() != DEFAULT_2026_MIN_WAGE) {
                                        BasicText(
                                            text = "최저시급 적용",
                                            style = ToraTheme.typography.caption.copy(
                                                color = colors.brand,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            modifier = Modifier.clickable { minWageText = DEFAULT_2026_MIN_WAGE.toString() }
                                        )
                                    }
                                }
                            }
                        }

                        ToraCard(contentPadding = PaddingValues(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    BasicText("예시 데이터로 먼저 둘러보기", style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                                    BasicText("언제든 삭제하거나 초기화할 수 있습니다", style = ToraTheme.typography.caption.copy(color = colors.textSecondary))
                                }
                                ToraSwitch(checked = loadSampleData, onCheckedChange = { loadSampleData = it })
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ToraCard(contentPadding = PaddingValues(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ToraDuotoneIcon(ToraIcons.Bell, colors.brand, size = 22.dp)
                                        Column {
                                            BasicText(
                                                text = if (notificationGranted) "알림 권한 허용됨" else "실시간 알림 권한 (선택)",
                                                style = ToraTheme.typography.headline.copy(color = colors.textPrimary)
                                            )
                                            BasicText(
                                                text = "상태바 Live Updates 및 출퇴근 리마인더",
                                                style = ToraTheme.typography.caption.copy(color = colors.textSecondary)
                                            )
                                        }
                                    }
                                    if (!notificationGranted) {
                                        ToraButton("허용", { notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }, height = 36.dp)
                                    } else {
                                        ToraBadge("허용됨", colors.successSoft, colors.onSuccessSoft)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (step == 1) {
                    ToraButton("이전", { step = 0 }, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(0.4f), height = 48.dp)
                }
                ToraButton(
                    text = if (step == 0) "다음" else "알바토라 시작하기",
                    height = 48.dp,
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
    icon: ToraIconSpec,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = ToraTheme.colors
    ToraCard(
        backgroundColor = if (selected) colors.brandSoft else colors.surface,
        borderColor = if (selected) colors.brand.copy(alpha = 0.55f) else colors.border,
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.13f)),
                contentAlignment = Alignment.Center
            ) {
                ToraDuotoneIcon(icon, accent, size = 22.dp)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(persona.label, style = ToraTheme.typography.headline.copy(color = colors.textPrimary))
                    ToraBadge(persona.badge, accent.copy(alpha = 0.14f), accent)
                }
                BasicText(persona.subtitle, style = ToraTheme.typography.bodySmall.copy(color = colors.textSecondary))
            }
            if (selected) {
                ToraDuotoneIcon(ToraIcons.CheckCircle, colors.brand, size = 22.dp)
            }
        }
    }
}
