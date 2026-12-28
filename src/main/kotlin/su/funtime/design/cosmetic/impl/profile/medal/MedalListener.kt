package su.funtime.design.cosmetic.impl.profile.medal

import su.funtime.design.configuration.design.DesignConfiguration
import su.funtime.design.storage.Profile

// Progress is supplied by the owning game mode through FunDesignAPI.
class MedalListener(private val config: DesignConfiguration) {
    fun progress(profile: Profile, id: String, delta: Long): Profile {
        require(delta > 0)
        val medal = config.items.getValue("medal:$id") as ProfileMedal
        val total = Math.addExact(profile.progress[id] ?: 0L, delta)
        val next = profile.copy(progress = profile.progress + (id to total))
        return if (medal.target > 0 && total >= medal.target && medal.key !in next.owned)
            config.grant(next,medal.key) else next
    }
}
