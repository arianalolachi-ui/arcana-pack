package dev.arcana.gamecheck;

import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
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
        // A guest plays together with the game that hosts, which holds the lock.
        if (System.getProperty("arcana.scenarioDir") == null || Boolean.getBoolean("arcana.guest")) {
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
}
