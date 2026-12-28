package de.quadrixyt.qavlen.updater.launcher;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** A tiny application packaged into test JARs. It records its version and asks for a restart when it is "old". */
public final class FakeApplication {
    private FakeApplication() { }

    public static void main(String[] arguments) throws Exception {
        String version;
        try (InputStream input = FakeApplication.class.getResourceAsStream("/version.txt")) {
            version = new String(input.readAllBytes()).trim();
        }
        Files.writeString(Path.of(arguments[0]), version + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        boolean restart = arguments.length > 1 && arguments[1].equals("restart");
        System.exit(restart ? UpdateLauncher.RESTART_EXIT_CODE : 0);
    }
}
