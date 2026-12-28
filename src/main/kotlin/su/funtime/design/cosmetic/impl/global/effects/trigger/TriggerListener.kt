package su.funtime.design.cosmetic.impl.global.effects.trigger

import org.bukkit.entity.Player
import org.bukkit.event.*
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.*
import su.funtime.design.FunDesign
import su.funtime.design.cosmetic.impl.global.effects.*

class TriggerListener(private val plugin: FunDesign) : Listener {
    fun fire(p: Player, trigger: EffectTrigger, destination: org.bukkit.Location? = null) {
        val state = plugin.cache[p.uniqueId] ?: return
        val items = plugin.catalog.items
        val effect = items[state.active[trigger.effectSlot]] as? AnimationDesign
        val sound = items[state.active[trigger.soundSlot]] as? SoundDesign
        if (effect == null && sound == null) return
        val at = destination ?: p.location
        effect?.play(plugin,at)
        sound?.play(at)
    }
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun teleport(e: PlayerTeleportEvent) = fire(e.player,EffectTrigger.ON_TELEPORT,e.to)
    @EventHandler fun world(e: PlayerChangedWorldEvent) = fire(e.player,EffectTrigger.ON_WORLD_CHANGE)
    @EventHandler fun respawn(e: PlayerRespawnEvent) {
        plugin.next { if (e.player.isOnline) fire(e.player, EffectTrigger.ON_RESPAWN) }
    }
    @EventHandler fun death(e: PlayerDeathEvent) {
        fire(e.entity,EffectTrigger.ON_DEATH)
        e.entity.killer?.let { fire(it,EffectTrigger.ON_KILL) }
    }
}

