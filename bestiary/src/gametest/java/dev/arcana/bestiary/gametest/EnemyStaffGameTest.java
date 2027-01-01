package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.combat.Polymorph;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Risen;
import dev.arcana.bestiary.health.PlayerShape;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.rules.Kick;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

/** Enemies with staffs, as Noita's pick up wands: they take one that lies there, fire it, and leave it when they die. */
public class EnemyStaffGameTest {

    private static final Vec3 HERE = new Vec3(1.5, 2, 3.5);
    private static final Vec3 THERE = new Vec3(6.0, 2, 3.5);

    /** Its bolts count in the pack's points: a spark is a scratch, not half a life. */
    @GameTest(maxTicks = 200)
    public void aGunnerFiresTheStaffItFinds(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy gunner = put(t, EnemyType.SCATTERGUNNER, HERE);
        lay(t, HERE);
        t.onEachTick(() -> {
            float taken = 100 - player.getHealth();
            if (taken > 0) {
                ShotsGameTest.end(t, player, () -> {
                    t.assertTrue(hasStaff(gunner), "it holds the staff");
                    t.assertTrue(StaffStack.data(gunner.getMainHandItem()).mana() < 100, "and has used its mana");
                    t.assertTrue(taken < 7, "one spark took " + taken);
                    t.assertTrue(lying(t) == 0, "nothing is left on the ground");
                });
            }
        });
    }

    /** Charmed, it leaves the player alone and fights its own; then it is an enemy again, and worth its gold. */
    @GameTest(maxTicks = 100)
    public void aCharmedEnemyChangesSidesForAWhile(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy charmed = put(t, EnemyType.SHAMBLER, HERE);
        ArcanaEnemy other = put(t, EnemyType.SHAMBLER, THERE);
        other.setNoAi(true); // it would win
        charmed.charm(60);
        t.assertTrue(charmed.herd() == Herd.FRIENDS && charmed.herd().attacks(other.herd()), "on the players' side");
        t.runAfterDelay(50, () -> t.assertTrue(charmed.isFriend(), "still charmed"));
        t.runAfterDelay(70, () -> {
            t.assertTrue(charmed.isAlive() && charmed.herd() == EnemyType.SHAMBLER.herd(), "its old self again");
            t.succeed();
        });
    }

    /** Killed by a haunted shot, it gets up again as a friend, once; killed otherwise, it doesn't. */
    @GameTest(maxTicks = 40)
    public void theDeadRiseToHelp(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        ArcanaEnemy enemy = put(t, EnemyType.SHAMBLER, THERE);
        enemy.setNoAi(true);
        enemy.setHealth(0.5f);
        Vec3 from = t.absoluteVec(HERE.add(1.0, 1.0, 0.0));
        CastManager.fireFrom(player, from, enemy.getBoundingBox().getCenter().subtract(from).normalize(), Spells.SPARK_BOLT,
                Mods.NONE.addExtra(Extra.RAISE));
        t.runAfterDelay(15, () -> ShotsGameTest.end(t, player, () -> {
            t.assertTrue(enemy.isDeadOrDying(), "it died");
            List<ArcanaEnemy> risen = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class,
                    enemy.getBoundingBox().inflate(6.0), Risen::isRisen);
            t.assertTrue(risen.size() == 1 && risen.getFirst().isFriend(), risen.size() + " have risen");
            risen.getFirst().hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
            t.assertTrue(t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, enemy.getBoundingBox().inflate(6.0),
                    e -> Risen.isRisen(e) && e.isAlive()).isEmpty(), "only once");
        }));
    }

    @GameTest(maxTicks = 60)
    public void itLeavesItsStaffWhenItDies(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        sapper.setItemSlot(EquipmentSlot.MAINHAND, staff());
        sapper.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
        t.runAfterDelay(5, () -> {
            t.assertTrue(lying(t) == 1, lying(t) + " staffs on the ground");
            t.succeed();
        });
    }

    /** Knocked out of its hand, it takes a while to pick it up again. */
    @GameTest(maxTicks = 160)
    public void aLostStaffIsNotBackAtOnce(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        sapper.setItemSlot(EquipmentSlot.MAINHAND, staff());
        t.runAfterDelay(5, () -> sapper.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY));
        t.runAfterDelay(7, () -> lay(t, sapper.position().subtract(t.absoluteVec(Vec3.ZERO))));
        t.runAfterDelay(45, () -> t.assertTrue(!hasStaff(sapper), "it has it back already"));
        // It wanders meanwhile, so the staff comes to it.
        t.runAfterDelay(80, () -> {
            for (ItemEntity e : t.getLevel().getEntitiesOfClass(ItemEntity.class, t.getBounds())) {
                e.setPos(sapper.position());
            }
        });
        t.runAfterDelay(100, () -> {
            t.assertTrue(hasStaff(sapper), "and later it does");
            t.succeed();
        });
    }

    @GameTest(maxTicks = 60)
    public void aFriendHatchesFromAnEgg(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 3.5)), new Vec3(0.0, -1.0, 0.0), Spells.STRANGE_EGG);
        t.runAfterDelay(20, () -> ShotsGameTest.end(t, player, () -> {
            List<ArcanaEnemy> hatched = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds());
            t.assertTrue(hatched.size() == 1 && hatched.getFirst().isFriend(), "one friend, not " + hatched);
            hatched.forEach(ArcanaEnemy::discard);
        }));
    }

    /** A pebble and a ghost, both a player's; the ghost has its own staff, keeps it through a kick, and leaves it when it dies. */
    @GameTest(maxTicks = 100)
    public void spellsCallFriends(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 3.5)), new Vec3(0.0, -1.0, 0.0), Spells.STONE_FRIEND);
        CastManager.fireFrom(player, t.absoluteVec(new Vec3(5.5, 3.0, 5.5)), new Vec3(0.0, -1.0, 0.0), Spells.ARMED_WRAITH);
        t.runAfterDelay(20, () -> ShotsGameTest.end(t, player, () -> {
            List<ArcanaEnemy> friends = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds());
            t.assertTrue(friends.size() == 2 && friends.stream().allMatch(ArcanaEnemy::isFriend), "two friends, not " + friends);
            ArcanaEnemy wraith = friends.stream().filter(e -> e.kind() == EnemyType.STAFFWRAITH).findAny().orElseThrow();
            t.assertTrue(hasStaff(wraith) && Kick.holdsTight.test(wraith), "it holds on to a staff of its own");
            wraith.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
            t.assertTrue(lying(t) == 1, "which stays behind: " + lying(t));
            friends.forEach(ArcanaEnemy::discard);
        }));
    }

    /** A sheep for a while, then itself again and as hurt as before, with what it held. A boss's guard is never one. */
    @GameTest(maxTicks = 100)
    public void anEnemyIsASheepForAWhile(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        sapper.setItemSlot(EquipmentSlot.MAINHAND, staff());
        sapper.setHealth(7);
        ArcanaEnemy sheep = Polymorph.change(sapper, EnemyType.FLEECELING, 40);
        t.assertTrue(sheep != null && sapper.isRemoved() && sheep.getHealth() == 2.5f, "a sheep with a sheep's health");
        t.assertTrue(Polymorph.change(sheep, EnemyType.PADDLER, 40) == null, "nobody is changed twice");
        ArcanaEnemy keeper = put(t, EnemyType.KEEPER, THERE);
        t.assertTrue(Polymorph.change(keeper, EnemyType.PADDLER, 40) == null, "nor a guardian at all");
        keeper.discard(); // it would go for the sheep
        t.runAfterDelay(60, () -> {
            List<ArcanaEnemy> all = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(), e -> e.kind() == EnemyType.SAPPER);
            t.assertTrue(sheep.isRemoved() && all.size() == 1, "it is back: " + all);
            t.assertTrue(all.getFirst().getHealth() == 7 && hasStaff(all.getFirst()), "as it was");
            t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds()).forEach(ArcanaEnemy::discard);
            t.succeed();
        });
    }

    /** The fields: foes change, the caster doesn't, a sheep that dies takes them along, and a shot becomes an animal. */
    @GameTest(maxTicks = 60)
    public void fieldsChangeFoesAndShots(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, HERE);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, THERE);
        sapper.setNoAi(true);
        CastManager.fireFrom(player, sapper.position().add(0.0, 1.0, 0.0), new Vec3(0.0, 1.0, 0.0), Spells.FLEECE_FIELD);
        t.runAfterDelay(8, () -> {
            List<ArcanaEnemy> now = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds());
            t.assertTrue(now.size() == 1 && now.getFirst().kind().helpless() && now.getFirst().isChanged(), "a sheep, not " + now);
            now.getFirst().hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 1000);
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 3.0, 3.5)), new Vec3(0.0, 1.0, 0.0), Spells.MENAGERIE);
            CastManager.fireFrom(player, t.absoluteVec(new Vec3(3.5, 2.5, 3.5)), new Vec3(1.0, 0.0, 0.0), Spells.DRIFTING_SEED);
        });
        t.runAfterDelay(35, () -> ShotsGameTest.end(t, player, () -> {
            List<ArcanaEnemy> now = t.getLevel().getEntitiesOfClass(ArcanaEnemy.class, t.getBounds(), ArcanaEnemy::isAlive);
            t.assertTrue(now.size() == 1 && now.getFirst().kind().helpless(), "one animal, not " + now);
            now.forEach(ArcanaEnemy::discard);
        }));
    }

    /** Two players are sheep, and themselves again later, as hurt as before. */
    @GameTest(maxTicks = 260)
    public void playersAreSheepForAWhile(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer caster = TestPlayers.join(t, HERE);
        ServerPlayer other = TestPlayers.join(t, HERE.add(1.0, 0.0, 0.0));
        caster.setHealth(60);
        ItemStack staff = staff();
        caster.setItemInHand(InteractionHand.MAIN_HAND, staff);
        // Not with the spell itself: it reaches 22 blocks, into the tests next door. The scenario flock_two_host casts it.
        PlayerShape.change(caster, EnemyType.FLEECELING, 200);
        PlayerShape.change(other, EnemyType.BUZZFLEECE, 200);
        t.runAfterDelay(5, () -> {
            for (ServerPlayer player : List.of(caster, other)) {
                t.assertTrue(PlayerShape.isChanged(player) && PlayerShape.of(player).helpless(), "a sheep");
                t.assertTrue(player.getMaxHealth() == (float) PlayerShape.of(player).stats().maxHealth()
                        && player.getHealth() == player.getMaxHealth(), "with a sheep's health, not " + player.getHealth());
                t.assertTrue(player.getScale() == 0.5f, "and small");
            }
            t.assertTrue(!CastManager.tryFire(caster, staff), "it can't cast");
            t.assertTrue(!PlayerShape.change(other, EnemyType.PADDLER, 10), "nobody is changed twice");
        });
        t.runAfterDelay(230, () -> {
            boolean back = !PlayerShape.isChanged(caster) && !PlayerShape.isChanged(other);
            float health = caster.getHealth();
            float most = caster.getMaxHealth();
            boolean held = caster.getMainHandItem() == staff;
            // A sheep takes the player with it.
            PlayerShape.change(other, EnemyType.FLEECELING, 100);
            other.hurtServer(t.getLevel(), t.getLevel().damageSources().genericKill(), 5);
            boolean dead = other.isDeadOrDying();
            TestPlayers.leave(t, other);
            TestPlayers.leave(t, caster);
            t.assertTrue(back && health == 60 && most == 100 && held, "themselves again, " + health + " of " + most);
            t.assertTrue(dead, "a dead sheep is a dead player");
            t.succeed();
        });
    }

    /** Ten worms, one after the other, each from high above, and they fall. Far from the other tests: nothing would be left of them. */
    @GameTest(maxTicks = 400)
    public void wormsRain(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        BlockPos far = t.absolutePos(BlockPos.ZERO).offset(0, 0, -600);
        ChunkPos middle = ChunkPos.containing(far);
        int reach = 4;
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                level.setChunkForced(middle.x() + x, middle.z() + z, true);
            }
        }
        ServerPlayer player = TestPlayers.join(t, HERE);
        player.setGameMode(GameType.CREATIVE);
        Map<Integer, Vec3> came = new LinkedHashMap<>();
        Map<Integer, Double> lowest = new HashMap<>();
        int[] age = {-1};
        Vec3[] from = new Vec3[1];
        t.onEachTick(() -> {
            if (age[0] < 0) {
                if (!level.isPositionEntityTicking(far) || !level.isPositionEntityTicking(far.offset(48, 0, 48))
                        || !level.isPositionEntityTicking(far.offset(-48, 0, -48))) {
                    return;
                }
                from[0] = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, far)).add(0.0, 1.5, 0.0);
                CastManager.fireFrom(player, from[0], new Vec3(0.0, 0.0, 1.0), Spells.WORMFALL);
            }
            age[0]++;
            List<ArcanaEnemy> worms = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(far).inflate(90.0),
                    e -> e.kind() == EnemyType.GORGEWORM && e.isAlive());
            for (ArcanaEnemy worm : worms) {
                came.putIfAbsent(worm.getId(), worm.position().subtract(from[0]));
                lowest.merge(worm.getId(), worm.getY() - from[0].y, Math::min);
            }
            // As it should be: one every 13 ticks.
            if (age[0] == 45 || age[0] == 95) {
                t.assertTrue(came.size() == age[0] / 13, came.size() + " worms after " + age[0] + " ticks");
            }
            if (age[0] == 170) {
                worms.forEach(ArcanaEnemy::discard);
                TestPlayers.leave(t, player);
                for (int x = -reach; x <= reach; x++) {
                    for (int z = -reach; z <= reach; z++) {
                        level.setChunkForced(middle.x() + x, middle.z() + z, false);
                    }
                }
                t.assertTrue(came.size() == 10, "ten worms, not " + came.size());
                t.assertTrue(came.values().stream().allMatch(v -> v.y > 14.0 && v.y < 34.0 && Math.abs(v.x) <= 23.0 && Math.abs(v.z) <= 23.0),
                        "from above: " + came);
                t.assertTrue(lowest.values().stream().allMatch(y -> y < 3.0), "all the way down: " + lowest);
                t.succeed();
            }
        });
    }

    /** The dead eat sheep, whoever it is; raiders let a sheep be. */
    @GameTest(maxTicks = 300)
    public void theDeadHuntAPlayerWhoIsASheep(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        PlayerShape.change(player, EnemyType.BUZZFLEECE, 1000);
        ArcanaEnemy shambler = put(t, EnemyType.SHAMBLER, HERE);
        t.succeedWhen(() -> {
            t.assertTrue(player.getHealth() < player.getMaxHealth(), "it has not been bitten yet");
            shambler.discard();
            TestPlayers.leave(t, player);
        });
    }

    @GameTest(maxTicks = 160)
    public void raidersLetASheepBe(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        PlayerShape.change(player, EnemyType.FLEECELING, 90);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        boolean[] hunted = new boolean[2];
        t.onEachTick(() -> hunted[PlayerShape.isChanged(player) ? 0 : 1] |= sapper.getTarget() == player);
        t.runAfterDelay(150, () -> ShotsGameTest.end(t, player, () -> {
            sapper.discard();
            t.assertTrue(!hunted[0], "it went for a sheep");
            t.assertTrue(hunted[1], "but not for the player afterwards");
        }));
    }

    /** Leaving and coming back doesn't end it, and it still ends in time, with the health from before. */
    @GameTest(maxTicks = 140)
    public void aSheepComesBackAsASheep(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer before = TestPlayers.join(t, HERE);
        before.setHealth(70);
        PlayerShape.change(before, EnemyType.BUZZFLEECE, 60);
        before.setHealth(3);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, before.registryAccess());
        before.saveWithoutId(out);
        TestPlayers.leave(t, before);
        ServerPlayer again = TestPlayers.join(t, HERE);
        again.load(TagValueInput.create(ProblemReporter.DISCARDING, again.registryAccess(), out.buildResult()));
        t.runAfterDelay(10, () -> t.assertTrue(PlayerShape.of(again) == EnemyType.BUZZFLEECE && Math.abs(again.getHealth() - 3) < 0.01
                && again.getMaxHealth() == 5 && again.getScale() == 0.5f, "a sheep with " + again.getHealth() + " of " + again.getMaxHealth()));
        t.runAfterDelay(90, () -> ShotsGameTest.end(t, again, () -> t.assertTrue(!PlayerShape.isChanged(again)
                && Math.abs(again.getHealth() - 70) < 0.01 && again.getMaxHealth() == 100 && again.getScale() == 1.0f,
                "themselves with " + again.getHealth() + " of " + again.getMaxHealth())));
    }

    /** Its staff is what a ghost fights with. */
    @GameTest(maxTicks = 200)
    public void aWraithFiresItsStaff(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        // A friend stays near a player: without one here it would go to the test next door.
        ServerPlayer player = TestPlayers.join(t, HERE);
        ArcanaEnemy wraith = put(t, EnemyType.STAFFWRAITH, HERE);
        wraith.setItemSlot(EquipmentSlot.MAINHAND, staff());
        ArcanaEnemy foe = put(t, EnemyType.CRAGBACK, THERE);
        foe.setNoAi(true);
        t.succeedWhen(() -> {
            t.assertTrue(foe.getHealth() < foe.getMaxHealth(), "it has not been hit yet");
            wraith.discard();
            foe.discard();
            TestPlayers.leave(t, player);
        });
    }

    /** The staves' shields know an enemy's shots. */
    @GameTest(maxTicks = 60)
    public void aShieldFieldStopsAnEnemysShot(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ServerPlayer player = TestPlayers.join(t, THERE);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        sapper.setNoAi(true);
        Vec3 middle = player.getBoundingBox().getCenter();
        CastManager.fireFrom(player, middle, new Vec3(1.0, 0.0, 0.0), Spells.SHIELD_FIELD);
        t.runAfterDelay(2, () -> Shots.fire(sapper, EnemyShot.PELLET, middle.add(-4.2, 0.0, 0.0), middle));
        t.runAfterDelay(20, () -> ShotsGameTest.end(t, player, () -> {
            t.assertTrue(player.getHealth() == 100, "the player's health is " + player.getHealth());
            t.assertTrue(Shots.near(t.getLevel(), middle, 6).isEmpty(), "the shot is gone");
        }));
    }

    /** Far above the other tests, whose shots would turn too. It stays the enemy's: it hurts the player who turned it. */
    @GameTest(maxTicks = 60)
    public void anEnemysShotTurnsIntoASaw(GameTestHelper t) {
        ServerPlayer player = TestPlayers.join(t, new Vec3(9.5, 160.0, 3.5));
        player.setNoGravity(true);
        ArcanaEnemy sapper = put(t, EnemyType.SAPPER, HERE);
        sapper.setNoAi(true);
        Vec3 middle = player.getBoundingBox().getCenter();
        Shots.fire(sapper, EnemyShot.PELLET, middle.add(-8.0, 0.0, 0.0), middle);
        CastManager.fireFrom(player, middle.add(0.0, 5.0, 0.0), new Vec3(0.0, 1.0, 0.0), Spells.TURN_SAWS);
        t.runAfterDelay(3, () -> t.assertTrue(Shots.near(t.getLevel(), middle, 12).isEmpty(), "the shot is gone"));
        t.runAfterDelay(20, () -> ShotsGameTest.end(t, player, () -> {
            float taken = 100 - player.getHealth();
            t.assertTrue(taken > 7.5f, "a saw's damage, not a pellet's 7: " + taken);
            sapper.discard();
        }));
    }

    @GameTest(maxTicks = 60)
    public void theDeadWantNoStaff(GameTestHelper t) {
        ShotsGameTest.room(t, Blocks.BEDROCK);
        ArcanaEnemy shambler = put(t, EnemyType.SHAMBLER, HERE);
        lay(t, HERE);
        t.runAfterDelay(30, () -> {
            t.assertTrue(!hasStaff(shambler) && lying(t) == 1, "it stays where it is");
            t.succeed();
        });
    }

    private static boolean hasStaff(ArcanaEnemy enemy) {
        return enemy.getMainHandItem().getItem() instanceof StaffItem;
    }

    private static int lying(GameTestHelper t) {
        return t.getLevel().getEntitiesOfClass(ItemEntity.class, t.getBounds(), e -> e.getItem().getItem() instanceof StaffItem).size();
    }

    private static void lay(GameTestHelper t, Vec3 where) {
        Vec3 at = t.absoluteVec(where);
        ItemEntity item = new ItemEntity(t.getLevel(), at.x, at.y, at.z, staff(), 0, 0, 0);
        item.setNoPickUpDelay();
        t.getLevel().addFreshEntity(item);
    }

    private static ItemStack staff() {
        ItemStack staff = new ItemStack(ModItems.staff(StaffTier.APPRENTICE));
        StaffStack.setStats(staff, new StaffStats(3, 100, 10, 3, 20, 0.0));
        StaffStack.setData(staff, StaffStack.data(staff).withSpells(List.of("spark_bolt")));
        return staff;
    }

    private static ArcanaEnemy put(GameTestHelper t, EnemyType kind, Vec3 where) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(t.getLevel(), EntitySpawnReason.COMMAND);
        Vec3 at = t.absoluteVec(where);
        enemy.snapTo(at.x, at.y, at.z, 0, 0);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }
}
