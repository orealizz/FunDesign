import kotlin.test.*
import net.kyori.adventure.text.minimessage.MiniMessage
import su.funtime.design.theme.ThemeManager
import su.funtime.design.storage.*
import su.funtime.design.storage.impl.*
import java.nio.file.Files
import java.util.UUID

class DesignTest {
    private val colors = mapOf("primary" to "#ff0000","secondary" to "#112233","accent" to "<gradient:#ff0000:#ff6600>")
    private val themes = ThemeManager("base",emptyMap(),mapOf("base" to colors,"dark" to mapOf("primary" to "#d15151")))
    private val mm = MiniMessage.miniMessage()
    @Test fun palettes() {
        fun checkTag(theme: String, tag: String, expected: String) {
            val json = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson()
            assertEquals(json.serialize(mm.deserialize("<$expected>Hi")),json.serialize(mm.deserialize("<$tag>Hi",themes.resolver(theme))))
        }
        checkTag("dark","primary","#d15151")
        checkTag("base","alt:secondary:#ffad21","#ffad21")
        checkTag("dark","alt:secondary:#ffad21","#112233")
        checkTag("dark","alt:gradient:#ff0000:#ff6600:primary","#d15151")
        checkTag("base","alt:gradient:#ff0000:#ff6600:primary","gradient:#ff0000:#ff6600")
        checkTag("dark","accent","gradient:#ff0000:#ff6600")
    }
    @Test fun persistence() {
        val path = Files.createTempDirectory("design").resolve("test.db")
        val id = UUID.randomUUID()
        SQLiteDesignStorage(path).use { db ->
            repeat(50) { n -> db.edit(id) { it.grant("title:$n") } }
            db.edit(id) { it.equip("title","title:1").copy(theme="dark") }.join()
        }
        SQLiteDesignStorage(path).use { db ->
            val (old,new) = db.edit(id) { it.revoke("title:1") }.join()
            assertEquals(50,old.owned.size)
            assertEquals("dark",old.theme)
            assertTrue(new.active.isEmpty())
        }
    }
    @Test fun catalog() {
        val files = su.funtime.design.configuration.design.DesignConfiguration.read(java.io.File("src/main/resources"))
        val config = su.funtime.design.configuration.design.DesignConfiguration(files)
        assertEquals(9,config.categories.size)
        val color = config.items.getValue("color:smoke")
        val equipped = Profile().grant(color.key).equip(color.position("title"),color.key).equip(color.position("prefix"),color.key)
        assertEquals(2,equipped.active.size)
        assertTrue(equipped.revoke(color.key).active.isEmpty())
        assertFailsWith<IllegalArgumentException> { config.items.getValue("sound:bell").position("on_kill") }
        val listener = su.funtime.design.cosmetic.impl.profile.medal.MedalListener(config)
        val partial = listener.progress(Profile(),"velikiy",4)
        assertTrue(partial.owned.isEmpty())
        assertTrue("medal:velikiy" in listener.progress(partial,"velikiy",1).owned)
        assertFailsWith<IllegalArgumentException> {
            su.funtime.design.configuration.design.DesignConfiguration(files + ("colors/duplicate.yml" to files.getValue("colors/rainbow.yml")))
        }
    }
    @Test fun libraryIntegration() {
        val id = UUID.randomUUID()
        val user = java.lang.reflect.Proxy.newProxyInstance(javaClass.classLoader,
            arrayOf(org.bukkit.OfflinePlayer::class.java)) { _,method,_ ->
            if (method.name == "getUniqueId") id else error(method.name)
        } as org.bukkit.OfflinePlayer
        su.funtime.library.text.ThemeTags.provider = { themes.resolver(if (it == id) "dark" else null) }
        try {
            val result = su.funtime.library.text.TextFormatter.format("<primary><person>",user,"person" to "<red>Hello")
            val json = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().serialize(result)
            assertTrue(json.contains("#d15151",ignoreCase=true),json)
            assertTrue(json.contains("<red>Hello"),json)
        } finally {
            su.funtime.library.text.ThemeTags.provider = null
        }
    }
    @Test fun hostParsers() {
        val tags = "<primary>Hello</primary> <alt:gradient:#ff0000:#ff6600:primary>World</alt>"
        assertEquals("<#ff0000>Hello</#ff0000> <gradient:#ff0000:#ff6600>World</gradient>",themes.expand("base",tags))
        assertEquals("<#d15151>Hello</#d15151> <#d15151>World</#d15151>",themes.expand("dark",tags))
        assertEquals("<#112233>Hi",themes.expand("dark","<alt:secondary:#ffad21>Hi"))
        val unrelated = "<bold>%player_name% <gradient:#123456:#000000>Test</gradient>"
        assertSame(unrelated,themes.expand("base",unrelated))
        assertEquals("<gradient:#ff0000:#ff6600>X</gradient>",themes.expand("dark","<accent>X</accent>"))
        assertEquals(mm.deserialize("<#d15151>Hello</#d15151>"),mm.deserialize(themes.expand("dark","<primary>Hello</primary>")))
    }
    @Test fun repeatedLinesStayIsolated() {
        val input = "<primary>Сервер</primary>"
        val first = themes.expand("base",input)
        assertSame(first,themes.expand("base",input))
        assertNotEquals(first,themes.expand("dark",input))
        // Equal Java hashes must never substitute another player's text.
        assertEquals("<Aa>".hashCode(),"<BB>".hashCode())
        assertEquals("<Aa>",themes.expand("dark","<Aa>"))
        assertEquals("<BB>",themes.expand("dark","<BB>"))
        repeat(1500) { n -> assertEquals("<#112233>$n",themes.expand("dark","<secondary>$n")) }
        assertEquals(first,themes.expand("base",input))
    }

    @Test fun repeatGrantAndEquip() {
        val profile = Profile().grant("elytra:slime").equip("elytra","elytra:slime")
        assertSame(profile,profile.grant("elytra:slime"))
        assertSame(profile,profile.equip("elytra","elytra:slime"))
        assertTrue(profile.revoke("elytra:slime").active.isEmpty())
    }
}
