package su.funtime.design.api.event.theme

import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.UUID

class ThemeAppliedEvent(val playerId: UUID, val theme: String) : Event() {
    override fun getHandlers() = HANDLERS
    companion object {
        private val HANDLERS = HandlerList()
        @JvmStatic fun getHandlerList() = HANDLERS
    }
}

