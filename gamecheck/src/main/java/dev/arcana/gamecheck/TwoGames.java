package dev.arcana.gamecheck;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Two real games in one world, over a real connection: one scenario hosts ("host"), one in a second game joins ("guest").
 * Only this computer can reach the host, and names aren't checked with Mojang, so no account is needed.
 */
final class TwoGames {
    private static final int LONGEST_WAIT_SECONDS = 300;

    private TwoGames() {
    }

    static void host(MinecraftServer server, int port) {
        try {
            server.setUsesAuthentication(false);
            server.getConnection().startTcpServerListener(InetAddress.getLoopbackAddress(), port);
        } catch (IOException e) {
            throw new IllegalStateException("Can't listen on port " + port, e);
        }
    }

    /** The scenario's port, moved by a number of this checkout's own. */
    static int port(String inScenario) {
        return Integer.parseInt(inScenario) + Integer.getInteger("arcana.portOffset", 0);
    }

    static void join(ClientGameTestContext context, int port) {
        for (int i = 0; !listens(port); i++) {
            if (i >= LONGEST_WAIT_SECONDS) {
                throw new AssertionError("Nobody hosts on port " + port);
            }
            context.waitTicks(20);
        }
        String address = InetAddress.getLoopbackAddress().getHostAddress() + ":" + port;
        context.runOnClient(mc -> ConnectScreen.startConnecting(new TitleScreen(), mc, ServerAddress.parseString(address),
                new ServerData("host", address, ServerData.Type.OTHER), false, null));
        context.waitFor(mc -> mc.level != null && mc.player != null && mc.getConnection() != null, 1200);
    }

    static void leave(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            if (mc.level != null) {
                mc.disconnectFromWorld(Component.literal("done"));
            }
        });
    }

    /** Waits until someone of this name plays here. */
    static void await(ClientGameTestContext context, java.util.function.BooleanSupplier there, String name) {
        for (int i = 0; !there.getAsBoolean(); i++) {
            if (i >= LONGEST_WAIT_SECONDS) {
                throw new AssertionError(name + " never came");
            }
            context.waitTicks(20);
        }
    }

    private static boolean listens(int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 200);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
