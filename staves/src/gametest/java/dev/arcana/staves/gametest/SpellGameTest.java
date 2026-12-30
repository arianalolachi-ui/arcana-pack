package dev.arcana.staves.gametest;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.BlockPos;
import dev.arcana.staves.block.PassingBlock;
import dev.arcana.staves.cast.BoltMotion;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What the projectile spells do in a real world: hit, push, bounce, heal, pull... (engine numbers: SpellListSelfTest). */
public class SpellGameTest {

    private static final Vec3 FROM = new Vec3(3.5, 3.0, 1.5);
    private static final Vec3 AHEAD = new Vec3(0.0, 0.0, 1.0);

    @GameTest(maxTicks = 60)
    public void aVolleyIsThreeBoltsAndTheyEnd(GameTestHelper t) {
        ServerPlayer player = join(t);
        t.setBlock(3, 3, 6, Blocks.STONE);
        cast(t, player, Spells.SPLINTER_VOLLEY);
        t.assertValueEqual(CastManager.countOf(player), 3, "splinters");
        t.runAfterDelay(50, () -> {
            t.assertValueEqual(CastManager.countOf(player), 0, "splinters left");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aHammerBoltHurtsMoreThanASparkBolt(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        cast(t, player, Spells.HAMMER_BOLT);
        t.runAfterDelay(8, () -> {
            float lost = husk.getMaxHealth() - husk.getHealth();
            t.assertTrue(lost > 9.0f && lost <= 13.0f, "a husk in no armour of note loses about 13: " + lost);
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aGustThrowsACreatureBack(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        double z = husk.getZ();
        cast(t, player, Spells.GUST);
        t.runAfterDelay(14, () -> {
            t.assertTrue(husk.getZ() - z > 1.5, "thrown " + (husk.getZ() - z) + " blocks");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 80)
    public void aPressureCrystalWaitsForAVisitor(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 5.0)), new Vec3(0.0, -1.0, 0.0),
                Spells.PRESSURE_CRYSTAL);
        t.runAfterDelay(50, () -> {
            t.assertValueEqual(CastManager.countOf(player), 1, "crystals lying in wait");
            Husk husk = t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 5.0));
            t.runAfterDelay(12, () -> {
                t.assertValueEqual(CastManager.countOf(player), 0, "crystals after a visit");
                t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the visitor is hurt");
                leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 60)
    public void aSleepingCrystalWakesOnlyWhenCalled(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 5.5)), new Vec3(0.0, -1.0, 0.0),
                Spells.SLEEPING_CRYSTAL);
        t.runAfterDelay(30, () -> {
            t.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health next to a sleeping crystal");
            cast(t, player, Spells.WAKE_UP_CALL);
            t.runAfterDelay(12, () -> {
                t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "it went off");
                t.assertValueEqual(CastManager.countOf(player), 0, "bolts left");
                leave(t, player);
            });
        });
    }

    /** Runs apart from the others: it pulls at every bolt within 16 blocks, such as a crystal that still tumbles. */
    @GameTest(maxTicks = 60, environment = "arcana_staves_gametest:pulls")
    public void aHungryVoidDragsCreaturesIn(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        double z = husk.getZ();
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 0.5)), new Vec3(0.0, 1.0, 0.0), Spells.HUNGRY_VOID);
        t.runAfterDelay(20, () -> {
            t.assertTrue(z - husk.getZ() > 0.5, "dragged " + (z - husk.getZ()) + " blocks");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 20)
    public void aLightRayHitsAtOnce(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        cast(t, player, Spells.LIGHT_RAY);
        t.runAfterDelay(2, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "it is hurt");
            t.assertValueEqual(CastManager.countOf(player), 0, "rays left");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 30)
    public void aMendingBoltHealsAndATradingBoltSwaps(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        husk.setHealth(5.0f);
        cast(t, player, Spells.MENDING_BOLT);
        t.runAfterDelay(6, () -> {
            t.assertTrue(husk.getHealth() > 12.0f, "health after mending: " + husk.getHealth());
            Vec3 there = husk.position();
            cast(t, player, Spells.TRADING_BOLT);
            t.runAfterDelay(6, () -> {
                t.assertTrue(player.position().distanceTo(there) < 1.0, "the caster stands where the husk was");
                leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void fieldsHealLiftAndShockWhoeverIsInside(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        husk.setHealth(4.0f);
        CastManager.fireFrom(player, husk.position(), AHEAD, Spells.MENDING_FIELD);
        t.runAfterDelay(14, () -> {
            float healed = husk.getHealth();
            t.assertTrue(healed > 7.0f, "health in a mending field: " + healed);
            CastManager.fireFrom(player, husk.position(), AHEAD, Spells.LIFTING_FIELD);
            t.runAfterDelay(10, () -> {
                t.assertTrue(husk.getDeltaMovement().y > 0.05 || husk.getY() > t.absoluteVec(FROM).y - 0.9, "it rises");
                leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 30)
    public void aFarCastReleasesItsSpellFurtherOn(GameTestHelper t) {
        ServerPlayer player = join(t);
        t.setBlock(3, 3, 6, Blocks.STONE);
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, Spells.FAR_CAST);
        t.runAfterDelay(3, () -> {
            t.assertValueEqual(CastManager.countOf(player), 0, "it is over at once, wall or not");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void looseEarthFalls(GameTestHelper t) {
        ServerPlayer player = join(t);
        t.setBlock(3, 5, 4, Blocks.STONE);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.2, 4.5)), new Vec3(0.0, 1.0, 0.0), Spells.LOOSE_EARTH);
        t.runAfterDelay(12, () -> {
            t.assertBlockPresent(Blocks.AIR, 3, 5, 4);
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aBlastSetsOffACrate(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 5.0)), new Vec3(0.0, -1.0, 0.0), Spells.POWDER_CRATE);
        t.runAfterDelay(25, () -> {
            t.assertValueEqual(CastManager.countOf(player), 1, "crates");
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(4.5, 3.0, 5.0)), AHEAD, Spells.PLAIN_BURST);
            t.runAfterDelay(12, () -> {
                t.assertValueEqual(CastManager.countOf(player), 0, "crates after a blast");
                leave(t, player);
            });
        });
    }

    @GameTest(maxTicks = 40)
    public void aLanternsRayGoesWhereItWasAimed(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        cast(t, player, Spells.BEAM_LANTERN);
        t.runAfterDelay(12, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the ray reaches the husk ahead");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aBarrierHurtsWhoeverTouchesItButNotItsCaster(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        float health = player.getHealth();
        // One right through the husk, one through the caster.
        CastManager.fireFrom(player, husk.getBoundingBox().getCenter(), AHEAD, Spells.GLOWING_WALL);
        CastManager.fireFrom(player, player.getBoundingBox().getCenter(), AHEAD, Spells.GLOWING_WALL);
        t.runAfterDelay(6, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the wall hurts the husk in it");
            t.assertValueEqual(player.getHealth(), health, "the caster's health");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aCageLeavesItsMiddleAlone(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        CastManager.fireFrom(player, husk.getBoundingBox().getCenter(), AHEAD, Spells.GLOWING_CAGE);
        t.runAfterDelay(8, () -> {
            t.assertValueEqual(husk.getHealth(), husk.getMaxHealth(), "health of a husk in the middle");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 140)
    public void aPassingWallStandsAWhileAndGoes(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.5, 1.5)), AHEAD, Spells.PASSING_WALL);
        t.runAfterDelay(4, () -> t.assertValueEqual(passing(t), 12, "blocks of light"));
        t.runAfterDelay(95, () -> t.assertValueEqual(passing(t), 12, "blocks of light just before the end"));
        t.runAfterDelay(110, () -> {
            t.assertValueEqual(passing(t), 0, "blocks of light after five seconds");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aPassingStepLeavesRoomForWhoeverStandsThere(GameTestHelper t) {
        ServerPlayer player = join(t);
        target(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 2.4)), AHEAD, Spells.PASSING_STEP);
        t.runAfterDelay(4, () -> {
            t.assertValueEqual(passing(t), 8, "blocks of light around the husk");
            leave(t, player);
        });
    }

    private static int passing(GameTestHelper t) {
        int n = 0;
        for (int x = 0; x < 8; x++) {
            for (int y = 1; y < 8; y++) {
                for (int z = 0; z < 8; z++) {
                    n += t.getBlockState(new BlockPos(x, y, z)).is(PassingBlock.BLOCK) ? 1 : 0;
                }
            }
        }
        return n;
    }

    @GameTest(maxTicks = 80)
    public void anElkRunsUntilItMeetsAFoe(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        for (int x = 0; x < 7; x++) { // it goes back and forth between these until it is armed
            for (int y = 2; y < 5; y++) {
                t.setBlock(x, y, 0, Blocks.STONE);
                t.setBlock(x, y, 6, Blocks.STONE);
            }
        }
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.4, 1.5)), AHEAD, Spells.VOLATILE_ELK);
        t.runAfterDelay(60, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the elk meets the husk");
            t.assertValueEqual(CastManager.countOf(player), 0, "elks left");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 60)
    public void aClodOfEarthIsThereAndAVacuumTakesIt(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.5, 3.5)), new Vec3(0.0, -1.0, 0.0), Spells.CLOD_OF_EARTH);
        t.runAfterDelay(3, () -> t.assertValueEqual(count(t, "loose_earth"), 10, "blocks of loose earth"));
        t.runAfterDelay(5, () -> {
            for (String more : List.of("loose_coal", "loose_snow")) { // whatever the materials mod calls a powder
                t.setBlock(more.equals("loose_coal") ? 1 : 5, 2, 1, BuiltInRegistries.BLOCK.getValue(
                        Identifier.fromNamespaceAndPath("arcana_materials", more)));
            }
            t.assertValueEqual(count(t, "loose_coal") + count(t, "loose_snow"), 2, "coal and snow");
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 3.5)), AHEAD, Spells.POWDER_VACUUM);
        });
        t.runAfterDelay(30, () -> {
            t.assertValueEqual(count(t, "loose_earth"), 0, "blocks of loose earth beside a vacuum");
            t.assertValueEqual(count(t, "loose_coal") + count(t, "loose_snow"), 0, "coal and snow beside a vacuum");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void groundTurnsToOilButNotWhatIsTooHard(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        t.setBlock(3, 1, 4, Blocks.OBSIDIAN);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 3.5)), AHEAD, Spells.TURN_TO_OIL);
        t.runAfterDelay(4, () -> {
            t.assertTrue(count(t, "oil") > 5, "the floor is oil");
            t.assertBlockPresent(Blocks.OBSIDIAN, 3, 1, 4);
            leave(t, player);
        });
    }

    private static int count(GameTestHelper t, String material) {
        Identifier id = Identifier.fromNamespaceAndPath("arcana_materials", material);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(-1, 0, -1), new BlockPos(8, 8, 8))) {
            n += BuiltInRegistries.BLOCK.getKey(t.getBlockState(p).getBlock()).equals(id) ? 1 : 0;
        }
        return n;
    }

    /** High above the other tests, so that it breaks nothing of theirs. */
    @GameTest(maxTicks = 100)
    public void aHugeBlastClearsAllButTheHardest(GameTestHelper t) {
        ServerPlayer player = join(t);
        BlockPos up = t.absolutePos(new BlockPos(3, 60, 3));
        ServerLevel level = t.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(up.offset(-3, -1, -3), up.offset(3, -1, 3))) {
            level.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState());
        }
        level.setBlockAndUpdate(up.offset(0, -1, 0), Blocks.OBSIDIAN.defaultBlockState());
        CastManager.fireFrom(player, Vec3.atCenterOf(up), new Vec3(0.0, -1.0, 0.0), Spells.LAST_DAWN);
        t.runAfterDelay(60, () -> {
            t.assertTrue(level.getBlockState(up.offset(3, -1, 3)).isAir(), "the floor is gone");
            t.assertTrue(level.getBlockState(up.offset(0, -1, 0)).is(Blocks.OBSIDIAN), "obsidian holds");
            level.setBlockAndUpdate(up.offset(0, -1, 0), Blocks.AIR.defaultBlockState());
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aBoulderHurtsWhoItFallsOn(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 7.5, 4.5)), new Vec3(0.0, -1.0, 0.0), Spells.BOULDER);
        t.runAfterDelay(20, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the boulder hurts the husk");
            t.assertValueEqual(CastManager.countOf(player), 1, "boulders");
            leave(t, player);
        });
    }

    /** High up, out of the way of the other tests' bolts, as the next one is. */
    @GameTest(maxTicks = 40)
    public void aShieldStopsWhatComesInButNotWhatGoesOut(GameTestHelper t) {
        ServerPlayer player = join(t);
        Vec3 middle = t.absoluteVec(new Vec3(3.5, 250.0, 3.5));
        CastManager.fireFrom(player, middle, AHEAD, Spells.SHIELD_FIELD);
        CastManager.fireFrom(player, middle.add(0.0, 0.0, -5.0), AHEAD, Spells.SPARK_BOLT);
        t.runAfterDelay(6, () -> {
            t.assertValueEqual(CastManager.countOf(player), 1, "the shield alone");
            CastManager.fireFrom(player, middle, AHEAD, Spells.SPARK_BOLT);
        });
        t.runAfterDelay(11, () -> {
            t.assertValueEqual(CastManager.countOf(player), 2, "the shield and a spark that went out");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void aBoltInAShotStormTurnsToLightning(GameTestHelper t) {
        ServerPlayer player = join(t);
        Vec3 middle = t.absoluteVec(new Vec3(3.5, 270.0, 3.5));
        CastManager.fireFrom(player, middle, AHEAD, Spells.SHOT_STORM_FIELD);
        CastManager.fireFrom(player, middle.add(0.0, 0.0, 1.0), AHEAD, Spells.SPARK_BOLT);
        t.runAfterDelay(4, () -> {
            t.assertValueEqual(CastManager.countOf(player), 1, "the field alone");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void darkFlamesBurnWhoeverStandsInThem(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        cast(t, player, Spells.DARK_FLAME);
        t.runAfterDelay(20, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the flames hurt the husk");
            t.assertTrue(CastManager.countOf(player) <= 32, "no more flames than can burn at once");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 70)
    public void aFaithfulFlyGoesForAFoeAndASwarmStays(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, Spells.FAITHFUL_FLY);
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, Spells.FLY_SWARM);
        t.runAfterDelay(60, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "the fly stings the husk");
            t.assertValueEqual(player.getHealth(), player.getMaxHealth(), "their caster's health");
            t.assertValueEqual(CastManager.countOf(player), 5, "flies still about");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 100)
    public void vinesStrikeOutOfTheirGate(GameTestHelper t) {
        ServerPlayer player = join(t);
        Husk husk = target(t);
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, Spells.VINE_GATE);
        t.runAfterDelay(90, () -> {
            t.assertTrue(husk.getHealth() < husk.getMaxHealth(), "a vine strikes the husk");
            leave(t, player);
        });
    }

    @GameTest(maxTicks = 40)
    public void groundTurnsToSpirits(GameTestHelper t) {
        ServerPlayer player = join(t);
        floor(t);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 3.5)), AHEAD, Spells.TURN_TO_SPIRITS);
        t.runAfterDelay(4, () -> {
            t.assertTrue(count(t, "spirits") > 5, "the floor is spirits");
            leave(t, player);
        });
    }

    /** Not about the world, but {@link BoltMotion} needs Minecraft's vectors. The aim preview flies by it too. */
    @GameTest
    public void modifiersAddToASpellsOwnFlight(GameTestHelper t) {
        BoltParams skip = Spells.SKIPPING_ORB.bolt();
        Mods heavier = Mods.NONE.addGravity(0.03).addBounces(2);
        t.assertValueEqual(BoltMotion.bounces(skip, heavier), skip.bounces() + 2, "bounces");
        Vec3 fast = BoltMotion.advance(new Vec3(1.0, 0.0, 0.0), Spells.GUST.bolt(), heavier);
        double drag = Spells.GUST.bolt().flight().accel();
        t.assertTrue(drag < 1.0 && Math.abs(fast.x - drag) < 1.0e-9, "its own air drag stays: " + fast);
        t.assertTrue(Math.abs(fast.y + (Spells.GUST.bolt().gravity() + 0.03) * drag) < 1.0e-9, "and it falls: " + fast);
        Vec3 up = new Vec3(0.0, 1.0, 0.0);
        t.assertTrue(BoltMotion.tumble(new Vec3(0.05, -0.1, 0.0), up) == Vec3.ZERO, "a slow bomb comes to rest");
        t.assertTrue(BoltMotion.tumble(new Vec3(0.0, -1.0, 0.0), up).y > 0.3, "a fast one bounces");
        t.succeed();
    }

    // --- Helpers ---

    /** A real player in survival, who casts from the test area: a bolt ends when its caster isn't in the world. */
    static ServerPlayer join(GameTestHelper t) {
        ServerPlayer player = t.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2.0, 0.5));
        player.snapTo(at.x, at.y, at.z, 0.0f, 0.0f);
        player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return player;
    }

    static void leave(GameTestHelper t, ServerPlayer player) {
        t.getLevel().getServer().getPlayerList().remove(player);
        t.succeed();
    }

    static void cast(GameTestHelper t, ServerPlayer player, SpellDef spell) {
        CastManager.fireFrom(player, t.absoluteVec(FROM), AHEAD, spell);
    }

    /** A husk that stands still 3 blocks ahead, on a floor. */
    static Husk target(GameTestHelper t) {
        floor(t);
        return t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, 4.5));
    }

    static void floor(GameTestHelper t) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                t.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }
}
