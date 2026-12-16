package com.bipul.ledger

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Which base theme to use. Pure black is a separate switch, as in Fixionary. */
enum class ThemeMode(val label: String) {
    System("System default"), Light("Light"), Dark("Dark")
}

/** User settings: observable by Compose, saved in SharedPreferences. */
class SettingsState(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // Version 0.1 stored the theme in lower case ("system"); read either spelling.
    var themeMode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name.equals(prefs.getString("theme", null), ignoreCase = true) } ?: ThemeMode.System
    ); private set
    var amoled by mutableStateOf(prefs.getBoolean("amoled", false)); private set
    var dynamicColor by mutableStateOf(prefs.getBoolean("dynamic", false)); private set
    var currency by mutableStateOf(prefs.getString("currency", "₹") ?: "₹"); private set

    fun updateTheme(v: ThemeMode) { themeMode = v; prefs.edit().putString("theme", v.name).apply() }
    fun updateAmoled(v: Boolean) { amoled = v; prefs.edit().putBoolean("amoled", v).apply() }
    fun updateDynamic(v: Boolean) { dynamicColor = v; prefs.edit().putBoolean("dynamic", v).apply() }
    fun updateCurrency(v: String) { currency = v; prefs.edit().putString("currency", v).apply() }

    fun money(paise: Long) = Money.format(paise, currency)
}
