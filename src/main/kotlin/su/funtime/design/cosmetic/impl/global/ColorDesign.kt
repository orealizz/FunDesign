package su.funtime.design.cosmetic.impl.global

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class ColorDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("color",id,data) {
    init { require(data.contains("hex")) }
}
