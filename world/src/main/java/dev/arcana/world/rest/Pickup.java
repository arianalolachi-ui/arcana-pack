package dev.arcana.world.rest;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.item.SpellItem;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.world.registry.WorldEntities;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.run.Ending;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Something that floats until it is taken. The heart and the spell font of a rest room work by walking into them, as in
 * Noita; in co-op each player gets their own, so they are there or gone per player. Staffs and spells are there once and
 * taken with the use key, bought or found.
 */
public final class Pickup extends Entity {

    public enum Kind {
        /** Heals to full and raises the maximum a little. */
        HEART,
        /** Lies in the caves: raises the maximum more, but doesn't heal. */
        FOUND_HEART,
        /** Gives every spell with limited uses all of them back. */
        FONT,
        /** A staff or a spell, taken with the use key by whoever comes first; in a shop, for its price. */
        THING
    }

    public static final float SIZE = 0.6F;
    private static final double TOUCH = 1.1;
    private static final EntityDataAccessor<ItemStack> STACK =
            SynchedEntityData.defineId(Pickup.class, EntityDataSerializers.ITEM_STACK);

    private Kind kind = Kind.HEART;
    private int price;
    private final Set<UUID> goneFor = new HashSet<>();

    public Pickup(EntityType<? extends Pickup> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** A staff or a flask lying in the caves. */
    public static Pickup found(ServerLevel level, ItemStack stack, Vec3 at) {
        Pickup p = create(level, Kind.THING, stack, at);
        p.setPos(at.add(0, 0.25, 0));
        p.setCustomName(title(stack));
        return p;
    }

    /** A heart lying in the caves: one for each player, as in the rest rooms. */
    public static Pickup heart(ServerLevel level, Vec3 at) {
        return create(level, Kind.FOUND_HEART, new ItemStack(WorldItems.LIFE_HEART), at);
    }

    static Pickup forSale(ServerLevel level, ItemStack stack, int price, boolean sale, Vec3 at) {
        Pickup p = found(level, stack, at);
        p.price = price;
        p.setCustomName(Component.empty().append(title(stack)).append(": ")
                .append(Component.literal(price + " gold" + (sale ? ", half price" : ""))
                        .withStyle(sale ? ChatFormatting.GREEN : ChatFormatting.GOLD)));
        return p;
    }

    /** For the bestiary: a staff in reach that costs nothing, taken away by an enemy, or an empty stack. */
    public static ItemStack snatch(ServerLevel level, AABB reach) {
        for (Pickup p : level.getEntitiesOfClass(Pickup.class, reach,
                p -> p.kind == Kind.THING && p.price == 0 && p.stack().getItem() instanceof StaffItem)) {
            p.discard();
            return p.stack().copy();
        }
        return ItemStack.EMPTY;
    }

    private static Component title(ItemStack stack) {
        return stack.getItem() instanceof StaffItem ? Goods.staffLine(stack) : stack.getHoverName();
    }

    static Pickup create(ServerLevel level, Kind kind, ItemStack stack, Vec3 at) {
        Pickup p = new Pickup(WorldEntities.PICKUP, level);
        p.kind = kind;
        p.entityData.set(STACK, stack);
        p.setPos(at.add(0, 0.6, 0));
        return p;
    }

    public Kind kind() {
        return kind;
    }

    public int price() {
        return price;
    }

    /** What it looks like. */
    public ItemStack stack() {
        return entityData.get(STACK);
    }

    public boolean isGoneFor(Player player) {
        return goneFor.contains(player.getUUID());
    }

    @Override
    public void tick() {
        // It hangs still: none of what Entity.tick does is needed.
        if (kind != Kind.THING && level() instanceof ServerLevel level) {
            for (ServerPlayer player : level.players()) {
                if (player.isAlive() && !player.isSpectator() && !isGoneFor(player)
                        && player.getBoundingBox().getCenter().distanceToSqr(getBoundingBox().getCenter()) < TOUCH * TOUCH) {
                    take(player);
                }
            }
        }
    }

    private void take(ServerPlayer player) {
        switch (kind) {
            case HEART -> {
                Hearts.takeRest(player);
                player.sendOverlayMessage(Component.literal("Healed, and you can take a little more from now on."));
            }
            case FOUND_HEART -> player.sendOverlayMessage(Component.literal(
                    "You can take " + Math.round(Hearts.takeFound(player)) + " more from now on."));
            case FONT -> {
                SpellStock.refresh(player);
                player.sendOverlayMessage(Component.literal("Your spells have all their uses again."));
            }
            case THING -> throw new IllegalStateException();
        }
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + SIZE / 2, getZ(), 24, 0.3, 0.3, 0.3, 0.06);
        level.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.4F);
        goneFor.add(player.getUUID());
        // broadcastToPlayer only counts when Minecraft next looks who can see this; don't wait for that.
        player.connection.send(new ClientboundRemoveEntitiesPacket(getId()));
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        // The client doesn't know the kind, but only a thing can be aimed at.
        if (player instanceof ServerPlayer taker && kind == Kind.THING) {
            return takeThing(taker) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Bought or picked up. With no room to spare a staff changes places with what the player holds, as in Noita; a spell
     * stays where it is.
     */
    private boolean takeThing(ServerPlayer player) {
        if (isRemoved()) {
            return false;
        }
        boolean spell = stack().getItem() instanceof SpellItem;
        boolean quintessence = stack().is(WorldItems.QUINTESSENCE);
        if (spell && !SpellStock.hasRoom(player)) {
            CastManager.refuse(player, "You have no room for another spell.");
            return false;
        }
        if (!Gold.spend(player, price)) {
            CastManager.refuse(player, "That costs " + price + " gold. You have " + Gold.get(player) + ".");
            return false;
        }
        ItemStack thing = stack().copy();
        ItemStack held = player.getMainHandItem();
        if (spell) {
            SpellStock.give(player, thing);
        } else if (player.getInventory().getFreeSlot() < 0) {
            level().addFreshEntity(found(player.level(), held.copy(), position().subtract(0, 0.25, 0)));
            player.setItemInHand(InteractionHand.MAIN_HAND, thing);
        } else {
            player.getInventory().add(thing);
        }
        player.sendOverlayMessage(title(stack()));
        level().playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6F, 0.9F);
        discard();
        if (quintessence) {
            Ending.taken(player);
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return level().isClientSide() ? hasCustomName() : kind == Kind.THING;
    }

    @Override
    public boolean broadcastToPlayer(ServerPlayer player) {
        return !isGoneFor(player);
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE_ENTITY;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(STACK, ItemStack.EMPTY);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        entityData.set(STACK, in.read("item", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        String name = in.getStringOr("kind", "");
        kind = Arrays.stream(Kind.values()).filter(k -> k.name().equals(name)).findFirst().orElse(Kind.THING);
        price = in.getIntOr("price", 0);
        goneFor.clear();
        in.read("gone_for", UUIDUtil.CODEC_SET).ifPresent(goneFor::addAll);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        if (!stack().isEmpty()) {
            out.store("item", ItemStack.CODEC, stack());
        }
        out.putString("kind", kind.name());
        out.putInt("price", price);
        out.store("gone_for", UUIDUtil.CODEC_SET, goneFor);
    }
}
