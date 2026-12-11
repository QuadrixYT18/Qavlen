package de.quadrixyt.qavlen.game.runtime;

import de.quadrixyt.qavlen.game.model.GameResultJava;
import java.util.List;
import java.time.Duration;
import java.util.function.Consumer;
import java.util.function.LongConsumer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

public final class GameJavaFacadeTest {
    @Test
    public void resultAndEventIdsAreAccessibleFromJava() {
        var result = GameResultJava.create("round-1", List.of("player-1"), "red", "won", false);
        var event = new GameEvent.Completed(result);

        assertEquals("round-1", GameResultJava.gameId(result));
        assertEquals(List.of("player-1"), List.copyOf(GameResultJava.winnerIds(result)));
        assertEquals("red", GameResultJava.winningTeamId(result));
        assertEquals("round-1", GameEventJava.gameId(event));
        assertEquals(result, GameEventJava.result(event));
    }

    @Test
    public void countdownAndClockCallbacksHaveJavaSamSignatures() throws Exception {
        var clock = GameInstanceJava.class.getMethod("clock", GameInstance.class, Duration.class, LongConsumer.class);
        var startCountdown = GameInstanceJava.class.getMethod("startCountdown", GameInstance.class, Consumer.class);
        var countdown = GameInstanceJava.class.getMethod(
            "countdown",
            GameInstance.class,
            Duration.class,
            Consumer.class,
            Runnable.class
        );

        assertEquals(AutoCloseable.class, clock.getReturnType());
        assertEquals(AutoCloseable.class, startCountdown.getReturnType());
        assertEquals(AutoCloseable.class, countdown.getReturnType());
    }
}
