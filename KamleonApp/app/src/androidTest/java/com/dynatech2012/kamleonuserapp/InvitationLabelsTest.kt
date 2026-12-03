package com.dynatech2012.kamleonuserapp

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.dynatech2012.kamleonuserapp.application.AppTheme
import com.dynatech2012.kamleonuserapp.models.InvitationItem
import com.dynatech2012.kamleonuserapp.models.InvitationRecord
import com.dynatech2012.kamleonuserapp.views.InvitationsContent
import com.dynatech2012.kamleonuserapp.views.InvitationsState
import org.junit.Rule
import org.junit.Test

class InvitationLabelsTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val now = 1_800_000_000L

    private fun item(id: String, state: InvitationItem.State) = InvitationItem(
        record = InvitationRecord(
            id = id, email = "", organizationID = "o", centerID = "c", teamID = "t", userType = "",
            userRole = "teamstaff_user", permissions = emptyList(), status = "sent", uiStatus = null,
            dateSent = now, dateAccepted = null, senderID = "s", position = null
        ),
        senderName = "Sample Sender",
        organizationName = "Sample Club",
        centerName = "North Center",
        teamName = "First team",
        state = state,
        unread = false,
        recent = true
    )

    private fun show(vararg items: InvitationItem) = composeRule.setContent {
        AppTheme(useDarkTheme = false) {
            InvitationsContent(
                state = InvitationsState.Loaded(items.toList()),
                busy = emptySet(), agreed = emptySet(), now = now, snackbar = SnackbarHostState(),
                showAll = true, onShowAll = {}, onAgree = { _, _ -> }, onOpenPolicy = {},
                onAccept = {}, onDecline = {}, onDismiss = {}, onRetry = {}
            )
        }
    }

    private fun labelled(text: Int) = composeRule.onAllNodesWithText(context.getString(text))

    @Test
    fun aPendingInvitationIsLabelled() {
        show(item("a", InvitationItem.State.PENDING))
        labelled(R.string.invitation_pending).assertCountEquals(1)
    }

    @Test
    fun answeredAndExpiredOnesAreNotLabelledPending() {
        show(item("a", InvitationItem.State.ACCEPTED), item("b", InvitationItem.State.EXPIRED))
        labelled(R.string.invitation_pending).assertCountEquals(0)
        labelled(R.string.invitation_accepted).assertCountEquals(1)
        labelled(R.string.invitation_expired).assertCountEquals(1)
    }
}
