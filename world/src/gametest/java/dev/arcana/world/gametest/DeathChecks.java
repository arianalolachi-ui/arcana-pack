package dev.arcana.world.gametest;

import com.mojang.serialization.JsonOps;
import dev.arcana.bestiary.health.PlayerShape;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.rest.StaffEditing;
import dev.arcana.world.run.Fallen;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Dying, being woken, and the end of a run, with Ann and Ben. Part of the one run test, see {@link DescentGameTest}. */
final class DeathChecks {

    private final GameTestHelper t;
    private final MinecraftServer server;
    private final ServerLevel level;
    private ServerPlayer ann;
    private ServerPlayer ben;
    private int slot;
    /** Within half a second of a hit only a harder one counts. */
    private float blow = 1000;

    DeathChecks(GameTestHelper t, ServerPlayer ann, ServerPlayer ben) {
        this.t = t;
        this.server = t.getLevel().getServer();
        this.level = Runs.level(server);
        this.ann = ann;
        this.ben = ben;
    }

    /** Starts at the beginning of a run with both in it. */
    GameTestSequence play(GameTestSequence sequence) {
        return sequence
                .thenExecute(() -> {
                    ann.getAbilities().invulnerable = false;
                    slot = state().slot();
                    PerkManager.take(ann, Perks.SECOND_WIND);
                    kill(ann);
                    t.assertTrue(!dead(ann) && !ann.isSpectator(), "Second Wind comes first");
                    Gold.add(ann, 70);
                    kill(ann);
                    t.assertTrue(dead(ann) && ann.isSpectator() && ann.isAlive(), "then she is dead, and watches");
                    t.assertTrue(!dead(ben), "Ben isn't");
                    t.assertTrue(!StaffEditing.allowed(ann), "she can't change a staff");
                    t.assertValueEqual(Fallen.wakeAll(ann, ann.blockPosition()), 0, "or wake herself");
                    Runs.toRest(ben, 0);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertTrue(ann.getCamera() == ben, "she sees what Ben sees");
                    ann.setCamera(ann);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    t.assertTrue(ann.getCamera() == ben && ann.distanceTo(ben) < 1, "and can't leave him");
                    t.assertTrue(!state().isOver(), "the run goes on while Ben lives");
                    ann = rejoin(ann);
                    t.assertTrue(dead(ann), "still dead after leaving and coming back");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertTrue(ann.isSpectator() && ann.getCamera() == ben, "and watching again");
                    for (int time = 1; time <= 3; time++) {
                        useStone();
                        t.assertTrue(!dead(ann) && !ann.isSpectator() && ann.getCamera() == ann, "awake, time " + time);
                        t.assertTrue(ann.position().distanceTo(Vec3.atBottomCenterOf(stone())) < 3, "beside the stone");
                        t.assertValueEqual(ann.getHealth(), ann.getMaxHealth() * Fallen.WOKEN_HEALTH, "her health");
                        // Only her own: a development build hands out another one on joining (staves, dev/DevTestStaff).
                        t.assertTrue(Gold.get(ann) == 70 && ann.getInventory().countItem(ModItems.staff(StaffTier.APPRENTICE)) == 2,
                                "with her gold and her staffs");
                        kill(ann);
                        t.assertTrue(dead(ann), "dead again");
                    }
                    useStone();
                    PlayerShape.change(ann, EnemyType.FLEECELING, 200);
                    t.assertValueEqual(ann.getMaxHealth(), 2.5F, "a sheep's health");
                    kill(ann);
                    t.assertTrue(dead(ann) && ann.isSpectator(), "a dead sheep is a dead player");
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertTrue(!PlayerShape.isChanged(ann) && ann.getScale() == 1.0F, "and no sheep any more");
                    useStone();
                    t.assertTrue(!dead(ann) && !ann.isSpectator(), "awake as herself");
                    t.assertValueEqual(ann.getHealth(), 100.0F * Fallen.WOKEN_HEALTH, "with her own health");
                    RunState copy = RunState.CODEC.parse(JsonOps.INSTANCE,
                            RunState.CODEC.encodeStart(JsonOps.INSTANCE, state()).getOrThrow()).getOrThrow();
                    t.assertTrue(copy.tally().equals(state().tally()) && copy.tally().ticks() > 40, "the count is saved");
                    ArcanaEnemy enemy = DescentGameTest.enemy(level, EnemyType.SKITTERLING, ben.position());
                    enemy.hurtServer(level, level.damageSources().playerAttack(ben), 1000);
                    t.assertValueEqual(state().tally().kills(), copy.tally().kills() + 1, "enemies killed");
                    kill(ben);
                    t.assertTrue(!dead(ben), "Ben has a Second Wind of his own from the perk that Ann took");
                    kill(ben);
                    kill(ann);
                    t.assertTrue(dead(ann) && dead(ben), "now both are dead");
                })
                .thenWaitUntil(() -> t.assertTrue(state().isOver(), "the run is over"))
                .thenExecute(() -> {
                    t.assertValueEqual(state().tally().gold(), 70, "gold at the end, once for the two of them");
                    t.assertTrue(state().tally().depth() > 80, "and how deep they were");
                    t.assertValueEqual(Fallen.wakeAll(ben, stone()), 0, "nobody can be woken now");
                    Fallen.askForNewRun(ben);
                    fresh(ann, 1);
                    fresh(ben, 1);
                    Fallen.askForNewRun(ann);
                    t.assertValueEqual(state().slot(), slot + 1, "a second press does nothing");
                    // So short a time away that there is no way back.
                    CastManager.fireFrom(ann, ann.getEyePosition(), ann.getLookAngle(), Spells.NOWHERE,
                            Mods.NONE.addLifetime(-14));
                })
                .thenIdle(300)
                .thenExecute(() -> t.assertTrue(!dead(ann) && ann.isInvisible(), "nowhere, but not dead yet"))
                .thenWaitUntil(() -> t.assertTrue(dead(ann) && ann.isSpectator(), "then she is given up"))
                .thenExecute(() -> {
                    t.assertTrue(!state().isOver(), "and Ben plays on");
                    // The last one alive leaves the game.
                    DescentGameTest.leave(ben);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isOver(), "that ends the run too"))
                .thenExecute(() -> {
                    Fallen.askForNewRun(ann);
                    fresh(ann, 2);
                    Gold.add(ann, 15);
                    ben = DescentGameTest.player(t, ben.getGameProfile());
                    t.assertTrue(Gold.get(ann) == 15 && Gold.get(ben) == 15, "who comes into a run leaves its gold alone");
                    Gold.spend(ben, 15);
                    fresh(ben, 2);
                    kill(ben);
                    DescentGameTest.leave(ann);
                })
                .thenWaitUntil(() -> t.assertTrue(state().isOver(), "and the other way round"))
                .thenExecute(() -> ann = DescentGameTest.player(t, ann.getGameProfile()))
                .thenWaitUntil(() -> t.assertTrue(dead(ann) && ann.isSpectator(), "who left alive comes back too late"))
                .thenExecute(() -> {
                    Fallen.askForNewRun(ann);
                    fresh(ann, 3);
                    fresh(ben, 3);
                    DescentGameTest.leave(ann);
                    DescentGameTest.leave(ben);
                });
    }

    private RunState state() {
        return Runs.state(server);
    }

    private boolean dead(ServerPlayer player) {
        return state().isFallen(player.getUUID());
    }

    private void kill(ServerPlayer player) {
        // Nothing hurts a player until their client says it has arrived, and there is no client here.
        player.hasChangedDimension();
        player.hurtServer(level, level.damageSources().generic(), blow *= 2);
    }

    private ServerPlayer rejoin(ServerPlayer player) {
        DescentGameTest.leave(player);
        return DescentGameTest.player(t, player.getGameProfile());
    }

    private BlockPos stone() {
        return Runs.block(server, RestRoom.WAKE_X, new RestRoom(0).pedestalY(), RestRoom.WAKE_Z);
    }

    private void useStone() {
        BlockPos stone = stone();
        t.assertTrue(level.getBlockState(stone) == WorldBlocks.state(Mat.WAKING_STONE), "the stone is there");
        level.getBlockState(stone).useWithoutItem(level, ben,
                new BlockHitResult(Vec3.atCenterOf(stone), Direction.UP, stone, false));
    }

    /** A new character at the start of the run that many after the first. */
    private void fresh(ServerPlayer player, int runs) {
        String who = player.getName().getString() + " in run " + runs + ": ";
        t.assertTrue(state().slot() == slot + runs && !state().isOver() && !dead(player), who + "a new run");
        t.assertTrue(!player.isSpectator() && player.getCamera() == player, who + "playing");
        t.assertValueEqual(player.getHealth(), 100.0F, who + "health");
        t.assertValueEqual(Gold.get(player), 0, who + "gold");
        t.assertTrue(player.position().distanceTo(Runs.at(server, Descent.START_X, Descent.GROUND, Descent.START_Z)) < 7,
                who + "at the start");
    }
}
