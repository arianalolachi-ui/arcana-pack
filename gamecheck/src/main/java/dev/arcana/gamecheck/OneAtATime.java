package dev.arcana.gamecheck;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * Several chats (worktrees) can start a client check at the same moment. Only one plays at a time, so they don't slow
 * each other down or run the PC out of memory; the others wait here, before their window opens. The system releases
 * the lock when the game exits, also after a crash.
 */
public final class OneAtATime implements PreLaunchEntrypoint {
    @SuppressWarnings("FieldCanBeLocal")
    private static FileChannel channel; // kept open: closing it would release the lock

    @Override
    public void onPreLaunch() {
        if (System.getProperty("arcana.scenarioDir") == null) {
            return;
        }
        // A guest plays together with the game that hosts, which holds the lock. It waits for that one's world.
        if (Boolean.getBoolean("arcana.guest")) {
            waitForHost();
            return;
        }
        Path file = Path.of(System.getProperty("java.io.tmpdir"), "arcana-client-check.lock");
        try {
            channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            if (channel.tryLock() == null) {
                System.out.println("[gamecheck] another client check is running; waiting for it to finish");
                channel.lock();
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Can't lock " + file, e);
        }
    }

    private static void waitForHost() {
        Path scenario = Path.of(System.getProperty("arcana.scenarioDir"), System.getProperty("arcana.scenarios") + ".txt");
        try {
            String port = Files.readAllLines(scenario).stream().filter(l -> l.startsWith("guest ")).findFirst().orElseThrow()
                    .split("\\s+")[1];
            // As long as other checks can take that are in front of the host; then it tries, and says what is wrong.
            for (int i = 0; i < 40 * 60 && !Ports.listens(Ports.ofThisCheckout(port)); i++) {
                Thread.sleep(1000);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Can't read " + scenario, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
