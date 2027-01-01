package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Deepwright;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

/**
 * Creatures that are something else for a while. The new shape is an enemy like any other, with a health of its own, and
 * carries the creature it was, just as it was. When the time is up that one is back; if the shape dies, so has it.
 */
public final class Polymorph {

    private static final List<EnemyType> SHEEP =
            List.of(EnemyType.FLEECELING, EnemyType.FLITTERFLEECE, EnemyType.BUZZFLEECE);
    private static final List<EnemyType> ANIMALS =
            List.of(EnemyType.PADDLER, EnemyType.FLEECELING, EnemyType.FLITTERFLEECE, EnemyType.BUZZFLEECE);
    private static final List<EnemyType> SHAPES = Arrays.stream(EnemyType.values()).filter(EnemyType::isShape).toList();
    /** One sheep in this many has wings. */
    private static final int WINGED = 5;
    /** So many blocks up it looks for room for the creature that comes back. */
    private static final int ROOM = 3;

    private Polymorph() {
    }

    /** A sheep, now and then one that flies. */
    public static EnemyType sheep(RandomSource random) {
        return random.nextInt(WINGED) > 0 ? EnemyType.FLEECELING : SHEEP.get(1 + random.nextInt(2));
    }

    /** Any of the helpless ones. */
    public static EnemyType animal(RandomSource random) {
        return ANIMALS.get(random.nextInt(ANIMALS.size()));
    }

    /** Nearly anything alive. */
    public static EnemyType anything(RandomSource random) {
        return SHAPES.get(random.nextInt(SHAPES.size()));
    }

    /** Whether it can be turned into something: no player, no boss, and nobody who is changed already. */
    public static boolean canChange(LivingEntity who) {
        return who.isAlive() && !who.isRemoved() && !(who instanceof Player) && !(who instanceof ArmorStand)
                && !(who instanceof Deepwright)
                && !(who instanceof ArcanaEnemy enemy && (enemy.kind().guards() || enemy.isChanged()));
    }

    /** Turns it into this for so many ticks. Returns what it is now, or null if it stays what it was. */
    public static ArcanaEnemy change(LivingEntity who, EnemyType into, int ticks) {
        if (!(who.level() instanceof ServerLevel level) || !canChange(who)) {
            return null;
        }
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        ArcanaEnemy now = BestiaryEntities.of(into).create(level, EntitySpawnReason.CONVERSION);
        if (now == null || !who.save(out)) {
            return null;
        }
        now.snapTo(who.getX(), who.getY(), who.getZ(), who.getYRot(), who.getXRot());
        now.setDeltaMovement(who.getDeltaMovement());
        now.wasOnce(out.buildResult(), ticks);
        who.discard();
        level.addFreshEntity(now);
        puff(level, now);
        return now;
    }

    /** The one it was is back, where it is now and as hurt as it was then. */
    public static void back(ServerLevel level, ArcanaEnemy shape, CompoundTag was) {
        Vec3 at = shape.position();
        shape.discard();
        Entity old = EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), was),
                level, EntitySpawnReason.CONVERSION, e -> e);
        if (old == null) {
            return;
        }
        for (int up = 0; up <= ROOM; up++) {
            old.snapTo(at.x, at.y + up * 0.5, at.z, shape.getYRot(), 0.0f);
            if (old.noPhysics || level.noCollision(old)) {
                break;
            }
        }
        old.setDeltaMovement(shape.getDeltaMovement());
        level.addFreshEntity(old);
        puff(level, old);
    }

    /** A burst of light around someone who has just changed. */
    public static void puff(ServerLevel level, Entity who) {
        level.sendParticles(ParticleTypes.POOF, who.getX(), who.getY(0.5), who.getZ(), 14, 0.4, 0.4, 0.4, 0.05);
        level.sendParticles(ParticleTypes.WITCH, who.getX(), who.getY(0.5), who.getZ(), 24, 0.6, 0.6, 0.6, 0.1);
        level.playSound(null, who.getX(), who.getY(), who.getZ(), SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 0.9f, 1.4f);
    }
}
