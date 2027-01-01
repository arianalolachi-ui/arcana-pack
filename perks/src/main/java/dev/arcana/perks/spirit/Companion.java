package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.state.PerkManager;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A spirit that a perk gives, one per copy. It drifts around its owner's head, through walls. Nothing can touch it, and
 * it isn't saved: it comes back with its owner.
 */
public abstract class Companion extends Entity {

    public static final float SIZE = 0.5F;
    /** Share of the way to its place that it covers each tick. */
    private static final double DRIFT = 0.075;
    private static final double ABOVE_HEAD = 0.6;
    private static final double SWAY = 2.0;
    private static final double BOB = 0.6;
    private static final double SWAY_SPEED = 0.043;
    private static final double BOB_SPEED = 0.195;
    /** Further away than this it doesn't fly after its owner, it appears beside them. */
    private static final double LOST = 24.0;

    ServerPlayer owner;

    Companion(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Makes sure a player has as many of these around them as copies of the perk. */
    static <T extends Companion> void keep(Map<ServerPlayer, List<T>> all, ServerPlayer player, Perk perk,
                                           Function<Level, T> make) {
        keep(all, player, Collections.frequency(PerkManager.taken(player), perk.id()), make);
    }

    static <T extends Companion> void keep(Map<ServerPlayer, List<T>> all, ServerPlayer player, int count,
                                           Function<Level, T> make) {
        int wanted = player.isSpectator() || !player.isAlive() ? 0 : count;
        List<T> have = all.get(player);
        if (wanted == 0 && have == null) {
            return;
        }
        have = have == null ? new ArrayList<>() : have;
        have.removeIf(Entity::isRemoved);
        while (have.size() > wanted) {
            have.removeLast().discard();
        }
        while (have.size() < wanted) {
            T spirit = make.apply(player.level());
            ((Companion) spirit).owner = player;
            spirit.setPos(((Companion) spirit).place());
            player.level().addFreshEntity(spirit);
            have.add(spirit);
        }
        all.put(player, have);
    }

    private Vec3 place() {
        // Every spirit keeps its own time, so two of them don't fly as one.
        double time = level().getGameTime() + getId() * 137.0;
        double sway = Math.sin(time * SWAY_SPEED) * SWAY;
        double turn = time * SWAY_SPEED * 0.37;
        return owner.position().add(Math.cos(turn) * sway, owner.getBbHeight() + ABOVE_HEAD + Math.sin(time * BOB_SPEED) * BOB,
                Math.sin(turn) * sway);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            getInterpolation().interpolate();
            return;
        }
        if (owner == null || owner.isRemoved() || !owner.isAlive() || owner.level() != level()) {
            discard();
            return;
        }
        Vec3 to = place();
        setPos(position().distanceToSqr(to) > LOST * LOST ? to : position().lerp(to, DRIFT));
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }
}
