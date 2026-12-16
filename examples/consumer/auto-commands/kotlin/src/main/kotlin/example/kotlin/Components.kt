package example.kotlin

import de.quadrixyt.qavlen.core.Service
import org.bukkit.event.Listener

@Service
class GreetingService {
    fun greeting(): String = "Hello!"
}

class JoinListener(val greetings: GreetingService) : Listener
