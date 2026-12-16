package com.bipul.ledger.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.bipul.ledger.Category
import com.bipul.ledger.Store
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.categoryAccent
import com.bipul.ledger.ui.categoryIcon
import com.bipul.ledger.ui.components.ChoiceChips
import com.bipul.ledger.ui.components.EmptyNote
import com.bipul.ledger.ui.components.GroupSlab
import com.bipul.ledger.ui.components.LedgerLazyScreen
import com.bipul.ledger.ui.components.LedgerRow
import com.bipul.ledger.ui.components.SectionHeader
import com.bipul.ledger.ui.components.groupedItems

private val KINDS = listOf("expense" to "Expense", "income" to "Income")

@Composable
fun CategoriesScreen(store: Store, nav: Nav) {
    val all = remember(store.version) { store.db.categories() }
    var editing by remember { mutableStateOf<Category?>(null) }

    LedgerLazyScreen(
        title = "Categories",
        onBack = nav::back,
        fab = { AddFab({ editing = Category(0, "", "expense") }, label = "New category") },
    ) {
        for ((kind, label) in KINDS) {
            item(key = "head-$kind") { SectionHeader(label) }
            val list = all.filter { it.kind == kind }
            if (list.isEmpty()) item(key = "none-$kind") { EmptyNote("None yet.") }
            groupedItems(list, key = { it.id }) { c, shape ->
                GroupSlab(shape) {
                    LedgerRow(title = c.name, icon = categoryIcon(c.name), accent = categoryAccent(c.name), onClick = { editing = c })
                }
            }
        }
        item(key = "hint") { EmptyNote("Deleting a category keeps its transactions; they show as Uncategorized.") }
    }

    editing?.let { CategoryDialog(it, store, onDismiss = { editing = null }) }
}

@Composable
private fun CategoryDialog(cat: Category, store: Store, onDismiss: () -> Unit) {
    val isNew = cat.id == 0L
    var name by remember { mutableStateOf(cat.name) }
    var kind by remember { mutableStateOf(cat.kind) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete “${cat.name}”?") },
            text = { Text("Its transactions stay, as Uncategorized. Balances don't change.") },
            confirmButton = {
                TextButton(onClick = { store.write { deleteCategory(cat.id) }; onDismiss() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isNew) "New category" else "Edit category") },
        text = {
            Column {
                OutlinedTextField(
                    value = name, onValueChange = { name = it; error = null },
                    label = { Text("Name") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                // Fixed once created: changing it would mismatch the category's existing transactions.
                ChoiceChips(KINDS, KINDS.first { it.first == kind }, { it.second }, { kind = it.first }, enabled = isNew)
                if (!isNew) Text(
                    "The type can't change once a category exists.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                if (n.isEmpty()) error = "Give the category a name."
                else { store.write { saveCategory(Category(cat.id, n, kind)) }; onDismiss() }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(
                    onClick = { confirmDelete = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text("Delete") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
