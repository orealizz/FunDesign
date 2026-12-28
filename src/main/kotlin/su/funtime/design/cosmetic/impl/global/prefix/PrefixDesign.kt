package su.funtime.design.cosmetic.impl.global.prefix

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class PrefixDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("prefix",id,data) {
    val group = data.str("group",id)
}
