package com.example.game

import android.content.Context
import android.content.SharedPreferences

class VicePreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("vice_horizon_prefs", Context.MODE_PRIVATE)

    var cash: Int
        get() = prefs.getInt("cash", 1500)
        set(value) = prefs.edit().putInt("cash", value.coerceAtLeast(0)).apply()

    var missionsCompleted: Int
        get() = prefs.getInt("missions_completed", 0)
        set(value) = prefs.edit().putInt("missions_completed", value).apply()

    var unlockedCars: Set<String>
        get() = prefs.getStringSet("unlocked_cars", setOf(VehicleCatalog.SUNSET_GT.id))
            ?.toSet() ?: setOf(VehicleCatalog.SUNSET_GT.id)
        set(value) = prefs.edit().putStringSet("unlocked_cars", value).apply()

    var activeCarId: String
        get() = prefs.getString("active_car_id", VehicleCatalog.SUNSET_GT.id)
            ?: VehicleCatalog.SUNSET_GT.id
        set(value) = prefs.edit().putString("active_car_id", value).apply()

    var activeNeonIndex: Int
        get() = prefs.getInt("active_neon_index", 0)
        set(value) = prefs.edit().putInt("active_neon_index", value).apply()

    var timeOfDay: TimeOfDay
        get() {
            val raw = prefs.getString("time_of_day", TimeOfDay.SUNSET.name)
            return TimeOfDay.entries.firstOrNull { it.name == raw } ?: TimeOfDay.SUNSET
        }
        set(value) = prefs.edit().putString("time_of_day", value.name).apply()

    var muted: Boolean
        get() = prefs.getBoolean("muted", false)
        set(value) = prefs.edit().putBoolean("muted", value).apply()

    var musicOn: Boolean
        get() = prefs.getBoolean("music_on", true)
        set(value) = prefs.edit().putBoolean("music_on", value).apply()
}
