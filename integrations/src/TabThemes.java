package su.funtime.integration;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import me.neznamy.tab.shared.TAB;
import me.neznamy.tab.shared.platform.TabPlayer;
import me.neznamy.tab.shared.features.types.*;
import me.neznamy.tab.shared.features.playerlist.PlayerList;
import me.neznamy.tab.shared.features.nametags.PrefixSuffixManager;
import org.bukkit.entity.Player;

public final class TabThemes {
    public static volatile BiFunction<UUID,String,String> renderer;
    private static final Map<TabPlayer,Set<RefreshableFeature>> features = Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile boolean themedList, themedTeams;

    public static String expand(String raw, TabPlayer viewer, RefreshableFeature listener) {
        var resolve = renderer;
        if (raw.indexOf('<') < 0) return raw;
        var result = resolve == null ? raw : resolve.apply(viewer.getUniqueId(),raw);
        if (listener != null && (result != raw || resolve == null)) {
            if (listener instanceof PlayerList) themedList = true;
            else if (listener instanceof PrefixSuffixManager) themedTeams = true;
            else features.computeIfAbsent(viewer, p -> ConcurrentHashMap.newKeySet()).add(listener);
        }
        return result;
    }

    private static final ThreadLocal<Boolean> updating = new ThreadLocal<>();
    public static boolean changed(boolean original) { return original || Boolean.TRUE.equals(updating.get()); }

    public static void refresh(Player player) {
        var tab = TAB.getInstance();
        if (tab == null) return;
        var viewer = tab.getPlayer(player.getUniqueId());
        if (viewer == null) return;
        for (var feature : features.getOrDefault(viewer,Set.of())) {
            var thread = feature instanceof CustomThreaded custom ? custom.getCustomThread() : tab.getCpu().getProcessingThread();
            thread.execute(() -> {
                if (tab.getPlayer(viewer.getUniqueId()) != viewer) return;
                updating.set(true);
                try { feature.refresh(viewer,true); } finally { updating.remove(); }
            });
        }
        if (themedList && tab.getTabListFormatManager() instanceof PlayerList list) {
            tab.getCpu().getProcessingThread().execute(() -> {
                for (var target : tab.getOnlinePlayers()) {
                    if (target.tablistData.prefix != null && !target.tablistData.disabled.get())
                    {
                        var display = list.getTabFormat(target,viewer);
                        var layout = viewer.layoutData.currentLayout;
                        var slot = layout == null ? null : layout.view.getSlot(target);
                        if (slot != null) viewer.getTabList().updateDisplayName(slot.getUniqueId(),display);
                        else viewer.getTabList().updateDisplayName(target,display);
                    }
                }
            });
        }
        var tags = tab.getNameTagManager();
        if (themedTeams && tags != null) tags.getCustomThread().execute(() -> {
            for (var target : tab.getOnlinePlayers()) {
                if (!viewer.teamData.hasTeamRegistered(target) || target.teamData.prefix == null) continue;
                String prefix = target.teamData.prefix.getFormat(viewer);
                viewer.getScoreboard().updateTeam(target.teamData.teamName,tags.getPrefixCache().get(prefix),
                    tags.getSuffixCache().get(target.teamData.suffix.getFormat(viewer)),
                    tags.getLastColorCache().get(prefix).getLastStyle().toEnumChatFormat());
            }
        });
    }
}


