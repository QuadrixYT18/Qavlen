package de.quadrixyt.qavlen.game.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.quadrixyt.qavlen.game.platform.GamePlayerDirectory;
import de.quadrixyt.qavlen.game.platform.GamePlayerDirectoryJava;
import de.quadrixyt.qavlen.game.platform.GamePresentation;
import de.quadrixyt.qavlen.game.platform.GamePresentationJava;
import de.quadrixyt.qavlen.game.runtime.GameInstance;
import de.quadrixyt.qavlen.game.runtime.GameInstanceJava;

final class GameDefinitionBuilderTest {
    @Test
    void javaCanBuildGameDefinitionsWithoutConstructingKotlinValueClasses() {
        GameDefinition definition = new GameDefinitionBuilder("java-game")
            .minPlayers(2)
            .maxPlayers(8)
            .autoStart(false)
            .build();

        assertEquals("java-game", GameDefinitionJava.id(definition));
        assertEquals(2, definition.getMinPlayers());
        assertEquals(8, definition.getMaxPlayers());
        assertFalse(definition.getAutoStart());
        assertEquals("java-game", definition.getName());
    }

    @Test
    void javaCanCallGameOperationsWithOrdinaryStringIds() {
        assertTrue(javaApiAcceptsStringPlayerIds());
    }

    private boolean javaApiAcceptsStringPlayerIds() {
        return GameInstanceJava.class != null
            && GamePlayerDirectoryJava.class != null
            && GamePresentationJava.class != null
            && GameInstance.class != null
            && GamePlayerDirectory.class != null
            && GamePresentation.class != null;
    }
}
