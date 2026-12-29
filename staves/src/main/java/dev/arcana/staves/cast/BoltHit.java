package dev.arcana.staves.cast;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** A bolt's hit that also says where on the body it struck, for creatures with a weak spot (the bestiary's head shots). */
public final class BoltHit extends DamageSource {
    private final Vec3 at;

    BoltHit(DamageSource source, Vec3 at) {
        super(source.typeHolder(), source.getDirectEntity(), source.getEntity());
        this.at = at;
    }

    public Vec3 at() {
        return at;
    }
}
