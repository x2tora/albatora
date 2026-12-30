package com.albatora.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.albatora.app.domain.LiveDashboardSnapshot
import com.albatora.app.domain.LiveShiftSnapshot
import com.albatora.app.domain.PaydayCountdownInfo
import com.albatora.app.domain.PayrollCalculator
import com.albatora.app.domain.ResolvedRecordItem
import com.albatora.app.domain.SettlementSummary
import com.albatora.app.model.AlbaToraDataState
import com.albatora.app.model.AllowanceSettings
import com.albatora.app.model.AppSettings
import com.albatora.app.model.BreakPayType
import com.albatora.app.model.Job
import com.albatora.app.model.JobKind
import com.albatora.app.model.PayType
import com.albatora.app.model.PaymentStatus
import com.albatora.app.model.TangibleItem
import com.albatora.app.model.TaxMode
import com.albatora.app.model.ThemeOption
import com.albatora.app.model.UserPersona
import com.albatora.app.model.WeeklyHolidayRule
import com.albatora.app.model.WishlistGoal
import com.albatora.app.model.WorkRecord
import com.albatora.app.ui.components.AppUpdateDialog
import com.albatora.app.ui.components.AppUpdatePhase
import com.albatora.app.ui.components.AppUpdateUiState
import com.albatora.app.ui.screens.HomeScreen
import com.albatora.app.ui.screens.WorkDetailScreen
import com.albatora.app.ui.theme.AlbaIrisApp
import com.albatora.app.ui.theme.iris.AlbaIris
import com.albatora.app.update.ReleaseApkAsset
import com.albatora.app.update.RemoteReleaseInfo
import com.github.takahirom.roborazzi.RoborazziRule
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class RoborazziGoldenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val roborazziRule = RoborazziRule()

    @Test
    fun home_light() {
        captureHome(
            themeOption = ThemeOption.LIGHT,
            amoledBlack = false,
            filePath = "src/test/screenshots/home_light.png"
        )
    }

    @Test
    fun home_dark() {
        captureHome(
            themeOption = ThemeOption.DARK,
            amoledBlack = false,
            filePath = "src/test/screenshots/home_dark.png"
        )
    }

    @Test
    fun home_amoled() {
        captureHome(
            themeOption = ThemeOption.DARK,
            amoledBlack = true,
            filePath = "src/test/screenshots/home_amoled.png"
        )
    }

    @Test
    fun detail_ticket() {
        val detailItem = sampleDetailItem()
        composeRule.setContent {
            AlbaIrisApp(themeOption = ThemeOption.LIGHT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AlbaIris.colors.canvas)
                ) {
                    WorkDetailScreen(
                        item = detailItem,
                        onBack = {},
                        onEdit = {},
                        onTogglePaid = {},
                        onConfirmVirtual = {},
                        onShowQrDialog = { _, _ -> },
                        onNotify = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/detail_ticket.png")
    }

    @Test
    fun update_dialog_markdown() {
        val release = RemoteReleaseInfo(
            versionName = "4.6.0",
            releaseTitle = "AlbaTora v4.6.0",
            releaseNotes = SAMPLE_MARKDOWN_NOTES,
            htmlUrl = "https://github.com/x2tora/albatora/releases/tag/v4.6.0",
            selectedAsset = ReleaseApkAsset(
                name = "albatora-arm64-v8a-release.apk",
                downloadUrl = "https://example.com/albatora-arm64-v8a-release.apk",
                sizeBytes = 14_680_064L
            ),
            matchedAbiLabel = "arm64-v8a"
        )
        val uiState = AppUpdateUiState(
            currentVersionName = "4.5.0",
            showDialog = true,
            phase = AppUpdatePhase.Available(release)
        )
        composeRule.setContent {
            AlbaIrisApp(themeOption = ThemeOption.LIGHT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AlbaIris.colors.canvas)
                ) {
                    AppUpdateDialog(
                        uiState = uiState,
                        onDismiss = {},
                        onStartDownload = {},
                        onInstallReadyApk = {},
                        onOpenPermissionSettings = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/update_dialog_markdown.png")
    }

    private fun captureHome(
        themeOption: ThemeOption,
        amoledBlack: Boolean,
        filePath: String
    ) {
        val state = sampleHomeState(themeOption = themeOption, amoledBlack = amoledBlack)
        val liveFlow = MutableStateFlow(sampleLiveDashboard())
        val monthSummary = sampleMonthSummary()
        val paydays = samplePaydays()
        val unpaidSummary = sampleUnpaidSummary()

        composeRule.setContent {
            AlbaIrisApp(
                themeOption = themeOption,
                amoledBlack = amoledBlack
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AlbaIris.colors.canvas)
                ) {
                    HomeScreen(
                        state = state,
                        liveDashboardFlow = liveFlow,
                        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
                        monthSummaryOverride = monthSummary,
                        paydaysOverride = paydays,
                        unpaidSummaryOverride = unpaidSummary,
                        onAddRegularJob = {},
                        onEditRegularJob = {},
                        onQuickAddShortTerm = {},
                        onOpenUnpaidRecords = {},
                        onOpenAnalytics = {},
                        onToggleBreak = {},
                        onClockOut = {},
                        onStartStopwatch = { _, _, _, _, _, _, _, _, _, _ -> },
                        onSelectTangibleItem = {},
                        onUpsertTangibleItem = {},
                        onDeleteTangibleItem = {},
                        onUpsertWishlistGoal = {},
                        onDeleteWishlistGoal = {},
                        onArchiveWishlistGoal = { _, _ -> },
                        onDeleteArchivedGoal = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = filePath)
    }

    companion object {
        private val FIXED_ZONE: ZoneId = ZoneId.of("Asia/Seoul")
        private val FIXED_DATE: LocalDate = LocalDate.of(2026, 12, 22)
        private val FIXED_EPOCH_MS: Long = LocalDateTime.of(2026, 12, 22, 14, 30)
            .atZone(FIXED_ZONE)
            .toInstant()
            .toEpochMilli()

        private val SAMPLE_CAFE_JOB = Job(
            id = "job_cafe",
            name = "카페 베르디",
            emoji = "coffee",
            kind = JobKind.REGULAR,
            colorHex = 0xFF6038FFL,
            payType = PayType.HOURLY,
            baseAmount = 11_500L,
            scheduleStartDate = "2026-11-01",
            schedules = emptyList(),
            taxMode = TaxMode.FREELANCE_3_3,
            allowance = AllowanceSettings(nightAllowanceEnabled = true),
            weeklyHoliday = WeeklyHolidayRule(enabled = true),
            paydayDay = 10,
            createdAtMillis = FIXED_EPOCH_MS
        )

        private val SAMPLE_STORE_JOB = Job(
            id = "job_store",
            name = "편의점 야간",
            emoji = "store",
            kind = JobKind.REGULAR,
            colorHex = 0xFF1A8CFFL,
            payType = PayType.HOURLY,
            baseAmount = 10_320L,
            scheduleStartDate = "2026-11-01",
            schedules = emptyList(),
            taxMode = TaxMode.INSURANCE_4,
            allowance = AllowanceSettings(nightAllowanceEnabled = true),
            weeklyHoliday = WeeklyHolidayRule(enabled = false),
            paydayDay = 25,
            createdAtMillis = FIXED_EPOCH_MS
        )

        private val SAMPLE_MARKDOWN_NOTES = """
            ## 주요 변경 사항
            ### 정산 및 성능 개선
            - **실시간 타이머** 안정성 강화 및 `WAL` 모드 최적화
            - `app-arm64-v8a-release.apk` 용량 절감 및 Baseline Profile 적용
              - 콜드 스타트 프레임 드롭 개선
            - 자세한 변경 내역은 [릴리스 노트](https://github.com/x2tora/albatora/releases)에서 확인하세요.
        """.trimIndent()

        private fun sampleHomeState(
            themeOption: ThemeOption,
            amoledBlack: Boolean
        ): AlbaToraDataState {
            // Keep explicit records strictly PAID and in the past so cumulativeEarned and
            // scheduledPendingUnpaid remain deterministic regardless of host date.
            val pastRecords = listOf(
                WorkRecord(
                    id = "rec_hist_1",
                    jobId = SAMPLE_CAFE_JOB.id,
                    title = SAMPLE_CAFE_JOB.name,
                    emoji = "coffee",
                    kind = JobKind.REGULAR,
                    colorHex = SAMPLE_CAFE_JOB.colorHex,
                    date = "2026-11-10",
                    startMinute = 9 * 60,
                    endMinute = 17 * 60,
                    payType = PayType.HOURLY,
                    unitAmount = 11_500L,
                    breakMinutes = 60,
                    breakPayType = BreakPayType.UNPAID,
                    paymentStatus = PaymentStatus.PAID,
                    paidAtDate = "2026-11-11",
                    createdAtMillis = FIXED_EPOCH_MS
                ),
                WorkRecord(
                    id = "rec_hist_2",
                    jobId = SAMPLE_STORE_JOB.id,
                    title = SAMPLE_STORE_JOB.name,
                    emoji = "store",
                    kind = JobKind.REGULAR,
                    colorHex = SAMPLE_STORE_JOB.colorHex,
                    date = "2026-11-14",
                    startMinute = 18 * 60,
                    endMinute = 24 * 60,
                    payType = PayType.HOURLY,
                    unitAmount = 12_000L,
                    breakMinutes = 30,
                    breakPayType = BreakPayType.UNPAID,
                    paymentStatus = PaymentStatus.PAID,
                    paidAtDate = "2026-11-25",
                    createdAtMillis = FIXED_EPOCH_MS
                )
            )
            return AlbaToraDataState(
                jobs = listOf(SAMPLE_CAFE_JOB, SAMPLE_STORE_JOB),
                records = pastRecords,
                tangibleItems = listOf(
                    TangibleItem(
                        id = "tangible_americano",
                        name = "아메리카노",
                        emoji = "coffee",
                        unitPrice = 4_500L,
                        isDefault = true
                    )
                ),
                wishlistGoals = listOf(
                    WishlistGoal(
                        id = "goal_airpods",
                        title = "에어팟 프로 3",
                        emoji = "favorites",
                        targetAmount = 350_000L,
                        createdAtMillis = FIXED_EPOCH_MS
                    )
                ),
                settings = AppSettings(
                    onboardingCompleted = true,
                    userPersona = UserPersona.MULTI_JOB,
                    themeOption = themeOption,
                    amoledBlackEnabled = amoledBlack,
                    selectedTangibleItemId = "tangible_americano"
                ),
                schemaVersion = 2
            )
        }

        private fun sampleLiveDashboard(): LiveDashboardSnapshot {
            val shift = LiveShiftSnapshot(
                runtimeKey = "sw_golden_1",
                isManualStopwatch = true,
                stopwatchId = "sw_golden_1",
                jobId = SAMPLE_CAFE_JOB.id,
                title = SAMPLE_CAFE_JOB.name,
                emoji = "coffee",
                kind = JobKind.REGULAR,
                colorHex = SAMPLE_CAFE_JOB.colorHex,
                startEpochMillis = FIXED_EPOCH_MS - 7_560_000L,
                plannedEndEpochMillis = FIXED_EPOCH_MS + 6_840_000L,
                liveEarnedWon = 24_600.0,
                perSecondRateWon = 3.19,
                perMinuteRateWon = 191.67,
                progressFraction = 0.62f,
                remainingMillis = 6_840_000L,
                elapsedWorkMillis = 7_560_000L,
                isPaused = false,
                isManualPaused = false,
                pauseReason = null,
                isBoostActive = true,
                boostMultiplier = 1.5,
                boostReasons = listOf("야간"),
                payType = PayType.HOURLY,
                unitAmount = 11_500L
            )
            return LiveDashboardSnapshot(
                activeShifts = listOf(shift),
                totalEarnedWon = shift.liveEarnedWon,
                totalPerSecondRateWon = shift.perSecondRateWon,
                totalPerMinuteRateWon = shift.perMinuteRateWon,
                anyBoostActive = true,
                maxBoostMultiplier = 1.5
            )
        }

        private fun sampleMonthSummary(): SettlementSummary = SettlementSummary(
            periodStart = LocalDate.of(2026, 12, 1),
            periodEnd = LocalDate.of(2026, 12, 31),
            totalWorkMinutes = 4_320,
            shiftCount = 12,
            totalBasePay = 828_000L,
            totalAllowancePay = 64_000L,
            totalWeeklyHolidayPay = 120_000L,
            totalSiteBonus = 20_000L,
            totalGrossPay = 1_032_000L,
            totalAgencyFee = 0L,
            totalTaxAmount = 34_056L,
            totalExpenses = 0L,
            totalNetPay = 997_944L,
            unpaidAmount = 120_000L,
            unpaidCount = 1,
            items = emptyList(),
            weeklyHolidayBreakdown = emptyList()
        )

        private fun samplePaydays(): List<PaydayCountdownInfo> = listOf(
            PaydayCountdownInfo(
                jobId = SAMPLE_CAFE_JOB.id,
                jobName = SAMPLE_CAFE_JOB.name,
                colorHex = SAMPLE_CAFE_JOB.colorHex,
                nominalPayday = LocalDate.of(2026, 12, 27),
                adjustedPayday = LocalDate.of(2026, 12, 24),
                dDay = 2L,
                wasAdjusted = true,
                estimatedPeriodNetPay = 640_000L
            ),
            PaydayCountdownInfo(
                jobId = SAMPLE_STORE_JOB.id,
                jobName = SAMPLE_STORE_JOB.name,
                colorHex = SAMPLE_STORE_JOB.colorHex,
                nominalPayday = LocalDate.of(2027, 1, 10),
                adjustedPayday = LocalDate.of(2027, 1, 8),
                dDay = 17L,
                wasAdjusted = true,
                estimatedPeriodNetPay = 357_944L
            )
        )

        private fun sampleUnpaidSummary(): Pair<Long, List<ResolvedRecordItem>> {
            val rec = WorkRecord(
                id = "rec_unpaid_1",
                jobId = null,
                title = "단기 행사 스태프",
                emoji = "store",
                kind = JobKind.SHORT_TERM,
                date = "2026-12-19",
                startMinute = 9 * 60,
                endMinute = 18 * 60,
                payType = PayType.DAILY,
                unitAmount = 120_000L,
                paymentStatus = PaymentStatus.UNPAID,
                createdAtMillis = FIXED_EPOCH_MS
            )
            return 120_000L to listOf(
                ResolvedRecordItem(
                    record = rec,
                    job = null,
                    isVirtualSchedule = false,
                    breakdown = PayrollCalculator.calculateShiftFinancials(rec)
                )
            )
        }

        private fun sampleDetailItem(): ResolvedRecordItem {
            val rec = WorkRecord(
                id = "rec_detail_golden",
                jobId = SAMPLE_CAFE_JOB.id,
                title = "카페 베르디 주말 대타",
                emoji = "coffee",
                kind = JobKind.REGULAR,
                colorHex = SAMPLE_CAFE_JOB.colorHex,
                date = FIXED_DATE.minusDays(2).toString(),
                startMinute = 18 * 60,
                endMinute = 24 * 60,
                payType = PayType.HOURLY,
                unitAmount = 11_500L,
                breakMinutes = 30,
                breakPayType = BreakPayType.UNPAID,
                siteBonus = 15_000L,
                taxMode = TaxMode.FREELANCE_3_3,
                allowance = AllowanceSettings(nightAllowanceEnabled = true),
                paymentStatus = PaymentStatus.PAID,
                paidAtDate = FIXED_DATE.minusDays(1).toString(),
                tags = listOf("대타", "주말", "야간"),
                memo = "오픈 마감 인수인계 완료. 원두 재고 확인 및 POS 마감 정산 기록.",
                createdAtMillis = FIXED_EPOCH_MS
            )
            return ResolvedRecordItem(
                record = rec,
                job = SAMPLE_CAFE_JOB,
                isVirtualSchedule = false,
                breakdown = PayrollCalculator.calculateShiftFinancials(rec)
            )
        }
    }
}
