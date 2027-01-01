package dev.arcana.materials.gametest;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.SimStats;
import dev.arcana.materials.sim.TestBox;
import dev.arcana.materials.world.LevelSim;
import dev.arcana.materials.world.Simulations;
import dev.arcana.materials.world.TestBoxes;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.protocol.game.ServerboundChunkBatchReceivedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Checks on real chunks, run by {@code ./gradlew :materials:runLoadCheck} on a headless server. The rules themselves
 * are covered by the self-test; this is about what lies between the grid and Minecraft: reading, writing, waking,
 * heightmaps and packets. All of it is one test, because the simulation's settings and the kept area are shared.
 */
public final class MaterialGameTests {
    private static final int SIZE = 24;
    /** -Parcana.measure: also run the bigger boxes, for server-side numbers without a client. */
    private static final boolean MEASURE = Boolean.getBoolean("arcana.measure");
    /** Chunks between the test and the place that is unloaded and loaded again. */
    private static final int FAR = 40;

    private static Block block(String name) {
        return ModBlocks.all().get(name);
    }

    @SuppressWarnings("removal") // the only helper that makes a player who is really in the level and gets packets
    @GameTest(maxTicks = 40_000)
    public void materialsInTheWorld(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        LevelSim sim = Simulations.of(level);
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        BoundingBox area = BoundingBox.fromCorners(base.offset(-4, -4, -4), base.offset(12, 24, 12));
        if (!MEASURE) {
            // No clock here: on a busy PC the time limits slow the materials down, and the ticks below would be too few.
            Simulations.settings().budgetMs = 1000.0;
            Simulations.scale().setEnabled(false);
        }
        ServerPlayer player = helper.makeMockServerPlayerInLevel();

        int farX = (base.getX() >> 4) + FAR;
        int farZ = base.getZ() >> 4;
        BlockPos far = new BlockPos(farX * 16 + 8, base.getY(), farZ * 16 + 8);
        ServerChunkEvents.CHUNK_UNLOAD.register((in, chunk) -> {
            if (in == level && chunk.getPos().x() == farX && chunk.getPos().z() == farZ) {
                farUnloads++;
            }
        });

        // A real client confirms every batch of chunks; without that the server stops sending it any.
        player.setNoGravity(true);
        helper.onEachTick(() -> player.connection.handleChunkBatchReceived(
                new ServerboundChunkBatchReceivedPacket(64.0F)));

        GameTestSequence sequence = helper.startSequence()
                .thenExecute(() -> {
                    sim.keepActive("check", area);
                    // A 5x5 stone basin, one block high, with a stone lid later used as a trapdoor.
                    basin(helper);
                    // Placed the ordinary way, as a player or /setblock would.
                    helper.setBlock(3, 7, 3, block("loose_sand"));
                })
                .thenIdle(10)
                .thenWaitUntil(() -> helper.assertTrue(asleep(sim, area), "landed sand sleeps"))
                .thenExecute(() -> {
                    helper.assertBlockPresent(block("loose_sand"), 3, 2, 3);
                    helper.assertBlockPresent(Blocks.AIR, 3, 7, 3);
                    helper.setBlock(3, 1, 3, Blocks.AIR); // dig out the floor under it
                    helper.setBlock(3, 0, 3, Blocks.STONE);
                })
                .thenExecuteAfter(10, () -> {
                    helper.assertBlockPresent(block("loose_sand"), 3, 1, 3);
                    for (int x = 1; x < 6; x++) {
                        for (int z = 1; z < 6; z++) {
                            helper.setBlock(x, 2, z, block("flowing_water"));
                        }
                    }
                    helper.setBlock(2, 8, 2, block("molten_rock"));
                })
                .thenExecuteAfter(60, () -> {
                    int rock = count(level, area, Blocks.BLACKSTONE);
                    helper.assertTrue(rock == 1, "molten rock cools to one block of rock in water, found " + rock);
                    helper.assertTrue(count(level, area, block("molten_rock")) == 0, "no molten rock is left");
                    int eighths = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
                        byte cell = ModBlocks.cell(level.getBlockState(pos));
                        eighths += Cells.material(cell) == Material.WATER ? Cells.amount(cell) : 0;
                    }
                    double water = eighths / 8.0;
                    // A block that isn't quite full can come back from steam as a full one; on average it evens out.
                    helper.assertTrue(water >= 24 && water < 26, "one block of water boils at most, " + water + " left");
                    // Clear it all, and see that the ground is still where the heightmap says.
                    sim.clear(area);
                    helper.assertTrue(count(level, area, block("flowing_water")) == 0, "clear removes materials");
                    helper.assertTrue(count(level, area, Blocks.BLACKSTONE) == 1, "clear leaves other blocks alone");
                })
                // Acid eats the ground and not glass; powder goes off and hurts who stands close, not who stands far.
                .thenExecuteAfter(5, () -> {
                    fillFloor(helper, Blocks.STONE);
                    helper.setBlock(3, 1, 3, Blocks.GLASS);
                    for (int x = 2; x < 5; x++) {
                        for (int z = 2; z < 5; z++) {
                            helper.setBlock(x, 2, z, block("acid"));
                            helper.setBlock(x, 3, z, block("acid"));
                        }
                    }
                })
                .thenExecuteAfter(300, () -> {
                    // Walls too: once in forty times it eats only those, and runs off through the hole.
                    int stone = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(0, 1, 0, 6, 5, 6)) {
                        stone += helper.getBlockState(pos).is(Blocks.STONE) ? 1 : 0;
                    }
                    helper.assertTrue(stone < BASIN - 1, "acid eats stone, " + stone + " of " + (BASIN - 1) + " left");
                    helper.assertBlockPresent(Blocks.GLASS, 3, 1, 3);
                    sim.clear(area);
                    // Rim and all: acid spreads over the whole floor and eats holes in it, which powder slides into.
                    basin(helper);
                    fillFloor(helper, Blocks.STONE);
                    for (int x = 1; x < 6; x++) {
                        helper.setBlock(x, 2, 1, block("black_powder"));
                    }
                    // Not something that bleeds: its blood would put the fire out.
                    near = Creatures.still(helper, EntityTypes.CHICKEN, Vec3.atBottomCenterOf(new BlockPos(3, 2, 2)));
                    away = Creatures.pig(helper, new BlockPos(3, 2, 5));
                    away.setNoGravity(true);
                    away.teleportTo(away.getX(), away.getY() + 8, away.getZ());
                    helper.setBlock(3, 3, 1, block("flame"));
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertTrue(count(level, area, block("black_powder")) <= 1, "the powder went off");
                    helper.assertTrue(near.getHealth() < near.getMaxHealth(), "powder hurts who stands close");
                    helper.assertTrue(away.getHealth() == away.getMaxHealth(), "but not who stands far");
                    near.discard();
                    away.discard();
                    sim.clear(area);
                    fillFloor(helper, Blocks.STONE);
                })
                .thenExecuteAfter(5, () -> {
                    sandTower(level, base.offset(3, 10, 3));
                    player.teleportTo(base.getX(), base.getY() + 2, base.getZ());
                })
                .thenIdle(60)
                // Smoke from the powder may still be fading above.
                .thenWaitUntil(() -> helper.assertTrue(asleep(sim, area), "a fallen tower sleeps"))
                .thenExecute(() -> {
                    BlockPos top = base.offset(3, 0, 3);
                    int says = level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX(), top.getZ());
                    int is = trueHeight(level, top.getX(), top.getZ());
                    helper.assertTrue(says == is, "the heightmap is right after things settle: " + says + ", is " + is);
                    sim.clear(area);
                    sim.keepActive("check", null);
                    level.setChunkForced(farX, farZ, true);
                })
                // Sand in mid-air, in a chunk that drops out of reach for a moment and comes straight back. Minecraft
                // may or may not unload it in between, depending on timing...
                .thenWaitUntil(() -> helper.assertTrue(isLoaded(level, far), "the far chunk loads"))
                .thenExecute(() -> {
                    for (BlockPos pos : BlockPos.betweenClosed(far.offset(-1, 0, -1), far.offset(1, 0, 1))) {
                        level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    }
                    level.setBlock(far.above(9), block("loose_sand").defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenExecuteAfter(20, () -> {
                    helper.assertTrue(level.getBlockState(far.above(9)).is(block("loose_sand")),
                            "nothing moves far from players");
                    helper.assertTrue(sim.sim().tracks(farX, far.above(9).getY() >> 4, farZ), "but the grid knows it");
                    level.setChunkForced(farX, farZ, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(!isLoaded(level, far), "the far chunk drops out of reach"))
                .thenExecute(() -> {
                    helper.assertTrue(!sim.sim().tracks(farX, far.above(9).getY() >> 4, farZ),
                            "the grid forgets a chunk that is out of reach");
                    level.setChunkForced(farX, farZ, true);
                })
                .thenWaitUntil(() -> helper.assertTrue(isLoaded(level, far), "the far chunk comes back"))
                .thenExecute(() -> {
                    ArcanaMaterials.LOGGER.info("The far chunk came back after {} unloads", farUnloads);
                    sim.keepActive("check", BoundingBox.fromCorners(far, far.above(9)));
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(level.getBlockState(far.above(1)).is(block("loose_sand")),
                            "sand in a chunk that came back falls once a player is near");
                    // ... and again with the chunk surely saved, unloaded and read back.
                    farUnloads = 0;
                    sim.keepActive("check", null);
                    level.setBlock(far.above(9), block("loose_sand").defaultBlockState(), Block.UPDATE_ALL);
                    level.setChunkForced(farX, farZ, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(farUnloads > 0, "the far chunk unloads"))
                .thenExecute(() -> level.setChunkForced(farX, farZ, true))
                .thenWaitUntil(() -> helper.assertTrue(isLoaded(level, far), "the far chunk loads again"))
                .thenExecute(() -> {
                    helper.assertTrue(level.getBlockState(far.above(9)).is(block("loose_sand")), "sand is saved");
                    sim.keepActive("check", BoundingBox.fromCorners(far, far.above(9)));
                })
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(level.getBlockState(far.above(9)).isAir(),
                            "sand from a loaded chunk falls once a player is near");
                    level.setChunkForced(farX, farZ, false);
                    sim.keepActive("check", null);
                });

        BlockPos corner = helper.absolutePos(new BlockPos(0, 40, 0));
        for (int[] size : MEASURE ? new int[][]{{24, 16}, {48, 16}, {64, 16}, {64, 64}} : new int[][]{{SIZE, 16}}) {
            for (TestBox kind : TestBox.values()) {
                sequence = sequence
                        .thenExecute(() -> force(level, corner, size[0], true))
                        .thenWaitUntil(() -> helper.assertTrue(isLoaded(level, corner.offset(-size[0], 0, size[1]))
                                && isLoaded(level, corner) && isLoaded(level, corner.offset(-size[0], 0, 0))
                                && isLoaded(level, corner.offset(0, 0, size[1])), "the box's chunks load"))
                        .thenExecute(() -> player.teleportTo(corner.getX() - size[0] / 2.0, corner.getY(),
                                corner.getZ() - 6.0))
                        .thenExecuteAfter(20, () -> box(helper, level, corner, kind, size[0], size[1]))
                        .thenWaitUntil(() -> helper.assertTrue(done, "the test box run ends"))
                        .thenExecute(() -> {
                            checkBox(helper, level, corner, kind, size[0], size[1]);
                            TestBoxes.remove();
                        });
            }
        }
        // Every command once, typed by a player. The box goes in front of the player, so onto forced chunks.
        sequence.thenExecute(() -> {
            player.teleportTo(corner.getX() - 12.0, corner.getY(), corner.getZ() - 6.0);
            player.setYRot(0.0F); // south
            player.setXRot(0.0F);
            for (String command : new String[]{"arcana sim stats", "arcana sim stats reset", "arcana sim hud",
                    "arcana sim hud", "arcana sim budget 3.5", "arcana sim budget 2", "arcana sim writes 8192",
                    "arcana sim writes 4096", "arcana sim adaptive off", "arcana sim adaptive on",
                    "arcana sim radius 32", "arcana sim radius 48", "arcana sim pause", "arcana sim pause",
                    "arcana testbox", "arcana testbox 16", "arcana testbox 16 water", "arcana testbox 16 fire cube",
                    "arcana testbox 16 lava 8", "arcana testbox remove", "arcana blob oil", "arcana blob loose_sand 5",
                    "arcana sim clear", "arcana stain oozy", "arcana stain oily 50", "arcana stain clean"}) {
                int result = run(level, player, command);
                helper.assertTrue(result > 0, "/" + command + " works, result " + result);
            }
            helper.assertTrue(run(level, player, "arcana testbox remove") == 0, "there is no box left to remove");
        }).thenSucceed();
    }

    private static int run(ServerLevel level, ServerPlayer player, String command) {
        int[] result = {-1}; // stays if the command does not parse or throws
        MinecraftServer server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(level)
                .withEntity(player).withPosition(player.position()).withCallback((success, value) -> result[0] = value), command);
        return result[0];
    }

    /** Nothing moves in this area. Other tests run at the same time in the same grid. */
    private static boolean asleep(LevelSim sim, BoundingBox area) {
        for (int sy = area.minY() >> 4; sy <= area.maxY() >> 4; sy++) {
            for (int sz = area.minZ() >> 4; sz <= area.maxZ() >> 4; sz++) {
                for (int sx = area.minX() >> 4; sx <= area.maxX() >> 4; sx++) {
                    if (sim.sim().isAwake(sx, sy, sz)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Facing south, a box runs west from its corner. */
    private static void force(ServerLevel level, BlockPos corner, int size, boolean on) {
        for (int x = corner.getX() - size >> 4; x <= corner.getX() + 1 >> 4; x++) {
            for (int z = corner.getZ() - 1 >> 4; z <= corner.getZ() + size >> 4; z++) {
                level.setChunkForced(x, z, on);
            }
        }
    }

    private static BoundingBox inside(BlockPos corner, int size, int depth) {
        return BoundingBox.fromCorners(corner, corner.offset(1 - size, size - 1, depth - 1));
    }

    private int sandBuilt;

    private void checkBox(GameTestHelper helper, ServerLevel level, BlockPos corner, TestBox kind, int size, int depth) {
        BoundingBox room = inside(corner, size, depth);
        SimStats stats = Simulations.stats();
        helper.assertTrue(stats.writes().max() > 100, "the box moved: " + kind);
        helper.assertTrue(stats.packets().max() > 0, "players near the box get section packets: " + kind);
        helper.assertTrue(stats.writes().max() <= Simulations.settings().writeCap + 32,
                "the write cap holds in the world: " + stats.writes().max());
        int sand = count(level, room, block("loose_sand"));
        helper.assertTrue(sand == sandBuilt, "no sand is lost in the world: " + sand + " of " + sandBuilt);
        LevelSim sim = Simulations.of(level);
        for (BlockPos pos : BlockPos.betweenClosed(room.minX(), room.minY(), room.minZ(), room.maxX(), room.maxY(), room.maxZ())) {
            byte grid = sim.sim().get(pos.getX(), pos.getY(), pos.getZ());
            byte world = ModBlocks.cell(level.getBlockState(pos));
            if (grid != world && !(grid == Material.ROCK.id() && world == Material.EARTH.id())) {
                helper.fail("grid and world differ in the " + kind + " box at " + pos + ": " + grid + ", " + world);
            }
        }
        if (kind == TestBox.LAYERS && sim.sim().asleep()) {
            int bottom = count(level, BoundingBox.fromCorners(corner, corner.offset(1 - size, 0, depth - 1)),
                    block("loose_sand"));
            helper.assertTrue(bottom == size * depth, "sand ends up at the bottom, " + bottom + " of " + size * depth);
        }
    }

    /** A whole floor under the basin again, two blocks thick, and nothing in it. */
    /** Blocks of stone in {@link #basin}: a floor of 7x7 and four layers of rim. */
    private static final int BASIN = 49 + 4 * 24;

    private static void basin(GameTestHelper helper) {
        for (int x = 0; x < 7; x++) {
            for (int z = 0; z < 7; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
                boolean rim = x == 0 || z == 0 || x == 6 || z == 6;
                for (int y = 2; y < 6; y++) {
                    helper.setBlock(x, y, z, rim ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
    }

    private static void fillFloor(GameTestHelper helper, Block floor) {
        for (int x = 1; x < 6; x++) {
            for (int z = 1; z < 6; z++) {
                helper.setBlock(x, 0, z, floor);
                helper.setBlock(x, 1, z, floor);
                for (int y = 2; y < 6; y++) {
                    helper.setBlock(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    private LivingEntity near;
    private LivingEntity away;
    private int farUnloads;
    private boolean done;

    private void box(GameTestHelper helper, ServerLevel level, BlockPos corner, TestBox kind, int size, int depth) {
        done = false;
        int changed = TestBoxes.build(level, corner, Direction.SOUTH, kind, size, depth, message -> {
            ArcanaMaterials.LOGGER.info("{}", message.getString());
            done = true;
        });
        ArcanaMaterials.LOGGER.info("Built a {} box at {}: {} blocks", kind, corner, changed);
        helper.assertTrue(changed > 5000, "a test box is built, " + changed + " blocks");
        sandBuilt = count(level, inside(corner, size, depth), block("loose_sand"));
    }

    private static void sandTower(ServerLevel level, BlockPos foot) {
        BlockState sand = block("loose_sand").defaultBlockState();
        for (int y = 0; y < 8; y++) {
            level.setBlock(foot.above(y), sand, Block.UPDATE_ALL);
        }
    }

    private static int trueHeight(ServerLevel level, int x, int z) {
        for (int y = level.getMaxY(); y >= level.getMinY(); y--) {
            if (Heightmap.Types.MOTION_BLOCKING.isOpaque().test(level.getBlockState(new BlockPos(x, y, z)))) {
                return y + 1;
            }
        }
        return level.getMinY();
    }

    private static int count(ServerLevel level, BoundingBox area, Block block) {
        int n = 0;
        for (BlockPos pos : BlockPos.betweenClosed(area.minX(), area.minY(), area.minZ(), area.maxX(), area.maxY(), area.maxZ())) {
            if (level.getBlockState(pos).is(block)) {
                n++;
            }
        }
        return n;
    }
}
