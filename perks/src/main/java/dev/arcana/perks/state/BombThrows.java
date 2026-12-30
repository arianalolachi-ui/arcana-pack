package dev.arcana.perks.state;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.engine.PocketBombs;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.registry.ModComponents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

/** Pocket Bombs: with a loose bomb spell in hand, the use button throws one, without a staff or mana. */
public final class BombThrows {

    private BombThrows() {
    }

    public static void init() {
        UseItemCallback.EVENT.register((player, level, hand) -> player instanceof ServerPlayer thrower
                && toss(thrower, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS);
    }

    /** Throws one, if this is a bomb and the player has the perk. A spell with no uses left stays, to be refilled. */
    public static boolean toss(ServerPlayer player, ItemStack stack) {
        SpellDef spell = SpellStack.spell(stack);
        if (!PocketBombs.isBomb(spell) || player.isSpectator() || !PerkManager.has(player, Perks.POCKET_BOMBS)
                || player.getCooldowns().isOnCooldown(stack)) {
            return false;
        }
        int uses = SpellStack.uses(stack);
        if (uses == 0) {
            player.sendOverlayMessage(Component.literal("No " + spell.displayName() + " left"));
            return false;
        }
        CastManager.fireFrom(player, player.getEyePosition().add(player.getLookAngle().scale(0.5)), player.getLookAngle(),
                spell);
        int left = PocketBombs.usesAfter(spell, uses, PerkManager.inRun(player, Perks.ENDLESS_SPELLS));
        if (left != uses) {
            stack.set(ModComponents.SPELL_USES, left);
        }
        player.getCooldowns().addCooldown(stack, PocketBombs.wait(spell));
        FoePerks.giveAway(player);
        return true;
    }
}
