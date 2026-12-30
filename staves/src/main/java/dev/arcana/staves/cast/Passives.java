package dev.arcana.staves.cast;

import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Passive;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.SparkArcPayload;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** The passive spells on the staff in a player's hand ({@link Passive}), once a tick. */
final class Passives {

    private static final int TORCH_LIGHT = 12;
    private static final int SPARK_LIGHT = 15;
    private static final int SHOCKS_EVERY = 11;
    private static final double SHOCKS_WITHIN = 1.2;
    private static final float SHOCK = 2.0f;
    private static final double WARD_RADIUS = 1.8;
    private static final double WARD_SEES = 6.0;
    /** A front ward covers this much to each side, as a cosine: 85 degrees. */
    private static final double FRONT = 0.087;
    private static final int WISP_EVERY = 8;
    private static final double WISP_RANGE = 12.0;

    /** What the ward of each player has left. */
    private static final Map<Player, Double> WARDS = new WeakHashMap<>();

    private Passives() {
    }

    static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ItemStack staff = player.getMainHandItem();
            if (player.isAlive() && !player.isSpectator() && staff.getItem() instanceof StaffItem) {
                Set<Passive> all = Passive.on(StaffStack.loadout(staff));
                if (!all.isEmpty()) {
                    help(player, all);
                }
            }
        }
    }

    private static void help(ServerPlayer player, Set<Passive> all) {
        ServerLevel level = player.level();
        int age = player.tickCount;
        Vec3 middle = player.getBoundingBox().getCenter();
        boolean sparks = all.contains(Passive.SPARK_TORCH);
        if (sparks || all.contains(Passive.TORCH)) {
            Glow.at(player.getUUID(), level, player.getEyePosition(), sparks ? SPARK_LIGHT : TORCH_LIGHT);
        }
        if (sparks && age % SHOCKS_EVERY == 0) {
            shock(level, player, middle);
        }
        if (all.contains(Passive.WARD) || all.contains(Passive.FRONT_WARD)) {
            ward(level, player, middle, !all.contains(Passive.WARD));
        }
        if (all.contains(Passive.WISP)) {
            wisp(level, player, age);
        }
    }

    private static void shock(ServerLevel level, ServerPlayer player, Vec3 at) {
        for (LivingEntity e : Areas.inside(level, at, SHOCKS_WITHIN)) {
            if (e == player ? player.isInWater() || Conditions.on(player, Condition.WET) : !CastManager.spares(player, e)) {
                SparkArcPayload.send(level, at, e.getBoundingBox().getCenter(), true);
                SpellDamage.hit(level, e, level.damageSources().indirectMagic(player, player), SHOCK);
            }
        }
    }

    private static void ward(ServerLevel level, ServerPlayer player, Vec3 at, boolean frontOnly) {
        double left = Math.min(Passive.WARD_HOLDS, WARDS.getOrDefault(player, Passive.WARD_HOLDS) + Passive.WARD_REGAINS);
        if (left >= 1.0) {
            Vec3 facing = player.getLookAngle();
            List<AirBolt> shots = new ArrayList<>(Incoming.near(level, at, WARD_SEES));
            shots.addAll(CastManager.hostile(level, player, at, WARD_SEES));
            left -= Wards.turn(level, at, player.getDeltaMovement(), WARD_RADIUS, facing, frontOnly ? FRONT : -1.0,
                    (int) left, shots);
            if (player.tickCount % 3 == 0) {
                Vec3 p = at.add(Bolt.withSpread(facing, frontOnly ? 170.0 : 360.0).scale(WARD_RADIUS));
                level.sendParticles(BoltLook.coloured(0x6AC8FF), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
        WARDS.put(player, left);
    }

    private static void wisp(ServerLevel level, ServerPlayer player, int age) {
        double turn = age * 0.09;
        Vec3 at = player.getEyePosition().add(Math.cos(turn) * 0.9, 0.35 + 0.15 * Math.sin(age * 0.17), Math.sin(turn) * 0.9);
        level.sendParticles(BoltLook.coloured(0xD8F4FF), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
        if (age % 4 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (age % WISP_EVERY != 0) {
            return;
        }
        Areas.inside(level, at, WISP_RANGE).stream()
                .filter(e -> e != player && !CastManager.spares(player, e) && !(e instanceof Player))
                .sorted(Comparator.comparingDouble(e -> e.distanceToSqr(player))).limit(4)
                .filter(e -> level.clip(new ClipContext(at, e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS)
                .findFirst().ifPresent(e -> CastManager.fireFrom(player, at,
                        e.getBoundingBox().getCenter().subtract(at).normalize(), shot(player), Mods.NONE));
    }

    private static SpellDef shot(ServerPlayer player) {
        double damage = Passive.wispDamage(player.getHealth(), player.getMaxHealth());
        BoltParams spark = Spells.SPARK_BOLT.bolt();
        return SpellDef.bolt("wisp_shot", "Wisp", 0,
                new BoltParams(spark.speed(), spark.lifetimeTicks(), damage, 0.0, 0, "glimmer"));
    }
}
