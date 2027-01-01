package dev.arcana.perks.state;

import java.util.Comparator;
import dev.arcana.perks.engine.FoeRules;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The perks about enemies: Bold Strikes, Barbed Aura, Bursting Foes, Restless Dead, Unseen, Sown Discord, Common Cause. */
public final class FoePerks {

    private static final int DRAW_TICKS = 4;

    private record Ghost(ServerPlayer owner, ServerLevel level, Vec3 at, int born, float damage) {
    }

    private static final List<Ghost> GHOSTS = new ArrayList<>();
    /** Until which server tick enemies see someone who has Unseen. */
    private static final Map<Player, Integer> SEEN_UNTIL = new WeakHashMap<>();

    private FoePerks() {
    }

    static void clear() {
        GHOSTS.clear();
        SEEN_UNTIL.clear();
    }

    /** How the herds of this world feel about each other. */
    public static int mood(ServerLevel level) {
        var run = PerkManager.run(level.getServer());
        return FoeRules.mood(run.count(Perks.SOWN_DISCORD), run.count(Perks.COMMON_CAUSE));
    }

    /** Whether an enemy is close enough for Bold Strikes. */
    public static boolean isFoeClose(Player player) {
        return PerkManager.has(player, Perks.BOLD_STRIKES) && isFoeWithin(player, FoeRules.BOLD_RADIUS);
    }

    static boolean isFoeWithin(Player player, double r) {
        return !player.level().getEntities(player, player.getBoundingBox().inflate(r),
                e -> isFoe(e) && e.distanceToSqr(player) <= r * r).isEmpty();
    }

    // ---- Unseen ----

    /** They cast, kicked or were hurt: enemies notice them for a while. */
    public static void giveAway(ServerPlayer player) {
        SEEN_UNTIL.put(player, player.level().getServer().getTickCount() + FoeRules.SEEN_TICKS);
    }

    /** Whether enemies overlook this player now. A stain shows them too. */
    public static boolean isUnseen(Player player) {
        return player.level() instanceof ServerLevel level && PerkManager.has(player, Perks.UNSEEN)
                && !player.isInWaterOrRain() && MatterPerks.isClean(player)
                && level.getServer().getTickCount() >= SEEN_UNTIL.getOrDefault(player, Integer.MIN_VALUE);
    }

    // ---- Every tick ----

    /** Barbed Aura: enemies right beside the player are hurt. */
    public static void sting(ServerPlayer player, int now) {
        if (now % FoeRules.BARBS_TICKS != 0 || !player.isAlive() || player.isSpectator()
                || !PerkManager.has(player, Perks.BARBED_AURA)) {
            return;
        }
        ServerLevel level = player.level();
        float damage = (float) FoeRules.barbs(player.getHealth(), player.getMaxHealth());
        for (Entity foe : level.getEntities(player, player.getBoundingBox().inflate(FoeRules.BARBS_REACH), FoePerks::isFoe)) {
            foe.hurtServer(level, level.damageSources().indirectMagic(player, player), damage);
            Vec3 at = foe.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0.2);
        }
    }

    public static void tickGhosts(int now) {
        for (Iterator<Ghost> it = GHOSTS.iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            int age = now - g.born;
            if (age > FoeRules.GHOST_LIFE || g.owner.isRemoved()) {
                it.remove();
                continue;
            }
            if (age % DRAW_TICKS == 0) {
                g.level.sendParticles(ParticleTypes.SOUL, g.at.x, g.at.y, g.at.z, 1, 0.25, 0.35, 0.25, 0.01);
            }
            if (age > 0 && age % FoeRules.GHOST_TICKS == 0) {
                double size = 2.0 * FoeRules.GHOST_REACH;
                for (Entity foe : g.level.getEntities(g.owner, AABB.ofSize(g.at, size, size, size), FoePerks::isFoe)) {
                    foe.hurtServer(g.level, g.level.damageSources().indirectMagic(g.owner, g.owner), g.damage);
                }
            }
        }
    }

    /** How many ghosts of Restless Dead there are, for tests. */
    public static int ghosts() {
        return GHOSTS.size();
    }

    // ---- When an enemy dies ----

    static void died(ServerLevel level, LivingEntity foe, DamageSource source) {
        Vec3 at = foe.getBoundingBox().getCenter();
        if (source.getEntity() instanceof ServerPlayer killer && PerkManager.has(killer, Perks.BURSTING_FOES)) {
            PerkBlasts.add(level, killer, at, FoeRules.BURST_RADIUS, FoeRules.BURST_DAMAGE);
        }
        // One ghost, the nearest player's.
        ServerPlayer near = level.players().stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(foe))).orElse(null);
        int copies = near == null ? 0 : count(near, Perks.RESTLESS_DEAD);
        if (copies > 0 && GHOSTS.size() < FoeRules.MOST_GHOSTS
                && near.distanceToSqr(foe) <= FoeRules.GHOST_RANGE * FoeRules.GHOST_RANGE) {
            GHOSTS.add(new Ghost(near, level, at, level.getServer().getTickCount(), (float) FoeRules.ghostDamage(copies)));
        }
    }

    /** An enemy that is alive and doesn't fight for the players. Works on both sides. */
    public static boolean isFoe(Entity e) {
        return e instanceof Enemy && e instanceof LivingEntity && e.isAlive() && !Allies.isFriend(e);
    }

    /** Wormsong and Wormsbane. With both, worms flee. */
    public static int wormAppeal(ServerPlayer player) {
        return PerkManager.has(player, Perks.WORMSBANE) ? -1 : count(player, Perks.WORMSONG);
    }

    public static boolean wormsDig(ServerLevel level) {
        return PerkManager.run(level.getServer()).count(Perks.WORMSBANE) == 0;
    }

    private static int count(ServerPlayer player, Perk perk) {
        return Collections.frequency(PerkManager.taken(player), perk.id());
    }
}
