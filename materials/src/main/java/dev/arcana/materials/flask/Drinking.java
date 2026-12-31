package dev.arcana.materials.flask;

import com.mojang.serialization.Codec;
import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Contact;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.materials.sim.Stomach.Effect;
import dev.arcana.materials.world.Powers;
import dev.arcana.materials.world.StainEffects;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/** What drinking does to a player, as in Noita: see {@link Stomach}. */
public final class Drinking {
    private static final int EVERY = 10;
    private static final double SECONDS = EVERY / 20.0;

    private static final AttachmentType<List<Double>> STOMACH = AttachmentRegistry.create(ArcanaMaterials.id("stomach"),
            // Whoever drank it sees on their own screen what it does.
            b -> b.persistent(Codec.DOUBLE.listOf()).syncWith(ByteBufCodecs.DOUBLE.apply(ByteBufCodecs.list()),
                    AttachmentSyncPredicate.targetOnly()));
    private static final List<Drunk> LISTENERS = new ArrayList<>();

    private static Rules rules = new Rules() {
    };

    private Drinking() {
    }

    /** What is different for a player, for perks. */
    public interface Rules {
        default boolean feels(ServerPlayer player, Effect effect) {
            return true;
        }

        /** Whether this makes them fuller; it has its effects either way. */
        default boolean fills(ServerPlayer player, Material what) {
            return true;
        }

        /** How many times faster than usual the stomach empties. */
        default double hunger(ServerPlayer player) {
            return 1.0;
        }
    }

    /** For one mod, while the game starts; perks does. */
    public static void setRules(Rules changed) {
        rules = changed;
    }

    /** Makes a player at least this full, from 0 to 1. */
    public static void fillTo(ServerPlayer player, double share) {
        Stomach stomach = of(player);
        stomach.fillTo(share);
        player.setAttached(STOMACH, stomach.save());
    }

    /** Told whenever a player has swallowed something: for perks such as one that heals with blood. */
    @FunctionalInterface
    public interface Drunk {
        /** @param eighths how much, in eighths of a block; a flask holds 80 */
        void drunk(ServerPlayer player, Material material, int eighths);
    }

    public static void onDrink(Drunk listener) {
        LISTENERS.add(listener);
    }

    static void init() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % EVERY == 0) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    digest(player);
                }
            }
        });
    }

    public static Stomach of(LivingEntity creature) {
        return Stomach.load(creature.getAttachedOrElse(STOMACH, List.of()));
    }

    public static void swallow(ServerLevel level, LivingEntity drinker, Material m, int eighths) {
        level.playSound(null, drinker.getX(), drinker.getY(), drinker.getZ(), SoundEvents.GENERIC_DRINK.value(),
                SoundSource.PLAYERS, 0.6F, 0.9F + level.getRandom().nextFloat() * 0.2F);
        if (!(drinker instanceof ServerPlayer player)) {
            return;
        }
        Stomach stomach = of(player);
        double over = stomach.swallow(m, eighths, rules.fills(player, m));
        player.setAttached(STOMACH, stomach.save());
        Powers.refresh(player);
        for (Drunk listener : LISTENERS) {
            listener.drunk(player, m, eighths);
        }
        if (over > 0) {
            ModDamage.hurt(level, player, ModDamage.OVERFULL, over * Stomach.TOO_MUCH_HURTS);
        }
        int full = (int) Math.round(stomach.fullness() * 100);
        player.sendOverlayMessage(Component.translatable("arcana_materials.stomach", full)
                .withStyle(full >= 100 ? ChatFormatting.RED : full >= 75 ? ChatFormatting.GOLD : ChatFormatting.WHITE));
    }

    private static void digest(ServerPlayer player) {
        if (!player.hasAttached(STOMACH) || !player.isAlive()) {
            return;
        }
        Stomach stomach = of(player);
        for (Effect e : Effect.values()) {
            if (!rules.feels(player, e)) {
                stomach.cure(e);
            }
        }
        ServerLevel level = player.level();
        if (stomach.left(Effect.POISONED) > 0) {
            ModDamage.hurt(level, player, ModDamage.VENOM, Contact.VENOM * SECONDS);
        }
        if (stomach.left(Effect.FREEZING) > 0) {
            ModDamage.hurt(level, player, ModDamage.COLD, Contact.perSecond(Material.RIME) / 2 * SECONDS);
            // Shivering, and slow with it, as in deep snow; never so far that Minecraft hurts them as well.
            player.setTicksFrozen(Math.max(player.getTicksFrozen(), player.getTicksRequiredToFreeze() - 1));
        }
        if (stomach.left(Effect.BURNING) > 0) {
            ModDamage.hurt(level, player, ModDamage.MOLTEN_ROCK, Contact.perSecond(Material.LAVA) / 2 * SECONDS);
            if (!StainEffects.of(player).stopsFire()) {
                player.setRemainingFireTicks(Math.max(player.getRemainingFireTicks(), 20));
            }
        }
        if (stomach.left(Effect.DRUNK) > 0 || stomach.left(Effect.SICK) > 0) {
            StainEffects.sway(player);
        }
        stomach.pass(SECONDS, rules.hunger(player));
        if (stomach.isEmpty()) {
            player.removeAttached(STOMACH);
        } else {
            player.setAttached(STOMACH, stomach.save());
        }
        Powers.refresh(player);
    }
}
