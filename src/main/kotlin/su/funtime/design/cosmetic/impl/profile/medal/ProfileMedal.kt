package su.funtime.design.cosmetic.impl.profile.medal

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class ProfileMedal(id: String, data: ConfigurationSection) : AbstractCosmetic("medal",id,data) {
    val levels = data.getConfigurationSection("descriptions.targets")?.getValues(false)
        ?.map { MedalLevel(it.key, (it.value as Number).toLong()) }?.sortedBy { it.target }.orEmpty()
    val target = data.getLong("descriptions.target", levels.firstOrNull()?.target ?: 0L)
    val reward = data.getString("title")?.removePrefix("title:")?.let { "title:$it" }
    fun level(progress: Long) = levels.lastOrNull { progress >= it.target }
}
