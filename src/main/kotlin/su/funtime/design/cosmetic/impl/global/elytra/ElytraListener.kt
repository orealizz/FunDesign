package su.funtime.design.cosmetic.impl.global.elytra

import io.papermc.paper.datacomponent.DataComponentTypes.*
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent

import org.bukkit.*
import org.bukkit.entity.Player
import org.bukkit.event.*
import org.bukkit.event.player.PlayerGameModeChangeEvent
import org.bukkit.event.player.PlayerRespawnEvent

import org.bukkit.inventory.*
import org.bukkit.persistence.PersistentDataType.BYTE_ARRAY
import su.funtime.design.FunDesign

class ElytraListener(private val plugin: FunDesign) : Listener {
    private val saved = NamespacedKey(plugin,"original_wings")
    private val applied = NamespacedKey(plugin,"wing_style")
    val packets = WingPackets()

    private fun restore(item: ItemStack): Boolean {
        if (item.type != Material.ELYTRA) return false
        val bytes = item.persistentDataContainer.get(saved,BYTE_ARRAY) ?: return false
        if (bytes.size > 65536 || !item.persistentDataContainer.has(applied)) return false
        val old = runCatching { ItemStack.deserializeBytes(bytes) }.getOrNull() ?: return false
        if (old.type != Material.ELYTRA) return false
        item.resetData(EQUIPPABLE)
        item.resetData(CUSTOM_MODEL_DATA)
        item.copyDataFrom(old) { it == EQUIPPABLE || it == CUSTOM_MODEL_DATA }
        item.editPersistentDataContainer { it.remove(saved); it.remove(applied) }
        return true
    }

    fun attach(player: Player) {
        runCatching { packets.attach(player) }.onFailure {
            plugin.logger.log(java.util.logging.Level.WARNING,"Не удалось подключить отображение элитр для ${player.uniqueId}",it)
        }
        // Migrate only wings tagged by the previous release, never ordinary items.
        migrate(player)
    }

    private fun migrate(player: Player) {
        val chest = player.inventory.chestplate
        if (restore(chest)) player.inventory.setChestplate(chest)
    }

    fun refresh(p: Player) {
        val style = plugin.catalog.items[plugin.cache[p.uniqueId]?.active?.get("elytra")] as? ElytraDesign
        if (packets.select(p.entityId,style?.appearance)) resend(p)
    }

    private fun resend(p: Player) {
        val wings = p.inventory.chestplate
        if (wings.type != Material.ELYTRA) return
        for (viewer in p.trackedBy) viewer.sendEquipmentChange(p,EquipmentSlot.CHEST,wings)
        packets.syncChest(p)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun equipment(e: EntityEquipmentChangedEvent) {
        val p = e.entity as? Player ?: return
        if (EquipmentSlot.CHEST !in e.equipmentChanges) return
        if (p.inventory.chestplate.type != Material.ELYTRA) return
        migrate(p)
        // Shift-click and right-click can be predicted locally without a slot packet.
        if (plugin.cache[p.uniqueId]?.active?.containsKey("elytra") == true && p.gameMode != GameMode.CREATIVE) {
            packets.syncChest(p)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    fun mode(e: PlayerGameModeChangeEvent) {
        packets.mode(e.player,e.newGameMode == GameMode.CREATIVE)
        val p = e.player
        if (plugin.cache[p.uniqueId]?.active?.containsKey("elytra") == true) {
            plugin.next { if (p.isOnline) packets.syncChest(p) }
        }
    }

    @EventHandler fun respawn(e: PlayerRespawnEvent) {
        val p = e.player
        plugin.next { if (p.isOnline) refresh(p) }
    }

    fun detach(p: Player, disabling: Boolean = false) {
        packets.detach(p)
        if (disabling && plugin.cache[p.uniqueId]?.active?.containsKey("elytra") == true) resend(p)
    }
}
