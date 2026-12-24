package com.albatora.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.irisui.content.IrisIconTile
import dev.irisui.core.IrisIcons
import dev.irisui.core.IrisTheme
import kotlin.math.cos
import kotlin.math.sin

private fun irisVec(
    name: String,
    filled: Boolean = false,
    strokeWidth: Float = 1.85f,
    block: PathBuilder.() -> Unit
): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
    fill = if (filled) SolidColor(Color.Black) else null,
    stroke = SolidColor(Color.Black),
    strokeLineWidth = strokeWidth,
    strokeLineCap = StrokeCap.Round,
    strokeLineJoin = StrokeJoin.Round,
    pathBuilder = block
).build()

private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcTo(r, r, 0f, true, true, cx - r, cy)
    arcTo(r, r, 0f, true, true, cx + r, cy)
    close()
}

private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
    moveTo(l + rad, t)
    lineTo(r - rad, t)
    arcTo(rad, rad, 0f, false, true, r, t + rad)
    lineTo(r, b - rad)
    arcTo(rad, rad, 0f, false, true, r - rad, b)
    lineTo(l + rad, b)
    arcTo(rad, rad, 0f, false, true, l, b - rad)
    lineTo(l, t + rad)
    arcTo(rad, rad, 0f, false, true, l + rad, t)
    close()
}

@Immutable
data class WorkplaceIconSpec(
    val id: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Stroke / filled 24dp ImageVector icons matching IrisIcons visual grammar.
 */
object AlbaIcons {

    val Calendar: ImageVector by lazy {
        irisVec("AlbaCalendar") {
            roundRect(3.5f, 5.5f, 20.5f, 20.5f, 3f)
            moveTo(3.5f, 10f); lineTo(20.5f, 10f)
            moveTo(8f, 3.2f); lineTo(8f, 7f)
            moveTo(16f, 3.2f); lineTo(16f, 7f)
            moveTo(8.5f, 14.5f); lineTo(8.5f, 14.5f)
            moveTo(12f, 14.5f); lineTo(12f, 14.5f)
            moveTo(15.5f, 14.5f); lineTo(15.5f, 14.5f)
        }
    }

    val CalendarFilled: ImageVector by lazy {
        ImageVector.Builder("AlbaCalendarFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                roundRect(3.5f, 5.5f, 20.5f, 20.5f, 3f)
                moveTo(5.5f, 10f); lineTo(18.5f, 10f); lineTo(18.5f, 11.6f); lineTo(5.5f, 11.6f); close()
                circle(9f, 15.2f, 1.15f)
                circle(15f, 15.2f, 1.15f)
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
                moveTo(8f, 3.2f); lineTo(8f, 6.2f)
                moveTo(16f, 3.2f); lineTo(16f, 6.2f)
            }
        }.build()
    }

    val Wallet: ImageVector by lazy {
        irisVec("AlbaWallet") {
            roundRect(3f, 6f, 21f, 19f, 3f)
            moveTo(6.5f, 6f); lineTo(16.5f, 3.8f); lineTo(18f, 6f)
            roundRect(14.5f, 10.5f, 21f, 14.5f, 2f)
        }
    }

    val WalletFilled: ImageVector by lazy {
        ImageVector.Builder("AlbaWalletFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                roundRect(3f, 6f, 21f, 19f, 3f)
                roundRect(14.2f, 10.4f, 20.2f, 14.6f, 2f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(16.8f, 12.5f, 1.1f)
            }
            path(stroke = SolidColor(Color.Black), strokeLineWidth = 1.9f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
                moveTo(6.5f, 6f); lineTo(16.5f, 3.8f)
            }
        }.build()
    }

    val Calculator: ImageVector by lazy {
        irisVec("AlbaCalculator") {
            roundRect(5f, 3f, 19f, 21f, 3f)
            roundRect(8f, 6f, 16f, 10f, 1f)
            moveTo(9f, 13.8f); lineTo(9f, 13.8f)
            moveTo(12f, 13.8f); lineTo(12f, 13.8f)
            moveTo(15f, 13.8f); lineTo(15f, 13.8f)
            moveTo(9f, 17.3f); lineTo(9f, 17.3f)
            moveTo(12f, 17.3f); lineTo(12f, 17.3f)
            moveTo(15f, 17.3f); lineTo(15f, 17.3f)
        }
    }

    val CalculatorFilled: ImageVector by lazy {
        ImageVector.Builder("AlbaCalculatorFilled", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
                roundRect(4.5f, 2.8f, 19.5f, 21.2f, 3.2f)
                roundRect(7.6f, 5.8f, 16.4f, 9.8f, 1.1f)
                circle(8.8f, 13.3f, 1.15f)
                circle(12f, 13.3f, 1.15f)
                circle(15.2f, 13.3f, 1.15f)
                circle(8.8f, 17.1f, 1.15f)
                circle(12f, 17.1f, 1.15f)
                circle(15.2f, 17.1f, 1.15f)
            }
        }.build()
    }

    val Settings: ImageVector by lazy {
        irisVec("AlbaSettings", strokeWidth = 1.8f) {
            circle(12f, 12f, 3.2f)
            circle(12f, 12f, 6.8f)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val c = cos(a).toFloat()
                val s = sin(a).toFloat()
                moveTo(12f + 6.9f * c, 12f + 6.9f * s)
                lineTo(12f + 9.4f * c, 12f + 9.4f * s)
            }
        }
    }

    val ChevronLeft: ImageVector by lazy {
        irisVec("AlbaChevronLeft", strokeWidth = 1.8f) {
            moveTo(15f, 5f); lineTo(8f, 12f); lineTo(15f, 19f)
        }
    }

    val Report: ImageVector by lazy {
        irisVec("AlbaReport") {
            roundRect(3.5f, 4.5f, 20.5f, 19.5f, 3f)
            moveTo(8f, 15.5f); lineTo(8f, 12.5f)
            moveTo(12f, 15.5f); lineTo(12f, 8.5f)
            moveTo(16f, 15.5f); lineTo(16f, 10.5f)
        }
    }

    val Play: ImageVector by lazy {
        irisVec("AlbaPlay", filled = true) {
            moveTo(8f, 6f); lineTo(18.5f, 12f); lineTo(8f, 18f); close()
        }
    }

    val Pause: ImageVector by lazy {
        irisVec("AlbaPause", filled = true) {
            roundRect(6.5f, 5.5f, 10f, 18.5f, 1.2f)
            roundRect(14f, 5.5f, 17.5f, 18.5f, 1.2f)
        }
    }

    val Stop: ImageVector by lazy {
        irisVec("AlbaStop", filled = true) {
            roundRect(6.5f, 6.5f, 17.5f, 17.5f, 2.2f)
        }
    }

    val Copy: ImageVector by lazy {
        irisVec("AlbaCopy") {
            roundRect(9f, 9f, 19.5f, 20.5f, 2.2f)
            moveTo(15f, 9f); lineTo(15f, 5.8f)
            arcTo(2.2f, 2.2f, 0f, false, false, 12.8f, 3.6f)
            lineTo(6.7f, 3.6f)
            arcTo(2.2f, 2.2f, 0f, false, false, 4.5f, 5.8f)
            lineTo(4.5f, 14f)
            arcTo(2.2f, 2.2f, 0f, false, false, 6.7f, 16.2f)
            lineTo(9f, 16.2f)
        }
    }

    val Pin: ImageVector by lazy {
        irisVec("AlbaPin") {
            moveTo(8f, 4.5f); lineTo(16f, 4.5f)
            moveTo(9.5f, 4.5f); lineTo(8.5f, 11f); lineTo(6f, 13.5f); lineTo(18f, 13.5f); lineTo(15.5f, 11f); lineTo(14.5f, 4.5f)
            moveTo(12f, 13.5f); lineTo(12f, 20.5f)
        }
    }

    val Archive: ImageVector by lazy {
        irisVec("AlbaArchive") {
            roundRect(3f, 4.5f, 21f, 9f, 1.8f)
            roundRect(4.5f, 9f, 19.5f, 19.5f, 2.2f)
            moveTo(9.5f, 13.5f); lineTo(14.5f, 13.5f)
        }
    }

    val Share: ImageVector by lazy {
        irisVec("AlbaShare") {
            circle(6.5f, 12f, 2.4f)
            circle(17.5f, 6f, 2.4f)
            circle(17.5f, 18f, 2.4f)
            moveTo(8.6f, 10.8f); lineTo(15.3f, 7.2f)
            moveTo(8.6f, 13.2f); lineTo(15.3f, 16.8f)
        }
    }

    val QrCode: ImageVector by lazy {
        irisVec("AlbaQrCode") {
            roundRect(4f, 4f, 10f, 10f, 1.2f)
            roundRect(14f, 4f, 20f, 10f, 1.2f)
            roundRect(4f, 14f, 10f, 20f, 1.2f)
            roundRect(14.5f, 14.5f, 19.5f, 19.5f, 1f)
        }
    }

    val Edit: ImageVector by lazy {
        irisVec("AlbaEdit") {
            moveTo(4.5f, 19.5f); lineTo(5.8f, 14.5f); lineTo(15.8f, 4.5f); lineTo(19.5f, 8.2f); lineTo(9.5f, 18.2f); close()
            moveTo(13.8f, 6.5f); lineTo(17.5f, 10.2f)
        }
    }

    val Download: ImageVector by lazy {
        irisVec("AlbaDownload") {
            moveTo(12f, 4f); lineTo(12f, 15f)
            moveTo(7.5f, 10.5f); lineTo(12f, 15f); lineTo(16.5f, 10.5f)
            moveTo(4.5f, 17f); lineTo(4.5f, 19f); arcTo(1.5f, 1.5f, 0f, false, false, 6f, 20.5f)
            lineTo(18f, 20.5f); arcTo(1.5f, 1.5f, 0f, false, false, 19.5f, 19f); lineTo(19.5f, 17f)
        }
    }

    val Backup: ImageVector by lazy {
        irisVec("AlbaBackup") {
            roundRect(4f, 4f, 20f, 20f, 3f)
            roundRect(7.5f, 4f, 16.5f, 10f, 1f)
            roundRect(7.5f, 13.5f, 16.5f, 20f, 1f)
        }
    }

    val Widget: ImageVector get() = IrisIcons.Grid

    val License: ImageVector by lazy {
        irisVec("AlbaLicense") {
            roundRect(5f, 3.5f, 19f, 20.5f, 2.5f)
            moveTo(8.5f, 8.5f); lineTo(15.5f, 8.5f)
            moveTo(8.5f, 12.5f); lineTo(15.5f, 12.5f)
            moveTo(8.5f, 16.5f); lineTo(13f, 16.5f)
        }
    }

    val Paste: ImageVector by lazy {
        irisVec("AlbaPaste") {
            roundRect(5f, 5.5f, 19f, 20.5f, 2.5f)
            roundRect(9f, 3.2f, 15f, 7.2f, 1.4f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
            moveTo(8.5f, 15.8f); lineTo(13.5f, 15.8f)
        }
    }

    val Moon: ImageVector by lazy {
        irisVec("AlbaMoon") {
            moveTo(19.2f, 14.4f)
            arcTo(7.4f, 7.4f, 0f, true, true, 9.6f, 4.8f)
            arcTo(5.8f, 5.8f, 0f, false, false, 19.2f, 14.4f)
            close()
        }
    }

    val AlertTriangle: ImageVector by lazy {
        irisVec("AlbaAlertTriangle") {
            moveTo(12f, 4f); lineTo(21f, 19.5f); lineTo(3f, 19.5f); close()
            moveTo(12f, 9.5f); lineTo(12f, 13.8f)
            moveTo(12f, 16.6f); lineTo(12f, 16.6f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        irisVec("AlbaCheckCircle") {
            circle(12f, 12f, 8.5f)
            moveTo(8.2f, 12.3f); lineTo(10.8f, 14.9f); lineTo(16f, 9.5f)
        }
    }

    val Layers: ImageVector by lazy {
        irisVec("AlbaLayers") {
            moveTo(12f, 4f); lineTo(20.5f, 8.8f); lineTo(12f, 13.6f); lineTo(3.5f, 8.8f); close()
            moveTo(3.5f, 13f); lineTo(12f, 17.8f); lineTo(20.5f, 13f)
            moveTo(3.5f, 16.8f); lineTo(12f, 21f); lineTo(20.5f, 16.8f)
        }
    }

    val Tag: ImageVector by lazy {
        irisVec("AlbaTag") {
            moveTo(4f, 4f); lineTo(12.2f, 4f); lineTo(20.5f, 12.3f); lineTo(12.3f, 20.5f); lineTo(4f, 12.2f); close()
            circle(8.4f, 8.4f, 1.3f)
        }
    }

    val Clock: ImageVector get() = IrisIcons.Stopwatch

    val Store: ImageVector by lazy {
        irisVec("AlbaStore") {
            moveTo(4f, 9.5f); lineTo(5.8f, 4.5f); lineTo(18.2f, 4.5f); lineTo(20f, 9.5f); close()
            moveTo(5f, 9.5f); lineTo(5f, 19.5f); lineTo(19f, 19.5f); lineTo(19f, 9.5f)
            moveTo(10f, 19.5f); lineTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 19.5f)
        }
    }

    val Coffee: ImageVector by lazy {
        irisVec("AlbaCoffee") {
            moveTo(4.5f, 9f); lineTo(16f, 9f); lineTo(16f, 15f)
            arcTo(4.5f, 4.5f, 0f, false, true, 11.5f, 19.5f)
            lineTo(9f, 19.5f)
            arcTo(4.5f, 4.5f, 0f, false, true, 4.5f, 15f)
            close()
            moveTo(16f, 10.5f); lineTo(18f, 10.5f)
            arcTo(2.5f, 2.5f, 0f, false, true, 18f, 15.5f); lineTo(16f, 15.5f)
            moveTo(8f, 4.5f); lineTo(8f, 6.5f)
            moveTo(12f, 3.8f); lineTo(12f, 6.5f)
        }
    }

    val Briefcase: ImageVector by lazy {
        irisVec("AlbaBriefcase") {
            roundRect(3.5f, 7.5f, 20.5f, 19.5f, 2.5f)
            moveTo(8.5f, 7.5f); lineTo(8.5f, 5.2f)
            arcTo(1.7f, 1.7f, 0f, false, true, 10.2f, 3.5f)
            lineTo(13.8f, 3.5f)
            arcTo(1.7f, 1.7f, 0f, false, true, 15.5f, 5.2f)
            lineTo(15.5f, 7.5f)
            moveTo(3.5f, 12.5f); lineTo(20.5f, 12.5f)
        }
    }

    val Delivery: ImageVector by lazy {
        irisVec("AlbaDelivery") {
            roundRect(2.5f, 6.5f, 14f, 16.5f, 1.8f)
            moveTo(14f, 9.5f); lineTo(18.5f, 9.5f); lineTo(21f, 13f); lineTo(21f, 16.5f); lineTo(14f, 16.5f)
            circle(7f, 17.5f, 2f)
            circle(17.5f, 17.5f, 2f)
        }
    }

    val WorkplaceCatalog: List<WorkplaceIconSpec> by lazy {
        listOf(
            WorkplaceIconSpec("store", "매장", Store),
            WorkplaceIconSpec("coffee", "카페", Coffee),
            WorkplaceIconSpec("briefcase", "사무", Briefcase),
            WorkplaceIconSpec("delivery", "배달", Delivery),
            WorkplaceIconSpec("clock", "시간", Clock),
            WorkplaceIconSpec("wallet", "급여", Wallet),
            WorkplaceIconSpec("favorites", "목표", IrisIcons.Star),
            WorkplaceIconSpec("tag", "태그", Tag)
        )
    }

    fun resolveWorkplace(keyOrLegacy: String): ImageVector = when (keyOrLegacy.lowercase()) {
        "coffee", "cafe", "카페", "☕" -> Coffee
        "delivery", "logistics", "배달", "물류", "🛵", "🚚" -> Delivery
        "office", "briefcase", "사무", "과외", "💼" -> Briefcase
        "store", "mart", "convenience", "편의점", "매장", "🛍", "🏪" -> Store
        "favorites", "star", "목표", "⭐" -> IrisIcons.Star
        "wallet", "money", "급여", "💰" -> Wallet
        "clock", "timer", "시간", "⏱" -> Clock
        "tag", "태그", "🏷" -> Tag
        else -> Store
    }
}

@Composable
fun AlbaIconTile(
    iconKey: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    IrisIconTile(
        icon = AlbaIcons.resolveWorkplace(iconKey),
        color = accentColor,
        size = size,
        shape = IrisTheme.shapes.small,
        modifier = modifier
    )
}
