package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.engine.Brood;
import dev.arcana.bestiary.engine.Burrow;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Enemies that come out of other enemies ({@link Brood}). */
public final class Hatchlings {

    private static final double AROUND = 24.0;
    /** What can be in a player's egg. */
    private static final List<EnemyType> EGGS =
            List.of(EnemyType.GNAWER, EnemyType.BLIGHT_BLOAT, EnemyType.DUSKWING, EnemyType.CINDERFLY);
    private static final int MOST_FRIENDS = 12;
    private static final int MOST_ANIMALS = 24;
    /** What one rain brings; a second one at the same time adds little. */
    private static final int MOST_WORMS = 12;
    private static final double WORMS_AROUND = 64.0;

    private Hatchlings() {
    }

    /** The Duskwing a Gloamwing spat out has arrived, unless there are plenty already. */
    static void duskwing(ServerLevel level, Vec3 at) {
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(at, at).inflate(AROUND),
                e -> e.kind() == EnemyType.DUSKWING && e.isAlive()).size();
        if (Brood.hatches(around)) {
            hatch(level, EnemyType.DUSKWING, 0, at, Vec3.ZERO);
        }
    }

    /** Out of an egg that a player threw, and on the players' side for good, unless there are plenty already. */
    public static void friend(ServerLevel level, Vec3 at) {
        friend(level, EGGS.get(level.getRandom().nextInt(EGGS.size())), at);
    }

    /** One of this kind, on the players' side for good, unless there are plenty already. */
    public static void friend(ServerLevel level, EnemyType kind, Vec3 at) {
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(at, at).inflate(AROUND),
                e -> e.isFriend() && e.isAlive()).size();
        if (around < MOST_FRIENDS) {
            ArcanaEnemy young = hatch(level, kind, 0, at, Vec3.ZERO);
            if (young != null) {
                young.befriend(0);
            }
        }
    }

    /** One of the largest worms, coming down, unless there are plenty already or it would be stuck in something it can't eat. */
    public static void greatWorm(ServerLevel level, Vec3 at) {
        BlockPos middle = BlockPos.containing(at);
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(at, at).inflate(WORMS_AROUND),
                e -> e.kind() == EnemyType.GORGEWORM && e.isAlive()).size();
        if (around < MOST_WORMS && !Burrow.stoppedBy(level.getBlockState(middle).getDestroySpeed(level, middle))) {
            ArcanaEnemy worm = hatch(level, EnemyType.GORGEWORM, 0, at, new Vec3(0.0, -0.4, 0.0));
            if (worm != null) {
                worm.playSound(SoundEvents.WARDEN_ROAR, 3.0f, 0.5f);
            }
        }
    }

    /** A shot that has become an animal, unless there are plenty already: then it is just gone. */
    public static void animal(ServerLevel level, Vec3 at) {
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(at, at).inflate(AROUND),
                e -> e.kind().helpless() && e.isAlive()).size();
        if (around < MOST_ANIMALS) {
            hatch(level, Polymorph.animal(level.getRandom()), 0, at, Vec3.ZERO);
        }
    }

    /** What a Brood Bloat falls apart into, flung to all sides. */
    public static void litter(ServerLevel level, ArcanaEnemy mother) {
        Vec3 at = mother.getBoundingBox().getCenter();
        double turn = mother.getRandom().nextDouble() * Math.PI * 2;
        for (int i = 0; i < Brood.LITTER; i++) {
            double way = turn + i * Math.PI * 2 / Brood.LITTER;
            Vec3 out = new Vec3(Math.cos(way), 0.0, Math.sin(way));
            hatch(level, EnemyType.BLIGHT_BLOAT, mother.layer(), at.add(out.scale(0.5)),
                    out.scale(0.35).add(0.0, mother.getRandom().nextDouble() * 0.3, 0.0));
        }
    }

    /** Lobbers that come to a Warcaller's help, out of thin air and at most three blocks away. */
    public static void callHelp(ServerLevel level, ArcanaEnemy leader, double before) {
        if (leader.kind() != EnemyType.WARCALLER) {
            return;
        }
        int around = level.getEntitiesOfClass(ArcanaEnemy.class, leader.getBoundingBox().inflate(AROUND),
                e -> e.kind() == EnemyType.LOBBER && e.isAlive()).size();
        int calls = Brood.calls(leader.kind(), leader.getMaxHealth(), before, leader.getHealth(), around);
        Vec3 from = leader.getBoundingBox().getCenter();
        for (int i = 0; i < calls; i++) {
            double way = leader.getRandom().nextDouble() * Math.PI * 2;
            Vec3 out = new Vec3(Math.cos(way), leader.getRandom().nextDouble() * 0.6 - 0.1, Math.sin(way)).normalize();
            Vec3 to = from.add(out.scale(1.0 + leader.getRandom().nextDouble() * 2.0));
            BlockHitResult wall = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, leader));
            Vec3 at = wall.getType() == HitResult.Type.MISS ? to : wall.getLocation().subtract(out.scale(0.6));
            // No room there for a whole Lobber: it comes out of the leader instead.
            Vec3 size = new Vec3(0.3, 0.85, 0.3);
            hatch(level, EnemyType.LOBBER, leader.layer(), level.noCollision(new AABB(at.subtract(size), at.add(size))) ? at : from, Vec3.ZERO);
            level.sendParticles(ParticleTypes.PORTAL, at.x, at.y, at.z, 30, 0.3, 0.6, 0.3, 0.4);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 0.7f, 1.3f);
        }
    }

    /** A helper the Deepwright has put together. */
    public static void wrightling(ServerLevel level, LivingEntity maker, Vec3 at) {
        double way = maker.getRandom().nextDouble() * Math.PI * 2;
        hatch(level, EnemyType.WRIGHTLING, 0, at.add(Math.cos(way) * 1.5, 0.0, Math.sin(way) * 1.5),
                new Vec3(Math.cos(way) * 0.3, 0.2, Math.sin(way) * 0.3));
    }

    private static ArcanaEnemy hatch(ServerLevel level, EnemyType kind, int layer, Vec3 at, Vec3 push) {
        ArcanaEnemy young = BestiaryEntities.of(kind).create(level, EntitySpawnReason.MOB_SUMMONED);
        if (young == null) {
            return null;
        }
        young.fromLayer(layer);
        young.snapTo(at.x, at.y - young.getBbHeight() / 2, at.z, young.getRandom().nextFloat() * 360.0f, 0.0f);
        young.setDeltaMovement(push);
        level.addFreshEntity(young);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.03);
        return young;
    }
}
