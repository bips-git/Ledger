package com.bipul.ledger

import android.content.ContentValues
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Account(val id: Long, val name: String, val type: String, val opening: Long, val balance: Long = 0)

data class Category(val id: Long, val name: String, val kind: String)

/** Amounts are integer paise, always > 0; [type] decides the direction. */
data class Txn(
    val id: Long,
    val type: String, // income | expense | transfer
    val amount: Long,
    val accountId: Long,
    val toAccountId: Long?,
    val categoryId: Long?,
    val date: String, // yyyy-MM-dd
    val note: String,
    val accountName: String = "",
    val toAccountName: String? = null,
    val categoryName: String? = null,
)

class Db private constructor(ctx: Context) : SQLiteOpenHelper(ctx, "ledger.db", null, 2) {
    companion object {
        @Volatile private var inst: Db? = null
        fun get(c: Context): Db = inst ?: synchronized(this) { inst ?: Db(c.applicationContext).also { inst = it } }
        val ACCOUNT_TYPES = listOf("Cash", "Bank", "Card", "Wallet")
        /** 10^14 paise = ₹1 lakh crore: far above any real entry, far below Long overflow in SUM(). */
        const val MAX_AMOUNT = 100_000_000_000_000L
    }

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE accounts(id INTEGER PRIMARY KEY, name TEXT NOT NULL, type TEXT NOT NULL, opening INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE TABLE categories(id INTEGER PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL CHECK(kind IN ('income','expense')))")
        createTxns(db)
        db.execSQL("INSERT INTO accounts(name, type, opening) VALUES('Cash', 'Cash', 0)")
        listOf("Food", "Groceries", "Transport", "Shopping", "Bills", "Rent", "Health", "Entertainment", "Other")
            .forEach { db.execSQL("INSERT INTO categories(name, kind) VALUES(?, 'expense')", arrayOf(it)) }
        listOf("Salary", "Business", "Gift", "Interest", "Other")
            .forEach { db.execSQL("INSERT INTO categories(name, kind) VALUES(?, 'income')", arrayOf(it)) }
    }

    /**
     * The database refuses rows the app's logic could never produce, so a bug
     * can't silently store a broken ledger:
     *  - amount is positive and at most 10^14 paise (₹1 lakh crore), so SUM() can't overflow
     *  - a transfer has a different "to" account and no category; income/expense have no "to" account
     *  - date is yyyy-MM-dd
     *  - an income/expense category must be of the same kind (trigger)
     */
    private fun createTxns(db: SQLiteDatabase, table: String = "txns") {
        db.execSQL(
            """CREATE TABLE $table(
                id INTEGER PRIMARY KEY,
                type TEXT NOT NULL CHECK(type IN ('income','expense','transfer')),
                amount INTEGER NOT NULL CHECK(amount > 0 AND amount <= $MAX_AMOUNT),
                account_id INTEGER NOT NULL REFERENCES accounts(id),
                to_account_id INTEGER REFERENCES accounts(id),
                category_id INTEGER REFERENCES categories(id) ON DELETE SET NULL,
                date TEXT NOT NULL CHECK(date GLOB '[0-9][0-9][0-9][0-9]-[01][0-9]-[0-3][0-9]'),
                note TEXT NOT NULL DEFAULT '',
                created INTEGER NOT NULL,
                CHECK((type = 'transfer' AND to_account_id IS NOT NULL AND to_account_id <> account_id AND category_id IS NULL)
                   OR (type <> 'transfer' AND to_account_id IS NULL)))"""
        )
    }

    private fun createTxnIndexesAndTriggers(db: SQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS txns_date ON txns(date)")
        db.execSQL("CREATE INDEX IF NOT EXISTS txns_account ON txns(account_id)")
        db.execSQL("CREATE INDEX IF NOT EXISTS txns_to_account ON txns(to_account_id)")
        for (op in listOf("INSERT", "UPDATE")) db.execSQL(
            """CREATE TRIGGER IF NOT EXISTS txns_category_kind_${op.lowercase()} BEFORE $op ON txns
               WHEN NEW.category_id IS NOT NULL
                AND (SELECT kind FROM categories WHERE id = NEW.category_id) IS NOT NEW.type
               BEGIN SELECT RAISE(ABORT, 'category kind does not match transaction type'); END"""
        )
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) createTxnIndexesAndTriggers(db)
    }

    /** Runs inside one transaction: either the whole upgrade happens or none of it. */
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // v1 had no row-level checks: rebuild txns with them, keeping every valid row.
            createTxns(db, "txns_v2")
            db.execSQL(
                """INSERT INTO txns_v2(id, type, amount, account_id, to_account_id, category_id, date, note, created)
                   SELECT id, type, amount, account_id,
                          CASE WHEN type = 'transfer' THEN to_account_id END,
                          CASE WHEN type = 'transfer' THEN NULL ELSE category_id END,
                          date, note, created
                   FROM txns
                   WHERE amount > 0 AND amount <= $MAX_AMOUNT
                     AND (type <> 'transfer' OR (to_account_id IS NOT NULL AND to_account_id <> account_id))"""
            )
            db.execSQL("DROP TABLE txns")
            db.execSQL("ALTER TABLE txns_v2 RENAME TO txns")
        }
    }

    // ---- accounts ----

    /** Balance = opening + income - expense - transfers out + transfers in. */
    private val balanceSql = """a.opening + COALESCE((SELECT SUM(CASE
            WHEN t.type = 'income' THEN t.amount
            WHEN t.type = 'expense' THEN -t.amount
            WHEN t.account_id = a.id THEN -t.amount
            ELSE t.amount END)
        FROM txns t WHERE t.account_id = a.id OR t.to_account_id = a.id), 0)"""

    fun accounts(): List<Account> =
        readableDatabase.rawQuery("SELECT a.id, a.name, a.type, a.opening, $balanceSql FROM accounts a ORDER BY a.id", null).use { c ->
            buildList { while (c.moveToNext()) add(Account(c.getLong(0), c.getString(1), c.getString(2), c.getLong(3), c.getLong(4))) }
        }

    fun saveAccount(a: Account) {
        val v = ContentValues().apply { put("name", a.name); put("type", a.type); put("opening", a.opening) }
        if (a.id == 0L) writableDatabase.insert("accounts", null, v)
        else writableDatabase.update("accounts", v, "id = ?", arrayOf(a.id.toString()))
    }

    /** Refuses (returns false) while any transaction still uses the account. */
    fun deleteAccount(id: Long): Boolean {
        val used = DatabaseUtils.longForQuery(
            readableDatabase, "SELECT COUNT(*) FROM txns WHERE account_id = ?1 OR to_account_id = ?1", arrayOf(id.toString())
        )
        if (used > 0) return false
        writableDatabase.delete("accounts", "id = ?", arrayOf(id.toString()))
        return true
    }

    // ---- categories ----

    fun categories(kind: String? = null): List<Category> {
        val where = if (kind == null) "" else "WHERE kind = ?"
        return readableDatabase.rawQuery(
            "SELECT id, name, kind FROM categories $where ORDER BY kind = 'income', name COLLATE NOCASE",
            kind?.let { arrayOf(it) }
        ).use { c -> buildList { while (c.moveToNext()) add(Category(c.getLong(0), c.getString(1), c.getString(2))) } }
    }

    fun saveCategory(cat: Category) {
        val v = ContentValues().apply { put("name", cat.name); put("kind", cat.kind) }
        if (cat.id == 0L) writableDatabase.insert("categories", null, v)
        else writableDatabase.update("categories", v, "id = ?", arrayOf(cat.id.toString()))
    }

    /** Transactions in it become "Uncategorized" (ON DELETE SET NULL). */
    fun deleteCategory(id: Long) = writableDatabase.delete("categories", "id = ?", arrayOf(id.toString()))

    // ---- transactions ----

    private val txnSelect = """SELECT t.id, t.type, t.amount, t.account_id, t.to_account_id, t.category_id, t.date, t.note,
            a.name, b.name, c.name
        FROM txns t
        JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        LEFT JOIN categories c ON c.id = t.category_id"""

    /** Newest first. [limit] = 0 means all. */
    fun txns(accountId: Long? = null, limit: Int = 0): List<Txn> {
        val lim = if (limit > 0) " LIMIT $limit" else ""
        return if (accountId == null) queryTxns("$txnSelect ORDER BY t.date DESC, t.id DESC$lim", null)
        else queryTxns(
            "$txnSelect WHERE t.account_id = ?1 OR t.to_account_id = ?1 ORDER BY t.date DESC, t.id DESC$lim",
            arrayOf(accountId.toString())
        )
    }

    fun txn(id: Long): Txn? = queryTxns("$txnSelect WHERE t.id = ?", arrayOf(id.toString())).firstOrNull()

    private fun queryTxns(sql: String, args: Array<String>?): List<Txn> =
        readableDatabase.rawQuery(sql, args).use { c ->
            buildList {
                while (c.moveToNext()) add(
                    Txn(
                        id = c.getLong(0), type = c.getString(1), amount = c.getLong(2), accountId = c.getLong(3),
                        toAccountId = if (c.isNull(4)) null else c.getLong(4),
                        categoryId = if (c.isNull(5)) null else c.getLong(5),
                        date = c.getString(6), note = c.getString(7),
                        accountName = c.getString(8), toAccountName = c.getString(9), categoryName = c.getString(10),
                    )
                )
            }
        }

    private fun txnValues(t: Txn) = ContentValues().apply {
        put("type", t.type); put("amount", t.amount); put("account_id", t.accountId)
        if (t.toAccountId == null) putNull("to_account_id") else put("to_account_id", t.toAccountId)
        if (t.categoryId == null) putNull("category_id") else put("category_id", t.categoryId)
        put("date", t.date); put("note", t.note)
    }

    /** Insert (id 0) or update. Throws if the database's checks refuse the row. */
    fun saveTxn(t: Txn) {
        val v = txnValues(t)
        if (t.id == 0L) {
            v.put("created", System.currentTimeMillis())
            writableDatabase.insertOrThrow("txns", null, v)
        } else writableDatabase.update("txns", v, "id = ?", arrayOf(t.id.toString()))
    }

    /** Puts a just-deleted transaction back under its old id (Undo). */
    fun restoreTxn(t: Txn) {
        val v = txnValues(t)
        v.put("id", t.id)
        v.put("created", System.currentTimeMillis())
        // Its category may have been deleted meanwhile: keep the row, uncategorized.
        if (t.categoryId != null && categories().none { it.id == t.categoryId }) v.putNull("category_id")
        writableDatabase.insertOrThrow("txns", null, v)
    }

    /** The category used most recently for [type], to preselect on a new entry. */
    fun lastCategory(type: String): Long? = readableDatabase.rawQuery(
        "SELECT category_id FROM txns WHERE type = ? AND category_id IS NOT NULL ORDER BY id DESC LIMIT 1", arrayOf(type)
    ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    fun deleteTxn(id: Long) = writableDatabase.delete("txns", "id = ?", arrayOf(id.toString()))

    /** (income, expense) for one month, e.g. "2026-12". Transfers don't count. */
    fun monthTotals(month: String): Pair<Long, Long> {
        var inc = 0L
        var exp = 0L
        readableDatabase.rawQuery(
            "SELECT type, SUM(amount) FROM txns WHERE date LIKE ? AND type != 'transfer' GROUP BY type", arrayOf("$month-%")
        ).use { c -> while (c.moveToNext()) if (c.getString(0) == "income") inc = c.getLong(1) else exp = c.getLong(1) }
        return inc to exp
    }
}
