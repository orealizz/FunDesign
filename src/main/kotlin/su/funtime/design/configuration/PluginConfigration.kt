package su.funtime.design.configuration

import su.funtime.design.configuration.design.*
import su.funtime.design.storage.impl.*
import org.bukkit.configuration.ConfigurationSection
import java.io.File

class PluginConfigration(config: ConfigurationSection, dir: File) {
    private val db = config.section("database")
    private val name = db.str("name").also { require(it.matches(Regex("[a-zA-Z0-9_-]+"))) }
    val storage = when(db.str("type").lowercase()) {
        "sqlite" -> SQLiteDesignStorage(dir.toPath().resolve("$name.db"))
        "mysql" -> MySQLDesignStorage(db.str("host"),name,db.str("username"),db.str("password"))
        else -> error("Неизвестный тип базы данных")
    }
}
