package com.albatora.app.domain

import com.albatora.app.model.PayType
import java.time.LocalDate
import kotlin.math.roundToLong

data class ParsedShiftDraft(
    val title: String? = null,
    val date: LocalDate? = null,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    val payType: PayType? = null,
    val amount: Long? = null,
    val tags: List<String> = emptyList()
)

object ShiftTextParser {

    private val fullDateRegex = Regex("""(\d{4})[./-](\d{1,2})[./-](\d{1,2})""")
    private val shortDateRegex = Regex("""(?<!\d)(0?[1-9]|1[0-2])[/.](0?[1-9]|[12]\d|3[01])(?!\d|\s*만)""")
    private val koreanDateRegex = Regex("""(\d{1,2})\s*월\s*(\d{1,2})\s*일""")
    private val timeRangeRegex = Regex("""(?<!\d)(\d{1,2}):(\d{2})\s*[~\-–—]\s*(\d{1,2}):(\d{2})(?!\d)""")
    private val manWonRegex = Regex("""(\d+(?:\.\d+)?)\s*만\s*원?""")
    private val wonRegex = Regex("""(\d{1,3}(?:,\d{3})+|\d{4,7})\s*원""")
    private val tagRegex = Regex("""#([\p{L}\p{N}_-]+)""")

    private fun resolveYearForMonth(month: Int, today: LocalDate): Int = when {
        today.monthValue == 12 && month == 1 -> today.year + 1
        today.monthValue == 1 && month == 12 -> today.year - 1
        else -> today.year
    }

    fun parse(raw: String, today: LocalDate = LocalDate.now()): ParsedShiftDraft {
        val text = raw.trim()
        if (text.isEmpty()) return ParsedShiftDraft()

        // Date (with Dec -> Jan / Jan -> Dec year rollover)
        val date = when {
            fullDateRegex.containsMatchIn(text) -> {
                val m = fullDateRegex.find(text)!!
                runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
            }
            koreanDateRegex.containsMatchIn(text) -> {
                val m = koreanDateRegex.find(text)!!
                val mo = m.groupValues[1].toInt()
                val dy = m.groupValues[2].toInt()
                val yr = resolveYearForMonth(mo, today)
                runCatching { LocalDate.of(yr, mo, dy) }.getOrNull()
            }
            shortDateRegex.containsMatchIn(text) -> {
                val m = shortDateRegex.find(text)!!
                val mo = m.groupValues[1].toInt()
                val dy = m.groupValues[2].toInt()
                if (mo in 1..12 && dy in 1..31) {
                    val yr = resolveYearForMonth(mo, today)
                    runCatching { LocalDate.of(yr, mo, dy) }.getOrNull()
                } else null
            }
            text.contains("어제") -> today.minusDays(1)
            text.contains("내일") -> today.plusDays(1)
            text.contains("오늘") -> today
            else -> null
        }

        // Time range (accepts 24:00 as end time)
        var startMin: Int? = null
        var endMin: Int? = null
        val tm = timeRangeRegex.find(text)
        if (tm != null) {
            val sh = tm.groupValues[1].toInt()
            val sm = tm.groupValues[2].toInt()
            val eh = tm.groupValues[3].toInt()
            val em = tm.groupValues[4].toInt()
            val validStart = sh in 0..23 && sm in 0..59
            val validEnd = (eh in 0..23 && em in 0..59) || (eh == 24 && em == 0)
            if (validStart && validEnd) {
                startMin = sh * 60 + sm
                endMin = eh * 60 + em
            }
        }

        // Amount & PayType
        var amount: Long? = null
        var payType: PayType? = null
        val explicitHourly = text.contains("시급") || text.contains("/h") || text.contains("시간당")
        val explicitDaily = text.contains("일급") || text.contains("일당")

        val manMatch = manWonRegex.find(text)
        val wonMatch = wonRegex.find(text)
        when {
            manMatch != null -> {
                amount = (manMatch.groupValues[1].toDouble() * 10_000.0).roundToLong()
                payType = if (explicitHourly) PayType.HOURLY else PayType.DAILY
            }
            wonMatch != null -> {
                amount = wonMatch.groupValues[1].replace(",", "").toLongOrNull()
                payType = when {
                    explicitHourly -> PayType.HOURLY
                    explicitDaily -> PayType.DAILY
                    (amount ?: 0L) in 1L..49_999L -> PayType.HOURLY
                    else -> PayType.DAILY
                }
            }
            explicitHourly -> {
                val num = Regex("""시급\s*([\d,]+)""").find(text)?.groupValues?.get(1)?.replace(",", "")?.toLongOrNull()
                if (num != null) {
                    amount = num
                    payType = PayType.HOURLY
                }
            }
        }

        // Tags
        val tags = tagRegex.findAll(text).map { it.groupValues[1] }.distinct().toList()

        // Title heuristic: strip matched tokens and pick first meaningful word/phrase
        var cleaned = text
        fullDateRegex.find(cleaned)?.let { cleaned = cleaned.replace(it.value, " ") }
        koreanDateRegex.find(cleaned)?.let { cleaned = cleaned.replace(it.value, " ") }
        shortDateRegex.find(cleaned)?.let { cleaned = cleaned.replace(it.value, " ") }
        tm?.let { cleaned = cleaned.replace(it.value, " ") }
        manMatch?.let { cleaned = cleaned.replace(it.value, " ") }
        wonMatch?.let { cleaned = cleaned.replace(it.value, " ") }
        tagRegex.findAll(cleaned).forEach { cleaned = cleaned.replace(it.value, " ") }
        cleaned = cleaned
            .replace(Regex("""(시급|일급|일당|오늘|어제|내일|근무|출근|알바|건당|원)"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val title = cleaned.takeIf { it.length in 1..30 && it.any(Char::isLetter) }

        return ParsedShiftDraft(
            title = title,
            date = date,
            startMinute = startMin,
            endMinute = endMin,
            payType = payType,
            amount = amount,
            tags = tags
        )
    }
}
