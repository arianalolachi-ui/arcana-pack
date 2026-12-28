package dev.arcana.perks.client;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.StaffGeometry;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The Sightline perk: a straight dotted line from the held staff to where it points. Unlike the staff's aim preview
 * it is always there, and it shows the direction, not the path a spell will take. Only its owner sees it.
 */
final class Sightline {

    private static final double LENGTH = 28.0;
    private static final double STEP = 0.8;
    private static final int COLOUR = 0xA0FF5A4F;

    private Sightline() {
    }

    static void tick(Minecraft mc) {
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null || mc.isPaused() || player.isSpectator()
                || !(player.getMainHandItem().getItem() instanceof StaffItem)
                || !PerkManager.has(player, Perks.SIGHTLINE)) {
            return;
        }
        Vec3 from = StaffGeometry.castOrigin(player);
        Vec3 aim = StaffGeometry.aimFrom(player, from);
        HitResult hit = mc.level.clip(new ClipContext(from, from.add(aim.scale(LENGTH)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        double length = hit.getType() == HitResult.Type.MISS ? LENGTH : hit.getLocation().distanceTo(from);
        ColorParticleOption dot = ColorParticleOption.create(ModParticles.AIM_DOT, COLOUR);
        for (double d = STEP; d < length; d += STEP) {
            Vec3 at = from.add(aim.scale(d));
            mc.level.addAlwaysVisibleParticle(dot, at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }
}
