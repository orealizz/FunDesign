package su.funtime.design.api

import org.bukkit.entity.Player
import su.funtime.design.FunDesign
import su.funtime.design.cosmetic.impl.profile.medal.MedalListener
import su.funtime.library.extension.component
import java.util.UUID

object FunDesignAPI {
    @Volatile private var instance: FunDesign? = null
    internal fun install(plugin: FunDesign?) { instance = plugin }
    private val plugin get() = checkNotNull(instance)
    @JvmStatic fun getResolver(player: Player) = plugin.catalog.themes.resolver(plugin.cache[player.uniqueId]?.theme)
    @JvmStatic fun deserialize(player: Player,text: String) = text.component(player)
    @JvmStatic fun getTheme(player: Player): String {
        val themes = plugin.catalog.themes
        return plugin.cache[player.uniqueId]?.theme?.takeIf { it in themes.names } ?: themes.default
    }
    @JvmStatic fun profile(id: UUID) = plugin.manager.edit(id)
    @JvmStatic fun grant(id: UUID,key: String) = plugin.catalog.let { config ->
        require(key in config.items)
        plugin.manager.edit(id) { config.grant(it,key) }
    }
    @JvmStatic fun revoke(id: UUID,key: String) = plugin.manager.edit(id) { it.revoke(key) }
    @JvmStatic @JvmOverloads fun set(id: UUID,key: String,option: String? = null) = plugin.catalog.let { config ->
        val slot = config.items.getValue(key).position(option)
        plugin.manager.edit(id) { config.grant(it,key).equip(slot,key) }
    }
    @JvmStatic fun setTheme(id: UUID,theme: String) = plugin.catalog.let {
        require(theme in it.themes.names)
        plugin.manager.edit(id) { profile -> profile.copy(theme = theme) }
    }
    @JvmStatic @JvmOverloads fun addMedalProgress(id: UUID,medal: String,amount: Long = 1) =
        MedalListener(plugin.catalog).let { listener ->
            require(amount > 0 && "medal:$medal" in plugin.catalog.items)
            plugin.manager.edit(id) { listener.progress(it,medal,amount) }
        }
}
