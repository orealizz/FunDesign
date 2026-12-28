package su.funtime.design.cosmetic.impl.global.elytra;

import com.mojang.datafixers.util.Pair;
import io.netty.channel.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.equipment.*;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Leaf 26.3. Only detached network copies are styled. No Bukkit calls from Netty. */
public final class WingPackets {
    private static final String NAME = "fundesign_wings";
    private static final int MENU_CHEST = 6;
    private static final int INVENTORY_CHEST = 38;
    private final Map<Integer,Style> styles = new ConcurrentHashMap<>();
    private final Map<UUID,Viewer> viewers = new HashMap<>();

    public record Style(ResourceKey<EquipmentAsset> model, float number) {
        public Style(String model, int number) {
            this(ResourceKey.create(EquipmentAssets.ROOT_ID, Identifier.parse(model)),(float)number);
        }

        public ItemStack render(ItemStack source) {
            if (source.getItem() != Items.ELYTRA) return source;
            var old = source.get(DataComponents.EQUIPPABLE);
            if (old == null || old.slot() != EquipmentSlot.CHEST) return source;
            var copy = source.copy();
            copy.set(DataComponents.EQUIPPABLE,new Equippable(old.slot(),old.equipSound(),Optional.of(model),
                old.cameraOverlay(),old.allowedEntities(),old.dispensable(),old.swappable(),old.damageOnHurt(),
                old.equipOnInteract(),old.canBeSheared(),old.shearingSound()));
            var data = source.getOrDefault(DataComponents.CUSTOM_MODEL_DATA,CustomModelData.EMPTY);
            var floats = new ArrayList<>(data.floats());
            if (floats.isEmpty()) floats.add(number);
            else floats.set(0,number);
            copy.set(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(floats,data.flags(),data.strings(),data.colors()));
            return copy;
        }
    }

    private static final java.util.logging.Logger LOG = java.util.logging.Logger.getLogger("FunDesign");
    private final java.util.concurrent.atomic.AtomicBoolean reported = new java.util.concurrent.atomic.AtomicBoolean();
    private final class Viewer extends ChannelOutboundHandlerAdapter {
        final Channel channel;
        final int entity;
        volatile boolean creative;
        Viewer(Channel channel,int entity,boolean creative) {
            this.channel=channel;
            this.entity=entity;
            this.creative=creative;
        }
        @Override public void write(ChannelHandlerContext ctx,Object msg,ChannelPromise promise) {
            Object output = msg;
            try {
                if (!styles.isEmpty()) output = transform(msg,entity,creative);
            } catch (RuntimeException error) {
                if (reported.compareAndSet(false,true)) LOG.log(java.util.logging.Level.WARNING,
                    "Ошибка отображения элитр. Отправлен оригинальный пакет",error);
            }
            ctx.write(output,promise);
        }
    }

    public Object transform(Object packet,int viewer,boolean creative) {
        if (packet instanceof ClientboundSetEquipmentPacket gear) {
            var skin = styles.get(gear.getEntity());
            if (skin == null || (creative && gear.getEntity() == viewer)) return packet;
            var slots = gear.getSlots();
            for (int i=0;i<slots.size();i++) {
                var pair = slots.get(i);
                if (pair.getFirst() != EquipmentSlot.CHEST) continue;
                var copy = skin.render(pair.getSecond());
                if (copy == pair.getSecond()) return packet;
                var changed = new ArrayList<>(slots);
                changed.set(i,Pair.of(EquipmentSlot.CHEST,copy));
                return new ClientboundSetEquipmentPacket(gear.getEntity(),changed);
            }
        }
        // Creative clients can send their displayed stack back to the server.
        if (creative) return packet;
        if (packet instanceof ClientboundContainerSetSlotPacket slot && slot.getContainerId()==0 && slot.getSlot()==MENU_CHEST) {
            var skin = styles.get(viewer);
            if (skin == null) return packet;
            var copy = skin.render(slot.getItem());
            if (copy != slot.getItem()) return new ClientboundContainerSetSlotPacket(0,slot.getStateId(),MENU_CHEST,copy);
        } else if (packet instanceof ClientboundContainerSetContentPacket all && all.containerId()==0 && all.items().size()>MENU_CHEST) {
            var skin = styles.get(viewer);
            if (skin == null) return packet;
            var chest = all.items().get(MENU_CHEST);
            var copy = skin.render(chest);
            if (copy != chest) {
                var changed = new ArrayList<>(all.items());
                changed.set(MENU_CHEST,copy);
                return new ClientboundContainerSetContentPacket(0,all.stateId(),changed,all.carriedItem());
            }
        } else if (packet instanceof ClientboundSetPlayerInventoryPacket slot && slot.slot()==INVENTORY_CHEST) {
            var skin = styles.get(viewer);
            if (skin == null) return packet;
            var copy = skin.render(slot.contents());
            if (copy != slot.contents()) return new ClientboundSetPlayerInventoryPacket(INVENTORY_CHEST,copy);
        }
        return packet;
    }

    public void syncChest(Player player) {
        var handle = ((CraftPlayer)player).getHandle();
        var menu = handle.inventoryMenu;
        handle.connection.send(new ClientboundContainerSetSlotPacket(0,menu.getStateId(),MENU_CHEST,menu.getSlot(MENU_CHEST).getItem()));
    }

    public void attach(Player player) {
        var handle = ((CraftPlayer)player).getHandle();
        var channel = handle.connection.connection.channel;
        if (channel == null || !channel.isActive()) return;
        var viewer = new Viewer(channel,player.getEntityId(),player.getGameMode()==org.bukkit.GameMode.CREATIVE);
        var pipeline = channel.pipeline();
        // Outbound traversal runs in reverse. Handle each member after bundle unpacking.
        if (pipeline.get("encoder") == null) throw new IllegalStateException("Нет обработчика encoder");
        pipeline.addAfter("encoder",NAME,viewer);
        viewers.put(player.getUniqueId(),viewer);
    }

    public void detach(Player player) {
        var viewer = viewers.remove(player.getUniqueId());
        if (viewer == null) return;
        styles.remove(viewer.entity);
        var pipeline = viewer.channel.pipeline();
        if (pipeline.context(viewer)!=null) pipeline.remove(viewer);
    }

    public boolean select(int id, Style style) {
        var previous = style == null ? styles.remove(id) : styles.put(id,style);
        return !Objects.equals(previous,style);
    }

    public void mode(Player player,boolean creative) {
        var viewer=viewers.get(player.getUniqueId());
        if (viewer!=null) viewer.creative=creative;
    }
}


