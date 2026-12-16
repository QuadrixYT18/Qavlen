package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.core.Services
import kotlin.test.Test
import kotlin.test.assertFalse

class PaperMenuServicesTest {
    @Test
    fun `does not create Paper menus outside a plugin`() {
        Services().use { services ->
            PaperMenuServices().contribute(services)
            assertFalse(services.contains(PaperMenus::class.java))
        }
    }
}
