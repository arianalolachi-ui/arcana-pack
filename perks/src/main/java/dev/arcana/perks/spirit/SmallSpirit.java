package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.perks.state.FoePerks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Joins a player who has all three ghost perks: it shoots at the nearest enemy it sees, harder the more they bleed. */
public final class SmallSpirit extends Companion {

    private static final Map<ServerPlayer, List<SmallSpirit>> SPIRITS = new WeakHashMap<>();
    private static final List<SpellDef> SHOTS = List.of(Spells.SPARK_BOLT, Spells.MAGIC_ARROW, Spells.HAMMER_BOLT, Spells.WILD_CRACKLE);
    private static final double SCATTER = 0.15;
    private static final double MORE_SCATTER = 0.05;

    public SmallSpirit(EntityType<? extends SmallSpirit> type, Level level) {
        super(type, level);
    }

    public static void keepCompany(ServerPlayer player) {
        keep(SPIRITS, player, AllyRules.haunted(PerkManager.taken(player)) ? 1 : 0, level -> new SmallSpirit(PerkEntities.SMALL_SPIRIT, level));
    }

    public static List<SmallSpirit> of(ServerPlayer player) {
        return SPIRITS.getOrDefault(player, List.of()).stream().filter(s -> !s.isRemoved()).toList();
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel level && !isRemoved() && tickCount % AllyRules.SMALL_SPIRIT_TICKS == 0) {
            shoot(level);
        }
    }

    /** Returns whether there was somebody to shoot at. */
    public boolean shoot(ServerLevel level) {
        Vec3 from = getBoundingBox().getCenter();
        Entity prey = null;
        for (Entity foe : level.getEntities(this, getBoundingBox().inflate(AllyRules.SMALL_SPIRIT_SIGHT), FoePerks::isFoe)) {
            if ((prey == null || distanceToSqr(foe) < distanceToSqr(prey)) && sees(level, from, foe)) {
                prey = foe;
            }
        }
        if (prey == null) {
            return false;
        }
        double lost = owner.getMaxHealth() - owner.getHealth();
        Vec3 aim = prey.getBoundingBox().getCenter().subtract(from).normalize();
        for (int i = 0; i < AllyRules.smallShots(lost); i++) {
            double off = i == 0 ? 0.0 : SCATTER + MORE_SCATTER * i;
            CastManager.fireFrom(owner, from, aim.add(random.nextGaussian() * off * 0.5, random.nextGaussian() * off * 0.5,
                    random.nextGaussian() * off * 0.5).normalize(), SHOTS.get(AllyRules.smallShot(lost)));
        }
        return true;
    }

    private boolean sees(ServerLevel level, Vec3 from, Entity foe) {
        return level.clip(new ClipContext(from, foe.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }
}
