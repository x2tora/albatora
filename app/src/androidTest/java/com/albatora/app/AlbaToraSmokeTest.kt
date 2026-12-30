package com.albatora.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbaToraSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun appLaunchesAndDisplaysCoreHomeUi() {
        waitForAppReadyAndCompleteOnboardingIfShown()

        val navHome = composeRule.activity.getString(R.string.nav_home)
        val actionSettings = composeRule.activity.getString(R.string.action_settings)
        val quickRegister = composeRule.activity.getString(R.string.nav_quick_register)

        composeRule.onNode(hasText(navHome) and hasClickAction()).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(actionSettings).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(quickRegister).assertIsDisplayed()
    }

    @Test
    fun navigatesPrimaryTabsAndOpensSettingsWithoutCrashing() {
        waitForAppReadyAndCompleteOnboardingIfShown()

        val navCalendar = composeRule.activity.getString(R.string.nav_calendar)
        val navRecords = composeRule.activity.getString(R.string.nav_records)
        val titleRecords = composeRule.activity.getString(R.string.title_records)
        val navCalculator = composeRule.activity.getString(R.string.nav_calculator)
        val titleCalculator = composeRule.activity.getString(R.string.title_calculator)
        val actionSettings = composeRule.activity.getString(R.string.action_settings)
        val settingsLanguageLabel = composeRule.activity.getString(R.string.settings_language_label)

        composeRule.onNode(hasText(navCalendar) and hasClickAction()).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasText(navCalendar) and hasClickAction()).assertIsDisplayed()

        composeRule.onNode(hasText(navRecords) and hasClickAction()).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(titleRecords).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText(titleRecords).onFirst().assertIsDisplayed()

        composeRule.onNode(hasText(navCalculator) and hasClickAction()).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(titleCalculator).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText(titleCalculator).onFirst().assertIsDisplayed()

        composeRule.onNodeWithContentDescription(actionSettings).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(settingsLanguageLabel).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(settingsLanguageLabel).assertIsDisplayed()
    }

    @Test
    fun opensQuickRegisterSheetAndLanguageSelectorCleanly() {
        waitForAppReadyAndCompleteOnboardingIfShown()

        val quickRegister = composeRule.activity.getString(R.string.nav_quick_register)
        val actionSettings = composeRule.activity.getString(R.string.action_settings)
        val settingsLanguageLabel = composeRule.activity.getString(R.string.settings_language_label)
        val langKo = composeRule.activity.getString(R.string.settings_lang_ko)
        val langEn = composeRule.activity.getString(R.string.settings_lang_en)

        composeRule.onNodeWithContentDescription(quickRegister).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText("빠른 등록").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("빠른 등록").assertIsDisplayed()

        composeRule.runOnUiThread {
            composeRule.activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription(actionSettings).performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithText(settingsLanguageLabel).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(settingsLanguageLabel).assertIsDisplayed()
        composeRule.onNodeWithText(langKo).assertIsDisplayed()
        composeRule.onNodeWithText(langEn).assertIsDisplayed()
    }

    private fun waitForAppReadyAndCompleteOnboardingIfShown() {
        val actionSettings = composeRule.activity.getString(R.string.action_settings)
        composeRule.waitUntil(timeoutMillis = 8_000L) {
            val hasSettings = composeRule
                .onAllNodesWithContentDescription(actionSettings)
                .fetchSemanticsNodes()
                .isNotEmpty()
            val hasOnboardingNext = composeRule
                .onAllNodesWithText("다음")
                .fetchSemanticsNodes()
                .isNotEmpty()
            hasSettings || hasOnboardingNext
        }

        if (composeRule.onAllNodesWithText("다음").fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText("다음").performClick()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                composeRule.onAllNodesWithText("알바토라 시작하기").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("알바토라 시작하기").performClick()
            composeRule.waitUntil(timeoutMillis = 8_000L) {
                composeRule
                    .onAllNodesWithContentDescription(actionSettings)
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
        }
        composeRule.waitForIdle()
    }
}
