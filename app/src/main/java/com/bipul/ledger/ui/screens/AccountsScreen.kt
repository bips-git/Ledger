package com.bipul.ledger.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bipul.ledger.Account
import com.bipul.ledger.Db
import com.bipul.ledger.Money
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Store
import com.bipul.ledger.ui.AccountRow
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.accountAccent
import com.bipul.ledger.ui.components.ChoiceChips
import com.bipul.ledger.ui.components.EmptyNote
import com.bipul.ledger.ui.components.GroupSlab
import com.bipul.ledger.ui.components.LedgerLazyScreen
import com.bipul.ledger.ui.components.groupedItems
import kotlin.math.abs

private val NEW = Account(0, "", "Bank", 0)

@Composable
fun AccountsScreen(settings: SettingsState, store: Store, nav: Nav) {
    val accounts = remember(store.version) { store.db.accounts() }
    var editing by remember { mutableStateOf<Account?>(null) }

    LedgerLazyScreen(
        title = "Accounts",
        onBack = nav::back,
        fab = { AddFab({ editing = NEW }, label = "New account") },
    ) {
        if (accounts.isEmpty()) item(key = "empty") { EmptyNote("No accounts yet. Add one to start.") }
        groupedItems(accounts, key = { it.id }) { a, shape ->
            GroupSlab(shape) { AccountRow(settings, a) { editing = a } }
        }
        item(key = "hint") {
            EmptyNote("Net worth is the sum of these balances. An account that has transactions can't be deleted.")
        }
    }

    editing?.let { AccountDialog(it.takeIf { a -> a.id != 0L }, settings, store, onDismiss = { editing = null }) }
}

/** Add ([account] null) or edit an account. Shared with the account's transactions screen. */
@Composable
fun AccountDialog(account: Account?, settings: SettingsState, store: Store, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(account?.name ?: "") }
    var type by remember { mutableStateOf(account?.type ?: "Bank") }
    var opening by remember { mutableStateOf(account?.opening?.takeIf { it != 0L }?.let { Money.plain(abs(it)) } ?: "") }
    var owe by remember { mutableStateOf((account?.opening ?: 0L) < 0) }
    var error by remember { mutableStateOf<String?>(null) }

    fun save() {
        val n = name.trim()
        val open = Money.parseSigned(opening)
        when {
            n.isEmpty() -> error = "Give the account a name."
            open == null || open < 0 -> error = "Enter the opening balance as a plain amount, like 2500 or 2500.50."
            else -> {
                store.write { saveAccount(Account(account?.id ?: 0, n, type, if (owe) -open else open)) }
                onDismiss()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (account == null) "New account" else "Edit account") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = null },
                    label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Text("Type", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ChoiceChips(Db.ACCOUNT_TYPES, type, { it }, { type = it }, accent = { accountAccent(it) })
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = opening,
                    onValueChange = { raw -> opening = raw.filter { it.isDigit() || it == '.' }; error = null },
                    label = { Text("Opening balance") },
                    prefix = { Text(settings.currency) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch) { owe = !owe }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("This is money I owe", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "For a credit card or loan: counts against net worth.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = owe, onCheckedChange = null)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = { TextButton(onClick = ::save) { Text("Save") } },
        dismissButton = {
            Row {
                if (account != null) TextButton(
                    onClick = {
                        if (store.write { deleteAccount(account.id) }) onDismiss()
                        else error = "This account has transactions. Delete them first, or keep the account."
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
