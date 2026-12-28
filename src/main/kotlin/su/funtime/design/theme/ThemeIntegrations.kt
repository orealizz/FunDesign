package su.funtime.design.theme

import org.bukkit.entity.Player
import su.funtime.design.FunDesign
import java.util.UUID
import java.util.function.BiFunction


class ThemeIntegrations(private val plugin: FunDesign) {
    private val bridges = mutableListOf<Class<*>>()
    private val refreshers = mutableListOf<java.lang.reflect.Method>()
    private val renderer = BiFunction<UUID?,String,String> { id,input ->
        plugin.catalog.themes.expand(id?.let { plugin.cache[it]?.theme },input)
    }
    fun bind() {
        for ((name,klass) in mapOf("TAB" to "TabThemes","FancyHolograms" to "HologramThemes","WorldGuard" to "RegionThemes")) {
            val owner = plugin.server.pluginManager.getPlugin(name) ?: continue
            try {
                val type = owner.javaClass.classLoader.loadClass("su.funtime.integration.$klass")
                type.getField("renderer").set(null,renderer)
                bridges.add(type)
                if (name != "WorldGuard") refreshers.add(type.getMethod("refresh",Player::class.java))
            } catch (_: ClassNotFoundException) {
                plugin.logger.warning("$name установлен без поддержки тем FunDesign")
            }
        }
    }
    fun refresh(player: Player) {
        for (method in refreshers) runCatching { method.invoke(null,player) }
            .onFailure { plugin.logger.warning("Ошибка обновления ${method.declaringClass.simpleName}: ${it.cause ?: it}") }
    }
    fun unbind() {
        bridges.forEach { it.getField("renderer").set(null,null) }
        bridges.clear()
        refreshers.clear()
    }
}

