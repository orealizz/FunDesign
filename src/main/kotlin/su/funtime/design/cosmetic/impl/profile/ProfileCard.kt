package su.funtime.design.cosmetic.impl.profile

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class ProfileCard(id: String, data: ConfigurationSection) : AbstractCosmetic("card",id,data) {
    val symbol = data.str("symbol")
    init { require(symbol.isNotBlank()) }
}
