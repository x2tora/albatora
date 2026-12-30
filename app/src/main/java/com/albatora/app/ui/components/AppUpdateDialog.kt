package com.albatora.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.albatora.app.ui.theme.AlbaTheme
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.tnum
import com.albatora.app.update.RemoteReleaseInfo
import dev.irisui.buttons.IrisPrimaryButton
import dev.irisui.buttons.IrisSecondaryButton
import dev.irisui.content.IrisMarkdownText
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.popups.IrisDialogContainer
import java.util.Locale

sealed interface AppUpdatePhase {
    data class Available(val release: RemoteReleaseInfo) : AppUpdatePhase
    data class Downloading(
        val release: RemoteReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdatePhase
    data class ReadyToInstall(val release: RemoteReleaseInfo, val needsPermission: Boolean = false) : AppUpdatePhase
    data class Error(val release: RemoteReleaseInfo?, val message: String) : AppUpdatePhase
}

data class AppUpdateUiState(
    val currentVersionName: String,
    val isChecking: Boolean = false,
    val showDialog: Boolean = false,
    val phase: AppUpdatePhase? = null,
    val lastStatusNote: String? = null
)

private fun formatMb(bytes: Long): String {
    if (bytes <= 0L) return "크기 확인 중"
    return String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
}

@Composable
fun AppUpdateDialog(
    uiState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallReadyApk: () -> Unit,
    onOpenPermissionSettings: () -> Unit = {}
) {
    var lastPhase by remember { mutableStateOf<AppUpdatePhase?>(null) }
    if (uiState.phase != null) {
        lastPhase = uiState.phase
    }
    val phase = uiState.phase ?: lastPhase
    val visible = uiState.showDialog && uiState.phase != null
    val colors = IrisTheme.colors
    val surface = AlbaIris.colors
    val spacing = AlbaIris.spacing
    val motion = AlbaIris.motion
    val semantic = AlbaTheme.semantic
    val isDownloading = phase is AppUpdatePhase.Downloading

    val title = when (phase) {
        is AppUpdatePhase.Available -> "새 버전 업데이트 안내"
        is AppUpdatePhase.Downloading -> "업데이트 다운로드 중"
        is AppUpdatePhase.ReadyToInstall -> if (phase.needsPermission) "설치 권한 허용 필요" else "설치 준비 완료"
        is AppUpdatePhase.Error -> "업데이트 오류"
        null -> "앱 업데이트"
    }

    IrisDialogContainer(
        visible = visible,
        onDismissRequest = { if (!isDownloading) onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xl, vertical = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IrisText(
                text = title,
                style = IrisTheme.typography.dialogTitle,
                color = colors.content,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedContent(
                targetState = phase,
                contentKey = { it?.let { p -> p::class } },
                transitionSpec = {
                    (fadeIn(motion.smoothSpring) + scaleIn(initialScale = 0.98f, animationSpec = motion.smoothSpring)) togetherWith
                        (fadeOut(motion.snappySpring) + scaleOut(targetScale = 0.98f, animationSpec = motion.snappySpring))
                },
                label = "albaUpdatePhaseTransition"
            ) { activePhase ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (activePhase) {
                        is AppUpdatePhase.Available -> {
                            val rel = activePhase.release
                            val notes = rel.releaseNotes.ifBlank { "성능 개선 및 오류 수정이 포함된 최신 버전입니다." }
                            val notesShape = AlbaIris.shapes.sm
                            IrisText(
                                text = "v${uiState.currentVersionName} → v${rel.versionName}",
                                style = IrisTheme.typography.title.tnum(),
                                color = colors.accentText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            IrisText(
                                text = "기기 맞춤 패키지: ${rel.matchedAbiLabel} (${formatMb(rel.selectedAsset.sizeBytes)})",
                                style = IrisTheme.typography.caption.tnum().copy(fontWeight = FontWeight.Normal),
                                color = colors.contentSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 240.dp)
                                    .clip(notesShape)
                                    .background(surface.surfaceElevated)
                                    .border(0.5.dp, surface.borderSubtle, notesShape)
                                    .verticalScroll(rememberScrollState())
                                    .padding(spacing.sm)
                            ) {
                                IrisMarkdownText(markdown = notes)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                IrisSecondaryButton(
                                    text = "나중에",
                                    onClick = onDismiss,
                                    modifier = Modifier.weight(1f)
                                )
                                IrisPrimaryButton(
                                    text = "업데이트",
                                    onClick = onStartDownload,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        is AppUpdatePhase.Downloading -> {
                            val clamped = activePhase.progress.coerceIn(0f, 1f)
                            val pct = (clamped * 100f).toInt().coerceIn(0, 100)
                            val downloadedMb = String.format(Locale.US, "%.2f", activePhase.downloadedBytes / (1024.0 * 1024.0))
                            val totalMb = if (activePhase.totalBytes > 0L) {
                                String.format(Locale.US, "%.2f", activePhase.totalBytes / (1024.0 * 1024.0))
                            } else "?"
                            IrisText(
                                text = "v${activePhase.release.versionName} 내려받는 중 $pct%",
                                style = IrisTheme.typography.body.tnum(),
                                color = colors.content,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            IrisProgressBar(
                                progress = clamped,
                                modifier = Modifier.fillMaxWidth()
                            )
                            IrisText(
                                text = "$downloadedMb MB / $totalMb MB (${activePhase.release.matchedAbiLabel})",
                                style = IrisTheme.typography.caption.tnum(),
                                color = colors.contentSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is AppUpdatePhase.ReadyToInstall -> {
                            IrisText(
                                text = if (activePhase.needsPermission) {
                                    "보안 설정에서 '알바토라'의 출처를 알 수 없는 앱 설치 권한을 허용한 뒤 [설치 실행]을 눌러 주세요."
                                } else {
                                    "v${activePhase.release.versionName} 다운로드가 끝났습니다. 지금 설치를 계속 진행할까요?"
                                },
                                style = IrisTheme.typography.bodySmall,
                                color = colors.contentSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                IrisSecondaryButton(
                                    text = "닫기",
                                    onClick = onDismiss,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activePhase.needsPermission) {
                                    IrisSecondaryButton(
                                        text = "권한 설정",
                                        onClick = onOpenPermissionSettings,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                IrisPrimaryButton(
                                    text = "설치 실행",
                                    onClick = onInstallReadyApk,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        is AppUpdatePhase.Error -> {
                            IrisText(
                                text = activePhase.message,
                                style = IrisTheme.typography.bodySmall,
                                color = semantic.danger,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(spacing.xs)
                            ) {
                                IrisSecondaryButton(
                                    text = "닫기",
                                    onClick = onDismiss,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activePhase.release != null) {
                                    IrisPrimaryButton(
                                        text = "다시 시도",
                                        onClick = onStartDownload,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        null -> Unit
                    }
                }
            }
        }
    }
}
