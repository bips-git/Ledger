package com.bipul.ledger.ui.screens

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.bipul.ledger.SettingsState
import com.bipul.ledger.ThemeMode
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.Route
import com.bipul.ledger.ui.components.LedgerGroup
import com.bipul.ledger.ui.components.LedgerRow
import com.bipul.ledger.ui.components.LedgerScreen
import com.bipul.ledger.ui.components.SectionHeader
import com.bipul.ledger.ui.theme.Accents

private val CURRENCIES = listOf("₹", "Rs", "$", "€", "£", "¥")

@Composable
fun SettingsScreen(settings: SettingsState, nav: Nav) {
    var pickCurrency by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }

    LedgerScreen(title = "Settings", onBack = nav::back) {
        SectionHeader("Theme")
        LedgerGroup(ThemeMode.entries) { mode ->
            LedgerRow(
                title = mode.label,
                icon = Icons.Outlined.DarkMode,
                accent = Accents.Violet,
                onClick = { settings.updateTheme(mode) },
                trailing = { RadioButton(selected = settings.themeMode == mode, onClick = null) },
            )
        }

        SectionHeader("Appearance")
        val options = buildList {
            add(0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(1)
        }
        LedgerGroup(options) { i ->
            if (i == 0) LedgerRow(
                title = "Pure black",
                subtitle = "True black backgrounds in dark theme",
                icon = Icons.Outlined.Contrast,
                accent = Accents.Blue,
                onClick = { settings.updateAmoled(!settings.amoled) },
                trailing = { Switch(checked = settings.amoled, onCheckedChange = null) },
            ) else LedgerRow(
                title = "Wallpaper colours",
                subtitle = "Use your phone's Material You colours",
                icon = Icons.Outlined.Palette,
                accent = Accents.Rose,
                onClick = { settings.updateDynamic(!settings.dynamicColor) },
                trailing = { Switch(checked = settings.dynamicColor, onCheckedChange = null) },
            )
        }

        SectionHeader("Money")
        LedgerGroup(listOf(0, 1, 2)) { i ->
            when (i) {
                0 -> LedgerRow(
                    title = "Currency symbol",
                    subtitle = "Amounts look like ${settings.money(123456789)}",
                    icon = Icons.Outlined.Payments,
                    accent = Accents.Green,
                    onClick = { pickCurrency = true },
                )
                1 -> LedgerRow(
                    title = "Accounts", subtitle = "Cash, bank, cards and wallets",
                    icon = Icons.Outlined.AccountBalance, accent = Accents.Blue,
                    onClick = { nav.go(Route.Accounts) },
                )
                else -> LedgerRow(
                    title = "Categories", subtitle = "What you spend on and earn from",
                    icon = Icons.Outlined.Category, accent = Accents.Amber,
                    onClick = { nav.go(Route.Categories) },
                )
            }
        }

        SectionHeader("About")
        LedgerGroup(listOf(0)) {
            LedgerRow(
                title = "Ledger $version",
                subtitle = "Everything stays on this phone: no internet access, no permissions, no tracking.",
                icon = Icons.Outlined.Info,
                accent = Accents.Teal,
            )
        }
    }

    if (pickCurrency) CurrencyDialog(settings.currency, onPick = { settings.updateCurrency(it); pickCurrency = false }) {
        pickCurrency = false
    }
}

@Composable
private fun CurrencyDialog(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var custom by remember { mutableStateOf(if (current in CURRENCIES) "" else current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Currency symbol") },
        text = {
            Column {
                CURRENCIES.forEach { c ->
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onPick(c) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = c == current, onClick = null)
                        Text(c, modifier = Modifier.padding(start = 12.dp))
                    }
                }
                OutlinedTextField(
                    value = custom,
                    onValueChange = { custom = it.take(4) },
                    label = { Text("Other") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { if (custom.isNotBlank()) onPick(custom.trim()) else onDismiss() }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
