package com.albatora.app.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

const val DEFAULT_2026_MIN_WAGE = 10320L

@Serializable
enum class ThemeOption(val label: String) {
    SYSTEM("시스템 설정"),
    LIGHT("라이트 모드"),
    DARK("다크 모드")
}

@Serializable
enum class WidgetThemeStyle(val label: String, val description: String) {
    AUTO("시스템 자동", "시스템 다크/라이트 모드에 맞춰 자동 전환"),
    LIGHT("밝은 카드", "낮·밤 관계없이 깔끔한 화이트 톤 유지"),
    DARK("어두운 카드", "낮·밤 관계없이 깊은 다크 톤 유지"),
    GLASS("글래스 반투명", "홈 화면 배경화면에 부드럽게 어우러지는 반투명")
}

@Serializable
enum class WidgetOpacity(val label: String, val percent: Int) {
    SOLID("100%", 100),
    HIGH("80%", 80),
    MEDIUM("55%", 55),
    LOW("35%", 35)
}

@Immutable
@Serializable
data class WidgetConfig(
    val themeStyle: WidgetThemeStyle = WidgetThemeStyle.AUTO,
    val opacity: WidgetOpacity = WidgetOpacity.HIGH,
    val useAppAccent: Boolean = true,
    val customAccentHex: Long = 0xFF6038FF,
    val showTangibleConversion: Boolean = true,
    val showQuickActions: Boolean = true,
    val weeklyHidePastDays: Boolean = true,
    val showMonthlyUnpaidBadge: Boolean = true,
    val defaultQuickJobId: String? = null
)

@Serializable
enum class JobKind(val label: String) {
    REGULAR("고정 근무"),
    SHORT_TERM("단기 근무")
}

@Serializable
enum class PayType(val label: String) {
    HOURLY("시급"),
    DAILY("일당"),
    PER_TASK("건당")
}

@Serializable
enum class TaxMode(val label: String, val shortLabel: String) {
    NONE("무공제 (0%)", "무공제"),
    FREELANCE_3_3("사업소득 3.3%", "3.3%"),
    INSURANCE_4("4대보험 (9.72%)", "4대보험"),
    DAILY_WORKER("일용근로소득 원천징수 (일 15만 비과세 후 2.97%)", "일용직 원천징수"),
    CUSTOM("직접 입력 (%)", "직접입력")
}

@Immutable
@Serializable
data class FourMajorInsuranceSelection(
    val nationalPension: Boolean = true,
    val healthInsurance: Boolean = true,
    val longTermCare: Boolean = true,
    val employmentInsurance: Boolean = true
) {
    /**
     * 2026 statutory employee shares totaling 9.72%:
     * 국민연금 4.75% + 건강보험 3.595% + 장기요양 0.475% + 고용보험 0.90% = 9.72%.
     */
    fun effectiveRate(): Double {
        var sum = 0.0
        if (nationalPension) sum += 0.0475
        if (healthInsurance) {
            sum += 0.03595
            if (longTermCare) sum += 0.00475
        }
        if (employmentInsurance) sum += 0.009
        return sum
    }

    fun effectivePercentLabel(): String {
        val pct = effectiveRate() * 100.0
        return String.format(java.util.Locale.US, "%.2f%%", pct)
    }
}

@Serializable
enum class BreakPayType(val label: String) {
    UNPAID("무급 휴게"),
    PAID("유급 휴게")
}

@Serializable
enum class FeeType(val label: String) {
    PERCENT("%"),
    FIXED("원")
}

@Serializable
enum class PaymentStatus(val label: String, val badgeEmoji: String) {
    UNPAID("입금 대기", "\uD83D\uDD34"),
    PAID("입금 완료", "\uD83D\uDFE2")
}

@Serializable
enum class ShiftStatus(val label: String) {
    NORMAL("정상 근무"),
    OVERTIME("연장 근무"),
    SUBSTITUTE("대타 근무"),
    EARLY_LEAVE("조퇴"),
    ABSENT("결근")
}

@Serializable
enum class SettlementPeriodMode(val label: String) {
    FIRST_TO_END("전월 1일 ~ 말일"),
    PREV_N_PLUS_1_TO_N("전월 N+1일 ~ 당월 N일"),
    CUSTOM_RANGE("사용자 직접 기준일 설정")
}

@Serializable
enum class PaydayHolidayRule(val label: String) {
    PREV_BUSINESS_DAY("전 평일 (앞당겨 지급)"),
    NEXT_BUSINESS_DAY("다음 평일 (미뤄서 지급)"),
    EXACT_DAY("당일 그대로")
}

@Immutable
@Serializable
data class WageRevision(
    val effectiveFromDate: String, // yyyy-MM-dd
    val hourlyOrBaseAmount: Long
)

@Immutable
@Serializable
data class ScheduleSlot(
    val dayOfWeek: Int, // 1 = Mon .. 7 = Sun (java.time.DayOfWeek.value)
    val startMinute: Int, // 0..1439
    val endMinute: Int,   // can be > startMinute or < startMinute if overnight, normalized in minutes (0..1439)
    val autoRecommendBreak: Boolean = true,
    val breakMinutes: Int = 0,
    val breakPayType: BreakPayType = BreakPayType.UNPAID,
    val fixedBreakStartMinute: Int? = null,
    val fixedBreakEndMinute: Int? = null
)

@Immutable
@Serializable
data class AllowanceSettings(
    val nightAllowanceEnabled: Boolean = false,    // 22:00~06:00 -> 1.5x
    val overtimeAllowanceEnabled: Boolean = false, // >8h/day or partial overtimeMinutes -> 1.5x
    val holidayAllowanceEnabled: Boolean = false,  // public holiday / weekend -> 1.5x
    val holidayIncludesWeekends: Boolean = true
)

@Immutable
@Serializable
data class WeeklyHolidayRule(
    val enabled: Boolean = true,                     // 주 15h 이상 자동 계산 (40h 캡)
    val excludeOnAbsenceOrEarlyLeave: Boolean = true, // 결근 시 해당 주 주휴수당 제외 (조퇴는 유지)
    val forceIncludeUnder15h: Boolean = false         // 주 15시간 미만 강제 포함
)

@Immutable
@Serializable
data class Job(
    val id: String,
    val name: String,
    val emoji: String = "",
    val kind: JobKind = JobKind.REGULAR,
    val colorHex: Long = 0xFF3482FF,
    val payType: PayType = PayType.HOURLY,
    val baseAmount: Long = DEFAULT_2026_MIN_WAGE,
    val wageHistory: List<WageRevision> = emptyList(),
    val scheduleStartDate: String = "", // yyyy-MM-dd
    val schedules: List<ScheduleSlot> = emptyList(),
    val taxMode: TaxMode = TaxMode.NONE,
    val customTaxRatePercent: Double = 0.0,
    val dailyWorkerIncludeLocalTax: Boolean = true, // true = 2.97%, false = 2.7%
    val insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection(),
    val employerNonTaxableMealPerShift: Long = 0L,
    val employerNonTaxableTransportPerShift: Long = 0L,
    val allowance: AllowanceSettings = AllowanceSettings(),
    val weeklyHoliday: WeeklyHolidayRule = WeeklyHolidayRule(),
    val settlementMode: SettlementPeriodMode = SettlementPeriodMode.FIRST_TO_END,
    val settlementCutoffDay: Int = 25,
    val settlementCustomStartDay: Int = 1,
    val settlementCustomEndDay: Int = 31,
    val settlementPrevMonthCycle: Boolean = true, // true = 전월 구간 -> 이번달 월급날
    val paydayDay: Int = 10, // 1..31 (31 = 말일)
    val paydayHolidayRule: PaydayHolidayRule = PaydayHolidayRule.PREV_BUSINESS_DAY,
    val memo: String = "",
    val isArchived: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
data class WorkRecord(
    val id: String,
    val jobId: String? = null,
    val title: String,
    val emoji: String = "",
    val kind: JobKind = JobKind.REGULAR,
    val colorHex: Long = 0xFF3482FF,
    val date: String, // yyyy-MM-dd
    val startMinute: Int,
    val endMinute: Int, // if <= startMinute, treated as overnight (+24h)
    val overtimeMinutes: Int = 0,
    val lateMinutes: Int = 0,
    val manualPauseMinutes: Int = 0,
    val status: ShiftStatus = ShiftStatus.NORMAL,
    val payType: PayType = PayType.HOURLY,
    val unitAmount: Long = DEFAULT_2026_MIN_WAGE,
    val breakMinutes: Int = 0,
    val breakPayType: BreakPayType = BreakPayType.UNPAID,
    val fixedBreakStartMinute: Int? = null,
    val fixedBreakEndMinute: Int? = null,
    val transportExpense: Long = 0L,
    val mealExpense: Long = 0L,
    val employerNonTaxableAllowance: Long = 0L,
    val siteBonus: Long = 0L,
    val extraDeduction: Long = 0L,
    val agencyFeeValue: Double = 0.0,
    val agencyFeeType: FeeType = FeeType.PERCENT,
    val taxMode: TaxMode = TaxMode.NONE,
    val customTaxRatePercent: Double = 0.0,
    val dailyWorkerIncludeLocalTax: Boolean = true,
    val insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection(),
    val allowance: AllowanceSettings = AllowanceSettings(),
    val forceHolidayPay: Boolean = false,
    val paymentStatus: PaymentStatus = PaymentStatus.PAID,
    val paidAtDate: String? = null,
    val isScheduledOverride: Boolean = false,
    val slotStartMinute: Int? = null,
    val isPinned: Boolean = false,
    val tags: List<String> = emptyList(),
    val memo: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
data class ShortTermTemplate(
    val id: String,
    val name: String,
    val emoji: String = "",
    val colorHex: Long = 0xFF10B981,
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 18 * 60,
    val payType: PayType = PayType.DAILY,
    val unitAmount: Long = 130000L,
    val breakMinutes: Int = 60,
    val breakPayType: BreakPayType = BreakPayType.UNPAID,
    val transportExpense: Long = 0L,
    val mealExpense: Long = 0L,
    val employerNonTaxableAllowance: Long = 0L,
    val siteBonus: Long = 0L,
    val extraDeduction: Long = 0L,
    val agencyFeeValue: Double = 0.0,
    val agencyFeeType: FeeType = FeeType.PERCENT,
    val taxMode: TaxMode = TaxMode.DAILY_WORKER,
    val customTaxRatePercent: Double = 0.0,
    val dailyWorkerIncludeLocalTax: Boolean = true,
    val insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection(),
    val allowance: AllowanceSettings = AllowanceSettings(),
    val memo: String = ""
)

@Immutable
@Serializable
data class ActualSettlementRecord(
    val id: String,
    val jobId: String,
    val periodStartIso: String,
    val periodEndIso: String,
    val expectedNetPay: Long,
    val actualDepositedWon: Long,
    val depositedDateIso: String,
    val memo: String = "",
    val createdAtMillis: Long = 0L
)

@Immutable
@Serializable
data class TangibleItem(
    val id: String,
    val name: String,
    val emoji: String,
    val unitPrice: Long,
    val isDefault: Boolean = false
)

@Immutable
@Serializable
data class WishlistGoal(
    val id: String,
    val title: String,
    val emoji: String,
    val targetAmount: Long,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
data class PauseInterval(
    val startEpochMillis: Long,
    val endEpochMillis: Long
)

@Immutable
@Serializable
data class ActiveStopwatchSession(
    val id: String,
    val jobId: String? = null,
    val title: String,
    val emoji: String = "",
    val kind: JobKind = JobKind.SHORT_TERM,
    val colorHex: Long = 0xFF3482FF,
    val payType: PayType = PayType.HOURLY,
    val unitAmount: Long = DEFAULT_2026_MIN_WAGE,
    val startEpochMillis: Long,
    val plannedEndEpochMillis: Long? = null,
    val isPaused: Boolean = false,
    val pausedAtEpochMillis: Long? = null,
    val accumulatedManualPauseMillis: Long = 0L,
    val pauseIntervals: List<PauseInterval> = emptyList(),
    val unpaidBreakMinutes: Int = 0,
    val breakPayType: BreakPayType = BreakPayType.UNPAID,
    val fixedBreakStartMinute: Int? = null,
    val fixedBreakEndMinute: Int? = null,
    val allowance: AllowanceSettings = AllowanceSettings(),
    val taxMode: TaxMode = TaxMode.NONE,
    val customTaxRatePercent: Double = 0.0,
    val dailyWorkerIncludeLocalTax: Boolean = true,
    val insuranceComponents: FourMajorInsuranceSelection = FourMajorInsuranceSelection(),
    val employerNonTaxableAllowance: Long = 0L,
    val slotStartMinute: Int? = null,
    val transportExpense: Long = 0L,
    val mealExpense: Long = 0L,
    val siteBonus: Long = 0L,
    val extraDeduction: Long = 0L,
    val agencyFeeValue: Double = 0.0,
    val agencyFeeType: FeeType = FeeType.PERCENT
)

@Immutable
@Serializable
data class ScheduledShiftRuntime(
    val key: String, // "${jobId}_${startEpochMillis}"
    val jobId: String,
    val isManualPaused: Boolean = false,
    val manualPausedAtEpochMillis: Long? = null,
    val accumulatedManualPauseMillis: Long = 0L,
    val pauseIntervals: List<PauseInterval> = emptyList(),
    val clockedOutAtEpochMillis: Long? = null
)

@Serializable
enum class UserPersona(
    val label: String,
    val subtitle: String,
    val badge: String
) {
    REGULAR_FOCUSED(
        label = "고정 알바 중심",
        subtitle = "주휴수당 · 월급날 D-Day · 출퇴근 루틴 우선",
        badge = "고정 · 장기"
    ),
    SHORT_TERM_FREELANCE(
        label = "단기 · 일용직 / 프리랜서",
        subtitle = "일당 · 교통/식대 · 일용/3.3% 공제 · 일일 정산 우선",
        badge = "단기 · 일용"
    ),
    MULTI_JOB(
        label = "N잡 · 병행 러너",
        subtitle = "고정 + 단기 통합 · 전체 미수금 한눈에",
        badge = "N잡 · 통합"
    )
}

@Immutable
data class LocalSnapshotMeta(
    val id: Long,
    val createdAtMillis: Long,
    val reason: String,
    val jobCount: Int,
    val recordCount: Int
)

@Immutable
data class BackupDiffSummary(
    val added: Int,
    val updated: Int,
    val unchanged: Int,
    val detailLabel: String
)

@Immutable
@Serializable
data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val userPersona: UserPersona = UserPersona.MULTI_JOB,
    val themeOption: ThemeOption = ThemeOption.SYSTEM,
    val amoledBlackEnabled: Boolean = false,
    val wideDualLayoutEnabled: Boolean = true,
    val ongoingNotificationEnabled: Boolean = true,
    val autoDndEnabled: Boolean = false,
    val preShiftReminderEnabled: Boolean = false,
    val preShiftReminderMinutes: Int = 15,
    val postShiftReminderEnabled: Boolean = false,
    val paydayReminderEnabled: Boolean = false,
    val hasShownBatteryPrompt: Boolean = false,
    val defaultMinWage: Long = DEFAULT_2026_MIN_WAGE,
    val monthlyIncomeGoalWon: Long = 0L,
    val annualIncomeThresholdWon: Long = 12_000_000L,
    val selectedTangibleItemId: String = "tangible_americano",
    val autoBackupTreeUri: String? = null,
    val lastAutoBackupMillis: Long = 0L,
    val widgetConfig: WidgetConfig = WidgetConfig()
)

@Immutable
@Serializable
data class ArchivedGoalAchievement(
    val id: String,
    val title: String,
    val emoji: String = "favorites",
    val targetAmount: Long,
    val achievedAmount: Long,
    val estimatedWorkHours: Double,
    val achievedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
@Serializable
data class AlbaToraDataState(
    val jobs: List<Job> = emptyList(),
    val records: List<WorkRecord> = emptyList(),
    val templates: List<ShortTermTemplate> = emptyList(),
    val tangibleItems: List<TangibleItem> = emptyList(),
    val wishlistGoals: List<WishlistGoal> = emptyList(),
    val archivedGoals: List<ArchivedGoalAchievement> = emptyList(),
    val actualSettlements: List<ActualSettlementRecord> = emptyList(),
    val activeStopwatches: List<ActiveStopwatchSession> = emptyList(),
    val scheduledRuntimes: List<ScheduledShiftRuntime> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val schemaVersion: Int = 1
) {
    companion object {
        fun initialEmptyState(): AlbaToraDataState = AlbaToraDataState(
            jobs = emptyList(),
            records = emptyList(),
            templates = emptyList(),
            tangibleItems = emptyList(),
            wishlistGoals = emptyList(),
            actualSettlements = emptyList(),
            activeStopwatches = emptyList(),
            scheduledRuntimes = emptyList(),
            settings = AppSettings()
        )
    }
}
