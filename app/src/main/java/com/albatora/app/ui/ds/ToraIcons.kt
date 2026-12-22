package com.albatora.app.ui.ds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 2-layer Solar Icons (Bold Duotone) + AlbaTora domain icon engine.
 * Draws the secondary layer at 0.42..0.45 alpha and primary layer at 1.0 alpha.
 */
@Immutable
data class ToraIconSpec(
    val id: String,
    val label: String,
    val drawSecondary: DrawScope.(color: Color) -> Unit,
    val drawPrimary: DrawScope.(color: Color) -> Unit
)

@Composable
fun ToraDuotoneIcon(
    icon: ToraIconSpec,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    secondaryAlpha: Float = 0.44f,
    contentDescription: String? = null
) {
    val semMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }
    Canvas(modifier = semMod.size(size)) {
        icon.drawSecondary(this, tint.copy(alpha = (tint.alpha * secondaryAlpha).coerceIn(0f, 1f)))
        icon.drawPrimary(this, tint)
    }
}

@Composable
fun ToraAvatarBadge(
    iconKey: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    cornerRadius: Dp = 12.dp
) {
    val icon = ToraIcons.resolveWorkplace(iconKey)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accentColor.copy(alpha = 0.13f)),
        contentAlignment = Alignment.Center
    ) {
        ToraDuotoneIcon(
            icon = icon,
            tint = accentColor,
            size = size * 0.56f
        )
    }
}

object ToraIcons {

    private fun DrawScope.s(frac: Float): Float = this.size.minDimension * frac

    val Home = ToraIconSpec(
        id = "home",
        label = "근무",
        drawSecondary = { c ->
            val p = Path().apply {
                moveTo(s(0.18f), s(0.46f))
                lineTo(s(0.18f), s(0.84f))
                quadraticTo(s(0.18f), s(0.88f), s(0.24f), s(0.88f))
                lineTo(s(0.76f), s(0.88f))
                quadraticTo(s(0.82f), s(0.88f), s(0.82f), s(0.84f))
                lineTo(s(0.82f), s(0.46f))
                lineTo(s(0.50f), s(0.20f))
                close()
            }
            drawPath(p, c)
        },
        drawPrimary = { c ->
            val roof = Path().apply {
                moveTo(s(0.12f), s(0.48f))
                lineTo(s(0.50f), s(0.16f))
                lineTo(s(0.88f), s(0.48f))
            }
            drawPath(roof, c, style = Stroke(width = s(0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawRoundRect(
                color = c,
                topLeft = Offset(s(0.41f), s(0.57f)),
                size = Size(s(0.18f), s(0.31f)),
                cornerRadius = CornerRadius(s(0.05f), s(0.05f))
            )
        }
    )

    val Report = ToraIconSpec(
        id = "report",
        label = "리포트",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.14f), s(0.16f)), Size(s(0.72f), s(0.68f)), CornerRadius(s(0.14f), s(0.14f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.26f), s(0.50f)), Size(s(0.11f), s(0.22f)), CornerRadius(s(0.04f), s(0.04f)))
            drawRoundRect(c, Offset(s(0.445f), s(0.34f)), Size(s(0.11f), s(0.38f)), CornerRadius(s(0.04f), s(0.04f)))
            drawRoundRect(c, Offset(s(0.63f), s(0.42f)), Size(s(0.11f), s(0.30f)), CornerRadius(s(0.04f), s(0.04f)))
        }
    )

    val Plus = ToraIconSpec(
        id = "plus",
        label = "추가",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.50f), s(0.26f)), Offset(s(0.50f), s(0.74f)), s(0.10f), StrokeCap.Round)
            drawLine(c, Offset(s(0.26f), s(0.50f)), Offset(s(0.74f), s(0.50f)), s(0.10f), StrokeCap.Round)
        }
    )

    val Search = ToraIconSpec(
        id = "search",
        label = "검색",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.30f), center = Offset(s(0.44f), s(0.44f)))
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.30f), center = Offset(s(0.44f), s(0.44f)), style = Stroke(width = s(0.085f)))
            drawLine(c, Offset(s(0.67f), s(0.67f)), Offset(s(0.86f), s(0.86f)), s(0.095f), StrokeCap.Round)
        }
    )

    val Settings = ToraIconSpec(
        id = "settings",
        label = "설정",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.34f))
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.14f))
            val r1 = s(0.29f)
            val r2 = s(0.42f)
            for (i in 0 until 6) {
                val angle = Math.toRadians((i * 60).toDouble())
                val cos = kotlin.math.cos(angle).toFloat()
                val sin = kotlin.math.sin(angle).toFloat()
                drawLine(
                    c,
                    Offset(s(0.5f) + cos * r1, s(0.5f) + sin * r1),
                    Offset(s(0.5f) + cos * r2, s(0.5f) + sin * r2),
                    s(0.10f),
                    StrokeCap.Round
                )
            }
        }
    )

    val Calculator = ToraIconSpec(
        id = "calculator",
        label = "계산기",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.10f)), Size(s(0.64f), s(0.80f)), CornerRadius(s(0.13f), s(0.13f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.30f), s(0.23f)), Size(s(0.40f), s(0.16f)), CornerRadius(s(0.04f), s(0.04f)))
            val pts = listOf(0.35f, 0.50f, 0.65f)
            for (py in listOf(0.54f, 0.72f)) {
                for (px in pts) {
                    drawCircle(c, radius = s(0.048f), center = Offset(s(px), s(py)))
                }
            }
        }
    )

    val Copy = ToraIconSpec(
        id = "copy",
        label = "복사",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.14f)), Size(s(0.48f), s(0.56f)), CornerRadius(s(0.10f), s(0.10f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.34f), s(0.30f)), Size(s(0.48f), s(0.56f)), CornerRadius(s(0.10f), s(0.10f)))
        }
    )

    val MoreDots = ToraIconSpec(
        id = "more",
        label = "더보기",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.095f), center = Offset(s(0.50f), s(0.50f)))
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.095f), center = Offset(s(0.50f), s(0.22f)))
            drawCircle(c, radius = s(0.095f), center = Offset(s(0.50f), s(0.78f)))
        }
    )

    val Pin = ToraIconSpec(
        id = "pin",
        label = "고정",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.26f), center = Offset(s(0.50f), s(0.34f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.50f), s(0.56f)), Offset(s(0.50f), s(0.88f)), s(0.09f), StrokeCap.Round)
            drawRoundRect(c, Offset(s(0.28f), s(0.16f)), Size(s(0.44f), s(0.14f)), CornerRadius(s(0.06f), s(0.06f)))
        }
    )

    val Archive = ToraIconSpec(
        id = "archive",
        label = "보관",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.16f), s(0.34f)), Size(s(0.68f), s(0.50f)), CornerRadius(s(0.11f), s(0.11f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.10f), s(0.18f)), Size(s(0.80f), s(0.20f)), CornerRadius(s(0.08f), s(0.08f)))
            drawLine(c, Offset(s(0.38f), s(0.56f)), Offset(s(0.62f), s(0.56f)), s(0.085f), StrokeCap.Round)
        }
    )

    val Share = ToraIconSpec(
        id = "share",
        label = "공유",
        drawSecondary = { c ->
            drawLine(c, Offset(s(0.28f), s(0.50f)), Offset(s(0.72f), s(0.24f)), s(0.075f), StrokeCap.Round)
            drawLine(c, Offset(s(0.28f), s(0.50f)), Offset(s(0.72f), s(0.76f)), s(0.075f), StrokeCap.Round)
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.12f), center = Offset(s(0.26f), s(0.50f)))
            drawCircle(c, radius = s(0.12f), center = Offset(s(0.74f), s(0.22f)))
            drawCircle(c, radius = s(0.12f), center = Offset(s(0.74f), s(0.78f)))
        }
    )

    val QrCode = ToraIconSpec(
        id = "qr",
        label = "QR",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.12f), s(0.12f)), Size(s(0.76f), s(0.76f)), CornerRadius(s(0.10f), s(0.10f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.20f), s(0.20f)), Size(s(0.24f), s(0.24f)), CornerRadius(s(0.05f), s(0.05f)))
            drawRoundRect(c, Offset(s(0.56f), s(0.20f)), Size(s(0.24f), s(0.24f)), CornerRadius(s(0.05f), s(0.05f)))
            drawRoundRect(c, Offset(s(0.20f), s(0.56f)), Size(s(0.24f), s(0.24f)), CornerRadius(s(0.05f), s(0.05f)))
            drawRoundRect(c, Offset(s(0.58f), s(0.58f)), Size(s(0.20f), s(0.20f)), CornerRadius(s(0.04f), s(0.04f)))
        }
    )

    val Trash = ToraIconSpec(
        id = "trash",
        label = "삭제",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.22f), s(0.32f)), Size(s(0.56f), s(0.54f)), CornerRadius(s(0.11f), s(0.11f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.14f), s(0.26f)), Offset(s(0.86f), s(0.26f)), s(0.085f), StrokeCap.Round)
            drawRoundRect(c, Offset(s(0.36f), s(0.14f)), Size(s(0.28f), s(0.12f)), CornerRadius(s(0.05f), s(0.05f)))
            drawLine(c, Offset(s(0.42f), s(0.46f)), Offset(s(0.42f), s(0.72f)), s(0.075f), StrokeCap.Round)
            drawLine(c, Offset(s(0.58f), s(0.46f)), Offset(s(0.58f), s(0.72f)), s(0.075f), StrokeCap.Round)
        }
    )

    val CheckCircle = ToraIconSpec(
        id = "check",
        label = "완료",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.32f), s(0.51f))
                lineTo(s(0.45f), s(0.64f))
                lineTo(s(0.69f), s(0.38f))
            }
            drawPath(p, c, style = Stroke(width = s(0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    )

    val Clock = ToraIconSpec(
        id = "clock",
        label = "시간",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.50f), s(0.28f)), Offset(s(0.50f), s(0.52f)), s(0.085f), StrokeCap.Round)
            drawLine(c, Offset(s(0.50f), s(0.52f)), Offset(s(0.66f), s(0.62f)), s(0.085f), StrokeCap.Round)
        }
    )

    val Play = ToraIconSpec(
        id = "play",
        label = "시작",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.41f), s(0.31f))
                lineTo(s(0.70f), s(0.50f))
                lineTo(s(0.41f), s(0.69f))
                close()
            }
            drawPath(p, c)
        }
    )

    val Pause = ToraIconSpec(
        id = "pause",
        label = "일시정지",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.35f), s(0.31f)), Size(s(0.11f), s(0.38f)), CornerRadius(s(0.04f), s(0.04f)))
            drawRoundRect(c, Offset(s(0.54f), s(0.31f)), Size(s(0.11f), s(0.38f)), CornerRadius(s(0.04f), s(0.04f)))
        }
    )

    val Stop = ToraIconSpec(
        id = "stop",
        label = "종료",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.42f))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.33f), s(0.33f)), Size(s(0.34f), s(0.34f)), CornerRadius(s(0.07f), s(0.07f)))
        }
    )

    val Calendar = ToraIconSpec(
        id = "calendar",
        label = "달력",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.14f), s(0.22f)), Size(s(0.72f), s(0.64f)), CornerRadius(s(0.13f), s(0.13f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.32f), s(0.12f)), Offset(s(0.32f), s(0.30f)), s(0.085f), StrokeCap.Round)
            drawLine(c, Offset(s(0.68f), s(0.12f)), Offset(s(0.68f), s(0.30f)), s(0.085f), StrokeCap.Round)
            drawLine(c, Offset(s(0.14f), s(0.42f)), Offset(s(0.86f), s(0.42f)), s(0.065f))
            drawCircle(c, s(0.06f), Offset(s(0.35f), s(0.62f)))
            drawCircle(c, s(0.06f), Offset(s(0.65f), s(0.62f)))
        }
    )

    val Wallet = ToraIconSpec(
        id = "wallet",
        label = "급여",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.12f), s(0.24f)), Size(s(0.76f), s(0.56f)), CornerRadius(s(0.13f), s(0.13f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.56f), s(0.42f)), Size(s(0.34f), s(0.20f)), CornerRadius(s(0.08f), s(0.08f)))
            drawLine(c, Offset(s(0.26f), s(0.24f)), Offset(s(0.68f), s(0.14f)), s(0.08f), StrokeCap.Round)
        }
    )

    val Tag = ToraIconSpec(
        id = "tag",
        label = "태그",
        drawSecondary = { c ->
            val p = Path().apply {
                moveTo(s(0.16f), s(0.16f))
                lineTo(s(0.52f), s(0.16f))
                lineTo(s(0.86f), s(0.50f))
                lineTo(s(0.50f), s(0.86f))
                lineTo(s(0.16f), s(0.52f))
                close()
            }
            drawPath(p, c)
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.08f), center = Offset(s(0.34f), s(0.34f)))
        }
    )

    val Sort = ToraIconSpec(
        id = "sort",
        label = "정렬",
        drawSecondary = { c ->
            drawLine(c, Offset(s(0.20f), s(0.30f)), Offset(s(0.80f), s(0.30f)), s(0.09f), StrokeCap.Round)
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.28f), s(0.52f)), Offset(s(0.72f), s(0.52f)), s(0.09f), StrokeCap.Round)
            drawLine(c, Offset(s(0.38f), s(0.74f)), Offset(s(0.62f), s(0.74f)), s(0.09f), StrokeCap.Round)
        }
    )

    val AlertTriangle = ToraIconSpec(
        id = "alert",
        label = "주의",
        drawSecondary = { c ->
            val p = Path().apply {
                moveTo(s(0.50f), s(0.14f))
                lineTo(s(0.88f), s(0.82f))
                lineTo(s(0.12f), s(0.82f))
                close()
            }
            drawPath(p, c)
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.50f), s(0.38f)), Offset(s(0.50f), s(0.58f)), s(0.085f), StrokeCap.Round)
            drawCircle(c, radius = s(0.055f), center = Offset(s(0.50f), s(0.71f)))
        }
    )

    val Back = ToraIconSpec(
        id = "back",
        label = "뒤로",
        drawSecondary = { c ->
            drawLine(c, Offset(s(0.24f), s(0.50f)), Offset(s(0.82f), s(0.50f)), s(0.085f), StrokeCap.Round)
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.48f), s(0.24f))
                lineTo(s(0.22f), s(0.50f))
                lineTo(s(0.48f), s(0.76f))
            }
            drawPath(p, c, style = Stroke(width = s(0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    )

    val ChevronLeft = ToraIconSpec(
        id = "chevron_left",
        label = "이전",
        drawSecondary = {},
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.62f), s(0.22f))
                lineTo(s(0.34f), s(0.50f))
                lineTo(s(0.62f), s(0.78f))
            }
            drawPath(p, c, style = Stroke(width = s(0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    )

    val ChevronRight = ToraIconSpec(
        id = "chevron_right",
        label = "다음",
        drawSecondary = {},
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.38f), s(0.22f))
                lineTo(s(0.66f), s(0.50f))
                lineTo(s(0.38f), s(0.78f))
            }
            drawPath(p, c, style = Stroke(width = s(0.095f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    )

    val Close = ToraIconSpec(
        id = "close",
        label = "닫기",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.40f))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.34f), s(0.34f)), Offset(s(0.66f), s(0.66f)), s(0.09f), StrokeCap.Round)
            drawLine(c, Offset(s(0.66f), s(0.34f)), Offset(s(0.34f), s(0.66f)), s(0.09f), StrokeCap.Round)
        }
    )

    val Download = ToraIconSpec(
        id = "download",
        label = "내보내기",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.14f), s(0.60f)), Size(s(0.72f), s(0.26f)), CornerRadius(s(0.09f), s(0.09f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.50f), s(0.14f)), Offset(s(0.50f), s(0.60f)), s(0.09f), StrokeCap.Round)
            val p = Path().apply {
                moveTo(s(0.30f), s(0.44f))
                lineTo(s(0.50f), s(0.64f))
                lineTo(s(0.70f), s(0.44f))
            }
            drawPath(p, c, style = Stroke(width = s(0.09f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    )

    val Backup = ToraIconSpec(
        id = "backup",
        label = "백업",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.16f), s(0.16f)), Size(s(0.68f), s(0.68f)), CornerRadius(s(0.15f), s(0.15f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.30f), s(0.16f)), Size(s(0.40f), s(0.24f)), CornerRadius(s(0.05f), s(0.05f)))
            drawRoundRect(c, Offset(s(0.28f), s(0.54f)), Size(s(0.44f), s(0.30f)), CornerRadius(s(0.07f), s(0.07f)))
        }
    )

    val Widget = ToraIconSpec(
        id = "widget",
        label = "위젯",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.12f), s(0.12f)), Size(s(0.34f), s(0.34f)), CornerRadius(s(0.08f), s(0.08f)))
            drawRoundRect(c, Offset(s(0.54f), s(0.54f)), Size(s(0.34f), s(0.34f)), CornerRadius(s(0.08f), s(0.08f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.54f), s(0.12f)), Size(s(0.34f), s(0.34f)), CornerRadius(s(0.08f), s(0.08f)))
            drawRoundRect(c, Offset(s(0.12f), s(0.54f)), Size(s(0.34f), s(0.34f)), CornerRadius(s(0.08f), s(0.08f)))
        }
    )

    val Bell = ToraIconSpec(
        id = "bell",
        label = "알림",
        drawSecondary = { c ->
            val p = Path().apply {
                moveTo(s(0.22f), s(0.68f))
                lineTo(s(0.26f), s(0.40f))
                quadraticTo(s(0.28f), s(0.16f), s(0.50f), s(0.16f))
                quadraticTo(s(0.72f), s(0.16f), s(0.74f), s(0.40f))
                lineTo(s(0.78f), s(0.68f))
                close()
            }
            drawPath(p, c)
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.16f), s(0.68f)), Offset(s(0.84f), s(0.68f)), s(0.09f), StrokeCap.Round)
            drawCircle(c, radius = s(0.09f), center = Offset(s(0.50f), s(0.80f)))
        }
    )

    val License = ToraIconSpec(
        id = "license",
        label = "라이선스",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.12f)), Size(s(0.64f), s(0.76f)), CornerRadius(s(0.12f), s(0.12f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.32f), s(0.34f)), Offset(s(0.68f), s(0.34f)), s(0.08f), StrokeCap.Round)
            drawLine(c, Offset(s(0.32f), s(0.50f)), Offset(s(0.68f), s(0.50f)), s(0.08f), StrokeCap.Round)
            drawLine(c, Offset(s(0.32f), s(0.66f)), Offset(s(0.54f), s(0.66f)), s(0.08f), StrokeCap.Round)
        }
    )

    val Edit = ToraIconSpec(
        id = "edit",
        label = "수정",
        drawSecondary = { c ->
            drawLine(c, Offset(s(0.18f), s(0.84f)), Offset(s(0.82f), s(0.84f)), s(0.085f), StrokeCap.Round)
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.24f), s(0.72f))
                lineTo(s(0.28f), s(0.54f))
                lineTo(s(0.66f), s(0.16f))
                lineTo(s(0.82f), s(0.32f))
                lineTo(s(0.44f), s(0.70f))
                close()
            }
            drawPath(p, c)
        }
    )

    val Store = ToraIconSpec(
        id = "store",
        label = "매장",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.40f)), Size(s(0.64f), s(0.44f)), CornerRadius(s(0.08f), s(0.08f)))
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.14f), s(0.40f))
                lineTo(s(0.24f), s(0.18f))
                lineTo(s(0.76f), s(0.18f))
                lineTo(s(0.86f), s(0.40f))
                close()
            }
            drawPath(p, c)
            drawRoundRect(c, Offset(s(0.42f), s(0.56f)), Size(s(0.16f), s(0.28f)), CornerRadius(s(0.04f), s(0.04f)))
        }
    )

    val Coffee = ToraIconSpec(
        id = "coffee",
        label = "카페",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.34f)), Size(s(0.52f), s(0.46f)), CornerRadius(s(0.12f), s(0.12f)))
        },
        drawPrimary = { c ->
            drawLine(c, Offset(s(0.16f), s(0.84f)), Offset(s(0.78f), s(0.84f)), s(0.085f), StrokeCap.Round)
            drawArc(
                color = c,
                startAngle = -90f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(s(0.56f), s(0.40f)),
                size = Size(s(0.26f), s(0.26f)),
                style = Stroke(width = s(0.08f), cap = StrokeCap.Round)
            )
            drawLine(c, Offset(s(0.34f), s(0.16f)), Offset(s(0.34f), s(0.26f)), s(0.07f), StrokeCap.Round)
            drawLine(c, Offset(s(0.52f), s(0.14f)), Offset(s(0.52f), s(0.26f)), s(0.07f), StrokeCap.Round)
        }
    )

    val Briefcase = ToraIconSpec(
        id = "briefcase",
        label = "사무",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.12f), s(0.30f)), Size(s(0.76f), s(0.54f)), CornerRadius(s(0.12f), s(0.12f)))
        },
        drawPrimary = { c ->
            drawRoundRect(
                c,
                Offset(s(0.34f), s(0.16f)),
                Size(s(0.32f), s(0.18f)),
                CornerRadius(s(0.06f), s(0.06f)),
                style = Stroke(width = s(0.08f))
            )
            drawRoundRect(c, Offset(s(0.42f), s(0.50f)), Size(s(0.16f), s(0.12f)), CornerRadius(s(0.04f), s(0.04f)))
        }
    )

    val Delivery = ToraIconSpec(
        id = "delivery",
        label = "배달",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.12f), s(0.24f)), Size(s(0.54f), s(0.48f)), CornerRadius(s(0.08f), s(0.08f)))
        },
        drawPrimary = { c ->
            val cab = Path().apply {
                moveTo(s(0.66f), s(0.38f))
                lineTo(s(0.84f), s(0.38f))
                lineTo(s(0.90f), s(0.54f))
                lineTo(s(0.90f), s(0.72f))
                lineTo(s(0.66f), s(0.72f))
                close()
            }
            drawPath(cab, c)
            drawCircle(c, radius = s(0.10f), center = Offset(s(0.30f), s(0.74f)))
            drawCircle(c, radius = s(0.10f), center = Offset(s(0.74f), s(0.74f)))
        }
    )

    val Star = ToraIconSpec(
        id = "favorites",
        label = "목표",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.40f))
        },
        drawPrimary = { c ->
            val p = Path().apply {
                moveTo(s(0.50f), s(0.20f))
                lineTo(s(0.59f), s(0.39f))
                lineTo(s(0.80f), s(0.42f))
                lineTo(s(0.65f), s(0.57f))
                lineTo(s(0.68f), s(0.77f))
                lineTo(s(0.50f), s(0.67f))
                lineTo(s(0.32f), s(0.77f))
                lineTo(s(0.35f), s(0.57f))
                lineTo(s(0.20f), s(0.42f))
                lineTo(s(0.41f), s(0.39f))
                close()
            }
            drawPath(p, c)
        }
    )

    val Layers = ToraIconSpec(
        id = "layers",
        label = "묶음",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.52f)), Size(s(0.64f), s(0.30f)), CornerRadius(s(0.08f), s(0.08f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.18f)), Size(s(0.64f), s(0.28f)), CornerRadius(s(0.08f), s(0.08f)))
        }
    )

    val Paste = ToraIconSpec(
        id = "paste",
        label = "붙여넣기",
        drawSecondary = { c ->
            drawRoundRect(c, Offset(s(0.18f), s(0.20f)), Size(s(0.64f), s(0.66f)), CornerRadius(s(0.12f), s(0.12f)))
        },
        drawPrimary = { c ->
            drawRoundRect(c, Offset(s(0.34f), s(0.12f)), Size(s(0.32f), s(0.16f)), CornerRadius(s(0.06f), s(0.06f)))
            drawLine(c, Offset(s(0.34f), s(0.48f)), Offset(s(0.66f), s(0.48f)), s(0.075f), StrokeCap.Round)
            drawLine(c, Offset(s(0.34f), s(0.64f)), Offset(s(0.56f), s(0.64f)), s(0.075f), StrokeCap.Round)
        }
    )

    val Moon = ToraIconSpec(
        id = "moon",
        label = "다크",
        drawSecondary = { c ->
            drawCircle(c, radius = s(0.36f))
        },
        drawPrimary = { c ->
            drawCircle(c, radius = s(0.10f), center = Offset(s(0.68f), s(0.30f)))
        }
    )

    val WorkplaceCatalog: List<ToraIconSpec> = listOf(
        Store, Coffee, Briefcase, Delivery, Clock, Wallet, Star, Tag
    )

    fun resolveWorkplace(keyOrLegacy: String): ToraIconSpec = when (keyOrLegacy.lowercase()) {
        "coffee", "cafe", "카페", "☕" -> Coffee
        "delivery", "logistics", "배달", "물류", "🛵", "🚚" -> Delivery
        "office", "briefcase", "사무", "과외", "💼" -> Briefcase
        "store", "mart", "convenience", "편의점", "매장", "🛍", "🏪" -> Store
        "favorites", "star", "목표", "⭐" -> Star
        "wallet", "money", "급여", "💰" -> Wallet
        "clock", "timer", "시간", "⏱" -> Clock
        "tag", "태그", "🏷" -> Tag
        else -> Store
    }
}
