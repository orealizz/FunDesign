package su.funtime.design.cosmetic

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.configuration.design.*

abstract class AbstractCosmetic(val type: String, val id: String, val data: ConfigurationSection) {
    val key = "$type:$id"
    open val name = data.str("display",data.str("name",id))
    val plainName by lazy { net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().stripTags(name) }
    val cost = data.getLong("cost",-1)
    val allowed = data.getStringList("allowed_triggers").ifEmpty { options(type) }
    val hex = data.str("hex","#FFFFFF").let { if (it.startsWith("<")) it else "<$it>" }
    val unlockedByDefault = data.getBoolean("default_for_new_players")
    val permission = "fundesign.$type.$id"
    fun position(option: String?): String {
        val result = slot(type, option)
        require(allowed.isEmpty() || result.substringAfter(':') in allowed) { "Доступно " + allowed.joinToString() }
        return result
    }
    init {
        require(allowed.all { it in options(type) }) { key }
        require(cost >= -1)
    }
}



