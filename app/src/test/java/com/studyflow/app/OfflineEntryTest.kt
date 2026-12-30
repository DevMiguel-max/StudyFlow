package com.studyflow.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [35])
class OfflineEntryTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun welcomeToOfflineDashboard() {
        fun click(tag: String) {
            compose.waitUntil(60000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            val node = compose.onNodeWithTag(tag)
            if (!node.isDisplayed()) node.performScrollTo()
            node.assertIsDisplayed().performClick()
            compose.waitForIdle()
        }
        click("chip_age_adult_18_plus")
        click("checkbox_terms_privacy")
        click("button_welcome_continue")
        click("link_continue_offline")
        compose.waitUntil(60000) { compose.onAllNodesWithText("Estudado Hoje").fetchSemanticsNodes().isNotEmpty() }
    }
}
