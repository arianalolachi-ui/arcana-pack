package dev.arcana.world.gametest;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.world.engine.Area;
import dev.arcana.world.engine.Bottom;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.rest.Pickup;
import dev.arcana.world.run.Ending;
import dev.arcana.world.run.Fallen;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

/**
 * Joining, and one whole run from the start to the win, through every way down. Part of the one run test, see
 * {@link DescentGameTest}.
 */
final class EndingChecks {

    private static final int LAST = Descent.LAYERS - 1;

    private final GameTestHelper t;
    private final MinecraftServer server;
    private final ServerLevel level;
    private ServerPlayer cat;
    private ServerPlayer dan;
    private int slot;
    private int kills;

    EndingChecks(GameTestHelper t) {
        this.t = t;
        this.server = t.getLevel().getServer();
        this.level = Runs.level(server);
    }

    GameTestSequence play(GameTestSequence sequence) {
        sequence.thenExecute(() -> {
            cat = DescentGameTest.player(t, new GameProfile(UUID.randomUUID(), "Cat"));
            Runs.join(cat, false);
            t.assertTrue(cat.level() != level, "someone who has played in this Minecraft world before stays where they are");
            Runs.start(server); // a real server does this for the first who joins
            slot = state().slot();
            cat.getAbilities().invulnerable = true;
            t.assertTrue(near(cat, Descent.START_X, Descent.GROUND, Descent.START_Z), "at the start");
        });
        for (int i = 0; i < Descent.LAYERS; i++) {
            down(sequence, i);
        }
        return bottom(sequence);
    }

    /** Through a layer's pool into its rest room, and out of that by the shaft. Dan joins in the third. */
    private void down(GameTestSequence sequence, int layer) {
        RestRoom rest = new RestRoom(layer);
        sequence.thenExecute(() -> {
            Spot pool = Runs.plan(server).layer(layer).portals().get(layer % 2);
            t.assertTrue(cat.getY() > Descent.layerBottom(layer), "still above the way down of layer " + layer);
            Runs.move(cat, pool.x(), pool.y(), pool.z());
        }).thenWaitUntil(() -> t.assertTrue(near(cat, RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z), "in rest room " + layer))
                .thenExecute(() -> {
                    if (layer == 2) {
                        dan = DescentGameTest.player(t, new GameProfile(UUID.randomUUID(), "Dan"));
                        Runs.join(dan, true);
                        dan.getAbilities().invulnerable = true;
                        t.assertTrue(near(dan, RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z), "who joins late starts where the others are");
                        t.assertTrue(dan.getInventory().getItem(1).getItem() == cat.getInventory().getItem(1).getItem(), "with the two staffs");
                    } else if (layer == 3) {
                        Runs.toRest(dan, layer);
                        DescentGameTest.leave(dan);
                    }
                    Runs.move(cat, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 2, RestRoom.MID_Z);
                    if (layer == 2 || layer > 3) {
                        Runs.move(dan, RestRoom.SHAFT_X0 + 4, rest.leftBelow() - 2, RestRoom.MID_Z);
                    }
                })
                .thenWaitUntil(() -> t.assertTrue(state().isClosed(Descent.MAIN_WORLD, layer), "rest room " + layer + " closes"))
                .thenExecute(() -> {
                    if (layer == 3) {
                        dan = DescentGameTest.player(t, dan.getGameProfile());
                        Runs.join(dan, false);
                        dan.getAbilities().invulnerable = true;
                        t.assertTrue(dan.getY() < rest.leftBelow() && dan.getInventory().getItem(1).getItem()
                                == cat.getInventory().getItem(1).getItem(), "who left in a room that has closed comes back behind it");
                    }
                });
    }

    private GameTestSequence bottom(GameTestSequence sequence) {
        return sequence
                .thenExecute(() -> {
                    Runs.move(cat, RestRoom.SHAFT_X0 + 3, Bottom.LOW, RestRoom.MID_Z);
                    t.assertValueEqual(Area.at(cat.getY()), Area.CAUSEWAY, "below the last rest room");
                    DescentGameTest.keepAwake(level, Runs.block(server, Bottom.MID_X, Bottom.DECK, Bottom.MID_Z));
                    DescentGameTest.keepAwake(level, Runs.block(server, Bottom.MACHINE_X, Bottom.MACHINE_Y, Bottom.MID_Z));
                    Runs.move(cat, Bottom.MID_X - 3, Bottom.DECK, Bottom.MID_Z);
                    Runs.move(dan, Bottom.MID_X - 3, Bottom.DECK, Bottom.MID_Z + 2);
                })
                .thenWaitUntil(() -> t.assertValueEqual(lying().size(), 1, "the Quintessence lies there"))
                .thenWaitUntil(() -> t.assertValueEqual(boss().size(), 1, "with the boss over it"))
                .thenExecute(() -> {
                    t.assertTrue(!boss().getFirst().isAwake(), "asleep");
                    take(cat);
                    t.assertTrue(Ending.carries(cat) && lying().isEmpty(), "taken");
                    t.assertTrue(boss().getFirst().isAwake(), "that wakes it");
                    int[] hole = Bottom.loose().getFirst();
                    t.assertTrue(level.getBlockState(Runs.block(server, hole[0], hole[1], hole[2])).getFluidState().is(FluidTags.LAVA), "and lava comes through the roof");
                    RunState copy = RunState.CODEC.parse(JsonOps.INSTANCE, RunState.CODEC.encodeStart(
                            JsonOps.INSTANCE, state()).getOrThrow()).getOrThrow();
                    t.assertTrue(RunState.CODEC.encodeStart(JsonOps.INSTANCE, copy).getOrThrow().toString()
                            .contains("\"stage\":2"), "how far it has come is saved");
                    // Its bearer dies.
                    cat.getAbilities().invulnerable = false;
                    // Nothing hurts a player until their client says it has arrived, and there is no client here.
                    cat.hasChangedDimension();
                    cat.hurtServer(level, level.damageSources().generic(), 100_000);
                    t.assertTrue(state().isFallen(cat.getUUID()) && !Ending.carries(cat), "the dead don't keep it");
                })
                .thenWaitUntil(() -> t.assertValueEqual(lying().size(), 1, "it is back for Dan"))
                .thenExecute(() -> {
                    take(dan);
                    // Thrown away.
                    int held = IntStream.range(0, 9)
                            .filter(n -> dan.getInventory().getItem(n).is(WorldItems.QUINTESSENCE)).findFirst().orElseThrow();
                    dan.getInventory().setSelectedSlot(held);
                    dan.drop(true);
                    t.assertTrue(!Ending.carries(dan), "thrown away");
                })
                .thenWaitUntil(() -> t.assertValueEqual(lying().size(), 1, "it is back again"))
                .thenExecute(() -> {
                    kills = state().tally().kills();
                    boss().getFirst().hurtServer(level, level.damageSources().playerAttack(dan), 1_000_000);
                })
                .thenWaitUntil(() -> t.assertTrue(level.getBlockState(Runs.block(server, Bottom.MID_X, Bottom.DECK, Bottom.MID_Z))
                        .equals(WorldBlocks.state(Mat.PORTAL)), "a portal opens under where it was"))
                .thenExecute(() -> t.assertValueEqual(state().tally().kills(), kills + 1, "the boss counts as one killed"))
                // Without the Quintessence.
                .thenExecute(() -> Runs.move(dan, Bottom.MID_X + 1, Bottom.DECK, Bottom.MID_Z))
                .thenWaitUntil(() -> t.assertTrue(near(dan, Bottom.VAULT_ARRIVE_X, Bottom.VAULT_FLOOR, Bottom.MID_Z), "in the last chamber"))
                .thenExecute(() -> {
                    Runs.move(dan, Bottom.MACHINE_X - 2, Bottom.vaultFloor(Bottom.MACHINE_X - 2, Bottom.MID_Z), Bottom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(lying().size() == 1 && Bottom.inVault(lying().getFirst().getY()), "it follows the last one alive"))
                .thenExecute(() -> {
                    t.assertTrue(!state().isWon(), "nothing happens without it");
                    take(dan);
                    Gold.add(dan, 35);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isWon(), "brought to the machine"))
                .thenExecute(() -> t.assertTrue(!state().isOver() && !Ending.carries(dan), "first there is something to see"))
                .thenWaitUntil(() -> t.assertTrue(state().isOver(), "then the run is over"))
                .thenExecute(() -> {
                    t.assertTrue(state().isWon() && cat.isSpectator() && dan.isSpectator(), "won, for the living and the dead");
                    t.assertTrue(state().tally().gold() >= 35 && state().tally().gold() == Gold.get(server),
                            "the gold of both is one sum: " + state().tally().gold());
                    t.assertTrue(level.getBlockState(Runs.block(server, Bottom.MACHINE_X - 10,
                            Bottom.vaultFloor(Bottom.MACHINE_X - 10, Bottom.MID_Z) - 1, Bottom.MID_Z))
                            .equals(WorldBlocks.state(Mat.WORK_GOLD)), "all in gold");
                    t.assertTrue(state().tally().area().equals(Area.VAULT), "as deep as it goes");
                    Fallen.askForNewRun(cat);
                    t.assertTrue(state().slot() == slot + 1 && !state().isOver() && !state().isWon()
                            && !cat.isSpectator() && !dan.isSpectator(), "the dead may start the next one too");
                    DescentGameTest.leave(cat);
                    DescentGameTest.leave(dan);
                });
    }

    private RunState state() {
        return Runs.state(server);
    }

    private boolean near(ServerPlayer p, int x, int y, int z) {
        return p.position().distanceTo(Runs.at(server, x, y, z)) < 3;
    }

    private AABB everywhere() {
        return new AABB(Runs.at(server, 0, Bottom.BOTTOM, 0), Runs.at(server, Descent.WIDTH, Bottom.TOP, Descent.DEPTH));
    }

    private List<Pickup> lying() {
        return level.getEntitiesOfClass(Pickup.class, everywhere(), p -> p.isAlive() && p.stack().is(WorldItems.QUINTESSENCE));
    }

    private List<Deepwright> boss() {
        return level.getEntitiesOfClass(Deepwright.class, everywhere(), Deepwright::isAlive);
    }

    private void take(ServerPlayer player) {
        player.getInventory().setItem(8, ItemStack.EMPTY);
        lying().getFirst().interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
        t.assertTrue(Ending.carries(player), "taken with the use key");
    }
}
