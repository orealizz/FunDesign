import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.util.*;
import java.util.jar.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static org.objectweb.asm.Opcodes.*;

public final class BuildPlugins {
    static final String PKG="su/funtime/integration/", WG=PKG+"RegionThemes", TAB=PKG+"TabThemes", FH=PKG+"HologramThemes";
    static final String STR="Ljava/lang/String;", PLAYER="Lorg/bukkit/entity/Player;", TP="Lme/neznamy/tab/shared/platform/TabPlayer;",
        FEATURE="Lme/neznamy/tab/shared/features/types/RefreshableFeature;", COMP="Lcom/sk89q/worldedit/util/formatting/text/Component;";
    static final Map<String,String> messages=new TreeMap<>();
    static final Map<String,String> actions=Map.ofEntries(
        Map.entry("place fire","разжигать огонь"),Map.entry("use frostwalker","замораживать воду"),
        Map.entry("place that block","ставить блоки"),Map.entry("use dynamite","использовать динамит"),
        Map.entry("break that block","ломать блоки"),Map.entry("use that","использовать этот предмет"),
        Map.entry("open that","открывать контейнеры"),Map.entry("take that","забирать предметы"),
        Map.entry("sleep","спать"),Map.entry("use anchors","использовать якоря возрождения"),
        Map.entry("use explosives","использовать взрывчатку"),Map.entry("place vehicles","ставить транспорт"),
        Map.entry("drop items","выбрасывать предметы"),Map.entry("drop XP","выбрасывать опыт"),
        Map.entry("use lingering potions","использовать оседающие зелья"),Map.entry("place things","размещать объекты"),
        Map.entry("break vehicles","ломать транспорт"),Map.entry("pick up items","подбирать предметы"),
        Map.entry("break things","ломать объекты"),Map.entry("change that","изменять этот объект"),
        Map.entry("ride that","садиться на транспорт"),Map.entry("hit that","атаковать эту цель"),
        Map.entry("PvP","атаковать игроков"),Map.entry("damage that","наносить урон"),Map.entry("harm that","причинять вред"));
    static int properties, holograms, wgHooks;
    static Path classes,base,out;
    public static void main(String[] args) throws Exception {
        classes=Path.of(args[0]); base=Path.of(args[1]); out=Path.of(args[2]);
        Files.createDirectories(out);
        build("TAB.v6.2.1.jar",TAB);
        build("FancyHolograms-3.0.0-SNAPSHOT.95.jar",FH);
        build("worldguard-bukkit-7.0.21.jar",WG);
        if(properties < 2 || holograms!=1 || wgHooks<4 || messages.size()<50)
            throw new IllegalStateException("Unsupported input plugins: "+properties+"/"+holograms+"/"+wgHooks+"/"+messages.size());
        System.out.println("TAB returns: "+properties+", hologram parser: "+holograms+", WorldGuard messages: "+messages.size());
    }

    static void put(JarOutputStream jar,String file,byte[] bytes) throws Exception {
        jar.putNextEntry(new JarEntry(file)); jar.write(bytes); jar.closeEntry();
    }
    static void build(String file,String bridge) throws Exception {
        try(var input=new JarFile(base.resolve(file).toFile());
            var target=new JarOutputStream(new java.io.BufferedOutputStream(Files.newOutputStream(out.resolve(file))))) {
            for (var entry : Collections.list(input.entries())) {
                String name=entry.getName();
                byte[] bytes;
                try(var stream=input.getInputStream(entry)){bytes=stream.readAllBytes();}
                if(name.equals("me/neznamy/tab/shared/Property.class") ||
                   name.equals("com/fancyinnovations/fancyholograms/api/hologram/Hologram.class") ||
                   (bridge.equals(WG) && name.startsWith("com/sk89q/worldguard/") && !name.contains("/libs/") && !name.contains("/internal/abstraction/") && name.endsWith(".class"))) {
                    var c=new ClassNode();
                    var reader=new ClassReader(bytes);
                    reader.accept(c,0);
                    boolean edited=false;
                    for(var m : List.copyOf(c.methods)) {
                        if(bridge.equals(TAB)) edited |= tab(c,m);
                        else if(bridge.equals(FH)) edited |= hologram(m);
                        else edited |= worldguard(c,m);
                    }
                    if(c.name.equals("com/sk89q/worldguard/bukkit/BukkitPlayer")) {
                        for(var method:List.of("print","printDebug","printError")) override(c,method,STR);
                        override(c,"print",COMP);
                        edited=true;
                    }
                    if(edited) {
                        var writer=new ClassWriter(reader,ClassWriter.COMPUTE_MAXS);
                        c.accept(writer);
                        bytes=writer.toByteArray();
                    }
                }
                put(target,name,bytes);
            }
            put(target,bridge+".class",Files.readAllBytes(classes.resolve(bridge+".class")));
            if(bridge.equals(WG)) {
                actions.forEach((action,translation) -> messages.put("actions."+action.replace(' ','-'),translation));
                messages.put("protection.deny","<error>[✘] <standard>Здесь нельзя <secondary>%what%<standard>.");
                messages.put("protection.entry","<error>[✘] <standard>Вход в этот регион запрещён.");
                messages.put("protection.exit","<error>[✘] <standard>Выход из этого региона запрещён.");
                messages.put("protection.teleport","<success>[✔] <standard>Вы телепортированы в регион <secondary>%id%<standard>.");
                messages.replaceAll((key,value) -> switch(value) {
                    case "chat" -> "писать в чат";
                    case "create portals" -> "создавать порталы";
                    case "use {0}" -> "использовать команду {0}";
                    case "WorldGuard configuration reloaded." -> "<success>[✔] <standard>Конфигурация WorldGuard обновлена.";
                    case "{0}You don't have permission." -> "<error>[✘] <standard>Недостаточно прав.";
                    case "A new region has been made named '%s'.", "A new region has been claimed named '%s'." ->
                        "<success>[✔] <standard>Создан регион <secondary>%s<standard>.";
                    case "Region '%s' has been updated with a new area." -> "<success>[✔] <standard>Границы региона <secondary>%s <standard>обновлены.";
                    case "Region '%s' updated with new members." -> "<success>[✔] <standard>Участники добавлены в регион <secondary>%s<standard>.";
                    case "Region '%s' updated with new owners." -> "<success>[✔] <standard>Владельцы добавлены в регион <secondary>%s<standard>.";
                    case "Region '%s' updated with members removed." -> "<success>[✔] <standard>Участники удалены из региона <secondary>%s<standard>.";
                    case "Region '%s' updated with owners removed." -> "<success>[✔] <standard>Владельцы удалены из региона <secondary>%s<standard>.";
                    case "No region could be found with the name of '{0}'." -> "<error>[✘] <standard>Регион <secondary>{0} <standard>не найден.";
                    case "This region is too large to claim." -> "<error>[✘] <standard>Размер региона превышает лимит.";
                    case "This region overlaps with someone else's region." -> "<error>[✘] <standard>Выделение пересекается с чужим регионом.";
                    case "Successfully removed {0}." -> "<success>[✔] <standard>Удалено <secondary>{0}<standard>.";
                    default -> value;
                });
                StringBuilder yaml=new StringBuilder("# WorldGuard 7.0.21 • Теги тем FunDesign. Сохраняйте {0}, {1}, %what% и %id%.\n");
                String section="";
                for(var e:messages.entrySet()) {
                    String[] key=e.getKey().split("\\.",2);
                    if(!section.equals(key[0])) { section=key[0]; yaml.append("\n").append(section).append(":\n"); }
                    yaml.append("  ").append(key[1]).append(": \"").append(e.getValue().replace("\\","\\\\").replace("\"","\\\"")
                        .replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")).append("\"\n");
                }
                var bytes=yaml.toString().getBytes(StandardCharsets.UTF_8);
                put(target,"messages.yml",bytes);
                Files.write(out.resolve("messages.yml"),bytes);
            }
        }
    }
    static MethodInsnNode call(String owner,String name,String desc) {
        return new MethodInsnNode(INVOKESTATIC,owner,name,desc,false);
    }
    static boolean tab(ClassNode c,MethodNode m) {
        if(!Set.of("get","getFormat","update").contains(m.name)) return false;
        for(var ins:m.instructions.toArray()) {
            if(m.name.equals("update") && ins.getOpcode()==IRETURN)
                m.instructions.insertBefore(ins,call(TAB,"changed","(Z)Z"));
            if(ins.getOpcode()!=ARETURN) continue;
            var extra=new InsnList();
            if(m.name.equals("getFormat")) extra.add(new VarInsnNode(ALOAD,1));
            else {
                extra.add(new VarInsnNode(ALOAD,0));
                extra.add(new FieldInsnNode(GETFIELD,c.name,"owner",TP));
            }
            extra.add(new VarInsnNode(ALOAD,0));
            extra.add(new FieldInsnNode(GETFIELD,c.name,"listener",FEATURE));
            extra.add(call(TAB,"expand","("+STR+TP+FEATURE+")"+STR));
            m.instructions.insertBefore(ins,extra);
            properties++;
        }
        return true;
    }
    static boolean hologram(MethodNode m) {
        if(!m.name.equals("getShownText")) return false;
        for(var ins:m.instructions.toArray()) if(ins instanceof MethodInsnNode call && call.name.equals("translate") && call.owner.endsWith("/PaperColor")) {
            // Resolve after the viewer-specific cache lookup, before native placeholder/colour handling.
            var extra=new InsnList();
            extra.add(call(FH,"expand","("+STR+PLAYER+")"+STR));
            extra.add(new VarInsnNode(ALOAD,1));
            m.instructions.insertBefore(ins,extra);
            holograms++;
        }
        return true;
    }

    static InsnList prepare(ClassNode c,int slot,String type) {
        var list=new InsnList();
        list.add(new VarInsnNode(ALOAD,slot));
        list.add(new VarInsnNode(ALOAD,0));
        list.add(new MethodInsnNode(INVOKEVIRTUAL,c.name,"getPlayer","()"+PLAYER,false));
        list.add(call(WG,type.equals(COMP)?"rich":"legacy","("+type+PLAYER+")"+type));
        list.add(new VarInsnNode(ASTORE,slot));
        return list;
    }
    static void override(ClassNode c,String name,String type) {
        String desc="("+type+")V";
        if(c.methods.stream().anyMatch(m -> m.name.equals(name)&&m.desc.equals(desc))) return;
        var m=new MethodNode(ACC_PUBLIC,name,desc,null,null);
        m.instructions.add(prepare(c,1,type));
        m.visitVarInsn(ALOAD,0); m.visitVarInsn(ALOAD,1);
        m.visitMethodInsn(INVOKESPECIAL,c.superName,name,desc,false);m.visitInsn(RETURN);
        c.methods.add(m);
    }

    static boolean worldguard(ClassNode c,MethodNode m) {
        var before=m.instructions.size();
        String simple=c.name.substring(c.name.lastIndexOf('/')+1);
        if(simple.equals("WorldGuardPlugin") && m.name.equals("onEnable")) {
            var init=new InsnList();
            init.add(new VarInsnNode(ALOAD,0));
            init.add(call(WG,"initialize","(Lorg/bukkit/plugin/java/JavaPlugin;)V"));
            m.instructions.insert(init);wgHooks++;
        }
        if(simple.equals("WorldGuardCommands") && m.name.equals("reload")) {
            m.instructions.insert(call(WG,"reload","()V")); wgHooks++;
        }
        if(simple.equals("BukkitPlayer") && (m.name.equals("printRaw") || m.name.equals("sendTitle"))) {
            m.instructions.insert(prepare(c,1,STR));
            if(m.name.equals("sendTitle")) m.instructions.insert(prepare(c,2,STR));
            wgHooks++;
        }
        if(simple.equals("RegionProtectionListener") && m.name.equals("formatAndSendDenyMessage")) {
            var patch=new InsnList();
            patch.add(new VarInsnNode(ALOAD,2));
            patch.add(new VarInsnNode(ALOAD,0));
            patch.add(call(WG,"denial","("+STR+STR+")"+STR));
            patch.add(new VarInsnNode(ASTORE,2));
            m.instructions.insert(patch);wgHooks++;
        }
        for(var ins:m.instructions.toArray()) {
            if (simple.equals("RegionCommands") && m.name.equals("teleport") && ins instanceof MethodInsnNode get && get.name.equals("getDefault")) {
                var next=ins.getNext();
                if(next instanceof TypeInsnNode cast && cast.desc.equals("java/lang/String"))
                    m.instructions.insert(next,call(WG,"teleport","("+STR+")"+STR));
            }
            if (ins instanceof MethodInsnNode actor && actor.owner.equals("com/sk89q/worldedit/extension/platform/Actor") &&
                actor.name.matches("print|printRaw|printDebug|printError") && actor.desc.equals("("+STR+")V")) {
                var prefix=new InsnList();
                prefix.add(new InsnNode(SWAP));
                prefix.add(new InsnNode(DUP_X1));
                prefix.add(call(WG,"forActor","("+STR+"Lcom/sk89q/worldedit/extension/platform/Actor;)"+STR));
                m.instructions.insertBefore(ins,prefix);
            }
            if(ins instanceof MethodInsnNode send && send.name.equals("sendMessage") && send.desc.equals("("+STR+")V") &&
                Set.of("org/bukkit/command/CommandSender","org/bukkit/entity/Player","org/bukkit/command/ConsoleCommandSender").contains(send.owner)) {
                m.instructions.set(ins,call(WG,"send","(Lorg/bukkit/command/CommandSender;"+STR+")V"));
                continue;
            }
            // Only player-facing subsystems. Never expose storage SQL, permissions, CLI or dependencies.
            if (!simple.matches("(BlockedPotionsListener|BukkitDebugHandler|BukkitStringMatcher|ChestProtectionListener|DefaultDomain|FlagHelperBox|GeneralCommands|LocationFlag|MemberCommands|Notify|RegionCommands|RegionCommandsBase|RegionLister|RegionPrintoutBuilder|RegionProtectionListener|RegionRemover|Session|StringMatcher|TellAction|ToggleCommands|WorldGuardCommands|WorldGuardEntityListener|WorldGuardPlayerListener|WorldGuardPlugin)([$].*)?")
                && !(simple.equals("WorldGuard") && m.name.equals("checkPlayer"))) continue;
            if(m.name.equals("<clinit>") || simple.endsWith("Configuration") || simple.equals("Flags")) continue;
            if(ins instanceof LdcInsnNode constant && constant.cst instanceof String text && candidate(ins,text)) {
                var patch=new InsnList();
                patch.add(new LdcInsnNode(key(simple,m.name,text)));
                patch.add(call(WG,"message","("+STR+STR+")"+STR));
                m.instructions.insert(ins,patch);
            } else if(ins instanceof InvokeDynamicInsnNode concat && concat.name.equals("makeConcatWithConstants") &&
                concat.bsmArgs.length==1 && concat.bsmArgs[0] instanceof String recipe && candidate(ins,recipe)) {
                replaceConcat(m,concat,recipe,simple);
            }
        }
        return before!=m.instructions.size();
    }

    static boolean candidate(AbstractInsnNode ins,String text) {
        if(text.startsWith("worldguard.") || text.startsWith("http") || text.startsWith("/") || text.equals("%what%") || text.equals("ride that")) return false;
        if(text.contains("%s") && text.contains(" ") && !text.contains("://") && !text.toLowerCase(Locale.ROOT).startsWith("select ")) return true;
        if(text.startsWith("Failed to ") || text.startsWith("Please wait") || text.startsWith("(Please wait")) return true;
        if(text.isBlank() || text.length()<2 || !text.matches("(?s).*\\p{L}.*")) return false;
        for(int i=0;i<10 && (ins=ins.getNext())!=null;i++) {
            if(ins.getOpcode()<0) continue;
            if(ins instanceof MethodInsnNode fn) {
                if(fn.name.matches("print|printError|printRaw|printDebug|sendMessage|sendMessageAfterDelay|onSuccess|onFailure|sendError|sendStringToChat|sendStringToTitle|tellErrorMessage|formatAndSendDenyMessage|broadcast|broadcastNotification|sendNotification|appendText|sendTitle|teleport|deny|setMessage")) return true;
                if(fn.owner.endsWith("/TextComponent") && fn.name.matches("of|content|builder")) return !text.startsWith("/") || text.contains(" ");
                if(fn.name.equals("<init>") && fn.owner.matches(".*(Command|Permission|Usage|Region|Invalid|Authorization|Protection).*Exception")) return true;
                if(!fn.name.matches("valueOf|toString|format|color|replace|translateAlternateColorCodes|of|asList|append")) return false;
            }
            if(ins.getOpcode()==ASTORE || ins.getOpcode()==RETURN || ins.getOpcode()==ARETURN || ins instanceof InvokeDynamicInsnNode) return false;
        }
        return false;
    }
    static String key(String simple,String method,String text) {
        String prefix=simple.replace('$','-')+"."+method.replaceAll("[^a-zA-Z0-9_-]","-");
        String key=prefix;
        int n=1;
        while(messages.containsKey(key) && !messages.get(key).equals(text)) key=prefix+"-"+(++n);
        messages.put(key,text);
        return key;
    }
    static void replaceConcat(MethodNode m,InvokeDynamicInsnNode ins,String recipe,String simple) {
        var types=Type.getArgumentTypes(ins.desc);
        StringBuilder text=new StringBuilder();
        int slot=0;
        for(char ch:recipe.toCharArray()) if(ch==1) text.append('{').append(slot++).append('}'); else text.append(ch);
        if(slot!=types.length) return;
        var patch=new InsnList();
        int[] locals=new int[types.length];
        for(int i=types.length-1;i>=0;i--) {
            locals[i]=m.maxLocals;
            m.maxLocals+=types[i].getSize();
            patch.add(new VarInsnNode(types[i].getOpcode(ISTORE),locals[i]));
        }
        patch.add(new LdcInsnNode(text.toString()));
        patch.add(new LdcInsnNode(key(simple,m.name,text.toString())));
        patch.add(new LdcInsnNode(types.length));patch.add(new TypeInsnNode(ANEWARRAY,"java/lang/Object"));
        for(int i=0;i<types.length;i++) {
            patch.add(new InsnNode(DUP));patch.add(new LdcInsnNode(i));
            patch.add(new VarInsnNode(types[i].getOpcode(ILOAD),locals[i]));
            if(types[i].getSort()<Type.ARRAY) {
                String type=types[i].getDescriptor();
                if(type.equals("B") || type.equals("S")) type="I";
                patch.add(call("java/lang/String","valueOf","("+type+")"+STR));
            }
            patch.add(new InsnNode(AASTORE));
        }
        patch.add(call(WG,"format","("+STR+STR+"[Ljava/lang/Object;)"+STR));
        m.instructions.insertBefore(ins,patch);m.instructions.remove(ins);
    }
}



