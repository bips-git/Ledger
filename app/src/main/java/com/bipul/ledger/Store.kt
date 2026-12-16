package com.bipul.ledger

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/**
 * The database plus a change counter. Screens read with `remember(store.version) { store.db... }`,
 * so every write made through [write] refreshes whatever is on screen. The data is small enough
 * that reading it on the main thread is instant.
 */
class Store(context: Context) {
    val db: Db = Db.get(context)

    var version by mutableIntStateOf(0)
        private set

    fun <T> write(block: Db.() -> T): T = db.block().also { version++ }
}
