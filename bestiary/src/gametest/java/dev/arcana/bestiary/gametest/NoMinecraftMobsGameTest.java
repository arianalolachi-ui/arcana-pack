package dev.arcana.bestiary.gametest;

import dev.arcana.bestiary.vanilla.NoMinecraftMobs;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.dimension.end.EnderDragonFight;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/** No Minecraft mob gets into a world (vanilla/NoMinecraftMobs): {@code ./gradlew :bestiary:runLoadCheck}. */
public class NoMinecraftMobsGameTest {

    private static final BlockPos POS = new BlockPos(3, 2, 3);

    /** Every mob type there is, for every reason the game has to make one, except a command. */
    @GameTest
    public void noMinecraftMobGetsIn(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        int mobs = 0;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!NoMinecraftMobs.isMinecrafts(type)
                    || !(type.create(level, EntitySpawnReason.NATURAL) instanceof Mob)) {
                continue;
            }
            mobs++;
            for (EntitySpawnReason reason : EntitySpawnReason.values()) {
                if (reason != EntitySpawnReason.COMMAND) {
                    t.assertFalse(add(t, type, reason), type + " got in: " + reason);
                }
            }
        }
        t.assertTrue(mobs > 70, "only " + mobs + " mob types were tried");
        t.succeed();
    }

    @GameTest
    public void biomesListNoMinecraftMobs(GameTestHelper t) {
        int biomes = 0;
        for (Biome biome : t.getLevel().registryAccess().lookupOrThrow(Registries.BIOME)) {
            biomes++;
            MobSpawnSettings spawns = biome.getAttributes()
                    .applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
            for (MobCategory category : MobCategory.values()) {
                spawns.getMobsToSpawn(category).unwrap().forEach(spawn -> t.assertFalse(
                        NoMinecraftMobs.isMinecrafts(spawn.value().type()), "a biome still lists " + spawn.value()));
            }
        }
        t.assertTrue(biomes > 50, "only " + biomes + " biomes were checked");
        t.succeed();
    }

    @GameTest
    public void ourOwnEnemiesAndOtherEntitiesGetIn(GameTestHelper t) {
        t.assertTrue(add(t, TestEnemy.TYPE, EntitySpawnReason.NATURAL), "an enemy of our own");
        t.assertTrue(add(t, TestEnemy.TYPE, EntitySpawnReason.LOAD), "an enemy of our own, loaded again");
        t.assertTrue(add(t, EntityTypes.ARMOR_STAND, EntitySpawnReason.STRUCTURE), "an armour stand is not a mob");
        t.assertTrue(add(t, EntityTypes.TNT, EntitySpawnReason.TRIGGERED), "lit TNT is not a mob");
        t.succeed();
    }

    /** The dev menu's "Spawn target" button (staves, DevTestScreen) runs this command. */
    @GameTest
    public void summonedTargetStays(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        level.getServer().getCommands().performPrefixedCommand(
                level.getServer().createCommandSourceStack().withLevel(level)
                        .withPosition(t.absoluteVec(Vec3.atBottomCenterOf(POS))),
                "summon minecraft:husk ~ ~ ~ {NoAI:1b,PersistenceRequired:1b}");
        List<Husk> husks = t.getEntities(EntityTypes.HUSK);
        t.assertValueEqual(husks.size(), 1, "summoned husks");

        // Loaded again with its chunk, it is known by its tag.
        Entity again = EntityTypes.HUSK.create(level, EntitySpawnReason.LOAD);
        husks.getFirst().entityTags().forEach(again::addTag);
        again.snapTo(t.absoluteVec(Vec3.atBottomCenterOf(POS)));
        t.assertTrue(level.addFreshEntity(again), "a summoned husk is let in again");
        t.succeed();
    }

    /** With no dragon to kill, the way home from the End has to be open anyway. */
    @GameTest
    public void theEndLetsYouLeave(GameTestHelper t) throws ReflectiveOperationException {
        ServerLevel end = t.getLevel().getServer().getLevel(Level.END);
        t.assertTrue(end != null, "the test server has an End");
        EnderDragonFight fight = end.getDragonFight();
        t.assertTrue(fight != null, "the End has a dragon fight");
        end.getChunk(0, 0);
        // The test world is kept between runs, so close the portal that an earlier run opened.
        Method spawnExitPortal = EnderDragonFight.class.getDeclaredMethod("spawnExitPortal", boolean.class);
        spawnExitPortal.setAccessible(true);
        spawnExitPortal.invoke(fight, false);
        Field killed = EnderDragonFight.class.getDeclaredField("dragonKilled");
        killed.setAccessible(true);
        killed.setBoolean(fight, false);
        t.assertFalse((boolean) call(fight, "hasActiveExitPortal"), "the way home starts closed");
        call(fight, "findOrCreateDragon");
        t.assertTrue((boolean) call(fight, "hasActiveExitPortal"), "the way home is open");
        t.assertTrue(killed.getBoolean(fight), "the fight is over, so there is no boss bar");
        t.assertTrue(end.getDragons().isEmpty(), "no dragon");
        t.succeed();
    }

    private static boolean add(GameTestHelper t, EntityType<?> type, EntitySpawnReason reason) {
        Entity entity = type.create(t.getLevel(), reason);
        entity.snapTo(t.absoluteVec(Vec3.atBottomCenterOf(POS)));
        return t.getLevel().addFreshEntity(entity);
    }

    private static Object call(EnderDragonFight fight, String method) throws ReflectiveOperationException {
        Method m = EnderDragonFight.class.getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(fight);
    }
}
