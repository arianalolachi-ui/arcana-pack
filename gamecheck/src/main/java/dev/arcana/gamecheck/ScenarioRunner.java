package dev.arcana.gamecheck;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Plays each scenario file in a fresh world. One step per line; see gamecheck/README.md for the list. A step that
 * fails, or a player who dies, stops its scenario with the file name and line, and the next scenario still runs.
 */
public final class ScenarioRunner implements FabricClientGameTest {

    /** Keys that "hold" pressed and no "release" let go of yet. */
    private static final Set<String> HELD = new LinkedHashSet<>();

    @Override
    public void runTest(ClientGameTestContext context) {
        // Half volume: these games play by themselves, often while someone is in the room.
        context.runOnClient(mc -> mc.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0.5));
        List<String> failures = new ArrayList<>();
        for (Path file : scenarios()) {
            String name = file.getFileName().toString().replace(".txt", "");
            System.out.println("[gamecheck] scenario " + name);
            int line = 0;
            String step = "";
            boolean dyingIsFine = false;
            boolean quit = false;
            TestSingleplayerContext world = null;
            try {
                tidy(context);
                List<Step> steps = unroll(Files.readAllLines(file), 0);
                boolean guest = steps.getFirst().text().startsWith("guest ");
                if (guest) {
                    TwoGames.join(context, Ports.ofThisCheckout(steps.removeFirst().text().split("\\s+")[1]));
                } else {
                    world = context.worldBuilder().create();
                }
                Path shots = Path.of(System.getProperty("arcana.shotDir"), name);
                Files.createDirectories(shots);
                context.waitTicks(40);
                String player = context.computeOnClient(mc -> mc.player.getGameProfile().name());
                Ground ground = guest ? null : world.getServer().computeOnServer(server ->
                        new Ground(server.getPlayerList().getPlayerByName(player)));
                for (Step next : steps) {
                    line = next.line();
                    step = next.text();
                    if (quit) {
                        throw new IllegalArgumentException("'quit' has to be the last step");
                    }
                    play(context, world, shots, step, ground, name + ".txt:" + line);
                    quit |= step.startsWith("quit ");
                    if (quit) {
                        continue;
                    }
                    if (!guest) {
                        world.getServer().runOnServer(Friend::arrive);
                    }
                    dyingIsFine |= step.equals("dying allowed");
                    // The rest would only show the death screen. In the descent the dead are spectators.
                    if (!dyingIsFine && context.computeOnClient(mc -> mc.player != null
                            && (mc.player.isDeadOrDying() || mc.player.isSpectator()))) {
                        throw new AssertionError("the player died");
                    }
                }
                System.out.println("[gamecheck] scenario " + name + " finished");
            } catch (Exception | AssertionError e) {
                failures.add(name + ".txt:" + line + " (" + step + "): " + e);
                e.printStackTrace();
            }
            try {
                leave(context, world);
            } catch (Exception | AssertionError e) {
                failures.add(name + ".txt, closing its world: " + e);
                e.printStackTrace();
            }
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("Scenarios failed:\n" + String.join("\n", failures));
        }
    }

    /** Minecraft keeps these between worlds: what one scenario leaves behind would show in the next one's pictures. */
    private static void tidy(ClientGameTestContext context) {
        HELD.forEach(name -> context.getInput().releaseKey(key(context, name)));
        HELD.clear();
        context.runOnClient(mc -> {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.mainHand().set(HumanoidArm.RIGHT);
            mc.options.guiScale().set(0);
            // The test tool puts every option back to Minecraft's own after the start. Ours is no tilt (bestiary, HurtScreen).
            mc.options.damageTiltStrength().set(0.0);
            // With two games open, one of them is always in the background.
            mc.options.pauseOnLostFocus = false;
        });
    }

    /** Closes the scenario's world, if the scenario didn't already do so itself. */
    private static void leave(ClientGameTestContext context, TestSingleplayerContext world) {
        if (world != null && context.computeOnClient(mc -> mc.level != null)) {
            world.close();
        } else {
            TwoGames.leave(context);
            context.setScreen(TitleScreen::new);
        }
    }

    private record Step(int line, String text) {
    }

    /** The steps in playing order: without comments, and with every "for X in a b c" ... "end" written out. */
    private static List<Step> unroll(List<String> lines, int before) {
        List<Step> out = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String step = lines.get(i).strip();
            if (step.isEmpty() || step.startsWith("#")) {
                continue;
            }
            if (!step.startsWith("for ")) {
                out.add(new Step(before + i + 1, step));
                continue;
            }
            int end = i;
            for (int open = 1; open > 0; ) {
                if (++end == lines.size()) {
                    throw new IllegalArgumentException("Line " + (before + i + 1) + ": 'for' without 'end'");
                }
                String s = lines.get(end).strip();
                open += s.startsWith("for ") ? 1 : s.equals("end") ? -1 : 0;
            }
            String[] words = step.split("\\s+"); // for X in a b c
            for (String value : Arrays.copyOfRange(words, 3, words.length)) {
                List<String> body = lines.subList(i + 1, end).stream()
                        .map(s -> s.replace("{" + words[1] + "}", value)).toList();
                out.addAll(unroll(body, before + i + 1));
            }
            i = end;
        }
        return out;
    }

    private static List<Path> scenarios() {
        Path dir = Path.of(System.getProperty("arcana.scenarioDir"));
        String wanted = System.getProperty("arcana.scenarios", "");
        try (Stream<Path> files = Files.list(dir)) {
            List<Path> all = files.filter(f -> f.toString().endsWith(".txt")).sorted().toList();
            if (wanted.isBlank()) {
                return all;
            }
            List<Path> picked = new ArrayList<>();
            for (String name : wanted.split(",")) {
                Path file = dir.resolve(name.strip() + ".txt");
                if (!Files.exists(file)) {
                    throw new IllegalArgumentException("No scenario " + file);
                }
                picked.add(file);
            }
            return picked;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void play(ClientGameTestContext context, TestSingleplayerContext world, Path shots, String step,
                             Ground ground, String where) {
        String[] part = step.split("\\s+", 2);
        String rest = part.length > 1 ? part[1] : "";
        String[] args = rest.isEmpty() ? new String[0] : rest.split("\\s+");
        TestInput input = context.getInput();
        switch (part[0]) {
            // Typed by the player, as in chat: needs the player's own rights and shows its answer in the chat.
            case "chat" -> context.runOnClient(mc -> mc.player.connection.sendCommand(rest));
            // Run by the server for the player, at the player: always allowed.
            // From a crater, heights count from the ground around it.
            case "cmd" -> {
                String name = context.computeOnClient(mc -> mc.player.getGameProfile().name());
                // All in one go: with ticks in between, a player who was moved up would start to fall.
                world.getServer().runOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayerByName(name);
                    boolean below = ground.isBelow(player);
                    if (below && rest.contains("~")) {
                        System.out.println("[gamecheck] " + where + ": the player is in a crater; counting from the ground");
                    }
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "execute as " + name
                            + " at @s " + (below ? "positioned ~ " + ground.height() + " ~ " : "") + "run " + rest);
                    if (rest.startsWith("tp @s")) {
                        ground.settle(player, where);
                    }
                });
            }
            case "check" -> { // a command that must succeed
                String name = context.computeOnClient(mc -> mc.player.getGameProfile().name());
                boolean ok = world.getServer().computeOnServer(server -> {
                    ServerPlayer player = server.getPlayerList().getPlayerByName(name);
                    boolean[] done = {false};
                    server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withEntity(player)
                            .withPosition(player.position()).withRotation(player.getRotationVector())
                            .withLevel(player.level()).withCallback((success, result) -> done[0] |= success && result > 0), rest);
                    return done[0];
                });
                if (!ok) {
                    throw new AssertionError("Not so: " + rest);
                }
            }
            case "dying" -> { // "dying allowed": this scenario is about it
            }
            case "host" -> world.getServer().runOnServer(server -> TwoGames.host(server, Ports.ofThisCheckout(args[0])));
            case "await" -> TwoGames.await(context, () -> world.getServer().computeOnServer(
                    server -> server.getPlayerList().getPlayerByName(args[0]) != null), args[0]);
            case "friend" -> world.getServer().runOnServer(server -> Friend.join(server, args[0]));
            case "wait" -> context.waitTicks(Integer.parseInt(args[0]));
            case "key" -> {
                KeyMapping key = key(context, args[0]);
                if (args.length > 1) {
                    input.holdKeyFor(key, Integer.parseInt(args[1]));
                } else {
                    input.pressKey(key);
                }
            }
            case "hold" -> {
                input.holdKey(key(context, args[0]));
                HELD.add(args[0]);
            }
            case "release" -> {
                input.releaseKey(key(context, args[0]));
                HELD.remove(args[0]);
            }
            case "camera" -> context.runOnClient(mc -> CameraWatch.start()); // says in the log what tilts it
            case "distortion" -> context.runOnClient(mc -> mc.options.screenEffectScale().set(Double.parseDouble(args[0])));
            case "escape" -> input.pressKey(InputConstants.KEY_ESCAPE);
            case "look" -> {
                float yaw = Float.parseFloat(args[0]);
                float pitch = Float.parseFloat(args[1]);
                input.lookAt(yaw, pitch);
                context.waitTick();
            }
            case "cursor" -> input.setCursorPos(Double.parseDouble(args[0]), Double.parseDouble(args[1]));
            case "click" -> input.pressMouse(args.length > 0 && args[0].equals("right") ? 3 : 1);
            case "scroll" -> input.scroll(Double.parseDouble(args[0])); // notches, below 0 is down
            case "type" -> input.typeChars(rest);
            case "gui" -> { // GUI scale, 0 for automatic
                context.runOnClient(mc -> mc.options.guiScale().set(Integer.parseInt(args[0])));
                context.waitTicks(2);
            }
            case "window" -> {
                context.runOnClient(mc -> mc.getWindow().setWindowed(Integer.parseInt(args[0]), Integer.parseInt(args[1])));
                context.waitTicks(5);
            }
            case "drag" -> { // from where the mouse is
                input.holdMouse(1);
                context.waitTick();
                input.setCursorPos(Double.parseDouble(args[0]), Double.parseDouble(args[1]));
                context.waitTick();
                input.releaseMouse(1);
            }
            case "button" -> context.clickScreenButton(rest);
            // A button that leaves the world. Minecraft closes the world and then shows the title screen. The test API puts
            // the closing off until after that, so here "Saving world" stays on the screen: no use in taking a picture.
            case "quit" -> {
                Thread server = context.computeOnClient(mc -> mc.getSingleplayerServer().getRunningThread());
                context.clickScreenButton(rest);
                context.waitForScreen(TitleScreen.class);
                // The client lets go of the world at once. It is saved when the server has ended.
                context.waitFor(mc -> mc.level == null && !server.isAlive(), 1200);
            }
            case "view" -> context.runOnClient(mc -> mc.options.setCameraType(switch (args[0]) {
                case "third" -> CameraType.THIRD_PERSON_BACK;
                case "front" -> CameraType.THIRD_PERSON_FRONT;
                default -> CameraType.FIRST_PERSON;
            }));
            case "hand" -> context.runOnClient(mc -> {
                mc.options.mainHand().set(args[0].equals("left") ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
                mc.options.broadcastOptions();
            });
            case "shot" -> {
                String name = context.computeOnClient(mc -> mc.player == null ? "" : mc.player.getGameProfile().name());
                if (!name.isEmpty() && world != null) {
                    world.getServer().runOnServer(server -> {
                        ServerPlayer player = server.getPlayerList().getPlayerByName(name);
                        if (player != null && !player.isSpectator() && player.isInWall()) {
                            throw new AssertionError("The player's head is inside a block, so the picture shows nothing");
                        }
                        if (player != null && ground.isBelow(player)) {
                            System.out.println("[gamecheck] " + where + ": taken from inside a crater, "
                                    + (ground.height() - player.getY()) + " below the ground");
                        }
                    });
                }
                Path file = context.takeScreenshot(TestScreenshotOptions.of(args[0]).withDestinationDir(shots)
                        .disableCounterPrefix());
                System.out.println("[gamecheck] picture " + file);
            }
            default -> throw new IllegalArgumentException("Unknown step '" + part[0] + "'");
        }
    }

    /** A key by its binding name: "jump", "use", "attack", or the end of a mod's own, such as "kick". */
    private static KeyMapping key(ClientGameTestContext context, String name) {
        return context.computeOnClient((Minecraft mc) -> Arrays.stream(mc.options.keyMappings)
                .filter(k -> k.getName().equals("key." + name) || k.getName().endsWith("." + name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("No key binding ends in '" + name + "'")));
    }
}
