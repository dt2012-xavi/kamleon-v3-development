package com.dynatech2012.kamleonuserapp.views.settings

import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedCallback
import com.dynatech2012.kamleonuserapp.R
import com.dynatech2012.kamleonuserapp.views.SheetResult
import com.dynatech2012.kamleonuserapp.views.SheetSpec
import com.dynatech2012.kamleonuserapp.views.onKamleonSheetResult
import com.dynatech2012.kamleonuserapp.views.showKamleonSheet
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

/**
 * The close (X) of a Settings form sheet, as on iOS: it closes the sheet, or, when something was typed
 * ([hasChanges]), first asks «Discard changes?». While there is input or a save is running ([busy]) the
 * sheet cannot be dragged, tapped or backed away, so the question cannot be skipped; Back then asks too.
 *
 * Create it as a property and call [install] from onViewCreated.
 */
internal class DiscardGuard(private val sheet: BottomSheetDialogFragment) {
    var hasChanges = false
        set(value) { field = value; update() }
    var busy = false
        set(value) { field = value; update() }

    private val back = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = close()
    }

    fun install() {
        (sheet.dialog as? ComponentDialog)?.onBackPressedDispatcher?.addCallback(sheet.viewLifecycleOwner, back)
        sheet.onKamleonSheetResult(DISCARD_SHEET) { if (it == SheetResult.PRIMARY) sheet.dismissAllowingStateLoss() }
        update()
    }

    fun close() {
        if (busy) return
        if (!hasChanges) {
            sheet.dismiss()
            return
        }
        sheet.childFragmentManager.showKamleonSheet(
            DISCARD_SHEET,
            SheetSpec(
                title = sheet.getString(R.string.settings_discard_title),
                message = sheet.getString(R.string.settings_discard_message),
                primary = sheet.getString(R.string.settings_discard_confirm),
                secondary = sheet.getString(R.string.settings_discard_keep),
                destructive = true,
                dismissible = false
            )
        )
    }

    private fun update() {
        // Not cancelable also means not hideable by dragging (BottomSheetDialog.setCancelable).
        sheet.isCancelable = !(hasChanges || busy)
        back.isEnabled = hasChanges && !busy
    }

    private companion object {
        const val DISCARD_SHEET = "settings_discard"
    }
}
