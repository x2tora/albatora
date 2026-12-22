package com.albatora.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.albatora.app.ui.ds.ToraButton
import com.albatora.app.ui.ds.ToraButtonStyle
import com.albatora.app.ui.ds.ToraDialog
import com.albatora.app.ui.ds.ToraTheme
import com.albatora.app.ui.ds.tnum
import com.albatora.app.update.RemoteReleaseInfo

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
    val phase = uiState.phase
    if (!uiState.showDialog || phase == null) return
    val colors = ToraTheme.colors

    when (phase) {
        is AppUpdatePhase.Available -> {
            ToraDialog(
                show = true,
                title = "새 버전 v${phase.release.versionName} 업데이트",
                summary = phase.release.releaseNotes.ifBlank { "성능 개선 및 오류 수정이 포함된 최신 버전입니다." },
                onDismiss = onDismiss
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraButton("나중에", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                    ToraButton("다운로드", onStartDownload, modifier = Modifier.weight(1f))
                }
            }
        }
        is AppUpdatePhase.Downloading -> {
            val pct = (phase.progress * 100f).toInt().coerceIn(0, 100)
            ToraDialog(
                show = true,
                title = "업데이트 다운로드 중 ($pct%)",
                summary = "v${phase.release.versionName} 설치 파일을 받고 있습니다.",
                onDismiss = {}
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(colors.surfaceSecondary)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(phase.progress.coerceIn(0.02f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.brand)
                    )
                }
                BasicText(
                    text = "$pct%",
                    style = ToraTheme.typography.caption.copy(color = colors.textSecondary).tnum()
                )
            }
        }
        is AppUpdatePhase.ReadyToInstall -> {
            ToraDialog(
                show = true,
                title = "설치 준비 완료",
                summary = "v${phase.release.versionName} 다운로드가 끝났습니다. 지금 설치할까요?",
                onDismiss = onDismiss
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraButton("취소", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                    ToraButton("설치하기", onInstallReadyApk, modifier = Modifier.weight(1f))
                }
            }
        }
        is AppUpdatePhase.Error -> {
            ToraDialog(
                show = true,
                title = "업데이트 오류",
                summary = phase.message,
                onDismiss = onDismiss
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ToraButton("닫기", onDismiss, style = ToraButtonStyle.SECONDARY, modifier = Modifier.weight(1f))
                    if (phase.release != null) {
                        ToraButton("다시 시도", onStartDownload, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
