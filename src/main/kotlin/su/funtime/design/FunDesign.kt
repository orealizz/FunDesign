package su.funtime.design

import me.clip.placeholderapi.expansion.PlaceholderExpansion
import net.luckperms.api.LuckPermsProvider
import net.luckperms.api.event.user.UserDataRecalculateEvent
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.event.*
import org.bukkit.event.player.*
import org.bukkit.plugin.java.JavaPlugin
import su.funtime.design.api.FunDesignAPI
import su.funtime.design.command.*
import su.funtime.design.configuration.PluginConfigration
import su.funtime.design.configuration.design.DesignConfiguration
import su.funtime.design.cosmetic.*
import su.funtime.design.cosmetic.impl.global.effects.trigger.*
import su.funtime.design.cosmetic.impl.global.elytra.ElytraListener
import su.funtime.design.cosmetic.impl.global.prefix.PrefixDetector
import su.funtime.design.storage.*
import su.funtime.library.text.ThemeTags
import java.util.UUID
import java.util.concurrent.*
import java.util.logging.Level

class FunDesign : JavaPlugin(), Listener {
    val cache = DesignCache()
    lateinit var storage: DesignStorage
    @Volatile lateinit var catalog: DesignConfiguration
    lateinit var access: PrefixDetector
    lateinit var manager: CosmeticManager
    private val integrations = su.funtime.design.theme.ThemeIntegrations(this)
    val animations = su.funtime.design.cosmetic.impl.global.effects.AnimationQueue(this)
    private val triggers = TriggerListener(this)
    private val wings by lazy { ElytraListener(this) }
    private val lp by lazy { LuckPermsProvider.get() }
    private val scheduler by lazy { server.scheduler }
    @Volatile private var running = false
    private var loading = false
    private val designParameters = setOf("color_prefix","color_title","prefix","title","openbracket","closebracket","card")
    private val expansion = object : PlaceholderExpansion() {
        override fun getIdentifier() = "design"
        override fun getAuthor() = "FunTime"
        override fun getVersion() = "1.0.0"
        override fun persist() = true
        override fun onRequest(player: OfflinePlayer?, params: String): String? {
            val key = when (val input = params.lowercase()) {
                "prefcolor" -> "color_prefix"
                "titlecolor" -> "color_title"
                else -> input
            }
            if (key !in designParameters) return null
            return player?.let { cache.placeholder(it.uniqueId,key) }.orEmpty()
        }
    }

    override fun onEnable() {
        listOf("config","themes","brackets/categoryName","cards/categoryName","colors/rainbow",
            "effects/categoryName","elytras/categoryName","medals/pvp","prefixes/privileges",
            "sounds/categoryName","titles/normal").forEach {
            if (!dataFolder.resolve("$it.yml").exists()) saveResource("$it.yml",false)
        }
        catalog = DesignConfiguration(DesignConfiguration.read(dataFolder))
        storage = PluginConfigration(catalog.config,dataFolder).storage
        access = PrefixDetector(lp,catalog)
        manager = CosmeticManager(this)
        scheduler
        running = true
        FunDesignAPI.install(this)
        integrations.bind()
        ThemeTags.provider = { id -> catalog.themes.resolver(cache[id]?.theme) }
        check(expansion.register()) { "Не удалось зарегистрировать %design_...%" }
        listOf(this,triggers,wings).forEach { server.pluginManager.registerEvents(it,this) }
        lp.eventBus.subscribe(this,UserDataRecalculateEvent::class.java) { event ->
            val id = event.user.uniqueId
            if (cache[id] != null) next { refreshPermissions(id) }
        }
        getCommand("fundesign")!!.setExecutor(PluginCommand(this))
        getCommand("tdesign")!!.setExecutor(ThemeCommand(this))
        server.onlinePlayers.forEach { load(it,false) }
    }

    fun next(action: () -> Unit) {
        if (running) scheduler.runTask(this,Runnable { if (running) action() })
    }

    fun publish(p: Player, state: Profile) {
        val previous = cache[p.uniqueId]
        cache.update(p,state,catalog,access)
        if (previous == null || previous.theme != state.theme) integrations.refresh(p)
        if (previous == null || previous.active["elytra"] != state.active["elytra"]) wings.refresh(p)
    }

    private fun refreshPermissions(id: UUID) {
        val p = server.getPlayer(id) ?: return
        val old = cache[id] ?: return
        publish(p, old)
        val invalid = old.active - cache[id]!!.active.keys
        if (invalid.isNotEmpty()) manager.edit(id) { db ->
            db.copy(active = db.active.filterNot { (slot,key) -> invalid[slot] == key })
        }
    }

    fun reload(sender: org.bukkit.command.CommandSender) {
        if (loading) return sender.fail("Конфигурация уже загружается")
        loading = true
        val dir = dataFolder
        CompletableFuture.supplyAsync { DesignConfiguration.read(dir) }.whenComplete { files, failure ->
            next {
                loading = false
                try {
                    if (failure != null) throw failure
                    val updated = DesignConfiguration(files)
                    val detector = PrefixDetector(lp,updated)
                    catalog = updated
                    access = detector
                    server.onlinePlayers.forEach { p -> cache[p.uniqueId]?.let { publish(p,it); wings.refresh(p); integrations.refresh(p) } }
                    sender.ok("Конфигурация FunDesign обновлена")
                } catch (e: Exception) {
                    logger.log(Level.SEVERE,"Ошибка загрузки конфигурации",e)
                    sender.fail("Ошибка загрузки конфигурации. Подробности в консоли")
                }
            }
        }
    }

    private fun load(p: Player, joined: Boolean) {
        wings.attach(p)
        val id = p.uniqueId
        manager.edit(id).thenAccept { state ->
            if (server.getPlayer(id) !== p) return@thenAccept
            val current = cache[id] ?: return@thenAccept
            val invalid = state.active - current.active.keys
            if (invalid.isNotEmpty()) manager.edit(id) { db ->
                db.copy(active = db.active.filterNot { (slot,key) -> invalid[slot] == key })
            }
            if (joined) triggers.fire(p,EffectTrigger.ON_JOIN)
        }
    }
    @EventHandler fun join(e: PlayerJoinEvent) = load(e.player,true)
    @EventHandler fun quit(e: PlayerQuitEvent) {
        triggers.fire(e.player,EffectTrigger.ON_QUIT)
        wings.detach(e.player)
        cache.remove(e.player.uniqueId)
    }
    override fun onDisable() {
        running = false
        if (::catalog.isInitialized) server.onlinePlayers.forEach { wings.detach(it,true) }
        integrations.unbind()
        ThemeTags.provider = null
        FunDesignAPI.install(null)
        if (expansion.isRegistered) expansion.unregister()
        if (::storage.isInitialized) storage.close()
    }
}






