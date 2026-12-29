package dev.arcana.perks.state;

import dev.arcana.perks.engine.PerkBody;
import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.rules.Levitation;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/**
 * The Stinging Wake perk: whoever flies leaves sparks hanging in the air, and the first creature to touch one takes the
 * damage and uses it up. Bounded: a player has at most {@link #LIFE} / {@link #GAP} of them, and each looks around it
 * every other tick. More copies make each spark hurt more, where Noita leaves more of them.
 */
public final class StingingWake {

    /** Ticks between two sparks, and how long each hangs there. */
    private static final int GAP = 3;
    private static final int LIFE = 80;
    private static final int LOOK_TICKS = 2;
    private static final int DRAW_TICKS = 4;
    private static final double SIZE = 0.9;
    private static final DustParticleOptions LOOK = new DustParticleOptions(0xB48CFF, 1.1F);

    private record Spark(ServerPlayer owner, ServerLevel level, Vec3 at, int born, float damage) {
    }

    private static final List<Spark> SPARKS = new ArrayList<>();

    private StingingWake() {
    }

    static void clear() {
        SPARKS.clear();
    }

    /** One tick of a player's flight. */
    public static void leave(ServerPlayer player, int now) {
        if (now % GAP != 0 || !Levitation.isRising(player)) {
            return;
        }
        int copies = Collections.frequency(PerkManager.taken(player), Perks.STINGING_WAKE.id());
        if (copies > 0) {
            SPARKS.add(new Spark(player, player.level(), player.position(), now, (float) PerkBody.wakeDamage(copies)));
        }
    }

    /** One tick of all sparks. */
    public static void tick(int now) {
        for (Iterator<Spark> it = SPARKS.iterator(); it.hasNext(); ) {
            Spark s = it.next();
            int age = now - s.born;
            if (age > LIFE || s.owner.isRemoved() || age % LOOK_TICKS == 0 && stings(s)) {
                it.remove();
            } else if (age % DRAW_TICKS == 0) {
                s.level.sendParticles(LOOK, s.at.x, s.at.y, s.at.z, 2, 0.08, 0.08, 0.08, 0.0);
            }
        }
    }

    private static boolean stings(Spark s) {
        List<Entity> near = s.level.getEntities(s.owner, AABB.ofSize(s.at, SIZE, SIZE, SIZE), e -> e instanceof LivingEntity
                && e.isAlive() && (CastManager.FRIENDLY_FIRE || !(e instanceof Player)));
        return !near.isEmpty() && near.getFirst().hurtServer(s.level,
                s.level.damageSources().indirectMagic(s.owner, s.owner), s.damage);
    }
}
