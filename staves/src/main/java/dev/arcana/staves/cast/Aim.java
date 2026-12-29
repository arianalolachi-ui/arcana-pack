package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Formation;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Which way each projectile of a shot or payload leaves, before spread. The server and the aim preview share it. */
public final class Aim {

    private Aim() {
    }

    /**
     * The direction of the {@code index}th spell of {@code shot}. A formation turns it sideways: in Noita the shapes
     * lie in the one plane there is, here in the plane of the aim and the caster's left and right.
     */
    public static Vec3 of(Vec3 aim, List<Emission> shot, int index) {
        double deg = Formation.angle(shot.get(index).mods().patternDeg(), index, shot.size());
        if (deg == 0.0) {
            return aim;
        }
        Vec3 dir = aim.normalize();
        Vec3 up = Math.abs(dir.y) > 0.99 ? new Vec3(1.0, 0.0, 0.0) : new Vec3(0.0, 1.0, 0.0);
        Vec3 right = dir.cross(up).normalize();
        double a = Math.toRadians(deg);
        return dir.scale(Math.cos(a)).add(right.scale(Math.sin(a)));
    }
}
