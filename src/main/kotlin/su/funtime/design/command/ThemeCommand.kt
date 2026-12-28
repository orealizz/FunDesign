package su.funtime.design.command

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import org.bukkit.command.*
import org.bukkit.entity.Player
import su.funtime.design.FunDesign
import su.funtime.design.api.FunDesignAPI
import java.util.UUID

class ThemeCommand(private val plugin: FunDesign) : TabExecutor {
    override fun onCommand(sender: CommandSender,cmd: Command,label: String,args: Array<out String>): Boolean {
        val theme = args.firstOrNull()
        val names = plugin.catalog.themes.names
        val display = names[theme]
        fun change(id: UUID, name: String, key: String, title: String) {
            FunDesignAPI.setTheme(id,key).report(sender) {
                val player = plugin.server.getPlayer(id)
                val message = "Установлена тема <#FFFF00><display>"
                sender.applied(message,title,id,player?.name ?: name)
                if (player != null && player != sender) player.applied(message,title,id,player.name)
            }
        }
        when {
            theme == null || args.size > 2 -> sender.info("<#FFFF00>/<label> <#FFFFE6><usage> • <#FFFF00><themes>",
                Placeholder.unparsed("label",label), Placeholder.unparsed("usage","<тема> [игрок]"),
                Placeholder.unparsed("themes",names.keys.joinToString()))
            display == null -> sender.fail("Тема <#FFFF00><theme> <#FFFFE6>не найдена. Доступны <#FFFF00><themes>",
                Placeholder.unparsed("theme",theme),Placeholder.unparsed("themes",names.keys.joinToString()))
            args.size == 2 && !sender.hasPermission("fundesign.theme.others") -> sender.fail("Недостаточно прав для смены чужой темы")
            args.size == 2 -> plugin.target(sender,args[1]) { change(it,args[1],theme,display) }
            sender is Player -> change(sender.uniqueId,sender.name,theme,display)
            else -> sender.fail("Укажите ник игрока после названия темы")
        }
        return true
    }
    override fun onTabComplete(sender: CommandSender,cmd: Command,label: String,args: Array<out String>): List<String>? =
        if (args.size == 1) plugin.catalog.themes.names.keys.filter { it.startsWith(args[0],true) }
        else if (args.size == 2 && sender.hasPermission("fundesign.theme.others")) null else emptyList()
}

