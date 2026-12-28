package su.funtime.design.cosmetic.impl.global.effects.trigger

enum class EffectTrigger {
    ON_JOIN, ON_QUIT, ON_KILL, ON_DEATH, ON_TELEPORT, ON_RESPAWN, ON_WORLD_CHANGE;
    val id = name.lowercase()
    val effectSlot = "effect:$id"
    val soundSlot = "sound:$id"
}

