package su.funtime.design.cosmetic

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.impl.global.*
import su.funtime.design.cosmetic.impl.global.effects.*
import su.funtime.design.cosmetic.impl.global.prefix.PrefixDesign
import su.funtime.design.cosmetic.impl.global.elytra.ElytraDesign
import su.funtime.design.cosmetic.impl.profile.ProfileCard
import su.funtime.design.cosmetic.impl.profile.medal.ProfileMedal

object CosmeticRegistry {
    private val factories = mapOf<String,(String,ConfigurationSection) -> AbstractCosmetic>(
        "prefix" to ::PrefixDesign, "title" to ::TitleDesign, "color" to ::ColorDesign,
        "bracket" to ::BracketDesign, "effect" to ::AnimationDesign, "sound" to ::SoundDesign,
        "elytra" to ::ElytraDesign, "card" to ::ProfileCard, "medal" to ::ProfileMedal
    )
    fun create(type: String,id: String,data: ConfigurationSection) = factories.getValue(type)(id,data)
}
