package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.rules.Flight;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * The server's count of levitation (rules/Levitation), in a real headless world. The movement itself happens on a
 * player's client: gamecheck/scenarios/levitation.txt plays that.
 */
public class LevitationGameTest {

    private static final BlockPos POS = new BlockPos(3, 2, 3);
    private static final int FULL = (int) (Flight.SECONDS * 20);

    @GameTest
    public void holdingJumpUsesUpTheCharge(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        t.assertValueEqual(hold(player, 200), FULL, "ticks of rising on a full charge");
        t.assertTrue(Levitation.of(player).share() == 0.0, "then the charge is empty");
        jump(player, false);
        player.setOnGround(true);
        for (int i = 0; i < 10; i++) {
            Levitation.tick(player);
        }
        t.assertTrue(Levitation.of(player).isFull(), "half a second on the ground fills it");
        t.succeed();
    }

    @GameTest
    public void onlySurvivalPlayersLevitate(GameTestHelper t) {
        t.assertValueEqual(hold(player(t, GameType.CREATIVE), 20), 0, "ticks of rising in Creative");
        t.assertValueEqual(hold(player(t, GameType.SPECTATOR), 20), 0, "ticks of rising in Spectator");
        t.assertValueEqual(hold(player(t, GameType.ADVENTURE), 20), 20, "ticks of rising in Adventure");
        t.succeed();
    }

    @GameTest
    public void aLadderIsForClimbing(GameTestHelper t) {
        t.setBlock(POS, Blocks.LADDER);
        t.assertValueEqual(hold(player(t, GameType.SURVIVAL), 20), 0, "ticks of rising on a ladder");
        t.succeed();
    }

    /** What the levitation perks will do. */
    @GameTest
    public void perksCanChangeIt(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        AttributeModifier twice = new AttributeModifier(ArcanaStaves.id("test"), 1.0,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        player.getAttribute(Levitation.TIME).addTransientModifier(twice);
        t.assertValueEqual(hold(player, 400), 2 * FULL, "ticks of rising with twice the time");
        Levitation.refill(player, 1.0);
        t.assertValueEqual(hold(player, 100), 20, "ticks of rising after getting a second back");
        player.getAttribute(Levitation.TIME).setBaseValue(0.0);
        t.assertTrue(!Levitation.has(player) && hold(player, 20) == 0, "a time of 0 turns it off");
        t.succeed();
    }

    /** A server kicks who floats for 4 seconds. Longer flights must not count, floating without a charge must. */
    @GameTest
    public void theServerExcusesOnlyRealFlight(GameTestHelper t) throws ReflectiveOperationException {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        Field floating = ServerGamePacketListenerImpl.class.getDeclaredField("aboveGroundTickCount");
        floating.setAccessible(true);
        floating.setInt(player.connection, 70);
        hold(player, 1);
        t.assertValueEqual(floating.getInt(player.connection), 0, "ticks of floating while levitating");
        hold(player, FULL);
        floating.setInt(player.connection, 70);
        hold(player, 20);
        t.assertValueEqual(floating.getInt(player.connection), 70, "ticks of floating on an empty charge");
        t.succeed();
    }

    /** Players without the bestiary's health rules still take fall damage, but not for the height they flew up. */
    @GameTest
    public void aFallCountsFromTheEndOfTheFlight(GameTestHelper t) {
        ServerPlayer player = player(t, GameType.SURVIVAL);
        player.fallDistance = 30.0;
        hold(player, 1);
        t.assertTrue(player.fallDistance == 0.0, "rising forgets the fall before it");
        t.succeed();
    }

    /** Holds jump in the air and counts the ticks the server lets the player rise. */
    private static int hold(ServerPlayer player, int ticks) {
        jump(player, true);
        player.setOnGround(false);
        int rising = 0;
        for (int i = 0; i < ticks; i++) {
            Levitation.tick(player);
            rising += Levitation.isRising(player) ? 1 : 0;
        }
        return rising;
    }

    private static void jump(ServerPlayer player, boolean held) {
        player.setLastClientInput(new Input(false, false, false, false, held, false, false));
    }

    private static ServerPlayer player(GameTestHelper t, GameType mode) {
        ServerPlayer player = FakePlayer.get(t.getLevel(), new GameProfile(UUID.randomUUID(), "flyer"));
        player.snapTo(t.absoluteVec(Vec3.atBottomCenterOf(POS)));
        player.setGameMode(mode);
        return player;
    }
}
