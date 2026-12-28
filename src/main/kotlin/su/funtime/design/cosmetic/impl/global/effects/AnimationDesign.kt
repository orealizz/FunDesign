package su.funtime.design.cosmetic.impl.global.effects

import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.configuration.ConfigurationSection
import su.funtime.design.FunDesign
import org.bukkit.scheduler.BukkitTask
import su.funtime.design.cosmetic.AbstractCosmetic
import kotlin.math.*

class AnimationDesign(id: String, data: ConfigurationSection) : AbstractCosmetic("effect",id,data) {
    init { require(id in setOf("divine_pillar","orbit","nova")) }
    private val particle = when(id) {
        "orbit" -> Particle.END_ROD
        "nova" -> Particle.FLAME
        else -> Particle.TOTEM_OF_UNDYING
    }
    private data class Point(val x: Double, val y: Double, val z: Double)
    private val count = if (id == "orbit") 4 else 12
    private val frames = Array(16) { frame ->
        val t = frame / 15.0

        Array(count) { i ->
            val a = i * 2 * PI / count + t * 5
            val radius = when(id) {
                "orbit" -> 0.85
                "nova" -> 0.25 + 2.4 * (2*t - t*t)
                else -> 0.2 + 0.5 * (1-t)
            }
            val y = when(id) {
                "orbit" -> 0.3 + 1.7*t + 0.25*sin(a*2)
                "nova" -> 0.2 + 3*t - 2.8*t*t
                else -> 5.0*(1-t) + i*0.08
            }
            Point(radius*cos(a),y,radius*sin(a))
        }
    }

    fun play(plugin: FunDesign, at: Location) = plugin.animations.start(this,at)

    internal fun draw(at: Location, frame: Int): Boolean {
        val world = at.world
        if (!world.isChunkLoaded(at.blockX shr 4,at.blockZ shr 4)) return false
        for (point in frames[frame]) {
            world.spawnParticle(particle,at.x+point.x,at.y+point.y,at.z+point.z,1,0.0,0.0,0.0,0.0)
        }
        return frame < frames.lastIndex
    }
}

// One synchronous task, only while there are visible effects.
class AnimationQueue(private val plugin: FunDesign) : Runnable {
    private class Playback(val effect: AnimationDesign, val at: Location, var frame: Int = 0)
    private val active = ArrayDeque<Playback>()
    private var task: BukkitTask? = null

    fun start(effect: AnimationDesign, at: Location) {
        active.addLast(Playback(effect,at.clone()))
        if (task == null) task = plugin.server.scheduler.runTaskTimer(plugin,this,0L,1L)
    }

    override fun run() {
        repeat(active.size) {
            val current = active.removeFirst()
            if (current.effect.draw(current.at,current.frame++)) active.addLast(current)
        }
        if (active.isEmpty()) {
            task?.cancel()
            task = null
        }
    }
}
