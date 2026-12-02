package com.example.schedule.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.schedule.data.models.Schedule
import com.example.schedule.features.staff.data.CachedStaffData
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesManager(private val context: Context) {
    
    private val gson = Gson()
    
    companion object {
        private val LAST_GROUP_KEY = stringPreferencesKey("last_group")
        private val LAST_SCHEDULE_KEY = stringPreferencesKey("last_schedule")
        private val SELECTED_SUBGROUP_KEY = intPreferencesKey("selected_subgroup")
        private val QUICK_SWITCH_TWO_SUBGROUPS_KEY = booleanPreferencesKey("quick_switch_two_subgroups")
        private val SHOW_OTHER_SUBGROUP_IN_DETAILS_KEY = booleanPreferencesKey("show_other_subgroup_in_details")
        private val WIDGET_UPDATE_INTERVAL_KEY = longPreferencesKey("widget_update_interval")
        private val LAST_UPDATE_CHECK_KEY = longPreferencesKey("last_update_check_time")
        private val DISMISSED_UPDATE_VERSION_KEY = stringPreferencesKey("dismissed_update_version")
        private val CACHED_STAFF_KEY = stringPreferencesKey("cached_staff_data")
    }
    
    val lastGroup: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[LAST_GROUP_KEY]
        }

    val lastSchedule: Flow<Schedule?> = context.dataStore.data
        .map { preferences ->
            preferences[LAST_SCHEDULE_KEY]?.let { json ->
                try {
                    gson.fromJson(json, Schedule::class.java)
                } catch (e: Exception) {
                    null
                }
            }
        }

    val selectedSubgroup: Flow<Int> = context.dataStore.data
        .map { preferences ->
            preferences[SELECTED_SUBGROUP_KEY] ?: 0
        }

    val quickSwitchOnlyTwoSubgroups: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[QUICK_SWITCH_TWO_SUBGROUPS_KEY] ?: false
        }

    val showOtherSubgroupInDetails: Flow<Boolean> = context.dataStore.data
        .map { preferences ->
            preferences[SHOW_OTHER_SUBGROUP_IN_DETAILS_KEY] ?: false
        }
    
    val widgetUpdateInterval: Flow<Long> = context.dataStore.data
        .map { preferences ->
            preferences[WIDGET_UPDATE_INTERVAL_KEY] ?: 60L
        }

    val lastUpdateCheckTime: Flow<Long> = context.dataStore.data
        .map { preferences ->
            preferences[LAST_UPDATE_CHECK_KEY] ?: 0L
        }

    val dismissedUpdateVersion: Flow<String?> = context.dataStore.data
        .map { preferences ->
            preferences[DISMISSED_UPDATE_VERSION_KEY]
        }

    val cachedStaff: Flow<CachedStaffData?> = context.dataStore.data
        .map { preferences ->
            preferences[CACHED_STAFF_KEY]?.let { json ->
                try {
                    gson.fromJson(json, CachedStaffData::class.java)
                } catch (e: Exception) {
                    null
                }
            }
        }
    
    suspend fun saveLastGroup(group: String) {
        context.dataStore.edit { preferences ->
            preferences[LAST_GROUP_KEY] = group
        }
    }

    suspend fun saveSchedule(schedule: Schedule) {
        context.dataStore.edit { preferences ->
            preferences[LAST_SCHEDULE_KEY] = gson.toJson(schedule)
        }
    }

    suspend fun setSelectedSubgroup(subgroup: Int) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_SUBGROUP_KEY] = subgroup
        }
    }

    suspend fun setQuickSwitchOnlyTwoSubgroups(onlyTwo: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[QUICK_SWITCH_TWO_SUBGROUPS_KEY] = onlyTwo
        }
    }

    suspend fun setShowOtherSubgroupInDetails(show: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SHOW_OTHER_SUBGROUP_IN_DETAILS_KEY] = show
        }
    }
    
    suspend fun setWidgetUpdateInterval(interval: Long) {
        context.dataStore.edit { preferences ->
            preferences[WIDGET_UPDATE_INTERVAL_KEY] = interval
        }
    }

    suspend fun setLastUpdateCheckTime(timestamp: Long) {
        context.dataStore.edit { preferences ->
            preferences[LAST_UPDATE_CHECK_KEY] = timestamp
        }
    }

    suspend fun setDismissedUpdateVersion(version: String?) {
        context.dataStore.edit { preferences ->
            if (version != null) {
                preferences[DISMISSED_UPDATE_VERSION_KEY] = version
            } else {
                preferences.remove(DISMISSED_UPDATE_VERSION_KEY)
            }
        }
    }

    suspend fun saveCachedStaff(data: CachedStaffData) {
        context.dataStore.edit { preferences ->
            preferences[CACHED_STAFF_KEY] = gson.toJson(data)
        }
    }
}
