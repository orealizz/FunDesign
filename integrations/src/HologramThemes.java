package su.funtime.integration;

import com.fancyinnovations.fancyholograms.api.FancyHolograms;
import org.bukkit.entity.Player;
import java.util.UUID;
import com.fancyinnovations.fancyholograms.api.hologram.Hologram;
import com.google.common.cache.Cache;
import java.lang.reflect.Field;
import java.util.function.BiFunction;

public final class HologramThemes {
    private static final Field cache;
    static {
        try {
            cache = Hologram.class.getDeclaredField("cachedTextPerPlayer");
            cache.setAccessible(true);
        } catch (ReflectiveOperationException e) { throw new ExceptionInInitializerError(e); }
    }

    public static volatile BiFunction<UUID,String,String> renderer;

    public static String expand(String text, Player viewer) {
        var resolve = renderer;
        return resolve == null || text.indexOf('<') < 0 ? text :
            resolve.apply(viewer == null ? null : viewer.getUniqueId(),text);
    }

    public static void refresh(Player viewer) throws IllegalAccessException {
        var api = FancyHolograms.get();
        if (api == null) return;
        var id = viewer.getUniqueId();
        for (var hologram : api.getRegistry().getAll()) {
            if (!hologram.isViewer(id)) continue;
            ((Cache<?,?>)cache.get(hologram)).invalidate(id);
            hologram.updateFor(viewer);
        }
    }
}

