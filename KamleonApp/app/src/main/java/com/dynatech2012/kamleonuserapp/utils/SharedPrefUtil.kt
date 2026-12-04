package com.dynatech2012.kamleonuserapp.utils

import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_PENDING_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_MEASURES_RETRY_FROM
import android.content.Context
import android.content.SharedPreferences
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_ABSENT_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_ABSENT_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_SEEN_AVERAGE_DAYS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_SEEN_AVERAGE_MONTHS
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_ACCEPTED_POLICY
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_DATEFIRESTORE
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_FIRST_LOGIN
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_REALTIMEDAILY
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_REALTIMEMONTHLY
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_USER_EMAIL
import com.dynatech2012.kamleonuserapp.constants.PreferenceConstants.PREF_USER_PASSWORD

class SharedPrefUtil(private val mContext: Context) {
    lateinit var mSharedPreferences: SharedPreferences
    lateinit var mEditor: SharedPreferences.Editor

    /**
     * Save a string into shared preference
     *
     * @param key   The name of the preference to modify
     * @param value The new value for the preference
     */
    fun saveString(key: String?, value: String?) {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        mEditor = mSharedPreferences.edit()
        mEditor.putString(key, value)
        mEditor.apply()
    }

    /**
     * Save a boolean into shared preference
     *
     * @param key   The name of the preference to modify
     * @param value The new value for the preference
     */
    fun saveBoolean(key: String?, value: Boolean) {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        mEditor = mSharedPreferences.edit()
        mEditor.putBoolean(key, value)
        mEditor.apply()
    }

    /**
     * Retrieve a String value from the preferences.
     *
     * @param key The name of the preference to retrieve.
     * @return Returns the preference value if it exists, or null.
     * Throws ClassCastException if there is a preference with this name that is not a String.
     */
    fun getString(key: String?): String? {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getString(key, null)
    }

    /**
     * Retrieve a String value from the preferences.
     *
     * @param key          The name of the preference to retrieve.
     * @param defaultValue Value to return if this preference does not exist.
     * @return Returns the preference value if it exists, or defaultValue.
     * Throws ClassCastException if there is a preference with this name that is not a String.
     */
    fun getString(key: String?, defaultValue: String?): String? {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getString(key, defaultValue)
    }

    /**
     * Retrieve a int value from the preferences.
     *
     * @param key The name of the preference to retrieve.
     * @return Returns the preference value if it exists, or 0.
     * Throws ClassCastException if there is a preference with this name that is not a int.
     */
    fun getInt(key: String?): Int {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getInt(key, 0)
    }

    /**
     * Retrieve a int value from the preferences.
     *
     * @param key The name of the preference to retrieve.
     * @return Returns the preference value if it exists, or 0.
     * Throws ClassCastException if there is a preference with this name that is not a int.
     */
    fun getLong(key: String?): Long {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getLong(key, 0)
    }

    /**
     * Retrieve a int value from the preferences.
     *
     * @param key          The name of the preference to retrieve.
     * @param defaultValue Value to return if this preference does not exist.
     * @return Returns the preference value if it exists, or defaultValue.
     * Throws ClassCastException if there is a preference with this name that is not a int.
     */
    fun getInt(key: String?, defaultValue: Int): Int {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getInt(key, defaultValue)
    }

    /**
     * Retrieve a boolean value from the preferences.
     *
     * @param key The name of the preference to retrieve.
     * @return Returns the preference value if it exists, or false.
     * Throws ClassCastException if there is a preference with this name that is not a boolean.
     */
    fun getBoolean(key: String?): Boolean {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getBoolean(key, false)
    }

    /**
     * Retrieve a boolean value from the preferences.
     *
     * @param key          The name of the preference to retrieve.
     * @param defaultValue Value to return if this preference does not exist.
     * @return Returns the preference value if it exists, or defaultValue.
     * Throws ClassCastException if there is a preference with this name that is not a boolean.
     */
    fun getBoolean(key: String?, defaultValue: Boolean): Boolean {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.getBoolean(key, defaultValue)
    }

    /**
     * Clears the shared preference file
     */
    fun clear() {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        mSharedPreferences.edit().clear().apply()
    }

    fun containsKey(key: String?): Boolean {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        return mSharedPreferences.contains(key)
    }

    fun removeKey(key: String?) {
        mSharedPreferences = mContext.getSharedPreferences(APP_PREFS, Context.MODE_PRIVATE)
        mEditor = mSharedPreferences.edit()
        mEditor.remove(key)
        mEditor.apply()
    }

    fun removeUser() {
        removeKey(PREF_USER_EMAIL)
        removeKey(PREF_USER_PASSWORD)
        removeKey(PREF_DATEFIRESTORE)
        removeKey(PREF_REALTIMEDAILY)
        removeKey(PREF_REALTIMEMONTHLY)
        removeKey(PREF_FIRST_LOGIN)
        removeKey(PREF_ACCEPTED_POLICY)
        removeKey(PREF_MEASURES_RETRY_FROM)
        removeKey(PREF_PENDING_AVERAGE_DAYS)
        removeKey(PREF_PENDING_AVERAGE_MONTHS)
        removeKey(PREF_ABSENT_AVERAGE_DAYS)
        removeKey(PREF_ABSENT_AVERAGE_MONTHS)
        removeKey(PREF_SEEN_AVERAGE_DAYS)
        removeKey(PREF_SEEN_AVERAGE_MONTHS)
    }

    companion object {
        /**
         * Name of the preference file
         */
        private const val APP_PREFS = "application_preferences"
    }
}