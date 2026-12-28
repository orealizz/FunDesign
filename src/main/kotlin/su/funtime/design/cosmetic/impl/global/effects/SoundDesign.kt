package su.funtime.design.cosmetic.impl.global.effects

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.configuration.design.str

class SoundDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("sound",id,data) {
    private val sound = data.str("sound.key")
    private val volume = data.getDouble("sound.volume",1.0).toFloat()
    private val pitch = data.getDouble("sound.pitch",1.0).toFloat()
    init { require(sound.isNotBlank()) }
    @Suppress("DEPRECATION")
    private val value by lazy { runCatching { org.bukkit.Sound.valueOf(sound) }.getOrNull() }
    fun play(at: org.bukkit.Location) {
        val value = this.value
        if (value != null) at.world.playSound(at,value,volume,pitch)
        else at.world.playSound(at,sound,volume,pitch)
    }
}

