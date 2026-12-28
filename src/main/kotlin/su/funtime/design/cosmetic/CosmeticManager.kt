package su.funtime.design.cosmetic

import su.funtime.design.FunDesign
import su.funtime.design.api.event.*
import su.funtime.design.api.event.theme.ThemeAppliedEvent
import su.funtime.design.storage.Profile
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.logging.Level

class CosmeticManager(private val plugin: FunDesign) {

    fun edit(id: UUID, change: (Profile) -> Profile = { it }): CompletableFuture<Profile> {
        val result = CompletableFuture<Profile>()
        plugin.storage.edit(id,change).whenComplete { pair,error ->
            plugin.next {
                if (error != null) {
                    plugin.logger.log(Level.SEVERE,"Не удалось обновить профиль $id",error)
                    result.completeExceptionally(error)
                    return@next
                }
                val (before,after) = pair
                plugin.server.getPlayer(id)?.let { plugin.publish(it,after) }
                for (key in after.owned - before.owned) DesignReceivedEvent(id,key).callEvent()
                for (key in before.owned - after.owned) DesignRemovedEvent(id,key).callEvent()
                for (slot in before.active.keys + after.active.keys) {
                    if (before.active[slot] != after.active[slot]) DesignAppliedEvent(id,after.active[slot],slot).callEvent()
                }
                if (before.theme != after.theme) ThemeAppliedEvent(id,after.theme ?: plugin.catalog.themes.default).callEvent()
                result.complete(after)
            }
        }
        return result
    }

}
