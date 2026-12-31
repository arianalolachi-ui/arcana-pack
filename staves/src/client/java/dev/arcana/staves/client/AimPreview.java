package dev.arcana.staves.client;

import dev.arcana.staves.cast.Aim;
import dev.arcana.staves.cast.BoltMotion;
import dev.arcana.staves.cast.BoltPath;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.cast.McUtil;
import dev.arcana.staves.cast.StaffGeometry;
import dev.arcana.staves.cast.Surroundings;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Loadout;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Shot;
import dev.arcana.staves.engine.ShotResult;
import dev.arcana.staves.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The aim preview: while the aim button is held, a dotted line along the path the next shot's bolt(s) would take,
 * and a ring where they would hit a block. Worked out on the client with the same engine and bolt motion as the
 * server (cast/Bolt): the next shot is played on a copy of the staff's state (Shot is a pure function), and each
 * bolt is stepped tick by tick with its speed, lifetime, gravity and pull back to its caster. Staff spread is
 * left out (the line shows the aim, not the scatter), and so are entities in the way.
 *
 * <p>Bounded: at most {@link #MAX_DOTS} dots a tick, and at most {@link #MAX_PATHS} distinct paths per shot.
 */
public final class AimPreview {

    private static final double SPACING = 0.55;  // blocks between dots
    private static final double FIRST_DOT = 0.5; // keep the first dot off the crystal
    private static final int MAX_DOTS = 240;
    private static final int MAX_PATHS = 6;
    private static final int NOT_READY_ALPHA = 0x70;
    private static final int READY_ALPHA = 0xE0;

    private AimPreview() {
    }

    public static void tick(Minecraft mc, Player player, ItemStack stack) {
        ClientLevel level = mc.level;
        StaffData data = StaffStack.data(stack);
        Loadout staff = StaffStack.loadout(stack);
        if (level == null || !staff.canFire() || staff.stats().shuffle() && data.seed() == 0L) {
            return; // the last one: a shuffle staff the server hasn't shuffled yet, so nobody knows what comes
        }
        long now = level.getGameTime();
        ShotResult shot = Shot.fire(staff, data.wandState(), data.manaNow(staff.stats(), now),
                CasterRules.of(player, true), Surroundings.of(player, stack, staff, true));
        int alpha = data.isReady(now) ? READY_ALPHA : NOT_READY_ALPHA;
        Vec3 origin = StaffGeometry.castOrigin(player);
        Vec3 aim = StaffGeometry.aimFrom(player, origin);

        int[] dots = {0};
        List<String> drawn = new ArrayList<>();
        for (int i = 0; i < shot.emissions().size(); i++) {
            Emission e = shot.emissions().get(i);
            BoltParams p = e.spell().bolt();
            if (p == null) {
                continue;
            }
            Mods m = e.mods();
            double speed = BoltMotion.speed(p, m);
            if (speed < 0.01) {
                continue; // it stays where it is cast
            }
            int life = BoltMotion.expectedLifetime(p, m);
            Vec3 way = Aim.of(aim, shot.emissions(), i);
            String key = speed + "/" + life + "/" + BoltMotion.gravity(p, m) + "/" + m.returning() + "/"
                    + p.flight().accel() * m.accel() + "/" + BoltMotion.bounces(p, m) + "/" + p.flight().rests()
                    + p.flight().ghost() + "/" + m.paths() + m.throughBlocks() + way;
            if (drawn.contains(key)) {
                continue; // a multicast of the same bolt follows the same line
            }
            drawn.add(key);
            int rgb = McUtil.releaseColour(p.particle());
            path(level, player, origin, way.scale(speed), life, p, m, alpha << 24 | rgb, dots);
            if (drawn.size() >= MAX_PATHS) {
                break;
            }
        }
    }

    private static void path(ClientLevel level, Player player, Vec3 origin, Vec3 vel, int life, BoltParams p,
                             Mods m, int argb, int[] dots) {
        ColorParticleOption dot = ColorParticleOption.create(ModParticles.AIM_DOT, argb);
        Vec3 pos = origin;
        double untilNext = FIRST_DOT;
        int bounces = BoltMotion.bounces(p, m);
        BoltPath bends = new BoltPath(m.paths(), origin, null);
        for (int t = 0; t < life && dots[0] < MAX_DOTS; t++) {
            pos = bends.skip(pos, vel, t + 1);
            vel = bends.bend(level, player, pos, vel, t + 1);
            Vec3 to = pos.add(vel);
            BlockHitResult hit = level.clip(new ClipContext(pos, to, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, player));
            boolean blocked = hit.getType() != HitResult.Type.MISS && !p.flight().ghost() && !bends.throughBlocks();
            if (blocked && m.throughBlocks()) {
                blocked = false;
                vel = BoltMotion.inBlocks(vel);
            }
            Vec3 end = blocked ? hit.getLocation() : to;
            Vec3 seg = end.subtract(pos);
            double len = seg.length();
            if (len > 1.0e-6) {
                Vec3 dir = seg.scale(1.0 / len);
                double along = untilNext;
                while (along <= len && dots[0] < MAX_DOTS) {
                    Vec3 d = pos.add(dir.scale(along));
                    level.addAlwaysVisibleParticle(dot, d.x, d.y, d.z, 0, 0, 0);
                    dots[0]++;
                    along += SPACING;
                }
                untilNext = along - len;
            }
            if (blocked && p.flight().rests()) {
                Vec3 n = hit.getDirection().getUnitVec3();
                vel = BoltMotion.tumble(vel, n);
                pos = end.add(n.scale(0.1));
                if (vel != Vec3.ZERO && (p.flight().runs() <= 0 || n.y <= 0.5)) {
                    continue;
                }
                level.addAlwaysVisibleParticle(ColorParticleOption.create(ModParticles.AIM_MARK, argb),
                        pos.x, pos.y, pos.z, 0, 0, 0);
                return;
            }
            if (blocked && bounces > 0) {
                Vec3 n = hit.getDirection().getUnitVec3();
                vel = BoltMotion.bounce(vel, n);
                pos = end.add(n.scale(0.05));
                bounces--;
                continue;
            }
            if (blocked) {
                Vec3 mark = end.subtract(vel.normalize().scale(0.05));
                level.addAlwaysVisibleParticle(ColorParticleOption.create(ModParticles.AIM_MARK, argb),
                        mark.x, mark.y, mark.z, 0, 0, 0);
                return;
            }
            pos = end;
            vel = BoltMotion.advance(vel, p, m);
            if (m.returning() > 0) {
                vel = BoltMotion.pullBack(vel, pos, player.getBoundingBox().getCenter(), m.returning());
            }
        }
    }
}
