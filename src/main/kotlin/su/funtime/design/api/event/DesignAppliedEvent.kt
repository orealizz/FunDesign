package su.funtime.design.api.event

import org.bukkit.event.Event
import org.bukkit.event.HandlerList
import java.util.UUID

class DesignAppliedEvent(val playerId: UUID, val key: String?, val slot: String) : Event() {
    override fun getHandlers() = HANDLERS
    companion object {
        private val HANDLERS = HandlerList()
        @JvmStatic fun getHandlerList() = HANDLERS
    }
}

