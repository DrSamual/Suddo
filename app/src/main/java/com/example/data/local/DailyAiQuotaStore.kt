package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.quotaDataStore by preferencesDataStore(name = "shuddho_ai_quota")

class DailyAiQuotaStore(private val context: Context) {

    private object Keys {
        val QUOTA_DATE = stringPreferencesKey("quota_date")
        val USED_COUNT = intPreferencesKey("daily_ai_used")
    }

    private fun todayKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date())
    }

    val usedTodayFlow: Flow<Int> = context.quotaDataStore.data.map { prefs ->
        val today = todayKey()
        if (prefs[Keys.QUOTA_DATE] == today) {
            prefs[Keys.USED_COUNT] ?: 0
        } else {
            0
        }
    }

    suspend fun getUsedToday(): Int {
        return usedTodayFlow.first()
    }

    /**
     * Checks whether an on-demand AI photo/authenticity call is allowed under the daily limit
     * and increments today's usage count atomically if permitted.
     */
    suspend fun tryConsumeAiCall(limit: Int, isUnlimited: Boolean): Boolean {
        if (isUnlimited) return true
        val today = todayKey()
        var allowed = false
        context.quotaDataStore.edit { prefs ->
            val currentDate = prefs[Keys.QUOTA_DATE]
            val currentCount = if (currentDate == today) (prefs[Keys.USED_COUNT] ?: 0) else 0
            if (currentCount < limit) {
                prefs[Keys.QUOTA_DATE] = today
                prefs[Keys.USED_COUNT] = currentCount + 1
                allowed = true
            } else {
                prefs[Keys.QUOTA_DATE] = today
                prefs[Keys.USED_COUNT] = currentCount
                allowed = false
            }
        }
        return allowed
    }
}
