package dev.arcana.materials.flask;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

/** A flask in the air. Wherever it lands it breaks, and everything in it is there. */
public final class ThrownFlask extends ThrowableItemProjectile {
    /** Back a little from what it hit, so the spill starts in the open. */
    private static final double BACK = 0.3;

    public ThrownFlask(EntityType<? extends ThrownFlask> type, Level level) {
        super(type, level);
    }

    public ThrownFlask(Level level, LivingEntity thrower, ItemStack stack) {
        super(Flasks.THROWN, thrower, level, stack);
    }

    @Override
    protected Item getDefaultItem() {
        return Flasks.FLASK;
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (level() instanceof ServerLevel level) {
            Flasks.shatter(level, hit.getLocation().subtract(getDeltaMovement().normalize().scale(BACK)),
                    FlaskItem.contents(getItem()));
            discard();
        }
    }
}
