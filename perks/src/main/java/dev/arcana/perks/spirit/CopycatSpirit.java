package dev.arcana.perks.spirit;

import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkEntities;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.Spells;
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
import java.util.WeakHashMap;

/**
 * The companion of the Copycat Spirit perk, one per copy. It drifts around its owner's head, through walls. Whenever
 * they cast, it fires the plain form of a spell it remembers, from where it is and the way they aim; then it picks up
 * one of the spells they just cast. Nothing can touch it, and it isn't saved: it comes back with its owner.
 */
public final class CopycatSpirit extends Entity {

    public static final float SIZE = 0.5F;
    /** Share of the way to its place that it covers each tick. */
    private static final double DRIFT = 0.075;
    private static final double ABOVE_HEAD = 0.6;
    private static final double SWAY = 2.0;
    private static final double BOB = 0.6;
    private static final double SWAY_SPEED = 0.043;
    private static final double BOB_SPEED = 0.195;
    /** Ticks it needs between two shots. */
    private static final int REST = 2;
    /** Further away than this it doesn't fly after its owner, it appears beside them. */
    private static final double LOST = 24.0;

    private static final Map<ServerPlayer, List<CopycatSpirit>> SPIRITS = new WeakHashMap<>();

    private ServerPlayer owner;
    private SpellDef memory = Spells.SPARK_BOLT;
    private int lastShot = -REST;

    public CopycatSpirit(EntityType<? extends CopycatSpirit> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Makes sure a player has as many spirits around them as copies of the perk. */
    public static void keepCompany(ServerPlayer player) {
        int wanted = player.isSpectator() || !player.isAlive() ? 0
                : Collections.frequency(PerkManager.taken(player), Perks.COPYCAT_SPIRIT.id());
        List<CopycatSpirit> have = SPIRITS.get(player);
        if (wanted == 0 && have == null) {
            return;
        }
        have = have == null ? new ArrayList<>() : have;
        have.removeIf(Entity::isRemoved);
        while (have.size() > wanted) {
            have.removeLast().discard();
        }
        while (have.size() < wanted) {
            CopycatSpirit spirit = new CopycatSpirit(PerkEntities.SPIRIT, player.level());
            spirit.owner = player;
            spirit.setPos(spirit.place());
            player.level().addFreshEntity(spirit);
            have.add(spirit);
        }
        SPIRITS.put(player, have);
    }

    /** All of a player's spirits. */
    public static List<CopycatSpirit> of(ServerPlayer player) {
        return List.copyOf(SPIRITS.getOrDefault(player, List.of()));
    }

    /** The player cast: every spirit of theirs repeats what it remembers and takes note of this shot. */
    public static void repeatFor(ServerPlayer caster, List<Emission> shot, Vec3 aim) {
        for (CopycatSpirit spirit : of(caster)) {
            if (!spirit.isRemoved()) {
                spirit.repeat(shot, aim);
            }
        }
    }

    private void repeat(List<Emission> shot, Vec3 aim) {
        if (tickCount - lastShot >= REST) {
            lastShot = tickCount;
            CastManager.fireFrom(owner, position().add(0.0, SIZE / 2, 0.0), aim, memory);
        }
        List<SpellDef> seen = shot.stream().map(Emission::spell).filter(spell -> spell.bolt() != null).toList();
        if (!seen.isEmpty()) {
            memory = seen.get(random.nextInt(seen.size()));
        }
    }

    /** What it will fire next. */
    public SpellDef memory() {
        return memory;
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
