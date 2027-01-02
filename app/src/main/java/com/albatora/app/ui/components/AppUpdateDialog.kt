package com.albatora.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.albatora.app.R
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

@Immutable
sealed interface AppUpdatePhase {
    @Immutable
    data class Available(val release: RemoteReleaseInfo) : AppUpdatePhase
    @Immutable
    data class Downloading(
        val release: RemoteReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdatePhase
    @Immutable
    data class ReadyToInstall(val release: RemoteReleaseInfo, val needsPermission: Boolean = false) : AppUpdatePhase
    @Immutable
    data class Error(val release: RemoteReleaseInfo?, val message: String) : AppUpdatePhase
}

@Immutable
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
    onCancelDownload: () -> Unit = {},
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
        is AppUpdatePhase.Available -> stringResource(R.string.update_title_available)
        is AppUpdatePhase.Downloading -> stringResource(R.string.update_title_downloading)
        is AppUpdatePhase.ReadyToInstall -> if (phase.needsPermission) {
            stringResource(R.string.update_title_permission)
        } else {
            stringResource(R.string.update_title_ready)
        }
        is AppUpdatePhase.Error -> stringResource(R.string.update_title_error)
        null -> stringResource(R.string.update_title_default)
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
                            val notes = rel.releaseNotes.ifBlank { stringResource(R.string.update_notes_default) }
                            val notesShape = AlbaIris.shapes.sm
                            val sizeText = if (rel.selectedAsset.sizeBytes <= 0L) {
                                stringResource(R.string.update_size_checking)
                            } else {
                                formatMb(rel.selectedAsset.sizeBytes)
                            }
                            IrisText(
                                text = "v${uiState.currentVersionName} → v${rel.versionName}",
                                style = IrisTheme.typography.title.tnum(),
                                color = colors.accentText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                            IrisText(
                                text = stringResource(R.string.update_abi_package_format, rel.matchedAbiLabel, sizeText),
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
                                    .background(surface.surfaceField)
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
                                    text = stringResource(R.string.update_btn_later),
                                    onClick = onDismiss,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IrisPrimaryButton(
                                    text = stringResource(R.string.update_btn_update),
                                    onClick = onStartDownload,
                                    compact = true,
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
                                text = stringResource(R.string.update_downloading_format, activePhase.release.versionName, pct),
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
                            IrisSecondaryButton(
                                text = "다운로드 취소",
                                onClick = onCancelDownload,
                                compact = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        is AppUpdatePhase.ReadyToInstall -> {
                            IrisText(
                                text = if (activePhase.needsPermission) {
                                    stringResource(R.string.update_ready_permission_desc)
                                } else {
                                    stringResource(R.string.update_ready_desc, activePhase.release.versionName)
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
                                    text = stringResource(R.string.update_btn_close),
                                    onClick = onDismiss,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activePhase.needsPermission) {
                                    IrisSecondaryButton(
                                        text = stringResource(R.string.update_btn_permission_settings),
                                        onClick = onOpenPermissionSettings,
                                        compact = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                IrisPrimaryButton(
                                    text = stringResource(R.string.update_btn_install),
                                    onClick = onInstallReadyApk,
                                    compact = true,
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
                                    text = stringResource(R.string.update_btn_close),
                                    onClick = onDismiss,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                if (activePhase.release != null) {
                                    IrisPrimaryButton(
                                        text = stringResource(R.string.update_btn_retry),
                                        onClick = onStartDownload,
                                        compact = true,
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
