package dev.arcana.bestiary.health;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.bestiary.combat.Polymorph;
import dev.arcana.bestiary.engine.EnemyType;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * A player who is a sheep for a while: small, slow, with a sheep's health, and no use of anything they carry. If the
 * sheep dies, so has the player; if not, they are back with the health they had. It is still the same player, so
 * whatever they own stays with them, and leaving the game doesn't end it.
 */
public final class PlayerShape {

    /** What they are, for everyone's screen. */
    private static final AttachmentType<String> SHAPE = AttachmentRegistry.create(ArcanaBestiary.id("shape"),
            builder -> builder.persistent(Codec.STRING).syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));
    private static final AttachmentType<Was> WAS = AttachmentRegistry.create(ArcanaBestiary.id("shape_was"),
            builder -> builder.persistent(Was.CODEC));

    private static final Identifier CHANGED = ArcanaBestiary.id("shape");
    private static final Identifier FIRST = ArcanaBestiary.id("shape_first");
    private static final Identifier FLIGHT = Identifier.fromNamespaceAndPath("arcana_staves", "levitation_time");
    private static final double SMALLER = -0.5;

    /** The game time at which it ends, and the health they get back then. */
    private record Was(long until, float health) {
        private static final Codec<Was> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.LONG.fieldOf("until").forGetter(Was::until),
                Codec.FLOAT.fieldOf("health").forGetter(Was::health)).apply(i, Was::new));
    }

    private PlayerShape() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(PlayerShape::tick));
        // Before anything else that a use could do, perks included.
        UseItemCallback.EVENT.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        UseItemCallback.EVENT.register(FIRST, (player, level, hand) -> answer(player));
        UseBlockCallback.EVENT.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.register(FIRST, (player, level, hand, hit) -> answer(player));
        UseEntityCallback.EVENT.addPhaseOrdering(FIRST, Event.DEFAULT_PHASE);
        UseEntityCallback.EVENT.register(FIRST, (player, level, hand, target, hit) -> answer(player));
    }

    private static InteractionResult answer(Player player) {
        return isChanged(player) ? InteractionResult.FAIL : InteractionResult.PASS;
    }

    /** What this player is right now, or null for themselves. Works on the client too. */
    public static EnemyType of(Player player) {
        String id = player.getAttached(SHAPE);
        if (id != null) {
            for (EnemyType kind : EnemyType.values()) {
                if (kind.id().equals(id)) {
                    return kind;
                }
            }
        }
        return null;
    }

    public static boolean isChanged(LivingEntity who) {
        return who instanceof Player player && of(player) != null;
    }

    /** Returns false if they stay what they are: changed already, dead, or only watching. */
    public static boolean change(ServerPlayer player, EnemyType into, int ticks) {
        if (isChanged(player) || !player.isAlive() || player.isSpectator()) {
            return false;
        }
        player.setAttached(WAS, new Was(player.level().getGameTime() + ticks, player.getHealth()));
        player.setAttached(SHAPE, into.id());
        player.stopUsingItem();
        player.closeContainer();
        fit(player, into);
        player.setHealth(player.getMaxHealth());
        Polymorph.puff(player.level(), player);
        return true;
    }

    private static void tick(ServerPlayer player) {
        EnemyType kind = of(player);
        if (kind == null) {
            return;
        }
        Was was = player.getAttached(WAS);
        if (player.isSpectator()) {
            end(player); // the sheep has died in a run: whoever wakes them wakes the player
        } else if (player.isAlive() && (was == null || player.level().getGameTime() >= was.until())) {
            end(player);
            if (was != null) {
                player.setHealth(Math.min(was.health(), player.getMaxHealth()));
            }
            Polymorph.puff(player.level(), player);
        } else if (!player.getAttribute(Attributes.SCALE).hasModifier(CHANGED)) {
            fit(player, kind); // they have just joined
        }
    }

    private static void end(ServerPlayer player) {
        player.removeAttached(SHAPE);
        player.removeAttached(WAS);
        change(player, Attributes.MAX_HEALTH, 0.0);
        change(player, Attributes.SCALE, 0.0);
        change(player, Attributes.MOVEMENT_SPEED, 0.0);
        BuiltInRegistries.ATTRIBUTE.get(FLIGHT).ifPresent(flight -> change(player, flight, 0.0));
    }

    private static void fit(ServerPlayer player, EnemyType kind) {
        change(player, Attributes.MAX_HEALTH, 0.0);
        change(player, Attributes.MAX_HEALTH, kind.stats().maxHealth() / player.getMaxHealth() - 1.0);
        change(player, Attributes.SCALE, SMALLER);
        change(player, Attributes.MOVEMENT_SPEED, kind.flies() ? -0.25 : -0.5);
        if (!kind.flies()) {
            BuiltInRegistries.ATTRIBUTE.get(FLIGHT).ifPresent(flight -> change(player, flight, -1.0));
        }
    }

    /** By this share of what it is; 0 for no change any more. */
    private static void change(ServerPlayer player, Holder<Attribute> what, double share) {
        AttributeInstance value = player.getAttribute(what);
        if (value != null) {
            value.removeModifier(CHANGED);
            if (share != 0.0) {
                value.addTransientModifier(new AttributeModifier(CHANGED, share, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
        }
    }
}
