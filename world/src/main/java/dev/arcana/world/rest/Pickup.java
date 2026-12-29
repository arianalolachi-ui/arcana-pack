package dev.arcana.world.rest;

import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.world.registry.WorldEntities;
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
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Something that floats in a rest room until it is taken. The heart and the spell font work by walking into them, as in
 * Noita; in co-op each player gets their own, so they are there or gone per player.
 */
public final class Pickup extends Entity {

    public enum Kind {
        /** Heals to full and raises the maximum a little. */
        HEART,
        /** Fills every staff the player carries. */
        FONT
    }

    public static final float SIZE = 0.6F;
    private static final double TOUCH = 1.1;
    private static final EntityDataAccessor<ItemStack> STACK =
            SynchedEntityData.defineId(Pickup.class, EntityDataSerializers.ITEM_STACK);

    private Kind kind = Kind.HEART;
    private final Set<UUID> goneFor = new HashSet<>();

    public Pickup(EntityType<? extends Pickup> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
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
        if (level() instanceof ServerLevel level) {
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
                Hearts.take(player);
                player.sendOverlayMessage(Component.literal("Healed, and you can take a little more from now on."));
            }
            case FONT -> {
                fillStaffs(player);
                player.sendOverlayMessage(Component.literal("Your staffs are full again."));
            }
        }
        ServerLevel level = player.level();
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + SIZE / 2, getZ(), 24, 0.3, 0.3, 0.3, 0.06);
        level.playSound(null, blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.0F, 1.4F);
        goneFor.add(player.getUUID());
        // broadcastToPlayer only counts when Minecraft next looks who can see this; don't wait for that.
        player.connection.send(new ClientboundRemoveEntitiesPacket(getId()));
    }

    /** All mana back and no waiting. Limited spell uses are filled here too once staves has them. */
    private static void fillStaffs(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof StaffItem) {
                StaffData data = stack.getOrDefault(ModComponents.STAFF_DATA, StaffData.EMPTY);
                stack.set(ModComponents.STAFF_DATA, data.reset().withMana(StaffData.FULL, 0L));
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        return InteractionResult.PASS;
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
        kind = in.getStringOr("kind", "").equals(Kind.FONT.name()) ? Kind.FONT : Kind.HEART;
        goneFor.clear();
        in.read("gone_for", UUIDUtil.CODEC_SET).ifPresent(goneFor::addAll);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        if (!stack().isEmpty()) {
            out.store("item", ItemStack.CODEC, stack());
        }
        out.putString("kind", kind.name());
        out.store("gone_for", UUIDUtil.CODEC_SET, goneFor);
    }
}
