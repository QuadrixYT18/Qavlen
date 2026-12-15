package de.quadrixyt.qavlen.game.platform;

import java.time.Duration;

public final class GameSchedulerJavaTest {
    @org.junit.jupiter.api.Test
    public void playerSchedulerFacadeHasJavaFriendlySignatures() throws Exception {
        var executeGlobal = GameSchedulerJava.class.getMethod("execute", GameScheduler.class, Runnable.class);
        var laterGlobal = GameSchedulerJava.class.getMethod("later", GameScheduler.class, Duration.class, Runnable.class);
        var repeating = GameSchedulerJava.class.getMethod(
            "repeating",
            GameScheduler.class,
            Duration.class,
            Duration.class,
            Runnable.class
        );
        var executeAt = GameSchedulerJava.class.getMethod(
            "executeAt",
            GameScheduler.class,
            de.quadrixyt.qavlen.game.model.GameLocation.class,
            Runnable.class
        );
        var laterAt = GameSchedulerJava.class.getMethod(
            "laterAt",
            GameScheduler.class,
            de.quadrixyt.qavlen.game.model.GameLocation.class,
            Duration.class,
            Runnable.class
        );
        var execute = GameSchedulerJava.class.getMethod(
            "executeForPlayer",
            GameScheduler.class,
            String.class,
            Runnable.class
        );
        var later = GameSchedulerJava.class.getMethod(
            "laterForPlayer",
            GameScheduler.class,
            String.class,
            Duration.class,
            Runnable.class
        );
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, executeAt.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, executeGlobal.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, laterGlobal.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, repeating.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, laterAt.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, execute.getReturnType());
        org.junit.jupiter.api.Assertions.assertEquals(AutoCloseable.class, later.getReturnType());
    }

    @org.junit.jupiter.api.Test
    public void playerSchedulerFacadeAcceptsTheUnmangledUuidFromJava() {
        var scheduledPlayer = new java.util.concurrent.atomic.AtomicReference<String>();
        var scheduler = (GameScheduler) java.lang.reflect.Proxy.newProxyInstance(
            GameScheduler.class.getClassLoader(),
            new Class<?>[] { GameScheduler.class },
            (proxy, method, arguments) -> {
                if (method.getName().startsWith("executeForPlayer") || method.getName().startsWith("laterForPlayer")) {
                    scheduledPlayer.set((String) arguments[0]);
                    return (AutoCloseable) () -> {};
                }
                return (AutoCloseable) () -> {};
            }
        );
        String playerId = "a40f0b0a-a953-4aa3-8dbb-c23855a7e561";

        GameSchedulerJava.executeForPlayer(scheduler, playerId, () -> {});

        org.junit.jupiter.api.Assertions.assertEquals(playerId, scheduledPlayer.get());
    }
}
