package dev.arcana.perks.state;

import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.perks.engine.BellyRules;
import dev.arcana.perks.engine.Perks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The perks about eating and drinking: Full Belly, Cast-Iron Gut and Queasy Vermin. */
public final class BellyPerks {

    private BellyPerks() {
    }

    public static void init() {
        Drinking.setRules(new Drinking.Rules() {
            @Override
            public boolean feels(ServerPlayer player, Stomach.Effect effect) {
                return BellyRules.feels(PerkManager.taken(player), effect);
            }

            @Override
            public boolean fills(ServerPlayer player, Material what) {
                return BellyRules.fills(PerkManager.taken(player), what);
            }

            @Override
            public double hunger(ServerPlayer player) {
                return BellyRules.hunger(PerkManager.taken(player));
            }
        });
    }

    public static void tick(ServerPlayer player, int now) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (now % 20 == 0 && PerkManager.has(player, Perks.FULL_BELLY)) {
            hunger(player);
        }
        if (now % BellyRules.BOUT_TICKS == 0 && PerkManager.has(player, Perks.QUEASY_VERMIN)
                && Drinking.of(player).left(Stomach.Effect.SICK) > 0) {
            throwUp(player);
        }
    }

    private static void hunger(ServerPlayer player) {
        double fullness = Drinking.of(player).fullness();
        if (!BellyRules.warns(fullness)) {
            return;
        }
        double loss = BellyRules.starving(fullness, player.getHealth(), player.getMaxHealth());
        if (loss > 0.0) {
            player.setHealth(player.getHealth() - (float) loss);
        }
        player.sendOverlayMessage(Component.literal(loss > 0.0 ? "You are starving. Drink blood or ooze"
                : "You are getting hungry").withStyle(ChatFormatting.RED));
    }

    /** What comes up is only drops, but rats may crawl out of it. */
    private static void throwUp(ServerPlayer player) {
        Vec3 way = player.getLookAngle();
        Vec3 at = player.getEyePosition().add(way.x * 0.4, -0.2, way.z * 0.4);
        player.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.state(Material.SLIME.id())),
                at.x, at.y, at.z, 24, 0.12, 0.1, 0.12, 0.1);
        player.level().playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.7F, 0.6F);
        Allies.thrownUp(player, player.position().add(way.x, 0.0, way.z));
    }
}
