package com.bipul.ledger.ui.screens

import android.database.SQLException
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.bipul.ledger.Account
import com.bipul.ledger.Money
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Store
import com.bipul.ledger.Txn
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.Route
import com.bipul.ledger.ui.TxnRow
import com.bipul.ledger.ui.accountAccent
import com.bipul.ledger.ui.accountIcon
import com.bipul.ledger.ui.components.AccentTile
import com.bipul.ledger.ui.components.DayLabel
import com.bipul.ledger.ui.components.EmptyNote
import com.bipul.ledger.ui.components.GroupSlab
import com.bipul.ledger.ui.components.LedgerLazyScreen
import com.bipul.ledger.ui.components.SwipeToDelete
import com.bipul.ledger.ui.components.groupedItems
import com.bipul.ledger.ui.groupByDay
import com.bipul.ledger.ui.theme.MoneyColors
import kotlinx.coroutines.launch

/** All transactions (searchable), or one account's with its balance on top. Swipe left to delete, with Undo. */
@Composable
fun TransactionsScreen(route: Route.Transactions, settings: SettingsState, store: Store, nav: Nav) {
    val accountId = route.accountId
    val v = store.version
    val account = remember(v) { accountId?.let { id -> store.db.accounts().firstOrNull { it.id == id } } }
    if (accountId != null && account == null) {
        LaunchedEffect(Unit) { nav.back() } // the account was deleted
        return
    }
    val all = remember(v) { store.db.txns(accountId) }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(all, query) { all.filter { it.matches(query) } }
    var editAccount by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val delete: (Txn) -> Unit = { t ->
        store.write { deleteTxn(t.id) }
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar("Transaction deleted", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) {
                try { store.write { restoreTxn(t) } } catch (e: SQLException) { snackbar.showSnackbar("Couldn't restore it") }
            }
        }
    }

    LedgerLazyScreen(
        title = account?.name ?: "Transactions",
        onBack = nav::back,
        actions = {
            if (account != null) IconButton(onClick = { editAccount = true }) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit account")
            }
        },
        fab = { AddFab({ nav.go(Route.Edit(accountId = accountId ?: 0)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) {
        if (account != null) item(key = "balance") { BalanceCard(settings, account) }
        item(key = "search") { SearchField(query, { query = it }, autoFocus = route.search) }
        if (shown.isEmpty()) item(key = "empty") {
            EmptyNote(if (query.isBlank()) "No transactions yet." else "Nothing matches “$query”.")
        }
        groupByDay(shown, accountId).forEach { (label, net, list) ->
            item(key = "day-$label") { DayLabel(label, settings.dayTotal(net)) }
            groupedItems(list, key = { "txn-${it.id}" }) { t, shape ->
                SwipeToDelete(shape, onDelete = { delete(t) }, modifier = Modifier.animateItem()) {
                    GroupSlab(shape) { TxnRow(settings, t, accountId) { nav.go(Route.Edit(id = t.id)) } }
                }
            }
        }
    }

    if (editAccount && account != null) AccountDialog(account, settings, store, onDismiss = { editAccount = false })
}

private fun Txn.matches(q: String): Boolean {
    if (q.isBlank()) return true
    val needle = q.trim().lowercase()
    return listOfNotNull(note, categoryName ?: "uncategorized", accountName, toAccountName, Money.plain(amount), type)
        .any { needle in it.lowercase() }
}

@Composable
private fun BalanceCard(settings: SettingsState, a: Account) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            AccentTile(accountIcon(a.type), accountAccent(a.type))
            Spacer(Modifier.width(16.dp))
            Column {
                Text("${a.type} balance", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    settings.money(a.balance),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (a.balance < 0) MoneyColors.Expense else MaterialTheme.colorScheme.onSurface,
                )
                if (a.opening != 0L) Text(
                    "Opening balance " + settings.money(a.opening),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The search pill, as a live text field. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, autoFocus: Boolean) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    TextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("Search note, category, account, amount") },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) {
                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().height(56.dp).focusRequester(focus),
    )
}
