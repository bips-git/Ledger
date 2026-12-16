package com.bipul.ledger.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.bipul.ledger.SettingsState
import com.bipul.ledger.Store
import com.bipul.ledger.ui.components.rememberMotionAllowed
import com.bipul.ledger.ui.screens.AccountsScreen
import com.bipul.ledger.ui.screens.CategoriesScreen
import com.bipul.ledger.ui.screens.EditTxnScreen
import com.bipul.ledger.ui.screens.HomeScreen
import com.bipul.ledger.ui.screens.SettingsScreen
import com.bipul.ledger.ui.screens.TransactionsScreen

sealed interface Route {
    data object Home : Route
    /** All transactions, or one account's when [accountId] is set. */
    data class Transactions(val accountId: Long? = null, val search: Boolean = false) : Route
    data class Edit(val id: Long = 0, val accountId: Long = 0) : Route
    data object Accounts : Route
    data object Categories : Route
    data object Settings : Route
}

class Nav {
    val stack = mutableStateListOf<Route>(Route.Home)
    var forward by mutableStateOf(true)
        private set

    fun go(r: Route) { forward = true; stack.add(r) }
    fun back() { if (stack.size > 1) { forward = false; stack.removeAt(stack.lastIndex) } }
}

@Composable
fun LedgerApp(settings: SettingsState, store: Store) {
    val nav = remember { Nav() }
    BackHandler(enabled = nav.stack.size > 1) { nav.back() }
    // Each screen keeps its scroll position and inputs while it's on the back stack.
    val holder = rememberSaveableStateHolder()
    val animate = rememberMotionAllowed()
    val entry = nav.stack.size to nav.stack.last()

    // Fixionary's short, quiet transitions; none when animations are off or in battery saver.
    AnimatedContent(
        targetState = entry,
        modifier = Modifier.background(MaterialTheme.colorScheme.background),
        transitionSpec = {
            when {
                !animate -> EnterTransition.None togetherWith ExitTransition.None
                nav.forward -> (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 14 }) togetherWith fadeOut(tween(120))
                else -> fadeIn(tween(200)) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { it / 14 })
            }
        },
        label = "nav",
    ) { (depth, route) ->
        val key = "$depth:$route"
        holder.SaveableStateProvider(key) {
            Screen(route, settings, store, nav)
        }
    }

    // Forget the saved state of screens that were popped.
    val seen = remember { mutableSetOf<String>() }
    SideEffect {
        val live = nav.stack.mapIndexed { i, r -> "${i + 1}:$r" }.toSet()
        seen.addAll(live)
        seen.filter { it !in live }.forEach { holder.removeState(it); seen.remove(it) }
    }
}

@Composable
private fun Screen(route: Route, settings: SettingsState, store: Store, nav: Nav) {
    when (route) {
        Route.Home -> HomeScreen(settings, store, nav)
        is Route.Transactions -> TransactionsScreen(route, settings, store, nav)
        is Route.Edit -> EditTxnScreen(route, settings, store, nav)
        Route.Accounts -> AccountsScreen(settings, store, nav)
        Route.Categories -> CategoriesScreen(store, nav)
        Route.Settings -> SettingsScreen(settings, nav)
    }
}
