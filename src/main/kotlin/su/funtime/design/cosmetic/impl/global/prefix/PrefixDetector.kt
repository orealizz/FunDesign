package su.funtime.design.cosmetic.impl.global.prefix

import net.luckperms.api.LuckPerms
import org.bukkit.entity.Player
import su.funtime.design.configuration.design.DesignConfiguration
import su.funtime.design.cosmetic.AbstractCosmetic
import su.funtime.design.storage.Profile

class PrefixDetector(private val lp: LuckPerms, private val config: DesignConfiguration) {
    private val ranks = config.categories["prefix"].orEmpty().filterIsInstance<PrefixDesign>().associateBy { it.group }
    private fun weight(group: String) = lp.groupManager.getGroup(group)?.weight?.orElse(0)
    private fun group(p: Player) = lp.userManager.getUser(p.uniqueId)?.primaryGroup ?: "default"
    fun default(p: Player) = ranks[group(p)] ?: ranks["default"]
    fun has(p: Player, state: Profile, item: AbstractCosmetic): Boolean {
        if (item.key in state.owned || item.key == config.base || item.unlockedByDefault) return true
        if (lp.userManager.getUser(p.uniqueId)?.cachedData?.permissionData?.checkPermission(item.permission)?.asBoolean() == true) return true
        if (item !is PrefixDesign) return false
        val group = group(p)
        return item.group == group || item.group == "default" ||
            (weight(item.group) ?: return false) < (weight(group) ?: 0)
    }
}

