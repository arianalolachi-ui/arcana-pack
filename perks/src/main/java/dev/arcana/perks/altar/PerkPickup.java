package dev.arcana.perks.altar;

import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.perks.state.PerkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * A perk lying at an altar. Right-click takes it. In co-op every player picks for themselves, so it is there or gone
 * per player: whoever took it, or whose choice made it vanish, no longer sees it, and it is removed once that holds
 * for everyone in the run.
 */
public final class PerkPickup extends Entity {

    public static final float SIZE = 0.6F;
    private static final int CHECK_TICKS = 20;
    private static final EntityDataAccessor<String> PERK =
            SynchedEntityData.defineId(PerkPickup.class, EntityDataSerializers.STRING);

    private BlockPos altar = BlockPos.ZERO;
    private long runSeed;
    private final Set<UUID> goneFor = new HashSet<>();

    public PerkPickup(EntityType<? extends PerkPickup> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static PerkPickup create(ServerLevel level, BlockPos altar, Vec3 at, Perk perk) {
        PerkPickup p = new PerkPickup(PerkEntities.PERK, level);
        p.altar = altar.immutable();
        p.runSeed = PerkManager.run(level.getServer()).seed();
        p.setPos(at);
        p.setPerk(perk);
        return p;
    }

    /** The perk, or null for an id this version doesn't know. */
    public Perk perk() {
        return Perks.get(entityData.get(PERK));
    }

    void setPerk(Perk perk) {
        entityData.set(PERK, perk.id());
    }

    BlockPos altar() {
        return altar;
    }

    public boolean isGoneFor(Player player) {
        return goneFor.contains(player.getUUID());
    }

    /** Takes it out of a player's world. */
    void vanishFor(ServerPlayer player) {
        goneFor.add(player.getUUID());
        // broadcastToPlayer only counts when Minecraft next looks who can see this; don't wait for that.
        player.connection.send(new ClientboundRemoveEntitiesPacket(getId()));
        discardIfDone();
    }

    private void discardIfDone() {
        PerkRun run = PerkManager.run(((ServerLevel) level()).getServer());
        boolean goneForAll = !run.members().isEmpty() && goneFor.containsAll(run.members());
        if (perk() == null || run.seed() != runSeed || goneForAll) {
            discard();
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer taker && isAlive() && !isGoneFor(taker)) {
            PerkAltars.take(this, taker);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void tick() {
        // It lies still: none of what Entity.tick does is needed.
        if (!level().isClientSide() && tickCount % CHECK_TICKS == 0) {
            discardIfDone();
        }
    }

    @Override
    public boolean broadcastToPlayer(ServerPlayer player) {
        return !isGoneFor(player);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity attacker) {
        return true;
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
        builder.define(PERK, "");
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        entityData.set(PERK, in.getStringOr("perk", ""));
        altar = in.read("altar", BlockPos.CODEC).orElse(BlockPos.ZERO);
        runSeed = in.getLongOr("run_seed", 0L);
        goneFor.clear();
        in.read("gone_for", UUIDUtil.CODEC_SET).ifPresent(goneFor::addAll);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        out.putString("perk", entityData.get(PERK));
        out.store("altar", BlockPos.CODEC, altar);
        out.putLong("run_seed", runSeed);
        out.store("gone_for", UUIDUtil.CODEC_SET, goneFor);
    }
}
