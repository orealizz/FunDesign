package su.funtime.design.cosmetic.impl.global

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class BracketDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("bracket",id,data) {
    val open = data.str("open")
    val close = data.str("close")
    override val name = data.str("name","$open … $close")
    init { require(open.isNotEmpty() && close.isNotEmpty()) }
}

