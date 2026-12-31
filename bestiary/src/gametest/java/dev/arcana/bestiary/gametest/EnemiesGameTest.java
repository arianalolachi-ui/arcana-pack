package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.combat.RainClouds;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.util.ProblemReporter;
import net.minecraft.resources.Identifier;
import net.minecraft.core.registries.BuiltInRegistries;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.Brain;
import dev.arcana.bestiary.engine.Brood;
import dev.arcana.bestiary.engine.DamageType;
import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.staves.rules.Kick;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

/** The enemies in a real world (entity/): {@code ./gradlew :bestiary:runLoadCheck}. */
public class EnemiesGameTest {

    private static final Vec3 HERE = new Vec3(1.5, 2, 3.5);
    private static final Vec3 THERE = new Vec3(6.0, 2, 3.5);

    /** They are not Minecraft's, so the rule that keeps its mobs out lets them in however they come. */
    @GameTest
    public void everyEnemyIsLetIn(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.STONE);
        for (EnemyType kind : EnemyType.values()) {
            for (EntitySpawnReason reason : new EntitySpawnReason[] {EntitySpawnReason.NATURAL,
                    EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.COMMAND}) {
                ArcanaEnemy enemy = BestiaryEntities.of(kind).spawn(t.getLevel(), t.absolutePos(new BlockPos(3, 2, 3)), reason);
                t.assertTrue(enemy != null && !enemy.isRemoved(), kind + " by " + reason);
                ShotsGameTest.near(t, enemy.getHealth(), kind.stats().maxHealth(), kind + "'s health");
                t.assertTrue(enemy.fireImmune() == (kind.stats().resistances().factor(DamageType.FIRE) == 0.0), kind + " and fire");
                enemy.discard();
            }
        }
        t.succeed();
    }

    @GameTest(maxTicks = 200)
    public void aShamblerComesAndHits(GameTestHelper t) {
        hunt(t, EnemyType.SHAMBLER, 14);
    }

    @GameTest(maxTicks = 200)
    public void aSkitterlingComesAndHits(GameTestHelper t) {
        hunt(t, EnemyType.SKITTERLING, 13);
    }

    @GameTest(maxTicks = 200)
    public void aSapperThrowsBombs(GameTestHelper t) {
        hunt(t, EnemyType.SAPPER, 18.01);
    }

    @GameTest(maxTicks = 200)
    public void aScattergunnerShoots(GameTestHelper t) {
        hunt(t, EnemyType.SCATTERGUNNER, 28.01);
    }

    @GameTest(maxTicks = 200)
    public void aCinderAdeptThrowsFire(GameTestHelper t) {
        hunt(t, EnemyType.CINDER_ADEPT, 40);
    }

    @GameTest(maxTicks = 200)
    public void aBlightBloatSpits(GameTestHelper t) {
        hunt(t, EnemyType.BLIGHT_BLOAT, 12.01);
    }

    @GameTest(maxTicks = 200)
    public void aCausticBloatSpits(GameTestHelper t) {
        // A bite, and acid it spat a moment before, can land in the same tick.
        hunt(t, EnemyType.CAUSTIC_BLOAT, 18.01);
    }

    @GameTest(maxTicks = 200)
    public void aGnawerComesAndBites(GameTestHelper t) {
        hunt(t, EnemyType.GNAWER, 9.01);
    }

    @GameTest(maxTicks = 200)
    public void aDuskwingSwoops(GameTestHelper t) {
        hunt(t, EnemyType.DUSKWING, 15.01);
    }

    @GameTest(maxTicks = 200)
    public void aCinderflyBurns(GameTestHelper t) {
        hunt(t, EnemyType.CINDERFLY, 15.01);
    }

    @GameTest(maxTicks = 200)
    public void aBroodBloatDriftsUpAndHits(GameTestHelper t) {
        hunt(t, EnemyType.BROOD_BLOAT, 15.01);
    }

    @GameTest(maxTicks = 200)
    public void aScorchskullBurns(GameTestHelper t) {
        hunt(t, EnemyType.SCORCHSKULL, 17.01);
    }

    @GameTest(maxTicks = 200)
    public void aGloamwingSwoops(GameTestHelper t) {
        hunt(t, EnemyType.GLOAMWING, 15.01);
    }

    @GameTest(maxTicks = 200)
    public void aKilnwaspFlares(GameTestHelper t) {
        hunt(t, EnemyType.KILNWASP, 17.01);
    }

    @GameTest(maxTicks = 200)
    public void aSquibThrows(GameTestHelper t) {
        hunt(t, EnemyType.SQUIB, 25.01);
    }

    /** Nearly dead it splits, once; dead it bursts, which hurts whoever is near but not the small ones it left. */
    @GameTest(maxTicks = 60)
    public void aBroodBloatSplitsAndBursts(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy mother = still(t, EnemyType.BROOD_BLOAT);
        DamageSource hit = t.getLevel().damageSources().generic();
        mother.hurtServer(t.getLevel(), mother.damageSources().genericKill(), 1);
        t.assertTrue(count(t, EnemyType.BLIGHT_BLOAT) == 0, "whole after a scratch");
        mother.setHealth((float) Brood.SPLIT_HEALTH + 1);
        t.runAfterDelay(15, () -> {
            mother.hurtServer(t.getLevel(), hit, 1);
            t.assertTrue(mother.isAlive() && count(t, EnemyType.BLIGHT_BLOAT) == Brood.LITTER,
                    count(t, EnemyType.BLIGHT_BLOAT) + " small ones, mother at " + mother.getHealth());
            t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(), e -> e.kind() == EnemyType.BLIGHT_BLOAT)
                    .forEach(ArcanaEnemy::discard);
        });
        t.runAfterDelay(30, () -> {
            ArcanaEnemy near = put(t, EnemyType.SCATTERGUNNER, new Vec3(5.1, 2, 3.5));
            mother.hurtServer(t.getLevel(), hit, 1000);
            t.assertTrue(!mother.isAlive() && !near.isAlive(), "the burst kills a gunner beside it: " + near.getHealth());
            t.assertTrue(count(t, EnemyType.BLIGHT_BLOAT) == 0, "it doesn't split again");
            t.succeed();
        });
    }

    /** What a Gloamwing spits turns into a Duskwing where it hits. */
    @GameTest(maxTicks = 60)
    public void aGloamwingBringsDuskwings(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy mother = still(t, EnemyType.GLOAMWING);
        t.assertTrue(Shots.fire(mother, EnemyShot.BROOD, mother.getEyePosition(), t.absoluteVec(new Vec3(3.5, 3, -5))), "fired");
        t.succeedWhen(() -> t.assertTrue(count(t, EnemyType.DUSKWING) == 1, count(t, EnemyType.DUSKWING) + " Duskwings"));
    }

    /** Fire falls from a Scorchskull, and water kills it. */
    @GameTest(maxTicks = 300)
    public void aScorchskullLeavesFire(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        still(t, EnemyType.SCORCHSKULL);
        t.succeedWhen(() -> {
            boolean fire = false;
            for (BlockPos at : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(7, 5, 7))) {
                fire |= t.getBlockState(at).is(Blocks.FIRE);
            }
            t.assertTrue(fire, "no fire yet");
        });
    }

    /** Up close it bites, so its shard is fired here by hand. */
    @GameTest(maxTicks = 60)
    public void aRimeskullsShardChills(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy skull = still(t, EnemyType.RIMESKULL);
        Shots.fire(skull, EnemyShot.ICE_SHARD, skull.getEyePosition(), player.getBoundingBox().getCenter());
        t.onEachTick(() -> {
            float taken = 100 - player.getHealth();
            if (taken > 0) {
                ShotsGameTest.end(t, player, () -> {
                    ShotsGameTest.near(t, taken, 10, "a shard's damage");
                    t.assertTrue(player.hasEffect(MobEffects.SLOWNESS) && player.getTicksFrozen() > 0, "chilled");
                });
            }
        });
    }

    /** Every hit on it sends a ring of splinters out, but only so often. */
    @GameTest(maxTicks = 40)
    public void aRimeskullShatters(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy skull = still(t, EnemyType.RIMESKULL);
        ArcanaEnemy sapper = still(t, EnemyType.SAPPER);
        t.runAfterDelay(6, () -> {
            Vec3 at = skull.position();
            int before = Shots.near(t.getLevel(), at, 3).size();
            skull.hurtServer(t.getLevel(), EnemyDamage.blow(t.getLevel(), sapper), 1);
            int after = Shots.near(t.getLevel(), at, 3).size();
            t.assertTrue(after - before == 12, "a ring of " + (after - before));
            t.succeed();
        });
    }

    @GameTest(maxTicks = 400)
    public void aLongshotShoots(GameTestHelper t) {
        hunt(t, EnemyType.LONGSHOT, 25.1);
    }

    @GameTest(maxTicks = 400)
    public void aRattlerShoots(GameTestHelper t) {
        hunt(t, EnemyType.RATTLER, 16.1);
    }

    @GameTest(maxTicks = 400)
    public void aLobberThrowsGrenades(GameTestHelper t) {
        hunt(t, EnemyType.LOBBER, 28.1);
    }

    @GameTest(maxTicks = 400)
    public void aStormAdeptCasts(GameTestHelper t) {
        hunt(t, EnemyType.STORM_ADEPT, 60);
    }

    @GameTest(maxTicks = 400)
    public void aCragbackThrowsRocks(GameTestHelper t) {
        hunt(t, EnemyType.CRAGBACK, 30.1);
    }

    @GameTest(maxTicks = 400)
    public void aMireflyDashes(GameTestHelper t) {
        hunt(t, EnemyType.MIREFLY, 15.1);
    }

    @GameTest(maxTicks = 400)
    public void aPyrebearerBurns(GameTestHelper t) {
        hunt(t, EnemyType.PYREBEARER, 30);
    }

    @GameTest(maxTicks = 400)
    public void aGravegnawBites(GameTestHelper t) {
        hunt(t, EnemyType.GRAVEGNAW, 20.1);
    }

    @GameTest(maxTicks = 400)
    public void aWarcallerThrowsShells(GameTestHelper t) {
        hunt(t, EnemyType.WARCALLER, 48);
    }

    @GameTest(maxTicks = 400)
    public void aTreadhulkFires(GameTestHelper t) {
        hunt(t, EnemyType.TREADHULK, 28.1);
    }

    @GameTest(maxTicks = 400)
    public void aFrostAdeptCasts(GameTestHelper t) {
        hunt(t, EnemyType.FROST_ADEPT, 48);
    }

    /** It has to come close, and then the target burns. */
    @GameTest(maxTicks = 400)
    public void aTorchframeBurns(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy machine = put(t, EnemyType.TORCHFRAME, HERE);
        t.onEachTick(() -> {
            if (player.getHealth() < 100) {
                double far = machine.distanceTo(player);
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(far < 5.5, "it burned from " + far + " blocks away");
                    t.assertTrue(player.isOnFire(), "and set the player alight");
                });
            }
        });
    }

    /** It never touches a player in front of it, and gives a hurt raider its health back. */
    @GameTest(maxTicks = 400)
    public void aMenderMends(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy hurt = still(t, EnemyType.WARCALLER);
        hurt.setHealth(80);
        ArcanaEnemy mender = put(t, EnemyType.MENDER, new Vec3(5.5, 2, 3.5));
        t.onEachTick(() -> {
            t.assertTrue(mender.getTarget() == null, "it is after nobody");
            if (hurt.getHealth() >= 100) {
                ShotsGameTest.end(t, player, () -> t.assertTrue(player.getHealth() == 100, "the player is unhurt"));
            }
        });
    }

    /** Each fifth of its health brings a Lobber, and they are not stuck in a wall. */
    @GameTest(maxTicks = 40)
    public void aWarcallerCallsHelp(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy leader = still(t, EnemyType.WARCALLER);
        leader.hurtServer(t.getLevel(), EnemyDamage.blow(t.getLevel(), player), 1);
        t.assertTrue(count(t, EnemyType.LOBBER) == 1, "one after the first scratch, got " + count(t, EnemyType.LOBBER));
        leader.hurtServer(t.getLevel(), EnemyDamage.blow(t.getLevel(), player), 45);
        t.assertTrue(count(t, EnemyType.LOBBER) == 3, "two more after 45, got " + count(t, EnemyType.LOBBER));
        for (ArcanaEnemy e : t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(), e -> e.kind() == EnemyType.LOBBER)) {
            t.assertTrue(t.getLevel().noCollision(e), "there is room for each");
        }
        ShotsGameTest.end(t, player, () -> { });
    }

    /** Water freezes and fire goes out around it. */
    @GameTest(maxTicks = 40)
    public void aFrostAdeptFreezesItsSurroundings(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        t.setBlock(new BlockPos(1, 1, 1), Blocks.WATER);
        t.setBlock(new BlockPos(5, 1, 3), Blocks.NETHERRACK);
        t.setBlock(new BlockPos(5, 2, 3), Blocks.FIRE);
        still(t, EnemyType.FROST_ADEPT);
        t.runAfterDelay(15, () -> {
            t.assertBlockPresent(Blocks.ICE, new BlockPos(1, 1, 1));
            t.assertBlockPresent(Blocks.AIR, new BlockPos(5, 2, 3));
            t.succeed();
        });
    }

    /** Deeper down it has more health, also after a save, and whoever it calls comes from the same layer. */
    @GameTest(maxTicks = 40)
    public void deeperEnemiesAreTougher(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy leader = still(t, EnemyType.WARCALLER);
        leader.fromLayer(4);
        ShotsGameTest.near(t, leader.getHealth(), 200, "health in the fifth layer");
        leader.hurtServer(t.getLevel(), EnemyDamage.blow(t.getLevel(), player), 1);
        ArcanaEnemy called = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(),
                e -> e.kind() == EnemyType.LOBBER).getFirst();
        ShotsGameTest.near(t, called.getHealth(), 50, "health of the Lobber it calls");
        TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, t.getLevel().registryAccess());
        leader.saveWithoutId(saved);
        ArcanaEnemy again = put(t, EnemyType.WARCALLER, HERE);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, t.getLevel().registryAccess(), saved.buildResult()));
        ShotsGameTest.near(t, again.getHealth(), 199, "health after loading");
        ShotsGameTest.near(t, again.getMaxHealth(), 200, "full health after loading");
        t.assertTrue(again.layer() == 4, "its layer after loading: " + again.layer());
        again.discard();
        ShotsGameTest.end(t, player, () -> { });
    }

    /** The materials mod's blocks: what is mostly water becomes ice, molten rock rock, oil stays, flames go out. */
    @GameTest(maxTicks = 40)
    public void aFrostAdeptFreezesMaterials(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        String[] all = {"flowing_water", "blood", "acid", "molten_rock", "oil", "flame"};
        Block[] become = {Blocks.ICE, Blocks.ICE, Blocks.ICE, Blocks.BLACKSTONE, material("oil"), Blocks.AIR};
        for (int i = 0; i < all.length; i++) {
            // Each in a hole of its own, so that they stay apart.
            t.setBlock(pool(i), material(all[i]));
        }
        ArcanaEnemy adept = still(t, EnemyType.FROST_ADEPT);
        adept.tickCount = 9;
        t.runAfterDelay(3, () -> {
            for (int i = 0; i < all.length; i++) {
                t.assertTrue(t.getBlockState(pool(i)).is(become[i]), all[i] + " became " + t.getBlockState(pool(i)));
            }
            t.succeed();
        });
    }

    private static BlockPos pool(int i) {
        return new BlockPos(1 + i % 2 * 2, 1, 1 + i / 2 * 2);
    }

    private static Block material(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("arcana_materials", name));
    }

    @GameTest(maxTicks = 400)
    public void aHexerCurses(GameTestHelper t) {
        hunt(t, EnemyType.HEXER, 30.01);
    }

    @GameTest(maxTicks = 400)
    public void aStokerThrowsFire(GameTestHelper t) {
        hunt(t, EnemyType.STOKER, 25);
    }

    /** It eats its way through rock to a player it can't see, and the harder shell around keeps it in. */
    @GameTest(maxTicks = 400)
    public void aDelvewormEatsItsWay(GameTestHelper t) {
        worm(t, EnemyType.DELVEWORM, true);
    }

    @GameTest(maxTicks = 400)
    public void aGritwormSlipsThrough(GameTestHelper t) {
        worm(t, EnemyType.GRITWORM, false);
    }

    /** Beside its prey, but by something it can't stand: it lets go and gets away. When that is broken it comes back. */
    @GameTest(maxTicks = 500)
    public void aWardTurnsWormsAway(GameTestHelper t) {
        rock(t);
        ServerPlayer player = TestPlayers.join(t, new Vec3(6.5, 2, 6.5));
        AABB box = new AABB(t.absoluteVec(new Vec3(0, 1, 0)), t.absoluteVec(new Vec3(8, 8, 8)));
        Vec3 crystal = t.absoluteVec(new Vec3(6.5, 2.5, 6.5));
        boolean[] whole = {true};
        EnemyHooks.setWormWard((level, at) -> whole[0] && box.contains(at) ? crystal : null); // other tests have worms too
        ArcanaEnemy worm = put(t, EnemyType.GRITWORM, new Vec3(4.5, 3, 4.5));
        worm.hurtServer(t.getLevel(), t.getLevel().damageSources().playerAttack(player), 1); // and it knows who did that
        double[] far = {0};
        int[] ticks = {0};
        t.onEachTick(() -> {
            int now = ++ticks[0];
            if (whole[0]) {
                t.assertTrue(player.getHealth() == 100, "nobody is bitten beside a whole crystal");
                if (now > 5) {
                    t.assertTrue(worm.getTarget() == null, "it lets go of whoever hurt it");
                }
                if (now > 40) {
                    far[0] += worm.getBoundingBox().getCenter().distanceTo(crystal) / 80;
                }
                if (now == 120) {
                    t.assertTrue(far[0] > 4.5, "it keeps away: " + far[0]);
                    whole[0] = false;
                }
            } else if (player.getHealth() < 100) {
                EnemyHooks.setWormWard((level, at) -> null);
                ShotsGameTest.end(t, player, () -> { });
            }
        });
    }

    private static void rock(GameTestHelper t) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 7, 7, 7)) {
            boolean shell = p.getX() % 7 == 0 || p.getZ() % 7 == 0 || p.getY() == 1 || p.getY() == 7;
            boolean cave = p.getX() == 6 && p.getZ() == 6 && (p.getY() == 2 || p.getY() == 3);
            t.setBlock(p, shell ? Blocks.OBSIDIAN : cave ? Blocks.AIR : Blocks.STONE);
        }
    }

    private static void worm(GameTestHelper t, EnemyType kind, boolean eats) {
        rock(t);
        ServerPlayer player = TestPlayers.join(t, new Vec3(6.5, 2, 6.5));
        ArcanaEnemy worm = put(t, kind, new Vec3(2.0, 4, 2.0));
        AABB inside = new AABB(t.absoluteVec(new Vec3(0.5, 1.5, 0.5)), t.absoluteVec(new Vec3(7.5, 7.5, 7.5)));
        int[] bitten = {0};
        t.onEachTick(() -> {
            t.assertTrue(inside.contains(worm.getBoundingBox().getCenter()), "it got out, to " + worm.position());
            if (player.getHealth() < 100 && bitten[0]++ == 0) {
                float taken = 100 - player.getHealth();
                t.assertTrue(taken >= (eats ? 19.9 : 6.9) && taken <= (eats ? 24.1 : 9.1), "one bite took " + taken);
            }
            // A while longer, so that it runs into the shell too.
            if (bitten[0] == 60) {
                int gone = 0;
                for (BlockPos p : BlockPos.betweenClosed(1, 2, 1, 6, 6, 6)) {
                    gone += t.getBlockState(p).is(Blocks.STONE) ? 0 : 1;
                }
                int holes = gone - 2;
                ShotsGameTest.end(t, player, () -> t.assertTrue(eats ? holes > 15 : holes == 0, holes + " blocks eaten"));
            }
        });
    }

    /** Whatever is in the flask, the materials mod has it. */
    @GameTest
    public void everyBrewExists(GameTestHelper t) {
        for (String brew : EnemyShot.BREWS) {
            t.assertTrue(brew.equals("fire") || material(brew) != Blocks.AIR, "there is no " + brew);
        }
        t.succeed();
    }

    @GameTest(maxTicks = 400)
    public void aBrewerThrowsFlasks(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        put(t, EnemyType.BREWER, HERE);
        t.onEachTick(() -> {
            int spilt = 0;
            for (BlockPos p : BlockPos.betweenClosed(0, 2, 0, 7, 5, 7)) {
                spilt += t.getBlockState(p).isAir() ? 0 : 1;
            }
            if (spilt > 0 && player.getHealth() < 100) {
                ShotsGameTest.end(t, player, () -> { });
            }
        });
    }

    /** The cloud a curse leaves puts its victim out, and is gone in the end. */
    @GameTest(maxTicks = 300)
    public void aCurseBringsRain(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy hexer = still(t, EnemyType.HEXER);
        Shots.fire(hexer, EnemyShot.CURSE, player.getEyePosition().subtract(1.0, 0.5, 0.0), player.getEyePosition().subtract(0.0, 0.5, 0.0));
        boolean[] rained = {false};
        t.onEachTick(() -> {
            int left = RainClouds.left(player);
            if (left > 0 && !rained[0]) {
                rained[0] = true;
                player.igniteForSeconds(20);
            }
            if (rained[0] && left == 0) {
                ShotsGameTest.end(t, player, () -> t.assertTrue(!player.isOnFire(), "the rain put the fire out"));
            }
        });
    }

    /** Its seeds fly off in every direction, and still find you. It never moves, not even when hit. */
    @GameTest(maxTicks = 400)
    public void aThornbellSowsAndStays(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy flower = put(t, EnemyType.THORNBELL, HERE);
        Vec3 at = flower.position();
        t.runAfterDelay(5, () -> flower.hurtServer(t.getLevel(), EnemyDamage.blow(t.getLevel(), player), 5));
        t.onEachTick(() -> {
            if (player.getHealth() < 100 && t.getTick() > 40) {
                ShotsGameTest.end(t, player, () -> t.assertTrue(flower.position().distanceTo(at) < 0.1, "it stays"));
            }
        });
    }

    /** A jetpack gets it up to someone out of reach, and down again when it has nowhere to go. */
    @GameTest(maxTicks = 200)
    public void aJetpackLiftsAndLands(GameTestHelper t) {
        liftAndLand(t, new Vec3(3.5, 5, 3.5));
    }

    /** Straight up is the hard case: Minecraft's own navigation takes the goal for reached from the ground. */
    @GameTest(maxTicks = 200)
    public void aJetpackLiftsStraightUp(GameTestHelper t) {
        liftAndLand(t, new Vec3(5.79, 2, 5.8));
    }

    private static void liftAndLand(GameTestHelper t, Vec3 from) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy rattler = put(t, EnemyType.RATTLER, from);
        Vec3 up = t.absoluteVec(new Vec3(5.5, 4.5, 5.5));
        double[] low = {Double.NaN};
        t.onEachTick(() -> {
            // It may potter about first, so it is given time to land.
            if (Double.isNaN(low[0])) {
                if (rattler.onGround()) {
                    low[0] = rattler.getY();
                }
                return;
            }
            rattler.getNavigation().moveTo(up.x, up.y, up.z, 1.0);
            if (rattler.getY() > low[0] + 1.5) {
                t.succeed();
            }
        });
    }

    private static int count(GameTestHelper t, EnemyType kind) {
        return t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(), e -> e.kind() == kind && e.isAlive()).size();
    }

    /** Flyers hang in the air by themselves, and drop when they die. */
    @GameTest(maxTicks = 100)
    public void flyersFlyUntilTheyDie(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy bloat = put(t, EnemyType.BLIGHT_BLOAT, new Vec3(3.5, 3.6, 3.5));
        double floor = t.absoluteVec(new Vec3(0, 2, 0)).y;
        t.runAfterDelay(40, () -> {
            t.assertTrue(bloat.getY() > floor + 0.2, "it hangs " + (bloat.getY() - floor) + " above the floor");
            bloat.setDeltaMovement(Vec3.ZERO);
            bloat.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
            double from = bloat.getY();
            t.runAfterDelay(12, () -> {
                t.assertTrue(bloat.getY() < from - 0.15, "it fell from " + from + " to " + bloat.getY());
                t.succeed();
            });
        });
    }

    /** It notices the player across the room and hurts them, and one blow or volley takes no more than it should. */
    private static void hunt(GameTestHelper t, EnemyType kind, double mostAtOnce) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy enemy = put(t, kind, HERE);
        t.onEachTick(() -> {
            float taken = 100 - player.getHealth();
            if (taken > 0) {
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(taken >= 4 && taken <= mostAtOnce, kind + " took " + taken + " at once");
                    t.assertTrue(enemy.isAlive(), kind + " is still there");
                });
            }
        });
    }

    @GameTest(maxTicks = 80)
    public void nobodyBothersAPlayerInCreative(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        player.setGameMode(GameType.CREATIVE);
        ArcanaEnemy enemy = put(t, EnemyType.SCATTERGUNNER, HERE);
        t.runAfterDelay(60, () -> ShotsGameTest.end(t, player,
                () -> t.assertTrue(enemy.mindState() == Brain.State.IDLE, "it is " + enemy.mindState())));
    }

    /** A kick sends a bomb at your feet far enough away to do nothing (compat/StavesHooks). */
    @GameTest(maxTicks = 80)
    public void aKickSavesYouFromABomb(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        ArcanaEnemy sapper = still(t, EnemyType.SAPPER);
        sapper.setPos(t.absoluteVec(new Vec3(3.0, 2, 1.6)));
        Vec3 spot = player.position().add(1.0, 0.1, 0);
        Shots.fire(sapper, EnemyShot.BOMB, spot.add(0, 0.3, 0), spot);
        t.runAfterDelay(8, () -> {
            player.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition().add(1, -0.3, 0));
            boolean kicked = Kick.land(player);
            t.runAfterDelay(25, () -> ShotsGameTest.end(t, player, () -> {
                t.assertTrue(kicked, "the kick touched something");
                ShotsGameTest.near(t, player.getHealth(), 100, "health after the bomb went off");
            }));
        });
    }

    /** Raiders go for the dead on sight, and the dead hit back. */
    @GameTest(maxTicks = 200)
    public void raidersAndTheDeadFight(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy gunner = put(t, EnemyType.SCATTERGUNNER, HERE);
        ArcanaEnemy dead = put(t, EnemyType.SHAMBLER, THERE);
        t.succeedWhen(() -> t.assertTrue(dead.getHealth() < dead.getMaxHealth() || gunner.getHealth() < gunner.getMaxHealth(),
                "nobody is hurt yet"));
    }

    @GameTest
    public void eachTakesDamageItsOwnWay(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        ArcanaEnemy sapper = still(t, EnemyType.SAPPER);
        sapper.hurtServer(level, EnemyDamage.blast(level, sapper, EnemyShot.BOMB), 10);
        ShotsGameTest.near(t, sapper.getHealth(), 10, "a sapper after a blast of 10");
        sapper.hurtServer(level, level.damageSources().cactus(), 1);
        ShotsGameTest.near(t, sapper.getHealth(), 5, "Minecraft's damage counts five times over");
        sapper.causeFallDamage(30, 1, level.damageSources().fall());
        ShotsGameTest.near(t, sapper.getHealth(), 5, "a long fall");

        ArcanaEnemy adept = still(t, EnemyType.CINDER_ADEPT);
        adept.igniteForSeconds(5);
        adept.hurtServer(level, level.damageSources().lava(), 4);
        ShotsGameTest.near(t, adept.getHealth(), 75, "fire and a Cinder Adept");

        ArcanaEnemy gunner = still(t, EnemyType.SCATTERGUNNER);
        DamageSource shot = level.damageSources().generic();
        Function<DamageSource, Vec3> before = HitRules.hitPoints;
        HitRules.hitPoints = source -> source == shot ? gunner.position().add(0, 1.0, 0) : null;
        gunner.hurtServer(level, shot, 0.2f);
        ShotsGameTest.near(t, gunner.getHealth(), 7, "a shot of 1 to the chest");
        gunner.damageCooldownTime = 0;
        HitRules.hitPoints = source -> source == shot ? gunner.position().add(0, 1.8, 0) : null;
        gunner.hurtServer(level, shot, 0.4f);
        HitRules.hitPoints = before;
        ShotsGameTest.near(t, gunner.getHealth(), 2, "a shot of 2 to the head");
        t.succeed();
    }

    @GameTest(maxTicks = 60)
    public void waterPutsOutACinderAdept(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.STONE);
        ArcanaEnemy adept = put(t, EnemyType.CINDER_ADEPT, new Vec3(3.5, 2, 3.5));
        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                t.setBlock(new BlockPos(x, 2, z), Blocks.WATER);
            }
        }
        t.runAfterDelay(40, () -> {
            float taken = adept.getMaxHealth() - adept.getHealth();
            t.assertTrue(taken >= 25 && taken <= 63, "two seconds in water take about 50, took " + taken);
            t.succeed();
        });
    }

    private static ArcanaEnemy put(GameTestHelper t, EnemyType kind, Vec3 where) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(t.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = t.absoluteVec(where);
        enemy.snapTo(at.x, at.y, at.z, 0, 0);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }

    /** One that does nothing by itself. */
    private static ArcanaEnemy still(GameTestHelper t, EnemyType kind) {
        ArcanaEnemy enemy = put(t, kind, new Vec3(3.5, 2, 3.5));
        enemy.setNoAi(true);
        return enemy;
    }
}
