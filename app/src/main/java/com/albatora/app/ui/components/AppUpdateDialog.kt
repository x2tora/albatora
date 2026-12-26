package com.albatora.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.ui.theme.tnum
import com.albatora.app.update.RemoteReleaseInfo
import dev.irisui.core.IrisText
import dev.irisui.core.IrisTheme
import dev.irisui.inputs.IrisProgressBar
import dev.irisui.popups.IrisDialog
import dev.irisui.popups.IrisDialogContainer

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

@Composable
fun AppUpdateDialog(
    uiState: AppUpdateUiState,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallReadyApk: () -> Unit
) {
    var lastPhase by remember { mutableStateOf<AppUpdatePhase?>(null) }
    if (uiState.phase != null) {
        lastPhase = uiState.phase
    }
    val phase = uiState.phase ?: lastPhase
    val visible = uiState.showDialog && uiState.phase != null
    val colors = IrisTheme.colors

    when (phase) {
        is AppUpdatePhase.Available -> {
            IrisDialog(
                visible = visible,
                onDismissRequest = onDismiss,
                title = "새 버전 v${phase.release.versionName} 업데이트",
                message = phase.release.releaseNotes.ifBlank { "성능 개선 및 오류 수정이 포함된 최신 버전입니다." },
                confirmText = "다운로드",
                dismissText = "나중에",
                onConfirm = onStartDownload
            )
        }
        is AppUpdatePhase.Downloading -> {
            val pct = (phase.progress * 100f).toInt().coerceIn(0, 100)
            IrisDialogContainer(
                visible = visible,
                onDismissRequest = {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AlbaIris.spacing.xl, vertical = AlbaIris.spacing.lg),
                    verticalArrangement = Arrangement.spacedBy(AlbaIris.spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IrisText(
                        text = "업데이트 다운로드 중 ($pct%)",
                        style = IrisTheme.typography.dialogTitle.tnum(),
                        color = colors.content
                    )
                    IrisText(
                        text = "v${phase.release.versionName} 설치 파일을 받고 있습니다.",
                        style = IrisTheme.typography.bodySmall,
                        color = colors.contentSecondary
                    )
                    IrisProgressBar(
                        progress = phase.progress.coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        is AppUpdatePhase.ReadyToInstall -> {
            IrisDialog(
                visible = visible,
                onDismissRequest = onDismiss,
                title = "설치 준비 완료",
                message = "v${phase.release.versionName} 다운로드가 끝났습니다. 지금 설치할까요?",
                confirmText = "설치하기",
                dismissText = "취소",
                onConfirm = onInstallReadyApk
            )
        }
        is AppUpdatePhase.Error -> {
            IrisDialog(
                visible = visible,
                onDismissRequest = onDismiss,
                title = "업데이트 오류",
                message = phase.message,
                confirmText = if (phase.release != null) "다시 시도" else "닫기",
                dismissText = if (phase.release != null) "닫기" else null,
                onConfirm = {
                    if (phase.release != null) onStartDownload() else onDismiss()
                }
            )
        }
        null -> Unit
    }
}
