package dev.arcana.staves.rules;

import dev.arcana.staves.cast.Absence;
import dev.arcana.staves.cast.Thralls;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.Curses;
import dev.arcana.staves.engine.Curse;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.KickAnimPayload;
import dev.arcana.staves.network.KickPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/**
 * The kick, in place of Minecraft's punch (docs/DESIGN.md section 9). As in Noita it is a shove, not a weapon: it
 * reaches just past your feet, does next to no damage, and sends what it touches flying: creatures, loose items, lit
 * bombs (ours and TNT), falling blocks, boats and carts. A creature carrying a staff drops it. It works with anything
 * in hand and never breaks blocks.
 *
 * <p>The client asks ({@link KickPayload}), the server decides: it enforces the cooldown and works out what is hit
 * from the player's own position and look. The foot lands {@link #WINDUP} ticks after the press, when the leg is out.
 * All numbers are ours, first guesses to tune in game.
 */
public final class Kick {

    /** Ticks between two kicks. */
    public static final int COOLDOWN = 10;
    /** Ticks from the press to the hit. */
    private static final int WINDUP = 2;
    /** Damage to creatures, in half hearts. */
    private static final float DAMAGE = 1.0f;
    /** Where the leg starts, as a share of the player's height, and how far out the foot lands, in blocks. */
    private static final double HIP = 0.4;
    private static final double REACH = 1.3;
    /** Everything this close to the foot is kicked, in blocks. */
    private static final double RADIUS = 1.1;
    /** Speed given to creatures (before their knockback resistance) and set on objects, in blocks per tick. */
    private static final double CREATURE_PUSH = 0.55;
    private static final double OBJECT_SPEED = 0.8;
    /** A kick always lifts a little, so things on the ground fly instead of scraping along it. */
    private static final double LIFT = 0.35;
    /** A kicked item can't be picked straight back up by walking into it, in ticks. */
    private static final int ITEM_PICKUP_DELAY = 15;

    /** What each step of extra strength adds to the damage, and multiplies the shove by; objects stay under a limit. */
    private static final float DAMAGE_PER_STEP = 15.0f;
    private static final double SHOVE_PER_STEP = 1.7;
    private static final double MAX_SHOVE = 4.0;

    /** Steps of extra strength in a player's kick. The perks mod sets this. */
    private static ToIntFunction<ServerPlayer> strength = player -> 0;

    /** What a player's kick does instead: true if that was all of it. The perks mod sets this. */
    private static Predicate<ServerPlayer> instead = player -> false;

    /** Things of other mods that a kick sends flying too: true if there was one within reach of the foot. */
    @FunctionalInterface
    public interface Extra {
        boolean kick(ServerLevel level, Vec3 foot, double radius, Vec3 velocity);
    }

    /** Add to it while the game starts. */
    public static final List<Extra> EXTRAS = new ArrayList<>();

    private record Pending(ServerPlayer player, int tick) {
    }

    private static final List<Pending> PENDING = new ArrayList<>();
    private static final Map<ServerPlayer, Integer> LAST = new WeakHashMap<>();

    private Kick() {
    }

    public static void init() {
        KickPayload.init();
        KickAnimPayload.init();
        ServerTickEvents.END_SERVER_TICK.register(Kick::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PENDING.clear();
            LAST.clear();
        });
    }

    /** Sets where a player's extra strength comes from. Call it from a mod initializer. */
    public static void setStrength(ToIntFunction<ServerPlayer> steps) {
        strength = steps;
    }

    /** Sets what may take a kick over when the foot lands. Call it from a mod initializer. */
    public static void setInstead(Predicate<ServerPlayer> takesOver) {
        instead = takesOver;
    }

    /** Starts a kick, unless the player is still finishing the last one. */
    public static void start(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || player.isSleeping() || Absence.isAway(player)
                || Thralls.isChanged(player)) {
            return;
        }
        int now = player.level().getServer().getTickCount();
        Integer last = LAST.get(player);
        if (last != null && now - last < COOLDOWN) {
            return;
        }
        LAST.put(player, now);
        PENDING.add(new Pending(player, now + WINDUP));
        KickAnimPayload.send(player);
    }

    private static void tick(MinecraftServer server) {
        int now = server.getTickCount();
        Iterator<Pending> it = PENDING.iterator();
        while (it.hasNext()) {
            Pending kick = it.next();
            if (now >= kick.tick()) {
                it.remove();
                if (kick.player().isAlive() && !kick.player().isRemoved()) {
                    land(kick.player());
                }
            }
        }
    }

    /** The foot lands: shoves everything within reach. Returns true if it touched anything. */
    public static boolean land(ServerPlayer player) {
        if (instead.test(player)) {
            return true;
        }
        ServerLevel level = player.level();
        Vec3 look = player.getLookAngle();
        Vec3 foot = player.position().add(0.0, player.getBbHeight() * HIP, 0.0).add(look.scale(REACH));
        int steps = strength.applyAsInt(player);
        Vec3 push = new Vec3(look.x, Math.max(look.y, LIFT), look.z).normalize()
                .scale(Math.min(MAX_SHOVE, Math.pow(SHOVE_PER_STEP, steps)));

        boolean hit = false;
        AABB around = AABB.ofSize(foot, RADIUS * 2, RADIUS * 2, RADIUS * 2);
        for (Entity e : level.getEntities(player, around, e -> kickable(player, e))) {
            if (e.getBoundingBox().distanceToSqr(foot) <= RADIUS * RADIUS && player.hasLineOfSight(e)) {
                shove(level, player, e, push, DAMAGE + DAMAGE_PER_STEP * steps);
                hit = true;
            }
        }
        hit |= CastManager.kickBombs(level, foot, RADIUS, push.scale(OBJECT_SPEED));
        for (Extra extra : EXTRAS) {
            hit |= extra.kick(level, foot, RADIUS, push.scale(OBJECT_SPEED));
        }

        level.playSound(null, foot.x, foot.y, foot.z,
                hit ? SoundEvents.PLAYER_ATTACK_KNOCKBACK : SoundEvents.PLAYER_ATTACK_NODAMAGE,
                SoundSource.PLAYERS, 0.7f, 0.75f + level.getRandom().nextFloat() * 0.1f);
        if (hit) {
            level.sendParticles(ParticleTypes.POOF, foot.x, foot.y, foot.z, 4, 0.15, 0.15, 0.15, 0.02);
        }
        return hit;
    }

    private static boolean kickable(ServerPlayer player, Entity e) {
        if (!e.isAlive() || e.isSpectator() || e.getRootVehicle() == player.getRootVehicle()) {
            return false;
        }
        if (e instanceof LivingEntity) {
            return CastManager.FRIENDLY_FIRE || !(e instanceof Player);
        }
        return isLoose(e);
    }

    /** Things that lie or fly around and can be moved. Bombs of staves are not entities: {@link CastManager#bombs}. */
    public static boolean isLoose(Entity e) {
        return e instanceof ItemEntity || e instanceof PrimedTnt || e instanceof FallingBlockEntity
                || e instanceof VehicleEntity;
    }

    /** Who keeps its staff when it is kicked. Another mod may set it. */
    public static Predicate<Mob> holdsTight = mob -> false;

    private static void shove(ServerLevel level, ServerPlayer player, Entity e, Vec3 push, float damage) {
        if (e instanceof LivingEntity living) {
            living.hurtServer(level, level.damageSources().playerAttack(player),
                    (float) (damage * Curses.more(living, Curse.KICKS)));
            double grip = 1.0 - Math.clamp(living.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
            living.push(push.scale(CREATURE_PUSH * grip));
            living.syncVelocity = true;
            if (living instanceof Mob mob && !holdsTight.test(mob) && mob.getMainHandItem().getItem() instanceof StaffItem) {
                ItemStack staff = mob.getMainHandItem().copy();
                mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                mob.spawnAtLocation(level, staff);
            }
            return;
        }
        e.setDeltaMovement(push.scale(OBJECT_SPEED));
        e.needsSync = true;
        e.syncVelocity = true;
        if (e instanceof ItemEntity item) {
            item.setPickUpDelay(ITEM_PICKUP_DELAY);
        }
    }
}
