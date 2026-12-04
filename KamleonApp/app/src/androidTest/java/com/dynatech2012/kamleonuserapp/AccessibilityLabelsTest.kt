package com.dynatech2012.kamleonuserapp

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.dynatech2012.kamleonuserapp.application.AppTheme
import com.dynatech2012.kamleonuserapp.models.InvitationItem
import com.dynatech2012.kamleonuserapp.models.InvitationRecord
import com.dynatech2012.kamleonuserapp.views.InvitationsContent
import com.dynatech2012.kamleonuserapp.views.InvitationsState
import com.ozcanalasalvar.datepicker.compose.datapicker.WheelDataPicker
import com.ozcanalasalvar.datepicker.compose.datepicker.WheelDatePicker
import org.junit.Rule
import org.junit.Test

/** What a screen reader is told where the screen only shows it (wheel positions, dots, link targets). */
class AccessibilityLabelsTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val now = 1_800_000_000L

    private fun named(label: String) = composeRule.onAllNodesWithContentDescription(label)

    @Test
    fun theDateWheelsAreNamed() {
        composeRule.setContent { WheelDatePicker(offset = 1) }
        named("Month").assertCountEquals(1)
        named("Day").assertCountEquals(1)
        named("Year").assertCountEquals(1)
    }

    @Test
    fun theDecimalWheelIsNamed() {
        composeRule.setContent {
            WheelDataPicker(offset = 1, values = listOf("70", "71"), startValue = "70.5", showDecimal = true, valueUnit = "kg")
        }
        named("Decimals").assertCountEquals(1)
    }

    @Test
    fun aWheelWithoutDecimalsNamesNone() {
        composeRule.setContent {
            WheelDataPicker(offset = 1, values = listOf("170", "171"), startValue = "170", valueUnit = "cm")
        }
        named("Decimals").assertCountEquals(0)
    }

    private fun item(unread: Boolean) = InvitationItem(
        record = InvitationRecord(
            id = "a", email = "", organizationID = "o", centerID = "c", teamID = "t", userType = "",
            userRole = "teamstaff_user", permissions = emptyList(), status = "sent", uiStatus = null,
            dateSent = now, dateAccepted = null, senderID = "s", position = null
        ),
        senderName = "Sample Sender",
        organizationName = "Sample Club",
        centerName = "North Center",
        teamName = "First team",
        state = InvitationItem.State.PENDING,
        unread = unread,
        recent = true
    )

    private fun show(item: InvitationItem) = composeRule.setContent {
        AppTheme(useDarkTheme = false) {
            InvitationsContent(
                state = InvitationsState.Loaded(listOf(item)),
                busy = emptySet(), agreed = emptySet(), now = now, snackbar = SnackbarHostState(),
                showAll = true, onShowAll = {}, onAgree = { _, _ -> }, onOpenPolicy = {},
                onAccept = {}, onDecline = {}, onDismiss = {}, onRetry = {}
            )
        }
    }

    @Test
    fun theUnreadDotIsSaid() {
        show(item(unread = true))
        named(context.getString(R.string.invitation_new)).assertCountEquals(1)
    }

    @Test
    fun aReadInvitationIsNotSaidToBeNew() {
        show(item(unread = false))
        named(context.getString(R.string.invitation_new)).assertCountEquals(0)
    }

    @Test
    fun thePrivacyTextSaysItOpensTheLink() {
        show(item(unread = false))
        val link = context.getString(R.string.invitation_privacy_link)
        composeRule.onNodeWithText(context.getString(R.string.invitation_privacy, link)).assert(
            SemanticsMatcher("its click is labelled Open link") {
                it.config.getOrNull(SemanticsActions.OnClick)?.label == context.getString(R.string.open_link)
            }
        )
    }
}
