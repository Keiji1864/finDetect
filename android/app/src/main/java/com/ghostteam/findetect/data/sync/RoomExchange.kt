package com.ghostteam.findetect.data.sync

import androidx.room.withTransaction
import android.database.Cursor
import android.util.Base64
import java.security.MessageDigest
import com.ghostteam.findetect.data.local.AppDatabase
import com.ghostteam.findetect.data.repository.ForecastHistory
import com.ghostteam.findetect.data.session.UserAccessGate
import com.ghostteam.findetect.domain.model.AchievementRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal typealias WireRow = Map<String, String?>

@Serializable
internal data class Changes(
    val revision: Long,
    val tables: Map<String, List<WireRow>>,
    @Transient val includeStarterHistory: Boolean = false,
    @Transient val supportsStarterAchievements: Boolean = false,
)

private data class Table(val name: String, val fields: String, val hasStatus: Boolean) {
    val columns = fields.split(" ")
    val columnSet = columns.toSet()
    val key = columns.first()
    val projection = columns.joinToString { "`$it`" }
    fun id(row: WireRow) = row.getValue(key)!!
    fun signature(row: WireRow, digest: MessageDigest): String {
        val bytes = Json.encodeToString(columns.map { row[it] }).toByteArray()
        return Base64.encodeToString(digest.digest(bytes), Base64.NO_WRAP)
    }
}

private data class Batch(val request: Changes, val observed: Map<String, Map<String, String>>)

/** Per-login state. A network round trip never holds a Room transaction or the session gate. */
internal class RoomExchange(private val room: AppDatabase, private val gate: UserAccessGate, private val history: ForecastHistory) {
    private val serial = Mutex()
    private var serverSupportsPlans = false
    private var serverSupportsStarterAchievements = false
    private val db get() = room.openHelper.writableDatabase

    suspend fun awaitChange() {
        kotlinx.coroutines.withTimeoutOrNull(45_000) {
            room.invalidationTracker.createFlow(*tables.map { it.name }.toTypedArray(), emitInitialState = false).first()
        }
    }

    suspend fun pending(): Boolean = gate.use { room.withTransaction {
        val batch = capture()
        batch == null || batch.request.tables.values.any { it.isNotEmpty() }
    } }

    suspend fun exchange(send: suspend (Changes) -> Changes, server: FinanceSyncApi.Paged): Boolean = serial.withLock {
        val batch = gate.use { room.withTransaction { capture() } } ?: return@withLock false
        val includeStarterHistory = batch.request.includeStarterHistory
        val firstPage = server.page(batch.request.revision, includeStarterHistory = includeStarterHistory)
        if (firstPage == null) {
            exchangeLegacy(batch, send)
            return@withLock true
        }

        val supportsStarters = firstPage.supportsStarterAchievements
        val dirty = batch.request.tables.flatMap { (section, rows) ->
            rows.filter { supportsStarters || !isStarterRow(section, it) }.map { section to it }
        }
        for (chunk in dirty.chunked(PAGE_ROWS)) {
            val request = Changes(batch.request.revision, chunk.groupBy({ it.first }, { it.second }))
            val response = server.push(request)
            apply(response.tables, batch.observed)
        }

        val pullBatch = if (dirty.isEmpty()) batch else
            gate.use { room.withTransaction { capture() } } ?: return@withLock false
        val localEdits = pullBatch.request.tables.mapValues { (section, rows) ->
            val table = tables.first { it.name == section }
            rows.map(table::id).toSet()
        }
        var page = if (dirty.isEmpty()) firstPage else checkNotNull(
            server.page(batch.request.revision, includeStarterHistory = includeStarterHistory),
        )
        val snapshot = page.revision
        require(snapshot >= batch.request.revision)
        while (true) {
            require(page.revision == snapshot && page.supportsStarterAchievements == supportsStarters)
            val completedRevision = snapshot.takeIf { page.nextSection == null }
            apply(page.tables, pullBatch.observed, localEdits, completedRevision,
                fetchedStarterHistory = includeStarterHistory && supportsStarters)
            val section = page.nextSection ?: break
            page = checkNotNull(server.page(batch.request.revision, snapshot, section, page.nextAfter, includeStarterHistory))
        }
        true
    }

    private suspend fun exchangeLegacy(batch: Batch, send: suspend (Changes) -> Changes) {
        val hasPlanEdits = batch.request.tables.getValue(PLAN_TABLE).isNotEmpty()
        val hasStarterEdits = batch.request.tables.any { (table, rows) -> rows.any { isStarterRow(table, it) } }
        if ((hasPlanEdits && !serverSupportsPlans) || (hasStarterEdits && !serverSupportsStarterAchievements)) {
            val probe = send(Changes(batch.request.revision, emptyMap()))
            serverSupportsPlans = PLAN_TABLE in probe.tables
            serverSupportsStarterAchievements = probe.supportsStarterAchievements
        }
        val sendsPlans = serverSupportsPlans
        val sendsStarters = serverSupportsStarterAchievements
        val request = batch.request.copy(tables = batch.request.tables
            .filterKeys { sendsPlans || it != PLAN_TABLE }
            .mapValues { (table, rows) -> if (sendsStarters) rows else rows.filterNot { isStarterRow(table, it) } })
        val response = send(request)
        serverSupportsPlans = PLAN_TABLE in response.tables
        serverSupportsStarterAchievements = response.supportsStarterAchievements
        // If the server just upgraded, submit pending local edits before applying their server copies.
        check(!hasPlanEdits || !serverSupportsPlans || sendsPlans)
        check(!hasStarterEdits || !serverSupportsStarterAchievements || sendsStarters)
        require(response.revision >= batch.request.revision)
        require(tables.all { it.name == PLAN_TABLE && !serverSupportsPlans || it.name in response.tables })
        apply(response.tables, batch.observed, completedRevision = response.revision,
            fetchedStarterHistory = request.includeStarterHistory && response.supportsStarterAchievements)
    }

    private suspend fun apply(
        incoming: Map<String, List<WireRow>>,
        observed: Map<String, Map<String, String>>,
        localEdits: Map<String, Set<String>> = emptyMap(),
        completedRevision: Long? = null,
        fetchedStarterHistory: Boolean = false,
    ) = gate.use { room.withTransaction {
        val digest = MessageDigest.getInstance("SHA-256")
        for (table in tables) {
            val before = observed.getValue(table.name)
            for (row in incoming[table.name].orEmpty()) {
                require(row.keys == table.columnSet)
                val id = table.id(row)
                val current = db.query("SELECT ${table.projection} FROM ${table.name} WHERE `${table.key}`=?", arrayOf(id)).use {
                    if (it.moveToFirst()) readRow(it, table) else null
                }
                // Preserve pending local changes and edits committed during the round trip.
                if (id !in localEdits[table.name].orEmpty() && current?.let { table.signature(it, digest) } == before[id] &&
                    (current != row || table.hasStatus)) applyRow(table, row, current != null)
                db.execSQL("INSERT OR REPLACE INTO sync_shadow (section,recordId,content) VALUES(?,?,?)",
                    arrayOf(table.name, id, table.signature(row, digest)))
            }
        }
        if (completedRevision != null) {
            if (fetchedStarterHistory) {
                db.execSQL("INSERT OR REPLACE INTO sync_shadow VALUES('capability','starter_achievements','1')")
            }
            history.checkpoint()
            db.execSQL("INSERT OR REPLACE INTO sync_shadow VALUES('cursor','','' || ?)", arrayOf(completedRevision))
        }
    } }

    private suspend fun capture(): Batch? {
        db.execSQL("""CREATE TABLE IF NOT EXISTS sync_shadow (
            section TEXT NOT NULL, recordId TEXT NOT NULL, content TEXT NOT NULL, PRIMARY KEY(section,recordId))""")
        val now = Clock.System.now()
        room.accountDeletionDao().releaseExpired(now)
        room.transactionDeletionDao().releaseExpired(now)
        val held = db.query("SELECT EXISTS(SELECT 1 FROM account_deletions) OR EXISTS(SELECT 1 FROM transaction_deletions)")
            .use { it.moveToFirst(); it.getInt(0) != 0 }
        if (held) return null
        val revision = db.query("SELECT content FROM sync_shadow WHERE section='cursor' AND recordId=''").use {
            if (it.moveToFirst()) it.getString(0).toLong() else 0L
        }
        val observed = mutableMapOf<String, Map<String, String>>()
        val digest = MessageDigest.getInstance("SHA-256")
        val dirty = tables.associate { table ->
            val signatures = mutableMapOf<String, String>()
            val changed = mutableListOf<WireRow>()
            val projection = table.columns.joinToString { "r.`$it`" }
            db.query("""SELECT $projection, s.content FROM ${table.name} r
                LEFT JOIN sync_shadow s ON s.section=? AND s.recordId=CAST(r.`${table.key}` AS TEXT)""",
                arrayOf(table.name)).use { cursor ->
                while (cursor.moveToNext()) {
                    val row = readRow(cursor, table)
                    val signature = table.signature(row, digest)
                    signatures[table.id(row)] = signature
                    if (signature != cursor.getString(table.columns.size)) changed.add(row)
                }
            }
            observed[table.name] = signatures
            table.name to changed
        }
        val hasStarterHistory = db.query(
            "SELECT 1 FROM sync_shadow WHERE section='capability' AND recordId='starter_achievements'",
        ).use { it.moveToFirst() }
        return Batch(Changes(revision, dirty, includeStarterHistory = !hasStarterHistory), observed)
    }

    private fun isStarterRow(table: String, row: WireRow): Boolean = when (table) {
        "achievements" -> row["code"] in starterCodes
        "xp_events" -> row["reason"] == "ACHIEVEMENT" && row["reasonRef"] in starterCodes
        else -> false
    }

    private fun readRow(cursor: Cursor, table: Table): WireRow = buildMap {
        table.columns.forEachIndexed { index, column -> put(column, cursor.getString(index)) }
    }

    private fun applyRow(t: Table,row: WireRow,exists: Boolean) {
        val values = LinkedHashMap(row)
        if (t.hasStatus) values["syncStatus"]="SYNCED"
        if (exists) {
            values.remove(t.key)
            val assignments=values.keys.joinToString { "`$it`=?" }
            bindRow("UPDATE ${t.name} SET $assignments WHERE `${t.key}`=?", values.values + t.id(row))
        } else {
            val columns=values.keys.joinToString { "`$it`" }
            val placeholders=values.keys.joinToString { "?" }
            bindRow("INSERT INTO ${t.name} ($columns) VALUES ($placeholders)", values.values)
        }
    }

    private fun bindRow(sql: String, values: Collection<String?>) {
        db.compileStatement(sql).use { statement ->
            values.forEachIndexed { index, value ->
                if (value == null) statement.bindNull(index + 1) else statement.bindString(index + 1, value)
            }
            statement.execute()
        }
    }

    companion object {
        private val starterCodes = AchievementRules.starterCodes.map { it.name }.toSet()
        private const val PAGE_ROWS = 100
        private const val PLAN_TABLE = "forecast_plans"
        private val tables = listOf(
            Table("categories", "id key nameRu nameEn iconId isIncome isArchived legacyEmoji", false),
            Table("accounts", "id name iconId currency initialBalanceMinor modifiedAt includeInForecast createdAt updatedAt deletedAt legacyEmoji", true),
            Table("transactions", "id accountId categoryId amountMinor transactionDate enteredAt modifiedAt comment createdAt updatedAt deletedAt", true),
            Table("balance_adjustments", "id accountId amountMinor occurredAt createdAt", true),
            Table("balance_confirmations", "requestId accountId currency actualMinor adjustmentId", false),
            Table("activity_days", "date hadTransaction noSpendingConfirmed enteredAt modifiedAt", false),
            Table("xp_state", "id startedAt legacyBestStreak", false),
            Table("achievement_state", "id startedAt startedOn zoneId freshStartDate", false),
            Table("achievement_transaction_facts", "transactionId enteredOn transactionOn zoneId enteredAt", false),
            Table("xp_events", "id reason sourceId reasonRef amount counted localDate occurredAt createdAt", true),
            Table("achievements", "code earnedAt earnedOn isLegacy xpEventId createdAt", true),
            Table(PLAN_TABLE, "currency savingsMinor paymentsMinor paymentDate manualDailyMinor modifiedAt", false),
            Table("forecast_days", "id currency day stamp accountIds fromUtc untilUtc limitMinor", false),
            Table("forecast_balances", "id currency stamp localDay targetDay rule accountIds balanceMinor", false),
            Table("personal_settings", "id gameEnabled reminderEnabled reminderHour modifiedAt nextIncomeDate incomeRepeat", false)
        )
    }
}
