package com.bipul.ledger.ui.screens

import android.database.SQLException
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.bipul.ledger.Category
import com.bipul.ledger.Dates
import com.bipul.ledger.Money
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Store
import com.bipul.ledger.Txn
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.Route
import com.bipul.ledger.ui.accountAccent
import com.bipul.ledger.ui.categoryAccent
import com.bipul.ledger.ui.components.ChoiceChips
import com.bipul.ledger.ui.components.EmptyNote
import com.bipul.ledger.ui.components.LedgerGroup
import com.bipul.ledger.ui.components.LedgerRow
import com.bipul.ledger.ui.components.LedgerScreen
import com.bipul.ledger.ui.components.SectionHeader
import com.bipul.ledger.ui.components.SectionHeaderWithAction
import com.bipul.ledger.ui.theme.Accents
import com.bipul.ledger.ui.theme.MoneyColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val TYPES = listOf("expense" to "Expense", "income" to "Income", "transfer" to "Transfer")
private val fullDate = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTxnScreen(route: Route.Edit, settings: SettingsState, store: Store, nav: Nav) {
    val existing = remember(route.id) { if (route.id > 0) store.db.txn(route.id) else null }
    if (route.id > 0 && existing == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val accounts = remember(store.version) { store.db.accounts() }
    if (accounts.isEmpty()) {
        LedgerScreen("New transaction", onBack = nav::back) {
            EmptyNote("Add an account first: money always moves in or out of one.")
            TextButton(onClick = { nav.go(Route.Accounts) }) { Text("Add an account") }
        }
        return
    }

    var type by rememberSaveable { mutableStateOf(existing?.type ?: "expense") }
    var amount by rememberSaveable { mutableStateOf(existing?.let { Money.plain(it.amount) } ?: "") }
    var fromId by rememberSaveable {
        mutableLongStateOf(existing?.accountId ?: route.accountId.takeIf { id -> accounts.any { it.id == id } } ?: accounts.first().id)
    }
    var toId by rememberSaveable { mutableStateOf(existing?.toAccountId) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId) }
    var date by rememberSaveable { mutableStateOf(existing?.date ?: LocalDate.now().toString()) }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    // A saved entry whose category was deleted stays "Uncategorized" unless the user picks one.
    val keepUncategorized = existing != null && existing.type == type && existing.categoryId == null && type != "transfer"
    val cats: List<Category> = remember(store.version, type, keepUncategorized) {
        val list = if (type == "transfer") emptyList() else store.db.categories(type)
        if (keepUncategorized) listOf(Category(0, "Uncategorized", type)) + list else list
    }
    LaunchedEffect(type, cats) {
        if (type == "transfer") return@LaunchedEffect
        if (keepUncategorized && categoryId == null) return@LaunchedEffect
        if (cats.none { it.id == categoryId }) {
            categoryId = store.db.lastCategory(type)?.takeIf { id -> cats.any { it.id == id } } ?: cats.firstOrNull()?.id
        }
    }
    LaunchedEffect(type, fromId) {
        if (type == "transfer" && (toId == null || toId == fromId)) toId = accounts.firstOrNull { it.id != fromId }?.id
    }

    fun save() {
        if (saving) return
        val amt = Money.parse(amount) ?: run { error = "Enter an amount above zero, with up to 2 decimals."; return }
        val to = if (type == "transfer") toId else null
        if (type == "transfer" && (to == null || to == fromId)) { error = "Pick two different accounts."; return }
        val cat = if (type == "transfer") null else categoryId?.takeIf { it > 0 }
        saving = true
        try {
            store.write { saveTxn(Txn(existing?.id ?: 0, type, amt, fromId, to, cat, date, note.trim())) }
            nav.back()
        } catch (e: SQLException) {
            saving = false
            error = "Couldn't save: ${e.message}"
        }
    }

    LedgerScreen(
        title = if (existing == null) "New transaction" else "Edit transaction",
        onBack = nav::back,
        actions = {
            if (existing != null) IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Outlined.Delete, contentDescription = "Delete transaction")
            }
        },
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            TYPES.forEachIndexed { i, (key, label) ->
                SegmentedButton(
                    selected = type == key,
                    onClick = { type = key; error = null },
                    shape = SegmentedButtonDefaults.itemShape(i, TYPES.size),
                ) { Text(label) }
            }
        }
        Spacer(Modifier.height(12.dp))
        AmountField(
            value = amount,
            onChange = { amount = it; error = null },
            symbol = settings.currency,
            color = when (type) {
                "income" -> MoneyColors.Income
                "expense" -> MoneyColors.Expense
                else -> MaterialTheme.colorScheme.onSurface
            },
            autoFocus = existing == null,
        )

        SectionHeader(if (type == "transfer") "From" else "Account")
        ChoiceChips(
            options = accounts, selected = accounts.firstOrNull { it.id == fromId }, label = { it.name },
            onSelect = { fromId = it.id; error = null }, accent = { accountAccent(it.type) },
        )
        if (type == "transfer") {
            SectionHeader("To")
            val others = accounts.filter { it.id != fromId }
            if (others.isEmpty()) {
                EmptyNote("Add a second account to move money between accounts.")
                TextButton(onClick = { nav.go(Route.Accounts) }) { Text("Add an account") }
            } else ChoiceChips(
                options = others, selected = others.firstOrNull { it.id == toId }, label = { it.name },
                onSelect = { toId = it.id; error = null }, accent = { accountAccent(it.type) },
            )
        } else {
            SectionHeaderWithAction("Category", "Edit") { nav.go(Route.Categories) }
            ChoiceChips(
                options = cats, selected = cats.firstOrNull { it.id == (categoryId ?: 0L) }, label = { it.name },
                onSelect = { categoryId = it.id }, accent = { categoryAccent(it.name) },
            )
        }

        SectionHeader("Details")
        LedgerGroup(listOf(0, 1)) { row ->
            if (row == 0) LedgerRow(
                title = Dates.label(date),
                subtitle = LocalDate.parse(date).format(fullDate),
                icon = Icons.Outlined.CalendarMonth,
                accent = Accents.Blue,
                onClick = { pickDate = true },
            ) else TextField(
                value = note,
                onValueChange = { note = it },
                placeholder = { Text("Add a note") },
                leadingIcon = { Icon(Icons.AutoMirrored.Outlined.Notes, contentDescription = null) },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }

        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp))
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = ::save, enabled = !saving, modifier = Modifier.fillMaxWidth().height(56.dp)) {
            Text(if (existing == null) "Save" else "Save changes", style = MaterialTheme.typography.labelLarge)
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this transaction?") },
            text = { Text("${settings.money(existing.amount)} · ${Dates.label(existing.date)}. Balances update straight away.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    store.write { deleteTxn(existing.id) }
                    nav.back()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

/** Big amount entry: currency prefix, Manrope display type, coloured by direction. */
@Composable
private fun AmountField(value: String, onChange: (String) -> Unit, symbol: String, color: Color, autoFocus: Boolean) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (autoFocus) focus.requestFocus() }
    TextField(
        value = value,
        // Digits and one decimal point only; a pasted "1,234.50" keeps its digits.
        onValueChange = { raw ->
            val cleaned = raw.filter { it.isDigit() || it == '.' }
            if (cleaned.count { it == '.' } <= 1) onChange(cleaned)
        },
        textStyle = MaterialTheme.typography.displaySmall.copy(color = color),
        prefix = { Text(symbol, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) },
        placeholder = { Text("0", style = MaterialTheme.typography.displaySmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
    )
}
