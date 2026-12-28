package su.funtime.design.storage

import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.entity.Player
import su.funtime.design.configuration.design.DesignConfiguration
import su.funtime.design.cosmetic.impl.global.BracketDesign
import su.funtime.design.cosmetic.impl.global.prefix.PrefixDetector
import su.funtime.design.cosmetic.impl.profile.ProfileCard

class DesignCache {
    private data class Entry(val state: Profile, val placeholders: Map<String,String>, val source: DesignConfiguration, val prefixKey: String?)
    private val players = ConcurrentHashMap<UUID,Entry>()
    operator fun get(id: UUID) = players[id]?.state
    fun remove(id: UUID) { players.remove(id) }
    fun placeholder(id: UUID, key: String) = players[id]?.placeholders?.get(key)

    fun update(player: Player, raw: Profile, config: DesignConfiguration, access: PrefixDetector) {
        val uid = player.uniqueId
        val previous = players[uid]
        val active = raw.active
        var valid: MutableMap<String,String>? = null
        for ((slot,key) in active) {
            val item = config.items[key]
            if (item != null && (if (item.allowed.isEmpty()) slot == item.type
                    else slot.startsWith(item.type) && slot.getOrNull(item.type.length) == ':' &&
                        slot.substring(item.type.length+1) in item.allowed) && access.has(player,raw,item)) continue
            if (valid == null) valid = active.toMutableMap()
            valid.remove(slot)
        }
        val state = if (valid == null) raw else raw.copy(active = valid)
        fun selected(slot: String) = config.items[state.active[slot]]
        val prefix = selected("prefix") ?: access.default(player)
        if (previous != null && previous.source === config && previous.prefixKey == prefix?.key &&
            previous.state.active == state.active) {
            if (previous.state !== state) players[uid] = previous.copy(state = state)
            return
        }
        val brackets = (selected("bracket") ?: config.items.getValue(config.base)) as BracketDesign
        players[uid] = Entry(state,mapOf(
            "prefix" to prefix?.plainName.orEmpty(), "title" to selected("title")?.plainName.orEmpty(),
            "color_prefix" to (selected("color:prefix")?.hex ?: prefix?.hex ?: "<#FFFFFF>"),
            "color_title" to (selected("color:title")?.hex ?: "<#FFFFFF>"),
            "openbracket" to brackets.open, "closebracket" to brackets.close,
            "card" to (selected("card") as? ProfileCard)?.symbol.orEmpty()
        ),config,prefix?.key)
    }
}


