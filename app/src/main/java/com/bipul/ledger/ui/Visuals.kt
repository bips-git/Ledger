package com.bipul.ledger.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Sell
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.bipul.ledger.Account
import com.bipul.ledger.Dates
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Txn
import com.bipul.ledger.ui.components.LedgerRow
import com.bipul.ledger.ui.theme.Accents
import com.bipul.ledger.ui.theme.MoneyColors

private val accentCycle = listOf(Accents.Amber, Accents.Blue, Accents.Violet, Accents.Teal, Accents.Rose, Accents.Green)

/** Icon for a category, picked from words in its name; custom categories get a tag. */
fun categoryIcon(name: String?): ImageVector {
    val n = name?.lowercase() ?: return Icons.Outlined.Category
    return when {
        listOf("food", "restaurant", "eat", "dining", "lunch", "dinner").any { it in n } -> Icons.Outlined.Restaurant
        listOf("grocer", "vegetable", "milk").any { it in n } -> Icons.Outlined.LocalGroceryStore
        listOf("transport", "travel", "fuel", "petrol", "bus", "cab", "taxi").any { it in n } -> Icons.Outlined.DirectionsBus
        "shop" in n -> Icons.Outlined.ShoppingBag
        listOf("bill", "recharge", "electric", "utility").any { it in n } -> Icons.Outlined.Receipt
        listOf("rent", "home", "house").any { it in n } -> Icons.Outlined.Home
        listOf("health", "medic", "doctor", "pharma").any { it in n } -> Icons.Outlined.MedicalServices
        listOf("entertain", "movie", "fun").any { it in n } -> Icons.Outlined.Movie
        listOf("salary", "wage", "work", "job").any { it in n } -> Icons.Outlined.Work
        "business" in n -> Icons.Outlined.Storefront
        "gift" in n -> Icons.Outlined.CardGiftcard
        listOf("interest", "saving", "dividend").any { it in n } -> Icons.Outlined.Savings
        n == "other" -> Icons.Outlined.Category
        else -> Icons.Outlined.Sell
    }
}

/** A stable accent per category name, so each category keeps its colour everywhere. */
fun categoryAccent(name: String?): Color =
    if (name == null) Accents.Violet else accentCycle[(name.lowercase().hashCode() and Int.MAX_VALUE) % accentCycle.size]

fun accountIcon(type: String): ImageVector = when (type) {
    "Cash" -> Icons.Outlined.Payments
    "Bank" -> Icons.Outlined.AccountBalance
    "Card" -> Icons.Outlined.CreditCard
    else -> Icons.Outlined.AccountBalanceWallet
}

fun accountAccent(type: String): Color = when (type) {
    "Cash" -> Accents.Green
    "Bank" -> Accents.Blue
    "Card" -> Accents.Rose
    else -> Accents.Amber
}

/**
 * The amount as it moves money: + income, − expense. A transfer is neutral (0) in an overall view;
 * seen from one account it's money out of [accountId] or into it.
 */
fun signedAmount(t: Txn, accountId: Long? = null): Long = when (t.type) {
    "income" -> t.amount
    "expense" -> -t.amount
    else -> when (accountId) {
        null -> 0
        t.accountId -> -t.amount
        else -> t.amount
    }
}

@Composable
fun MoneyText(settings: SettingsState, signed: Long, neutral: Long = 0) {
    Text(
        when {
            signed > 0 -> "+" + settings.money(signed)
            signed < 0 -> settings.money(signed)
            else -> settings.money(neutral)
        },
        style = MaterialTheme.typography.titleMedium,
        color = when {
            signed > 0 -> MoneyColors.Income
            signed < 0 -> MoneyColors.Expense
            else -> MaterialTheme.colorScheme.onSurface
        },
    )
}

@Composable
fun TxnRow(settings: SettingsState, t: Txn, accountId: Long? = null, onClick: () -> Unit) {
    val transfer = t.type == "transfer"
    val where = if (transfer) "${t.accountName} → ${t.toAccountName}" else t.accountName
    LedgerRow(
        title = if (transfer) "Transfer" else t.categoryName ?: "Uncategorized",
        subtitle = if (t.note.isBlank()) where else "$where · ${t.note}",
        icon = if (transfer) Icons.Outlined.SwapHoriz else categoryIcon(t.categoryName),
        accent = if (transfer) Accents.Teal else categoryAccent(t.categoryName),
        onClick = onClick,
        trailing = { MoneyText(settings, signedAmount(t, accountId), neutral = t.amount) },
    )
}

@Composable
fun AccountRow(settings: SettingsState, a: Account, onClick: () -> Unit) {
    LedgerRow(
        title = a.name,
        subtitle = a.type,
        icon = accountIcon(a.type),
        accent = accountAccent(a.type),
        onClick = onClick,
        trailing = {
            Text(
                settings.money(a.balance),
                style = MaterialTheme.typography.titleMedium,
                color = if (a.balance < 0) MoneyColors.Expense else MaterialTheme.colorScheme.onSurface,
            )
        },
    )
}

/** Transactions grouped by day, newest first: (day label, the day's net, rows). */
fun groupByDay(txns: List<Txn>, accountId: Long? = null): List<Triple<String, Long, List<Txn>>> =
    txns.groupBy { it.date }.map { (date, list) -> Triple(Dates.label(date), list.sumOf { signedAmount(it, accountId) }, list) }
