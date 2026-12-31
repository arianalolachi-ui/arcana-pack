package dev.arcana.gamecheck;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Where two games of one check meet. No Minecraft classes here: it is also used before the game has loaded. */
final class Ports {

    private Ports() {
    }

    /** The scenario's port, moved by a number of this checkout's own. */
    static int ofThisCheckout(String inScenario) {
        return Integer.parseInt(inScenario) + Integer.getInteger("arcana.portOffset", 0);
    }

    static boolean listens(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 200);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
