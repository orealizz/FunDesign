package su.funtime.design.cosmetic.impl.global.elytra

import io.papermc.paper.datacomponent.DataComponentTypes.CUSTOM_MODEL_DATA
import io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerRespawnEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import su.funtime.design.FunDesign
import java.util.UUID

class ElytraListener(private val plugin: FunDesign) : Listener {
    private data class Applied(val item: ItemStack, val original: ItemStack, val style: ElytraDesign)
    private val active = mutableMapOf<UUID, Applied>()

    private fun restore(id: UUID) {
        val saved = active.remove(id) ?: return
        saved.item.copyDataFrom(saved.original) { it == CUSTOM_MODEL_DATA || it == EQUIPPABLE }
    }



    fun refresh(player: Player) {
        val item = player.inventory.chestplate
        val style = plugin.catalog.items[plugin.cache[player.uniqueId]?.active?.get("elytra")] as? ElytraDesign
        val old = active[player.uniqueId]
        if (old != null && old.style === style && old.item == item) return
        restore(player.uniqueId)
        if (style == null || item.type != Material.ELYTRA) return
        val original = item.clone()
        item.editMeta { meta ->
            val model = meta.customModelDataComponent
            val floats = model.floats.toMutableList()
            if (floats.isEmpty()) floats.add(style.customModel.toFloat()) else floats[0] = style.customModel.toFloat()
            model.floats = floats
            meta.setCustomModelDataComponent(model)
            val equippable = meta.equippable
            equippable.model = style.model
            meta.setEquippable(equippable)
        }
        active[player.uniqueId] = Applied(item, original, style)
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun click(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        if (player.uniqueId !in active && event.currentItem?.type != Material.ELYTRA && event.cursor.type != Material.ELYTRA) return
        restore(player.uniqueId)
        plugin.next { if (player.isOnline) refresh(player) }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun drag(event: InventoryDragEvent) {
        val player = event.whoClicked as? Player ?: return
        if (player.uniqueId !in active) return
        restore(player.uniqueId)
        plugin.next { if (player.isOnline) refresh(player) }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    fun drop(event: PlayerDropItemEvent) {
        restore(event.player.uniqueId)
        plugin.next { if (event.player.isOnline) refresh(event.player) }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun equipment(event: EntityEquipmentChangedEvent) {
        val player = event.entity as? Player ?: return
        if (EquipmentSlot.CHEST in event.equipmentChanges) refresh(player)
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun death(event: org.bukkit.event.entity.PlayerDeathEvent) {
        val saved = active[event.entity.uniqueId] ?: return
        for (drop in event.drops) {
            if (drop == saved.item) drop.copyDataFrom(saved.original) { it == CUSTOM_MODEL_DATA || it == EQUIPPABLE }
        }
        restore(event.entity.uniqueId)
    }

    @EventHandler fun respawn(event: PlayerRespawnEvent) {
        plugin.next { if (event.player.isOnline) refresh(event.player) }
    }

    fun detach(player: Player) = restore(player.uniqueId)
}

