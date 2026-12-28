package su.funtime.design.command

import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.luckperms.api.LuckPermsProvider
import org.bukkit.command.*
import su.funtime.design.FunDesign
import su.funtime.design.api.FunDesignAPI as API
import su.funtime.design.configuration.design.*
import su.funtime.design.storage.Profile
import java.util.UUID
import java.util.concurrent.CompletableFuture

fun FunDesign.target(sender: CommandSender,name: String,action: (UUID) -> Unit) {
    val known = runCatching { UUID.fromString(name) }.getOrNull()
        ?: server.getPlayerExact(name)?.uniqueId ?: server.getOfflinePlayerIfCached(name)?.uniqueId
    if (known != null) return action(known)
    LuckPermsProvider.get().userManager.lookupUniqueId(name).whenComplete { id,err ->
        next {
            if (err != null || id == null) sender.fail("Игрок <#FFFF00><player> <#FFFFE6>не найден",Placeholder.unparsed("player",name))
            else action(id)
        }
    }
}
fun CompletableFuture<Profile>.report(sender: CommandSender, action: (Profile) -> Unit) {
    whenComplete { profile,error -> if (error == null) action(profile) else sender.fail("Не удалось сохранить изменения профиля") }
}

class PluginCommand(private val plugin: FunDesign) : TabExecutor {
    private val actions = listOf("reload","grant","revoke","set","reset")
    private fun help(sender: CommandSender) {
        for (command in actions) {
            val usage = when (command) {
                "reload" -> ""
                "reset" -> " <тип> <игрок> [слот]"
                "set" -> " <тип:id> <игрок> [слот]"
                else -> " <тип:id> <игрок>"
            }
            sender.info("<#FFFF00>/fundesign <action><#FFFFE6><usage>",
                Placeholder.unparsed("action",command), Placeholder.unparsed("usage",usage))
        }
    }
    override fun onCommand(sender: CommandSender,cmd: Command,label: String,args: Array<out String>): Boolean {
        val action = args.firstOrNull()?.lowercase()
        val key = args.getOrNull(1).orEmpty()
        val item = plugin.catalog.items[key]
        val option = args.getOrNull(3)
        when (action) {
            "reload" -> plugin.reload(sender)
            "set","reset","grant","revoke" -> {
                if (args.size !in 3..4 || (option != null && action in listOf("grant","revoke"))) help(sender)
                else if (action != "reset" && item == null) sender.fail("Дизайн <#FFFF00><key> <#FFFFE6>не найден",Placeholder.unparsed("key",key))
                else {
                    val position = try {
                        when (action) {
                            "set" -> item!!.position(option)
                            "reset" -> slot(key,option)
                            else -> ""
                        }
                    } catch (_: IllegalArgumentException) {
                        val choices = item?.allowed ?: options(key)
                        when {
                            action == "reset" && key !in folders -> sender.fail("Неизвестный тип дизайна <#FFFF00><type>",Placeholder.unparsed("type",key))
                            choices.isEmpty() -> sender.fail("Для этого дизайна указывать слот не нужно")
                            else -> sender.fail("Укажите один из слотов <#FFFF00><slots>",Placeholder.unparsed("slots",choices.joinToString()))
                        }
                        return true
                    }
                    plugin.target(sender,args[2]) { id ->
                        var removedKey: String? = null
                        val job = when (action) {
                            "grant" -> API.grant(id,key)
                            "revoke" -> API.revoke(id,key)
                            "reset" -> plugin.manager.edit(id) { profile ->
                                removedKey = profile.active[position]
                                profile.copy(active = profile.active - position)
                            }
                            else -> API.set(id,key,option)
                        }
                        job.report(sender) {
                            val name = plugin.server.getPlayer(id)?.name ?: args[2]
                            when (action) {
                                "reset" -> {
                                    val old = removedKey
                                    if (old == null) sender.info("В этом слоте дизайн уже снят")
                                    else sender.applied("Снят дизайн <#FFFF00><display>",plugin.catalog.items[old]?.name ?: old,id,name)
                                }
                                "grant" -> sender.ok("Выдан дизайн <#FFFF00><display> <#FFFFE6>игроку <#FFFF00><player>",
                                    sender.displayTag(item!!.name),
                                    Placeholder.unparsed("player",name))
                                "revoke" -> sender.ok("Отозван дизайн <#FFFF00><display> <#FFFFE6>у игрока <#FFFF00><player>",
                                    sender.displayTag(item!!.name),Placeholder.unparsed("player",name))
                                else -> sender.applied("Установлен дизайн <#FFFF00><display>",item!!.name,id,name)
                            }
                        }
                    }
                }
            }
            else -> help(sender)
        }
        return true
    }
    override fun onTabComplete(sender: CommandSender,cmd: Command,label: String,args: Array<out String>): List<String>? {
        val values = when(args.size) {
            1 -> actions
            2 -> when(args[0]) {
                "reset" -> folders.keys
                "reload" -> emptyList()
                "grant","revoke","set" -> plugin.catalog.items.keys
                else -> emptyList()
            }
            3 -> if (args[0] in actions && args[0] != "reload") return null else emptyList()
            4 -> when(args[0]) {
                "set" -> plugin.catalog.items[args[1]]?.allowed.orEmpty()
                "reset" -> options(args[1])
                else -> emptyList()
            }
            else -> emptyList()
        }
        return values.filter { it.startsWith(args.last(),true) }
    }
}


