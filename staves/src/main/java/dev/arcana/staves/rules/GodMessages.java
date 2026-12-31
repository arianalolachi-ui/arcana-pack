package dev.arcana.staves.rules;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;

import java.util.EnumSet;
import java.util.Set;

/**
 * What the gods say about what players do, in Noita's own words (the user's decision, CLAUDE.md rule 1). When each comes
 * is in docs/DESIGN.md section 9. Those about rest rooms belong to the world mod.
 */
public enum GodMessages {
    /** Somebody, a player or not, made a shot that never ends. */
    IMPRESSED("The Gods are very impressed with you"),
    /** One hit of more than {@link #HUGE_HIT}, dealt or taken by a player. */
    AFRAID("The Gods are afraid"),
    /** A player has been nowhere for a while. */
    CANNOT_FIND("The Gods cannot find you"),
    /** And still is. */
    LOOKING("The Gods are looking for you");

    public static final float HUGE_HIT = 1_000_000.0f;

    private static final Set<GodMessages> SAID = EnumSet.noneOf(GodMessages.class);

    private final String line;

    GodMessages(String line) {
        this.line = line;
    }

    public static void init() {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            // Not /kill or the void, which only use a huge number to be sure.
            if (amount > HUGE_HIT && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && (entity instanceof Player || source.getEntity() instanceof Player)) {
                AFRAID.sayOnce(entity.level().getServer());
            }
            return true;
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> newRun());
    }

    /** Everything can be said for the first time again. */
    public static void newRun() {
        SAID.clear();
    }

    public boolean wasSaid() {
        return SAID.contains(this);
    }

    /** To everyone, the first time in a run. */
    public void sayOnce(MinecraftServer server) {
        if (!wasSaid()) {
            say(server);
        }
    }

    /** To everyone. */
    public void say(MinecraftServer server) {
        SAID.add(this);
        BigMessage.show(server.getPlayerList().getPlayers(), line);
    }
}
