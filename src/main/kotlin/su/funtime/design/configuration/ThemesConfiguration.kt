package su.funtime.design.configuration

import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.configuration.design.*
import su.funtime.design.theme.*

object ThemesConfiguration {
    fun load(root: ConfigurationSection): ThemeManager {
        val list = root.section("themes").getKeys(false).associateWith { id ->
            val t = root.section("themes.$id")
            PlayerTheme(id,t.str("name",id),t.section("colors").getValues(false).mapValues { it.value.toString() })
        }
        return ThemeManager(root.str("default"),list.mapValues { it.value.name },list.mapValues { it.value.colors })
    }
}
