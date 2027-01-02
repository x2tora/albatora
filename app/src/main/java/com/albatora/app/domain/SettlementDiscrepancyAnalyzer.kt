package com.albatora.app.domain

import androidx.compose.runtime.Immutable
import com.albatora.app.model.Job
import com.albatora.app.model.TaxMode
import kotlin.math.abs
import kotlin.math.roundToLong

enum class DiscrepancyCauseKind(val label: String) {
    MISSING_WEEKLY_HOLIDAY("주휴수당 누락 의심"),
    MISSING_ALLOWANCE("야간·연장·휴일 수당 누락 의심"),
    TAX_MODE_MISMATCH("3.3% ↔ 4대보험 세액 차이 의심"),
    PLATFORM_OR_AGENCY_FEE("소개·플랫폼 수수료 차감 의심"),
    MISSING_NON_TAXABLE("비과세 식대·교통비 누락 의심"),
    UNEXPECTED_DEDUCTION("기타 공제·가불·계산 오차")
}

@Immutable
data class DiscrepancyCause(
    val kind: DiscrepancyCauseKind,
    val estimatedAmountWon: Long,
    val explanation: String
)

@Immutable
data class SettlementDiscrepancyReport(
    val title: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val expectedNetPay: Long,
    val actualDepositedWon: Long,
    /** Positive = overpaid, Negative = underpaid. */
    val differenceWon: Long,
    val causes: List<DiscrepancyCause>,
    val summary: String
)

object SettlementDiscrepancyAnalyzer {

    fun analyze(
        title: String,
        expectedSummary: SettlementSummary,
        actualDepositedWon: Long,
        job: Job? = null
    ): SettlementDiscrepancyReport {
        val expectedNet = expectedSummary.totalNetPay
        val diff = actualDepositedWon - expectedNet
        val shortfall = -diff // positive when underpaid
        val causes = mutableListOf<DiscrepancyCause>()

        if (abs(diff) <= 10L) {
            return SettlementDiscrepancyReport(
                title = title,
                periodStartIso = PayrollCalculator.formatDate(expectedSummary.periodStart),
                periodEndIso = PayrollCalculator.formatDate(expectedSummary.periodEnd),
                expectedNetPay = expectedNet,
                actualDepositedWon = actualDepositedWon,
                differenceWon = diff,
                causes = emptyList(),
                summary = if (diff == 0L) "예상 실수령액과 실제 입금액이 정확히 일치합니다." else "10원 이하 반올림 차이로 정상 입금되었습니다."
            )
        }

        if (shortfall > 0L) {
            val wh = expectedSummary.totalWeeklyHolidayPay
            if (wh > 0L && isCloseOrCovers(wh, shortfall)) {
                val afterTaxWh = if (job != null && job.taxMode != TaxMode.NONE) {
                    wh - PayrollCalculator.computeTaxAmount(
                        wh,
                        job.taxMode,
                        job.customTaxRatePercent,
                        job.dailyWorkerIncludeLocalTax,
                        job.insuranceComponents
                    )
                } else {
                    wh
                }
                causes += DiscrepancyCause(
                    kind = DiscrepancyCauseKind.MISSING_WEEKLY_HOLIDAY,
                    estimatedAmountWon = -afterTaxWh,
                    explanation = "주휴수당(${PayrollCalculator.formatWon(wh)})이 입금에서 제외되었을 가능성이 높습니다."
                )
            }

            val allow = expectedSummary.totalAllowancePay
            if (allow > 0L && isCloseOrCovers(allow, shortfall)) {
                causes += DiscrepancyCause(
                    kind = DiscrepancyCauseKind.MISSING_ALLOWANCE,
                    estimatedAmountWon = -allow,
                    explanation = "야간·연장·휴일 가산수당(${PayrollCalculator.formatWon(allow)})이 미반영되었을 수 있습니다."
                )
            }

            val nonTaxable = expectedSummary.totalNonTaxableAllowance
            if (nonTaxable > 0L && isCloseOrCovers(nonTaxable, shortfall)) {
                causes += DiscrepancyCause(
                    kind = DiscrepancyCauseKind.MISSING_NON_TAXABLE,
                    estimatedAmountWon = -nonTaxable,
                    explanation = "비과세 식대·교통비(${PayrollCalculator.formatWon(nonTaxable)}) 지급 누락을 확인해 보세요."
                )
            }
        }

        // Check tax regime mismatch (3.3% vs 4대보험 vs 무공제)
        val gross = expectedSummary.totalGrossPay
        if (gross > 0L) {
            val tax33 = (gross * 0.033).roundToLong()
            val taxIns4 = (gross * (job?.insuranceComponents?.effectiveRate() ?: 0.0972)).roundToLong()
            val recordedTax = expectedSummary.totalTaxAmount
            val deltaToIns4 = recordedTax - taxIns4 // negative when recorded < ins4
            val deltaTo33 = recordedTax - tax33
            val deltaToNone = recordedTax // positive when employer didn't deduct tax

            when {
                abs(diff - deltaToIns4) <= tolerance(abs(deltaToIns4)) && abs(deltaToIns4) >= 500L -> {
                    causes += DiscrepancyCause(
                        kind = DiscrepancyCauseKind.TAX_MODE_MISMATCH,
                        estimatedAmountWon = deltaToIns4,
                        explanation = "앱 설정 대신 4대보험(${PayrollCalculator.formatWon(taxIns4)})으로 공제된 금액과 가깝습니다."
                    )
                }
                abs(diff - deltaTo33) <= tolerance(abs(deltaTo33)) && abs(deltaTo33) >= 500L -> {
                    causes += DiscrepancyCause(
                        kind = DiscrepancyCauseKind.TAX_MODE_MISMATCH,
                        estimatedAmountWon = deltaTo33,
                        explanation = "앱 설정 대신 사업소득 3.3%(${PayrollCalculator.formatWon(tax33)})로 공제된 금액과 가깝습니다."
                    )
                }
                abs(diff - deltaToNone) <= tolerance(abs(deltaToNone)) && deltaToNone >= 500L -> {
                    causes += DiscrepancyCause(
                        kind = DiscrepancyCauseKind.TAX_MODE_MISMATCH,
                        estimatedAmountWon = deltaToNone,
                        explanation = "세금 공제(${PayrollCalculator.formatWon(deltaToNone)}) 없이 지급된 금액과 가깝습니다."
                    )
                }
            }
        }

        if (shortfall > 0L) {
            val recordedFee = expectedSummary.totalAgencyFee
            val est10Fee = (gross * 0.10).roundToLong()
            if (recordedFee == 0L && gross > 0L && abs(shortfall - est10Fee) <= tolerance(est10Fee)) {
                causes += DiscrepancyCause(
                    kind = DiscrepancyCauseKind.PLATFORM_OR_AGENCY_FEE,
                    estimatedAmountWon = -est10Fee,
                    explanation = "소개/플랫폼 수수료 약 10%(${PayrollCalculator.formatWon(est10Fee)})가 차감되었을 수 있습니다."
                )
            } else if (recordedFee > 0L && isCloseOrCovers(recordedFee, shortfall)) {
                causes += DiscrepancyCause(
                    kind = DiscrepancyCauseKind.PLATFORM_OR_AGENCY_FEE,
                    estimatedAmountWon = -recordedFee,
                    explanation = "수수료(${PayrollCalculator.formatWon(recordedFee)}) 이중 차감 또는 비율 차이를 확인하세요."
                )
            }
        }

        if (causes.isEmpty()) {
            causes += DiscrepancyCause(
                kind = DiscrepancyCauseKind.UNEXPECTED_DEDUCTION,
                estimatedAmountWon = diff,
                explanation = if (shortfall > 0L) {
                    "예상액보다 ${PayrollCalculator.formatWon(shortfall)} 적게 입금되었습니다. 급여명세서 공제·근무시간을 대조해 주세요."
                } else {
                    "예상액보다 ${PayrollCalculator.formatWon(diff)} 더 입금되었습니다. 추가 수당·상여 또는 이전 미수금 합산을 확인해 주세요."
                }
            )
        }

        val summary = if (shortfall > 0L) {
            "예상 대비 -${PayrollCalculator.formatWon(shortfall)} 부족 (원인 후보 ${causes.size}건)"
        } else {
            "예상 대비 +${PayrollCalculator.formatWon(diff)} 초과 입금"
        }

        return SettlementDiscrepancyReport(
            title = title,
            periodStartIso = PayrollCalculator.formatDate(expectedSummary.periodStart),
            periodEndIso = PayrollCalculator.formatDate(expectedSummary.periodEnd),
            expectedNetPay = expectedNet,
            actualDepositedWon = actualDepositedWon,
            differenceWon = diff,
            causes = causes,
            summary = summary
        )
    }

    private fun tolerance(amount: Long): Long = maxOf(1_500L, (amount * 0.12).roundToLong())

    private fun isCloseOrCovers(component: Long, shortfall: Long): Boolean {
        val tol = tolerance(component)
        return abs(shortfall - component) <= tol || (component >= shortfall * 0.5 && abs(shortfall - component) <= maxOf(5_000L, (shortfall * 0.25).roundToLong()))
    }
}
