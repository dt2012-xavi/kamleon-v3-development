package com.dynatech2012.kamleonuserapp.views.settings

import android.app.Dialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import com.dynatech2012.kamleonuserapp.R
import com.dynatech2012.kamleonuserapp.views.kamleonBody
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * How a Settings form sheet closes. Without changes it closes at once, however it is asked to: the X,
 * a swipe down, a tap outside or Back. With unsaved changes ([hasChanges]) any of them asks first, with
 * [DiscardDialog] while [asking] is true. While a save is running ([busy]) it cannot be closed.
 *
 * Create it as a property, return [createDialog] from onCreateDialog, call [install] from
 * onViewCreated and compose [DiscardDialog] while [asking].
 */
internal class DiscardGuard(private val sheet: BottomSheetDialogFragment) {
    var hasChanges = false
    var busy = false
        set(value) { field = value; sheet.isCancelable = !value }
    var asking by mutableStateOf(false)
        private set

    /** Swipe, tap outside and Back all end in cancel(): that is where the question goes. */
    fun createDialog(): Dialog = object : BottomSheetDialog(sheet.requireContext(), sheet.theme) {
        override fun cancel() {
            if (!hasChanges || busy) {
                super.cancel()
                return
            }
            asking = true
            // A swipe or a predictive Back has already taken the sheet away: bring it back.
            window?.decorView?.post { behavior.state = BottomSheetBehavior.STATE_EXPANDED }
        }
    }

    fun install() {
        sheet.isCancelable = !busy
    }

    /** The X. */
    fun close() {
        if (busy) return
        if (hasChanges) asking = true else sheet.dismiss()
    }

    fun keepEditing() {
        asking = false
    }

    fun discard() {
        asking = false
        sheet.dismissAllowingStateLoss()
    }
}

/** «Discard changes?», a Material dialog over the sheet. Dismissing it keeps editing. */
@Composable
fun DiscardDialog(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        containerColor = colorResource(R.color.white),
        titleContentColor = colorResource(R.color.kamleon_dark_grey),
        textContentColor = colorResource(R.color.kamleon_secondary_grey_70),
        title = { Text(stringResource(R.string.settings_discard_title)) },
        text = { Text(stringResource(R.string.settings_discard_message), style = kamleonBody()) },
        confirmButton = {
            TextButton(onClick = onDiscard, modifier = Modifier.testTag("settings_discard_confirm")) {
                Text(stringResource(R.string.settings_discard_confirm), color = colorResource(R.color.kmln_red))
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing, modifier = Modifier.testTag("settings_discard_keep")) {
                Text(stringResource(R.string.settings_discard_keep), color = colorResource(R.color.kamleon_dark_grey))
            }
        }
    )
}
