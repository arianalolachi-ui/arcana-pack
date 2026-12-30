package dev.arcana.perks.state;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.AllyRules;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.List;

/**
 * Many Legs and Long Legs: extra limbs that hold on to walls and lash out at enemies. Everybody's client knows how many
 * a player has, to draw them.
 */
public final class Legs {

    private static final AttachmentType<Integer> PERKS = AttachmentRegistry.create(ArcanaPerks.id("legs"),
            b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
    /** A wall this close can be held on to. */
    private static final double GRIP = 0.15;

    private Legs() {
    }

    /** Registers the attachment. */
    public static void init() {
    }

    /** How many copies of the leg perks this player has. Works on both sides, for every player. */
    public static int of(Player player) {
        return player.getAttachedOrElse(PERKS, 0);
    }

    static void refresh(ServerPlayer player, List<String> taken) {
        int now = AllyRules.legPerks(taken);
        if (now != of(player)) {
            player.setAttached(PERKS, now);
        }
    }

    /** Whether the player hangs on a wall now: beside one, off the ground, and not letting go by crouching. */
    public static boolean clings(Player player) {
        if (of(player) == 0 || player.onGround() || player.isShiftKeyDown() || player.isSpectator()
                || player.isPassenger()) {
            return false;
        }
        AABB body = player.getBoundingBox();
        return !player.level().noBlockCollision(player, body.inflate(GRIP, -0.1, GRIP));
    }

    /** The enemy the legs strike at now, or null. The client asks too, to draw it. */
    public static Entity target(Player player) {
        int perks = of(player);
        if (perks == 0) {
            return null;
        }
        double reach = AllyRules.legReach(perks);
        return player.level().getEntities(player, player.getBoundingBox().inflate(reach), e -> FoePerks.isFoe(e)
                        && e.getBoundingBox().distanceToSqr(player.getEyePosition()) <= reach * reach && player.hasLineOfSight(e))
                .stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    static void tick(ServerPlayer player, int now) {
        if (now % AllyRules.LEG_STRIKE_TICKS != 0 || of(player) == 0 || !player.isAlive() || player.isSpectator()) {
            return;
        }
        Entity foe = target(player);
        if (foe != null) {
            strike(player, foe);
        }
    }

    public static void strike(ServerPlayer player, Entity foe) {
        ServerLevel level = player.level();
        foe.hurtServer(level, level.damageSources().indirectMagic(player, player), (float) AllyRules.legDamage(of(player)));
    }
}
