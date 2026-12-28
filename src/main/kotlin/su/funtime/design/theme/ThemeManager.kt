package su.funtime.design.theme

import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.minimessage.Context
import net.kyori.adventure.text.minimessage.tag.Tag
import net.kyori.adventure.text.minimessage.tag.resolver.ArgumentQueue
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags
import java.util.function.Supplier

private class Stops(val colors: List<Tag.Argument>) : ArgumentQueue {
    private var i = 0
    override fun hasNext() = i < colors.size
    override fun reset() { i = 0 }
    override fun peek(): Tag.Argument? = colors.getOrNull(i)
    override fun pop() = checkNotNull(peek()).also { i++ }
    override fun popOr(message: String) = pop()
    override fun popOr(message: Supplier<String>) = pop()
}

class ThemeManager(val default: String, val names: Map<String,String>, palettes: Map<String,Map<String,String>>) {
    private val resolvers = palettes.mapValues { (id, entries) ->
        val colors = (palettes.getValue(default) + entries).mapValues { (_, value) ->
            value.removeSurrounding("<", ">").removePrefix("gradient:").split(':').also {
                require(it.all { c -> c.matches(Regex("#[a-fA-F0-9]{6}")) }) { "Некорректный цвет $id / $value" }
            }
        }
        // Adventure seals Tag.Argument. Parse configured stops once, create a fresh gradient per message.
        val parsed = colors.values.distinct().filter { it.size > 1 }.associateWith { stops ->
            var result = emptyList<Tag.Argument>()
            val capture = TagResolver.resolver("stops") { queue, _ ->
                result = buildList { while (queue.hasNext()) add(queue.pop()) }
                Tag.selfClosingInserting(net.kyori.adventure.text.Component.empty())
            }
            net.kyori.adventure.text.minimessage.MiniMessage.miniMessage().deserialize("<stops:" + stops.joinToString(":") + ">",capture)
            result
        }
        fun tag(values: List<String>, context: Context, raw: List<Tag.Argument>? = null): Tag {
            if (values.size == 1) return Tag.styling(requireNotNull(TextColor.fromHexString(values.first())))
            return requireNotNull(StandardTags.gradient().resolve("gradient", Stops(raw ?: parsed.getValue(values)), context))
        }
        val builder = TagResolver.builder()
        colors.forEach { (name, value) ->
            require(name != "alt" && !StandardTags.defaults().has(name)) { "Занятый тег $name" }
            builder.tag(name) { _, ctx -> tag(value, ctx) }
        }
        builder.tag("alt") { queue, ctx ->
            val raw = buildList { while (queue.hasNext()) add(queue.pop()) }
            val args = raw.map { it.value() }
            val gradient = args.firstOrNull() == "gradient"
            if (if (gradient) args.size < 4 else args.size != 2) throw ctx.newException("Неверные аргументы alt")
            val key = if (gradient) args.last() else args.first()
            val explicit = if (gradient) args.subList(1, args.lastIndex) else args.drop(1)
            if (explicit.any { TextColor.fromHexString(it) == null }) throw ctx.newException("Неверный HEX")
            if (id == default) tag(explicit,ctx,if (gradient) raw.subList(1,raw.lastIndex) else null)
            else tag(colors[key] ?: throw ctx.newException("Неизвестный цвет $key"),ctx)
        }
        builder.build()
    }
    init { require(default in resolvers) }
    fun resolver(id: String?) = resolvers[id] ?: resolvers.getValue(default)
    private val native = palettes.mapValues { (_, entries) ->
        (palettes.getValue(default) + entries).mapValues { it.value.removeSurrounding("<",">") }
    }
    private val token = Regex("""(?<!\\)<(/?)([a-zA-Z0-9_-]+)(:[^<>]*)?>""")
    private val hex = Regex("#[a-fA-F0-9]{6}")

    // Preserve all unrelated markup for each host plugin's own parser.
    fun expand(id: String?, text: String): String {
        if ('<' !in text) return text
        val theme = id?.takeIf { it in native } ?: default
        if (text.length > 512) return render(theme,text)
        val cache = lines.getValue(theme)
        val hash = text.hashCode()
        val index = (hash xor (hash ushr 16)) and (cache.length()-1)
        val hit = cache.get(index)
        if (hit != null && hit.source == text) return hit.result
        val expanded = render(theme,text)
        cache.set(index,Line(text,expanded))
        return expanded
    }

    // Fixed-size per-palette cache. Dynamic placeholders cannot grow it indefinitely.
    private data class Line(val source: String, val result: String)
    private val lines = native.mapValues { java.util.concurrent.atomic.AtomicReferenceArray<Line>(512) }

    private fun render(theme: String,text: String): String {
        val palette = native.getValue(theme)
        var output: StringBuilder? = null
        var offset = 0
        var alternatives: ArrayDeque<String>? = null
        for (match in token.findAll(text)) {
            val (end,key,tail) = match.destructured
            val name = key.lowercase()
            val value = when {
                name == "alt" && end == "/" -> alternatives?.removeLastOrNull() ?: continue
                name == "alt" -> {
                    val args = tail.drop(1).split(':')
                    val gradient = args[0] == "gradient"
                    if (if (gradient) args.size < 4 else args.size != 2) continue
                    val colors = if (gradient) args.subList(1,args.lastIndex) else args.drop(1)
                    if (!colors.all(hex::matches)) continue
                    val alt = if (theme != default) palette[if (gradient) args.last() else args.first()] ?: continue
                        else if (gradient) "gradient:" + colors.joinToString(":") else colors.first()
                    if (alternatives == null) alternatives = ArrayDeque()
                    alternatives.addLast(alt)
                    alt
                }
                tail.isEmpty() -> palette[name] ?: continue
                else -> continue
            }
            if (output == null) output = StringBuilder(text.length + 16)
            output.append(text,offset,match.range.first).append('<').append(end)
                .append(if (end.isEmpty()) value else value.substringBefore(':')).append('>')
            offset = match.range.last+1
        }
        return output?.append(text,offset,text.length)?.toString() ?: text
    }
}


