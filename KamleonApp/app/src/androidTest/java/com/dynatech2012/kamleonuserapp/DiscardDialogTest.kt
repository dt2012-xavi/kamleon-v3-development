package com.dynatech2012.kamleonuserapp

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.dynatech2012.kamleonuserapp.application.AppTheme
import com.dynatech2012.kamleonuserapp.views.settings.DiscardDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DiscardDialogTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun eachButtonDoesItsOwnThing() {
        var discarded = 0
        var kept = 0
        composeRule.setContent {
            AppTheme(useDarkTheme = false) { DiscardDialog(onDiscard = { discarded++ }, onKeepEditing = { kept++ }) }
        }

        composeRule.onNodeWithTag("settings_discard_keep").performClick()
        composeRule.onNodeWithTag("settings_discard_confirm").performClick()
        composeRule.runOnIdle { assertEquals(1 to 1, discarded to kept) }
    }
}
