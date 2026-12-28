package su.funtime.design.storage

import com.google.gson.Gson
import su.funtime.library.database.provider.SQLDatabaseProvider
import java.util.UUID
import su.funtime.library.database.DatabaseType
import java.util.concurrent.*

data class Profile(
    val owned: Set<String> = emptySet(),
    val active: Map<String,String> = emptyMap(),
    val progress: Map<String,Long> = emptyMap(),
    val theme: String? = null,
) {
    fun grant(key: String) = if (key in owned) this else copy(owned = owned + key)
    fun revoke(key: String) = copy(owned = owned - key, active = active.filterValues { it != key })
    fun equip(slot: String, key: String) = if (active[slot] == key) this else copy(active = active + (slot to key))
}

open class DesignStorage(factory: () -> SQLDatabaseProvider) : AutoCloseable {
    private val worker = Executors.newSingleThreadExecutor { Thread(it,"FunDesign-SQL") }
    private val gson = Gson()
    private val emptyJson = gson.toJson(Profile())
    private val provider = lazy {
        factory().also {
            it.execute("CREATE TABLE IF NOT EXISTS fundesign_profiles (uuid VARCHAR(36) PRIMARY KEY, profile TEXT NOT NULL)")
        }
    }

    private val db by provider

    // All read-modify-write cycles run in submission order, including offline grants.
    fun edit(id: UUID, change: (Profile) -> Profile = { it }) = CompletableFuture.supplyAsync({
        if (db.type == DatabaseType.MYSQL) return@supplyAsync editMySql(id.toString(),change)
        val before = db.query("SELECT profile FROM fundesign_profiles WHERE uuid=?", id.toString()) {
            gson.fromJson(it.getString(1), Profile::class.java)
        }.firstOrNull() ?: Profile()
        val after = change(before)
        if (after != before) db.execute("REPLACE INTO fundesign_profiles(uuid,profile) VALUES (?,?)", id.toString(), gson.toJson(after))
        before to after
    }, worker)

    // Lock just this UUID when several servers write to the same MySQL database.
    private fun editMySql(id: String, change: (Profile) -> Profile) = db.transaction { connection ->
        connection.prepareStatement("INSERT INTO fundesign_profiles(uuid,profile) VALUES (?,?) ON DUPLICATE KEY UPDATE uuid=uuid").use {
            it.setString(1,id)
            it.setString(2,emptyJson)
            it.executeUpdate()
        }
        val before = connection.prepareStatement("SELECT profile FROM fundesign_profiles WHERE uuid=? FOR UPDATE").use {
            it.setString(1,id)
            it.executeQuery().use { rows ->
                check(rows.next())
                gson.fromJson(rows.getString(1),Profile::class.java)
            }
        }
        val after = change(before)
        if (after != before) connection.prepareStatement("UPDATE fundesign_profiles SET profile=? WHERE uuid=?").use {
            it.setString(1,gson.toJson(after))
            it.setString(2,id)
            it.executeUpdate()
        }
        before to after
    }

    override fun close() {
        worker.execute { if (provider.isInitialized()) db.close() }
        worker.shutdown()
        worker.awaitTermination(15, TimeUnit.SECONDS)
    }
}

