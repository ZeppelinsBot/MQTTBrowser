package com.mbusino.mqttexplorer.data

import android.content.Context

/**
 * Plain (unencrypted) app settings that are not tied to the encrypted connection
 * store. Currently only the optional background-keep-alive toggle (issue #11).
 */
object AppSettings {
    private const val PREFS_NAME = "mqtt_settings"
    private const val KEY_KEEP_ALIVE_BACKGROUND = "keep_alive_in_background"

    fun isKeepAliveInBackground(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_KEEP_ALIVE_BACKGROUND, false)
    }

    fun setKeepAliveInBackground(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_KEEP_ALIVE_BACKGROUND, enabled)
            .apply()
    }
}
