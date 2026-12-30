package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.perks.state.FoePerks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The spider of Weaver's Company. It goes for whatever enemy is near it, else it stays with its owner. */
public final class Weaver extends Companion {

    private static final Map<ServerPlayer, List<Weaver>> WEAVERS = new WeakHashMap<>();
    private static final double TO_PREY = 0.25;

    public Weaver(EntityType<? extends Weaver> type, Level level) {
        super(type, level);
    }

    public static void keepCompany(ServerPlayer player) {
        keep(WEAVERS, player, Perks.WEAVERS_COMPANY, level -> new Weaver(PerkEntities.WEAVER, level));
    }

    public static List<Weaver> of(ServerPlayer player) {
        return WEAVERS.getOrDefault(player, List.of()).stream().filter(w -> !w.isRemoved()).toList();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        Entity prey = null;
        // It doesn't stray: only enemies near its owner count.
        for (Entity foe : level.getEntities(this, owner.getBoundingBox().inflate(AllyRules.WEAVER_SIGHT), FoePerks::isFoe)) {
            if (prey == null || distanceToSqr(foe) < distanceToSqr(prey)) {
                prey = foe;
            }
        }
        if (prey == null) {
            return;
        }
        Vec3 to = prey.getBoundingBox().getCenter().add(0.0, -SIZE / 2, 0.0);
        setPos(position().lerp(to, TO_PREY));
        if (tickCount % AllyRules.WEAVER_TICKS == 0) {
            strike(level);
        }
    }

    /** Everything it can reach is hurt. */
    public void strike(ServerLevel level) {
        for (Entity foe : level.getEntities(this, getBoundingBox().inflate(AllyRules.WEAVER_REACH), FoePerks::isFoe)) {
            foe.hurtServer(level, level.damageSources().indirectMagic(this, owner), (float) AllyRules.WEAVER_DAMAGE);
        }
    }
}
