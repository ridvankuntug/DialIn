package com.example.data

import android.content.Context

class SelectionPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "dialin_selection_prefs",
        Context.MODE_PRIVATE
    )

    fun getLastStationId(userId: String, householdId: String): String? {
        if (userId.isBlank() || householdId.isBlank()) return null
        return prefs.getString("last_station_${userId}_$householdId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setLastStationId(userId: String, householdId: String, stationId: String?) {
        if (userId.isBlank() || householdId.isBlank()) return
        prefs.edit().apply {
            if (stationId.isNullOrBlank()) remove("last_station_${userId}_$householdId")
            else putString("last_station_${userId}_$householdId", stationId)
        }.apply()
    }

    fun getLastBeanId(userId: String, householdId: String): String? {
        if (userId.isBlank() || householdId.isBlank()) return null
        return prefs.getString("last_bean_${userId}_$householdId", null)
            ?.takeIf { it.isNotBlank() }
    }

    fun setLastBeanId(userId: String, householdId: String, beanId: String?) {
        if (userId.isBlank() || householdId.isBlank()) return
        prefs.edit().apply {
            if (beanId.isNullOrBlank()) remove("last_bean_${userId}_$householdId")
            else putString("last_bean_${userId}_$householdId", beanId)
        }.apply()
    }
}
