package su.funtime.design.cosmetic.impl.global

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class TitleDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("title",id,data) {
    val rarity = data.str("rarity","common")
}
