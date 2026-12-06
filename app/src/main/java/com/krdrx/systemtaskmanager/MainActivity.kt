package com.krdrx.systemtaskmanager

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.krdrx.systemtaskmanager.core.AccentPreset
import com.krdrx.systemtaskmanager.core.ThemeMode
import com.krdrx.systemtaskmanager.ui.navigation.TaskManagerShell
import com.krdrx.systemtaskmanager.ui.theme.SystemTaskManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("stm_settings", Context.MODE_PRIVATE)

        setContent {
            var themeMode by remember {
                val saved = prefs.getString("theme_mode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
                mutableStateOf(ThemeMode.valueOf(saved))
            }
            var accentPreset by remember {
                val saved = prefs.getString("accent_preset", AccentPreset.TURQUOISE.name) ?: AccentPreset.TURQUOISE.name
                mutableStateOf(AccentPreset.valueOf(saved))
            }
            var refreshIntervalMs by remember {
                mutableLongStateOf(prefs.getLong("refresh_interval_ms", 1000L))
            }

            SystemTaskManagerTheme(themeMode = themeMode, accentPreset = accentPreset) {
                TaskManagerShell(
                    themeMode = themeMode,
                    onThemeModeChange = { next ->
                        themeMode = next
                        prefs.edit().putString("theme_mode", next.name).apply()
                    },
                    accentPreset = accentPreset,
                    onAccentPresetChange = { next ->
                        accentPreset = next
                        prefs.edit().putString("accent_preset", next.name).apply()
                    },
                    refreshIntervalMs = refreshIntervalMs,
                    onRefreshIntervalChange = { nextMs ->
                        refreshIntervalMs = nextMs
                        prefs.edit().putLong("refresh_interval_ms", nextMs).apply()
                    }
                )
            }
        }
    }
}
