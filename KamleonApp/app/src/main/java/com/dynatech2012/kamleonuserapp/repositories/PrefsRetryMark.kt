package com.dynatech2012.kamleonuserapp.repositories

import android.content.Context
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_MEASURES_RETRY_FROM
import com.dynatech2012.kamleonuserapp.utils.SharedPrefUtil

/** The [RetryMark] in the user's preferences, which the logout clears. */
class PrefsRetryMark(private val context: Context) : RetryMark {
    override var retryFrom: Long?
        get() = SharedPrefUtil(context).getString(PREF_MEASURES_RETRY_FROM, null)?.toLongOrNull()
        set(value) = SharedPrefUtil(context).saveString(PREF_MEASURES_RETRY_FROM, value?.toString())
}
