package su.funtime.design.cosmetic.impl.global.elytra

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class ElytraDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("elytra",id,data) {
    val model = requireNotNull(org.bukkit.NamespacedKey.fromString(data.str("equippable")))
    val customModel = data.getInt("customModelData")
    val appearance by lazy { WingPackets.Style(model.toString(),customModel) }
    init { require(data.isInt("customModelData")) }
}


