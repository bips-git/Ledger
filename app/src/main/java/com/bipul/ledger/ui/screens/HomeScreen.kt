package com.bipul.ledger.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Store
import com.bipul.ledger.ui.AccountRow
import com.bipul.ledger.ui.Nav
import com.bipul.ledger.ui.Route
import com.bipul.ledger.ui.TxnRow
import com.bipul.ledger.ui.components.DayLabel
import com.bipul.ledger.ui.components.EmptyNote
import com.bipul.ledger.ui.components.GroupSlab
import com.bipul.ledger.ui.components.LedgerLazyScreen
import com.bipul.ledger.ui.components.NetWorthCard
import com.bipul.ledger.ui.components.SearchPill
import com.bipul.ledger.ui.components.SectionHeaderWithAction
import com.bipul.ledger.ui.components.groupedItems
import com.bipul.ledger.ui.groupByDay
import java.time.YearMonth

private const val RECENT = 15

@Composable
fun AddFab(onClick: () -> Unit, label: String = "Add") {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
        text = { Text(label) },
    )
}

/** Day total as shown next to a day label: signed, or nothing when the day nets to zero. */
fun SettingsState.dayTotal(net: Long): String? = when {
    net > 0 -> "+" + money(net)
    net < 0 -> money(net)
    else -> null
}

@Composable
fun HomeScreen(settings: SettingsState, store: Store, nav: Nav) {
    val v = store.version
    val accounts = remember(v) { store.db.accounts() }
    val month = remember(v) { store.db.monthTotals(YearMonth.now().toString()) }
    val recent = remember(v) { store.db.txns(limit = RECENT) }

    LedgerLazyScreen(
        title = "Ledger",
        actions = {
            IconButton(onClick = { nav.go(Route.Settings) }) {
                Icon(Icons.Outlined.Settings, contentDescription = "Settings")
            }
        },
        fab = { AddFab({ nav.go(Route.Edit()) }) },
    ) {
        item(key = "search") { SearchPill("Search transactions", onClick = { nav.go(Route.Transactions(search = true)) }) }
        item(key = "gap") { Spacer(Modifier.height(14.dp)) }
        item(key = "hero") {
            NetWorthCard(
                netWorth = settings.money(accounts.sumOf { it.balance }),
                symbol = settings.currency,
                monthIn = settings.money(month.first),
                monthOut = settings.money(month.second),
                onClick = { nav.go(Route.Accounts) },
            )
        }

        item(key = "acc-head") { SectionHeaderWithAction("Accounts", "Manage") { nav.go(Route.Accounts) } }
        groupedItems(accounts, key = { "acc-${it.id}" }) { a, shape ->
            GroupSlab(shape) { AccountRow(settings, a) { nav.go(Route.Transactions(accountId = a.id)) } }
        }

        item(key = "recent-head") { SectionHeaderWithAction("Recent", "See all") { nav.go(Route.Transactions()) } }
        if (recent.isEmpty()) {
            item(key = "empty") { EmptyNote("No transactions yet. Tap Add to record your first one.") }
        }
        groupByDay(recent).forEach { (label, net, list) ->
            item(key = "day-$label") { DayLabel(label, settings.dayTotal(net)) }
            groupedItems(list, key = { "txn-${it.id}" }) { t, shape ->
                GroupSlab(shape) { TxnRow(settings, t) { nav.go(Route.Edit(id = t.id)) } }
            }
        }
    }
}
