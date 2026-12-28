package su.funtime.design.command

import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import su.funtime.design.api.FunDesignAPI
import java.util.UUID

private val mini = MiniMessage.miniMessage()

private fun CommandSender.palette() =
    if (this is Player) FunDesignAPI.getResolver(this) else TagResolver.empty()

fun CommandSender.ok(message: String, vararg tags: TagResolver) {
    sendMessage(mini.deserialize("<#00FF00>[✔] <#FFFFE6>$message",palette(),*tags))
}

fun CommandSender.fail(message: String, vararg tags: TagResolver) {
    sendMessage(mini.deserialize("<#FF0000>[✘] <#FFFFE6>$message",palette(),*tags))
}

fun CommandSender.info(message: String, vararg tags: TagResolver) {
    sendMessage(mini.deserialize("<#FF6600>[i] <#FFFFE6>$message",palette(),*tags))
}

internal fun CommandSender.displayTag(display: String) = Placeholder.component("display",mini.deserialize(display,palette()))

internal fun CommandSender.applied(message: String, display: String, id: UUID, name: String) {
    val title = displayTag(display)
    if (this is Player && uniqueId == id) {
        ok(message,title)
    } else {
        ok("$message <#FFFFE6>игроку <#FFFF00><player>",title,Placeholder.unparsed("player",name))
    }
}


