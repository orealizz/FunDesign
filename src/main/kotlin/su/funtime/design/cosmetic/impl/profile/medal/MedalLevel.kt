package su.funtime.design.cosmetic.impl.profile.medal

data class MedalLevel(val id: String, val target: Long) { init { require(target > 0) } }
