package dev.arcana.materials.flask;

import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Flask;
import dev.arcana.materials.sim.Material;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/**
 * A glass flask, used as in Noita: held in a liquid it fills by itself; the attack button sprays what is in it; the
 * use button throws it, and it breaks where it lands; crouching, the use button drinks from it.
 */
public final class FlaskItem extends Item {
    /** What a flask found lying about may hold, all as likely. Noita's list, as far as we have the materials. */
    private static final List<Material> FOUND = List.of(Material.LAVA, Material.WATER, Material.BLOOD, Material.SPIRITS,
            Material.OIL, Material.SLIME, Material.ACID, Material.SLUDGE);

    private static final float THROWN = 1.3F;
    /** Ticks between two gulps, and eighths of a block in one. */
    private static final int GULP_EVERY = 8;
    private static final int GULP = 5;
    private static final int REACTS_EVERY = 10;

    public FlaskItem(Properties properties) {
        super(properties);
    }

    // ------------------------------------------------------------------ what is in it

    public static Flask contents(ItemStack stack) {
        return stack.getOrDefault(Flasks.CONTENTS, Flask.EMPTY);
    }

    public static ItemStack with(Flask contents) {
        ItemStack stack = new ItemStack(Flasks.FLASK);
        fill(stack, contents);
        return stack;
    }

    /** A flask full of one liquid. */
    public static ItemStack full(Material liquid) {
        return with(Flask.of(liquid, Flask.CAPACITY));
    }

    /** A flask as one finds them in the world. */
    public static ItemStack found(RandomSource random) {
        return full(FOUND.get(random.nextInt(FOUND.size())));
    }

    static void fill(ItemStack stack, Flask contents) {
        stack.set(Flasks.CONTENTS, contents);
        if (contents.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_MODEL_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(
                    List.of(contents.amount() / (float) Flask.CAPACITY), List.of(), List.of(), List.of(colour(contents))));
        }
    }

    /** The mix of the liquids' colours. */
    static int colour(Flask contents) {
        double r = 0;
        double g = 0;
        double b = 0;
        double all = Math.max(1, contents.amount());
        for (Map.Entry<Material, Integer> e : contents.contents().entrySet()) {
            int c = Flasks.COLOURS.getOrDefault(e.getKey(), 0xFFFFFF);
            r += (c >> 16 & 255) * e.getValue() / all;
            g += (c >> 8 & 255) * e.getValue() / all;
            b += (c & 255) * e.getValue() / all;
        }
        return 0xFF000000 | (int) r << 16 | (int) g << 8 | (int) b;
    }

    private static MutableComponent name(Material m) {
        return Component.translatable("block." + ArcanaMaterials.MOD_ID + "." + ModBlocks.name(m));
    }

    @Override
    public Component getName(ItemStack stack) {
        Material most = contents(stack).most();
        return most == null ? Component.translatable(getDescriptionId() + ".empty")
                : Component.translatable(getDescriptionId() + ".of", name(most));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines,
                                TooltipFlag flag) {
        Flask flask = contents(stack);
        flask.contents().forEach((m, some) -> lines.accept(Component.literal(some * 100 / Flask.CAPACITY + "% ")
                .append(name(m)).withStyle(ChatFormatting.GRAY)));
        lines.accept(Component.translatable(getDescriptionId() + ".how").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        int amount = contents(stack).amount();
        return amount > 0 && amount < Flask.CAPACITY;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.clamp(Math.round(13F * contents(stack).amount() / Flask.CAPACITY), 1, 13);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return colour(contents(stack));
    }

    // ------------------------------------------------------------------ using it

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (contents(stack).isEmpty()) {
                return InteractionResult.FAIL;
            }
            player.startUsingItem(hand);
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            Projectile.spawnProjectileFromRotation(ThrownFlask::new, server, stack.copyWithCount(1), player, 0F, THROWN, 1F);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW,
                SoundSource.PLAYERS, 0.5F, 0.7F);
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 72000; // until let go
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.DRINK;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        int used = getUseDuration(stack, user) - left;
        if (used == 0 || used % GULP_EVERY != 0) {
            return;
        }
        Flask flask = contents(stack);
        if (flask.isEmpty()) {
            user.stopUsingItem();
        } else if (level instanceof ServerLevel server) {
            Material m = flask.next(server.getRandom()::nextInt);
            int gulp = Math.min(GULP, flask.amount(m));
            fill(stack, flask.with(m, -gulp));
            Drinking.swallow(server, user, m, gulp);
        }
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        if (!(owner instanceof Player player)) {
            return;
        }
        if (slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND) {
            if (!player.isUsingItem() && !Flasks.justSprayed(player)) {
                Flasks.suck(level, player.getBoundingBox(), stack, Flasks.SUCKS);
            }
        }
        if ((level.getGameTime() + owner.getId()) % REACTS_EVERY == 0) {
            Flask flask = contents(stack);
            Flask after = flask.react(level.getRandom()::nextInt);
            if (after != flask) {
                fill(stack, after);
            }
        }
    }
}
