package dev.arcana.staves.cast;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.rules.GodMessages;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Who is out of this world for a moment: nobody sees them, nothing hurts them, and they can't do anything. Kept up tick
 * by tick by a spell. In Noita the player is an empty creature meanwhile, without a body, controls or health.
 */
public final class Absence {

    /** Ticks until the gods notice, and until they start to look. Ours: nobody has written down Noita's. */
    static final int NOTICED = 100;
    static final int LOOKED_FOR = 200;
    /** Ticks after which someone with no way back is given up. */
    static final int LOST = 400;

    private static final Identifier STILL = ArcanaStaves.id("nowhere");
    private static final List<Holder<Attribute>> STOPPED = List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH,
            Attributes.GRAVITY, Levitation.TIME);
    private static final double SLACK = 0.1;

    private static final Map<LivingEntity, Away> AWAY = new HashMap<>();
    private static final Set<LivingEntity> KEPT = new HashSet<>();
    private static Consumer<ServerPlayer> lost = player -> {
    };

    private static final class Away {
        private final boolean wasInvisible;
        private final Vec3 at;
        private int ticks;

        private Away(LivingEntity who) {
            this.wasInvisible = who.isInvisible();
            this.at = who.position();
        }
    }

    private Absence() {
    }

    static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
                !isAway(entity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    /** Sets what becomes of a player whose way back never comes. Call it from a mod initializer. */
    public static void onLost(Consumer<ServerPlayer> then) {
        lost = then;
    }

    public static boolean isAway(LivingEntity who) {
        return AWAY.containsKey(who);
    }

    /** The same, on the client too: the game sends it this modifier. */
    public static boolean isGone(LivingEntity who) {
        AttributeInstance speed = who.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(STILL);
    }

    /** Returns false once they are given up: nothing keeps them away any more. */
    static boolean keep(ServerLevel level, LivingEntity who, boolean forGood) {
        Away away = AWAY.get(who);
        if (away != null && forGood && away.ticks >= LOST) {
            back(who, away);
            AWAY.remove(who);
            if (who instanceof ServerPlayer player) {
                lost.accept(player);
            }
            return false;
        }
        if (away == null) {
            away = new Away(who);
            AWAY.put(who, away);
            puff(level, who);
            STOPPED.forEach(a -> change(who, a, true));
        }
        if (KEPT.add(who)) {
            away.ticks++;
            if (who instanceof ServerPlayer player) {
                hold(player, away);
            }
        }
        who.setInvisible(true);
        return true;
    }

    private static void hold(ServerPlayer player, Away away) {
        if (player.position().distanceTo(away.at) > SLACK) {
            player.teleportTo(away.at.x, away.at.y, away.at.z);
        }
        player.setDeltaMovement(Vec3.ZERO);
        player.resetFallDistance();
        player.connection.resetFlyingTicks();
        if (away.ticks == NOTICED) {
            GodMessages.CANNOT_FIND.say(player.level().getServer());
        } else if (away.ticks == LOOKED_FOR) {
            GodMessages.LOOKING.say(player.level().getServer());
        }
    }

    private static void change(LivingEntity who, Holder<Attribute> what, boolean stop) {
        AttributeInstance value = who.getAttribute(what);
        if (value != null) {
            value.removeModifier(STILL);
            if (stop) {
                value.addTransientModifier(new AttributeModifier(STILL, -1.0,
                        AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }

    /** After the bolts of this tick: whoever none of them kept away is back. */
    static void tick() {
        for (LivingEntity who : new ArrayList<>(AWAY.keySet())) {
            if (!KEPT.contains(who)) {
                back(who, AWAY.remove(who));
            }
        }
        KEPT.clear();
    }

    static void clear() {
        AWAY.forEach(Absence::back);
        AWAY.clear();
        KEPT.clear();
    }

    private static void back(LivingEntity who, Away away) {
        who.setInvisible(away.wasInvisible);
        STOPPED.forEach(a -> change(who, a, false));
        if (who.level() instanceof ServerLevel level) {
            puff(level, who);
        }
    }

    private static void puff(ServerLevel level, Entity who) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, who.getX(), who.getY(0.5), who.getZ(), 40, 0.3, 0.6, 0.3, 0.05);
    }
}
