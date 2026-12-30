package dev.arcana.staves.cast;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/** A bolt's hit that also says where on the body it struck, for creatures with a weak spot (the bestiary's head shots). */
public final class BoltHit extends DamageSource {
    private final Vec3 at;
    private final boolean electric;

    BoltHit(DamageSource source, Vec3 at, boolean electric) {
        super(source.typeHolder(), source.getDirectEntity(), source.getEntity());
        this.at = at;
        this.electric = electric;
    }

    public Vec3 at() {
        return at;
    }

    /** Lightning, for whoever is safe from it (the perks mod). */
    public boolean electric() {
        return electric;
    }
}
