package dev.arcana.perks.state;

import net.minecraft.world.phys.AABB;
import dev.arcana.materials.sim.Cells;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.engine.BellyRules;
import dev.arcana.perks.engine.MatterRules;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Creatures that perks bring to the players' side: rats, sprouts and helpers. They are the bestiary's enemies, befriended
 * ({@link ArcanaEnemy#befriend}): they fight what the players fight, follow someone when there is nothing to do, and
 * leave no gold.
 */
public final class Allies {

    private static final EnemyType[] HELPERS = {EnemyType.BLIGHT_BLOAT, EnemyType.CAUSTIC_BLOAT, EnemyType.CINDERFLY,
            EnemyType.SCATTERGUNNER};
    private static final double HELPER_RANGE = 64.0;

    private static final List<ArcanaEnemy> RATS = new ArrayList<>();
    private static final List<ArcanaEnemy> SPROUTS = new ArrayList<>();
    private static final List<ArcanaEnemy> HELPING = new ArrayList<>();

    private Allies() {
    }

    static void clear() {
        RATS.clear();
        SPROUTS.clear();
        HELPING.clear();
    }

    /** One of the players' own creatures, not an enemy. */
    public static boolean isFriend(Entity e) {
        return e instanceof ArcanaEnemy a && a.isFriend();
    }

    public static int rats() {
        return alive(RATS).size();
    }

    public static int sprouts() {
        return alive(SPROUTS).size();
    }

    public static List<ArcanaEnemy> helpers() {
        return List.copyOf(alive(HELPING));
    }

    private static List<ArcanaEnemy> alive(List<ArcanaEnemy> list) {
        list.removeIf(e -> e.isRemoved() || !e.isAlive());
        return list;
    }

    /** Vengeful Vermin: rats jump out of a player who was hurt by someone else. */
    static void hurt(ServerPlayer player) {
        if (PerkManager.has(player, Perks.VENGEFUL_VERMIN)) {
            rats(player.level(), player.position(), AllyRules.rolls(AllyRules.rats(PerkManager.taken(player))),
                    AllyRules.RAT_REVENGE_CHANCE);
        }
    }

    /** Queasy Vermin: what a sick player brings up. */
    static void thrownUp(ServerPlayer player, Vec3 at) {
        rats(player.level(), at, AllyRules.rolls(AllyRules.rats(PerkManager.taken(player))), BellyRules.BOUT_CHANCE);
    }

    /** Teeming Carcasses and Sprouting Dead: once for each enemy, however many players are near. */
    static void died(ServerLevel level, LivingEntity foe) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(foe) > AllyRules.RANGE * AllyRules.RANGE) {
                continue;
            }
            List<String> taken = PerkManager.taken(player);
            if (taken.contains(Perks.TEEMING_CARCASSES.id())) {
                rats(level, foe.position(), AllyRules.rolls(AllyRules.rats(taken)), AllyRules.GROWS_CHANCE);
            }
            if (taken.contains(Perks.SPROUTING_DEAD.id())) {
                for (int i = AllyRules.rolls(AllyRules.sprouts(taken)); i > 0; i--) {
                    if (level.getRandom().nextDouble() < AllyRules.GROWS_CHANCE) {
                        sprout(level, foe.position());
                    }
                }
            }
            return;
        }
    }

    /**
     * Ooze Garden: some of the ooze near the player grows into sprouts, as long as there is room for more. Each takes a
     * whole block's worth, out of a thin puddle as well.
     */
    public static void garden(ServerPlayer player, int now) {
        if (now % MatterRules.FIELD_TICKS != 0 || !player.isAlive() || player.isSpectator()
                || !PerkManager.has(player, Perks.OOZE_GARDEN)) {
            return;
        }
        ServerLevel level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(player.getBoundingBox().inflate(AllyRules.GARDEN_RADIUS))) {
            if (ModBlocks.materialId(level.getBlockState(pos)) == Material.SLIME.id()
                    && level.getRandom().nextDouble() < AllyRules.GARDEN_CHANCE) {
                AABB patch = new AABB(pos).inflate(AllyRules.GARDEN_PATCH);
                if (MatterPerks.amount(level, patch, Material.SLIME) >= Cells.FULL && sprout(level, Vec3.atBottomCenterOf(pos))) {
                    MatterPerks.take(level, patch, Material.SLIME, Cells.FULL);
                }
                return;
            }
        }
    }

    /** Rats leave the players alone in a run where somebody has a rat perk. */
    public static boolean isTame(ServerLevel level, Herd herd) {
        if (herd != Herd.RODENTS) {
            return false;
        }
        var run = PerkManager.run(level.getServer());
        return run.count(Perks.VENGEFUL_VERMIN) + run.count(Perks.TEEMING_CARCASSES)
                + run.count(Perks.QUEASY_VERMIN) > 0;
    }

    /** First Impressions: a staff nobody has changed heals whoever fires its first shots. */
    public static void fired(ServerPlayer player) {
        int copies = Collections.frequency(PerkManager.taken(player), Perks.FIRST_IMPRESSIONS.id());
        ItemStack staff = player.getMainHandItem();
        if (copies == 0 || !(staff.getItem() instanceof StaffItem) || staff.getOrDefault(ModComponents.EDITED, false)) {
            return;
        }
        double points = copies * AllyRules.firstShots(StaffStack.data(staff).swings(), StaffStack.stats(staff).shuffle());
        if (points > 0.0 && player.getHealth() < player.getMaxHealth()) {
            player.setHealth(player.getHealth() + (float) (points * PerkEffects.point(player)));
            player.level().sendParticles(ParticleTypes.HEART, player.getX(), player.getY(1.0), player.getZ(), 3, 0.3, 0.2, 0.3, 0.0);
        }
    }

    private static void rats(ServerLevel level, Vec3 at, int rolls, double chance) {
        for (int i = 0; i < rolls && rats() < AllyRules.MOST_RATS; i++) {
            if (level.getRandom().nextDouble() < chance) {
                ArcanaEnemy rat = call(level, BestiaryEntities.of(EnemyType.GNAWER), at, AllyRules.RAT_TICKS, 0.9, 0.0);
                if (rat != null) {
                    RATS.add(rat);
                }
            }
        }
    }

    /** A friendly sprout, unless there are enough. */
    static boolean sprout(ServerLevel level, Vec3 at) {
        ArcanaEnemy sprout = sprouts() >= AllyRules.MOST_SPROUTS ? null
                : call(level, PerkEntities.SPROUT, at, AllyRules.SPROUT_TICKS, 1.0, 0.0);
        return sprout != null && SPROUTS.add(sprout);
    }

    /**
     * Little Helpers: call it once whenever a rest room is behind the players (the world mod does). Another helper joins
     * one of them, up to a limit for all together that grows with every copy.
     */
    public static void leftRestRoom(List<ServerPlayer> players) {
        if (players.isEmpty()) {
            return;
        }
        ServerPlayer player = players.get(players.getFirst().getRandom().nextInt(players.size()));
        int copies = Collections.frequency(PerkManager.taken(player), Perks.LITTLE_HELPERS.id());
        if (copies == 0 || helpers().size() >= AllyRules.mostHelpers(copies)) {
            return;
        }
        EnemyType kind = HELPERS[player.getRandom().nextInt(HELPERS.length)];
        ArcanaEnemy helper = call(player.level(), BestiaryEntities.of(kind), player.position().add(0.0, 0.5, 0.0), 0,
                AllyRules.HELPER_SIZE, player.getMaxHealth() * AllyRules.HELPER_HEALTH);
        if (helper != null) {
            HELPING.add(helper);
            player.sendOverlayMessage(Component.literal("A little helper joins you."));
        }
    }

    /** @param health its maximum, 0 for what its kind has */
    private static ArcanaEnemy call(ServerLevel level, EntityType<? extends ArcanaEnemy> type, Vec3 at, int ticks,
                                    double size, double health) {
        ArcanaEnemy ally = type.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (ally == null) {
            return null;
        }
        RandomSource random = level.getRandom();
        ally.befriend(ticks);
        ally.snapTo(at.x, at.y + 0.1, at.z, random.nextFloat() * 360.0F, 0.0F);
        ally.getAttribute(Attributes.SCALE).setBaseValue(size);
        if (health > 0.0) {
            ally.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            ally.setHealth(ally.getMaxHealth());
        }
        ally.setDeltaMovement(random.nextGaussian() * 0.12, 0.25, random.nextGaussian() * 0.12);
        level.addFreshEntity(ally);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.3, at.z, 6, 0.2, 0.2, 0.2, 0.02);
        return ally;
    }
}
