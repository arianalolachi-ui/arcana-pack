package dev.arcana.perks.state;

import dev.arcana.bestiary.api.GoldHooks;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.perks.engine.GoldTuning;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Comparator;

/** The perks about gold: Golden Touch, Sly Profit, Lasting Gold, Blood Price, Volatile Gold and Gold Lure. */
public final class GoldPerks implements GoldHooks {

    private static final int LURE_TICKS = 2;
    private static final double LURE_PULL = 0.09;
    private static final double LURE_KEEP = 0.8;
    private static final double TOUCH = 0.3;
    private static final double SEALED_CHANCE = 0.2;

    /** Nobody can tell who earned a trick kill, so the best copy count in this world counts. */
    @Override
    public int killFactor(ServerLevel level, boolean trick) {
        int plain = GoldHooks.super.killFactor(level, trick);
        return trick ? GoldTuning.trickFactor(plain, level.players().stream()
                .mapToInt(p -> copies(p, Perks.SLY_PROFIT)).max().orElse(0)) : plain;
    }

    @Override
    public boolean bloodMoney(ServerLevel level, boolean trick) {
        // As in Noita one Sealed Staves is enough for everyone's kills.
        return trick && inRun(level, Perks.BLOOD_PRICE) > 0
                || inRun(level, Perks.SEALED_STAVES) > 0 && level.getRandom().nextDouble() < SEALED_CHANCE;
    }

    @Override
    public int value(ServerPlayer player, int amount) {
        return GoldTuning.touched(amount, copies(player, Perks.GOLDEN_TOUCH));
    }

    @Override
    public boolean lasts(ServerLevel level) {
        return inRun(level, Perks.LASTING_GOLD) > 0;
    }

    /** Volatile Gold goes off under an enemy's feet. */
    @Override
    public void lying(ServerLevel level, GoldNugget nugget) {
        if (inRun(level, Perks.VOLATILE_GOLD) > 0 && !level.getEntities(nugget, nugget.getBoundingBox().inflate(TOUCH),
                e -> e instanceof Enemy && e.isAlive()).isEmpty()) {
            nugget.discard();
            gone(level, nugget, null);
        }
    }

    @Override
    public void gone(ServerLevel level, GoldNugget nugget, ServerPlayer by) {
        int copies = inRun(level, Perks.VOLATILE_GOLD);
        if (copies == 0) {
            return;
        }
        ServerPlayer owner = by != null ? by : level.players().stream()
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(nugget))).orElse(null);
        if (owner != null) {
            PerkBlasts.add(level, owner, nugget.position().add(0.0, 0.2, 0.0),
                    GoldTuning.burstRadius(nugget.amount(), copies), GoldTuning.burstDamage(nugget.amount(), copies));
        }
    }

    /** Gold Lure: nuggets nearby drift to the player, along the ground or through the air, but not through walls. */
    public static void lure(ServerPlayer player, int now) {
        int copies = now % LURE_TICKS == 0 ? copies(player, Perks.GOLD_LURE) : 0;
        if (copies == 0 || !player.isAlive() || player.isSpectator()) {
            return;
        }
        double range = GoldTuning.lureRange(copies);
        Vec3 to = player.position().add(0.0, 0.4, 0.0);
        for (GoldNugget nugget : player.level().getEntitiesOfClass(GoldNugget.class, new AABB(to, to).inflate(range),
                n -> n.isAlive() && n.position().distanceToSqr(to) <= range * range)) {
            Vec3 way = to.subtract(nugget.position());
            // Enough upward to beat its weight, so that it hops over small steps.
            nugget.setDeltaMovement(nugget.getDeltaMovement().scale(LURE_KEEP)
                    .add(way.normalize().scale(LURE_PULL * LURE_TICKS)).add(0.0, 0.05, 0.0));
            nugget.needsSync = true;
        }
    }

    private static int copies(ServerPlayer player, Perk perk) {
        return Collections.frequency(PerkManager.taken(player), perk.id());
    }

    private static int inRun(ServerLevel level, Perk perk) {
        return PerkManager.run(level.getServer()).countAll(perk);
    }
}
