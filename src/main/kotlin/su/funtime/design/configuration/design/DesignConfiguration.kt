package su.funtime.design.configuration.design

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration

import su.funtime.design.cosmetic.*
import su.funtime.design.cosmetic.impl.profile.medal.ProfileMedal
import su.funtime.design.configuration.ThemesConfiguration
import su.funtime.design.cosmetic.impl.global.effects.trigger.EffectTrigger
import su.funtime.design.storage.Profile
import java.io.File

val folders = mapOf("prefix" to "prefixes", "title" to "titles", "bracket" to "brackets",
    "color" to "colors", "medal" to "medals", "effect" to "effects", "sound" to "sounds",
    "elytra" to "elytras", "card" to "cards")
val triggers = EffectTrigger.entries.map { it.id }
fun options(type: String) = when(type) {
    "color" -> listOf("prefix","title")
    "sound","effect" -> triggers
    else -> emptyList()
}
fun slot(type: String, option: String?): String {
    require(type in folders)
    val opts = options(type)
    if (opts.isEmpty()) { require(option == null); return type }
    val value = option ?: if (type == "color") "prefix" else null
    require(value in opts) { "Укажите " + opts.joinToString() }
    return "$type:$value"
}
fun ConfigurationSection.section(path: String) = requireNotNull(getConfigurationSection(path)) { "Нет раздела $path" }
fun ConfigurationSection.str(path: String, fallback: String = "") = getString(path) ?: fallback

class DesignConfiguration(files: Map<String,String>) {
    private val yaml = files.mapValues { (file, text) ->
        try { YamlConfiguration().apply { loadFromString(text) } }
        catch (e: Exception) { throw IllegalArgumentException(file,e) }
    }
    val config = yaml.getValue("config.yml")
    val themes = ThemesConfiguration.load(yaml.getValue("themes.yml"))
    val items = buildMap<String,AbstractCosmetic> {
        folders.forEach { (type,folder) ->
            yaml.filterKeys { it.startsWith("$folder/") }.values.forEach { file ->
                val root = file.section(folder)
                for (id in root.getKeys(false)) {
                    require(id.matches(Regex("[\\p{L}0-9_-]+")))
                    val item = CosmeticRegistry.create(type,id,root.section(id))
                    require(put(item.key,item) == null) { "Повторяется ${item.key}" }
                }
            }
        }
    }
    val categories = items.values.groupBy { it.type }
    val base = "bracket:" + config.str("default.brackets","base")
    init {
        require(base in items)
        items.values.filterIsInstance<ProfileMedal>().forEach { require(it.reward == null || it.reward in items) }
    }
    fun grant(profile: Profile, key: String): Profile {
        val design = items.getValue(key)
        val result = profile.grant(key)
        return if (design is ProfileMedal && design.reward != null) result.grant(design.reward) else result
    }
    companion object {
        fun read(dir: File) = dir.walkTopDown().filter { it.isFile && it.extension == "yml" }
            .associate { it.relativeTo(dir).invariantSeparatorsPath to it.readText() }
    }
}
