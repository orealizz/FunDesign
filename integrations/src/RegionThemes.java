package su.funtime.integration;

import com.sk89q.worldedit.util.formatting.text.Component;
import com.sk89q.worldedit.util.formatting.text.TextComponent;
import com.sk89q.worldedit.util.formatting.text.serializer.gson.GsonComponentSerializer;
import com.sk89q.worldguard.protection.flags.Flags;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.util.*;
import java.util.function.BiFunction;
import java.util.regex.Pattern;

public final class RegionThemes {
    public static volatile BiFunction<UUID,String,String> renderer;
    private static volatile Map<String,String> messages = Map.of();
    private static JavaPlugin owner;
    private static final Pattern SLOT = Pattern.compile("\\{(\\d+)}");
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.builder()
        .hexColors().useUnusualXRepeatedCharacterHexFormat().build();
    private static final MiniMessage MM = MiniMessage.builder().tags(TagResolver.resolver(
        StandardTags.color(),StandardTags.gradient(),StandardTags.decorations(),StandardTags.reset(),
        StandardTags.newline(),StandardTags.rainbow())).build();

    public static void initialize(JavaPlugin plugin) {
        owner = plugin;
        if (!new File(plugin.getDataFolder(),"messages.yml").isFile()) plugin.saveResource("messages.yml",false);
        reload();
    }
    public static void reload() {
        try {
            var yaml = new YamlConfiguration();
            yaml.load(new File(owner.getDataFolder(),"messages.yml"));
            Map<String,String> values = new HashMap<>();
            for (String key : yaml.getKeys(true)) if (yaml.isString(key)) values.put(key,yaml.getString(key));
            messages = Map.copyOf(values);
        } catch (Exception e) {
            owner.getLogger().severe("WorldGuard/messages.yml: " + e.getMessage());
        }
    }
    public static void refresh(Player ignored) {}
    public static String message(String fallback,String key) { return messages.getOrDefault(key,fallback); }
    public static String format(String fallback,String key,Object[] args) {
        var matcher = SLOT.matcher(message(fallback,key));
        var out = new StringBuilder();
        while (matcher.find()) {
            int index;
            try { index = Integer.parseInt(matcher.group(1)); } catch (NumberFormatException ignored) { continue; }
            if (index >= args.length) continue;
            matcher.appendReplacement(out,java.util.regex.Matcher.quoteReplacement(String.valueOf(args[index])));
        }
        return matcher.appendTail(out).toString();
    }
    public static String teleport(String value) { return message(value,"protection.teleport"); }
    public static String denial(String value,String what) {
        return value != null && value.equals(Flags.DENY_MESSAGE.getDefault()) ? message(value,"protection.deny").replace("%what%",message(what,"actions."+what.replace(' ','-'))) : value;
    }
    private static String expand(String text,Player player) {
        if (text == null) return null;
        if (text.equals(Flags.ENTRY_DENY_MESSAGE.getDefault())) text = message(text,"protection.entry");
        if (text.equals(Flags.EXIT_DENY_MESSAGE.getDefault())) text = message(text,"protection.exit");
        if (text.equals(Flags.TELE_MESSAGE.getDefault())) text = message(text,"protection.teleport");
        var resolve = renderer;
        return resolve == null || text.indexOf('<') < 0 ? text : resolve.apply(player == null ? null : player.getUniqueId(),text);
    }
    private static final Pattern OLD = Pattern.compile("(?i)§x(?:§[0-9a-f]){6}|§[0-9a-fk-or]");
    private static final String[] STYLES = {
        "black","dark_blue","dark_green","dark_aqua","dark_red","dark_purple","gold","gray",
        "dark_gray","blue","green","aqua","red","light_purple","yellow","white",
        "obfuscated","bold","strikethrough","underlined","italic","reset"
    };
    private static String normalize(String text) {
        if (text.indexOf('§') < 0) return text;
        return OLD.matcher(text).replaceAll(match -> {
            String code = match.group().toLowerCase(Locale.ROOT);
            if (code.length()>2) return "<reset><#"+code.substring(2).replace("§","")+">";
            int index="0123456789abcdefklmnor".indexOf(code.charAt(1));
            return (index<16 ? "<reset>" : "")+"<"+STYLES[index]+">";
        });
    }
    public static String forActor(String text,com.sk89q.worldedit.extension.platform.Actor actor) {
        return actor instanceof com.sk89q.worldguard.LocalPlayer ? text : legacy(text,null);
    }
    public static String legacy(String text,Player player) {
        var value = expand(text,player);
        if (value == null || value.indexOf('<') < 0) return value;
        return LEGACY.serialize(MM.deserialize(normalize(value)));
    }
    public static void send(CommandSender sender,String text) {
        sender.sendMessage(legacy(text,sender instanceof Player p ? p : null));
    }
    public static Component rich(Component original,Player player) {
        if (original == null) return null;
        var result = original;
        if (original instanceof TextComponent part && part.content().contains("<")) {
            var text = expand(part.content(),player);
            var parsed = MM.deserialize(normalize(text));
            if (!(parsed instanceof net.kyori.adventure.text.TextComponent t && t.content().equals(text) && t.style().isEmpty())) {
                String json = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(parsed);
                result = part.content("").children(List.of()).append(GsonComponentSerializer.INSTANCE.deserialize(json));
            }
        }
        if (!original.children().isEmpty()) {
            var children = new ArrayList<Component>();
            if (result != original) children.addAll(result.children());
            for (var child : original.children()) children.add(rich(child,player));
            result = result.children(children);
        }
        return result;
    }
}


