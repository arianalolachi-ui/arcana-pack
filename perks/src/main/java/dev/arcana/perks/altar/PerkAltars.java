package dev.arcana.perks.altar;

import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.state.PerkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** What happens at an altar: laying out perks, taking one, rerolling the rest. The rules are {@link PerkRun}'s. */
public final class PerkAltars {

    /** The perks share a row this wide, however many there are (as in Noita). */
    private static final double ROW_WIDTH = 5.0;
    /** Height of the perks above the altar's floor. */
    private static final double ROW_HEIGHT = 1.35;
    /** How far from a reroll stone its altar can be, and from an altar its perks. */
    private static final double RANGE = 8.0;

    private PerkAltars() {
    }

    /** Lays the run's next perks out in a row through the altar block, across the way it faces. */
    public static List<PerkPickup> fill(ServerLevel level, BlockPos altar, Direction facing) {
        clear(level, altar);
        List<Perk> offer = PerkManager.run(level.getServer()).altarOffer();
        PerkManager.changed(level.getServer());
        Direction along = facing.getClockWise();
        List<PerkPickup> row = new ArrayList<>();
        for (int i = 0; i < offer.size(); i++) {
            double d = ((i + 0.5) / offer.size() - 0.5) * ROW_WIDTH;
            Vec3 at = Vec3.atBottomCenterOf(altar).add(along.getStepX() * d, ROW_HEIGHT, along.getStepZ() * d);
            PerkPickup p = PerkPickup.create(level, altar, at, offer.get(i));
            level.addFreshEntity(p);
            row.add(p);
        }
        return row;
    }

    /** Removes the altar's perks (the altar was broken, or is filled again). */
    public static void clear(ServerLevel level, BlockPos altar) {
        perksAt(level, altar).forEach(PerkPickup::discard);
    }

    /** The perks still lying at this altar, for anyone. */
    public static List<PerkPickup> perksAt(ServerLevel level, BlockPos altar) {
        return level.getEntitiesOfClass(PerkPickup.class, new AABB(altar).inflate(RANGE),
                p -> p.isAlive() && p.altar().equals(altar));
    }

    /** A player takes a perk that lies there. */
    static void take(PerkPickup pickup, ServerPlayer player) {
        ServerLevel level = player.level();
        Perk perk = pickup.perk();
        if (perk == null) {
            return;
        }
        List<Perk> got = PerkManager.take(player, perk);
        if (got.isEmpty()) {
            player.sendOverlayMessage(Component.literal("You can't take another " + perk.name() + "."));
            return;
        }
        announce(player, got);
        effect(level, pickup.position(), SoundEvents.BEACON_POWER_SELECT);
        // The perk has done its work before this roll, so Lucky Altars already counts for its own altar (as in Noita).
        boolean vanish = level.getRandom().nextDouble() < PerkManager.run(level.getServer()).vanishChance();
        List<PerkPickup> row = perksAt(level, pickup.altar());
        pickup.vanishFor(player);
        if (vanish) {
            row.stream().filter(p -> p != pickup).forEach(p -> p.vanishFor(player));
        }
    }

    /** Tells a player what they got. */
    public static void announce(ServerPlayer player, List<Perk> got) {
        Perk perk = got.getFirst();
        player.connection.send(new ClientboundSetTitlesAnimationPacket(5, 50, 15));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(perk.description())));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(perk.name())));
        if (got.size() > 1) {
            String extra = got.stream().skip(1).map(p -> p.name() + " (" + p.description() + ")")
                    .collect(Collectors.joining(" and "));
            player.sendSystemMessage(Component.literal(perk.name() + " gives you " + extra));
        }
    }

    /**
     * Swaps the perks still lying at the altar nearest to {@code near} for others, in place. Only for a player who
     * still has a choice there: once their last perk is gone, that altar is finished for them (as in Noita, where the
     * reroll machine then switches off).
     *
     * @return how many perks changed; 0 if there was nothing to reroll
     */
    public static int reroll(ServerPlayer player, BlockPos near) {
        ServerLevel level = player.level();
        Vec3 from = Vec3.atCenterOf(near);
        PerkPickup nearest = level.getEntitiesOfClass(PerkPickup.class, new AABB(near).inflate(RANGE),
                        p -> p.isAlive() && !p.isGoneFor(player)).stream()
                .min(Comparator.comparingDouble(p -> p.altar().distToCenterSqr(from))).orElse(null);
        if (nearest == null) {
            player.sendOverlayMessage(Component.literal("There are no perks here to reroll."));
            return 0;
        }
        List<PerkPickup> row = perksAt(level, nearest.altar());
        PerkRun run = PerkManager.run(level.getServer());
        long price = run.rerollPrice();
        List<Perk> fresh = run.reroll(row.size());
        PerkManager.changed(level.getServer());
        for (int i = 0; i < Math.min(row.size(), fresh.size()); i++) {
            row.get(i).setPerk(fresh.get(i));
            effect(level, row.get(i).position(), null);
        }
        level.playSound(null, near, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.literal("Rerolled. Free for now; with gold in the game this would cost "
                + price + "."));
        return fresh.size();
    }

    private static void effect(ServerLevel level, Vec3 at, SoundEvent sound) {
        double y = at.y + PerkPickup.SIZE / 2;
        level.sendParticles(ParticleTypes.END_ROD, at.x, y, at.z, 16, 0.2, 0.2, 0.2, 0.05);
        if (sound != null) {
            level.playSound(null, at.x, y, at.z, sound, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }
}
