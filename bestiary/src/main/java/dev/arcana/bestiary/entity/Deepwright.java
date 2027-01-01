package dev.arcana.bestiary.entity;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.api.BossFight;
import dev.arcana.bestiary.combat.Hatchlings;
import dev.arcana.bestiary.combat.HerdMember;
import dev.arcana.bestiary.combat.Incoming;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.BossMind;
import dev.arcana.bestiary.engine.BossRules;
import dev.arcana.bestiary.engine.Burrow;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.engine.PlayerRules;
import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.health.EnemyHealth;
import dev.arcana.bestiary.health.HitRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * The maker at the bottom of a run. It hangs in its hall and works on the thing everyone came for, and minds nobody until
 * that is taken. What it does then comes from {@link BossMind}, what it stands from {@link BossRules}; this is its body.
 * Not an {@link ArcanaEnemy}: it can't be charmed, haunted or won over, and lives in no layer.
 */
public class Deepwright extends Monster implements HerdMember {

    private static final EntityDataAccessor<Byte> LOOKS = SynchedEntityData.defineId(Deepwright.class, EntityDataSerializers.BYTE);
    private static final int AWAKE = 1;
    private static final int EYE = 2;
    private static final int SHIELD = 4;
    private static final int RAGING = 8;
    private static final int DYING = 16;

    /** The health Minecraft knows of ({@link #health} is the real one). */
    public static final double SHARES = 1000.0;
    private static final double SEES = 128.0;
    /** Its health is shown to whoever is this close. */
    private static final double SHOWN = 94.0;
    private static final int DYING_TICKS = 40;
    private static final double FOLLOWS = 0.13;
    private static final double CHASES = 0.55;
    private static final double RETURNS = 0.6;
    private static final double DODGES = 0.4;
    private static final double SPRAY_FASTER = 1.5;
    private static final int DIGS_EVERY = 4;
    /** Slower than this no bolt gets into the shield unseen. */
    private static final double FASTEST_BOLT = 8.0;
    /** What it does away with, of the materials mod. */
    private static final Set<String> FOUL = Set.of("acid", "blight_sludge", "venom");

    private static final DustParticleOptions BLOOD = new DustParticleOptions(0x6A3FD0, 1.3f);
    private static final DustParticleOptions WARNING = new DustParticleOptions(0xFF5A3C, 1.4f);
    private static final DustParticleOptions SPARK = new DustParticleOptions(0x7FD8FF, 1.1f);

    private final SplittableRandom dice;
    private final ServerBossEvent bar;
    private BossMind mind = new BossMind(0);
    private int strength;
    private Vec3 home;
    private int dying;
    private int shieldLeft;
    private Vec3 dodgeTo;
    /** The blow it has left behind: where, for how long still, and how many orbs come out of it. */
    private Vec3 slamAt;
    private int slamIn;
    private int slamOrbs;
    /** The slice of its surroundings it clears next, or past the end. */
    private int cleansing = BossRules.CLEANSES + 1;
    private BlockPos cleanseAt = BlockPos.ZERO;
    /** Client: how far its shutters are open, 0 to 1, now and a tick ago. */
    private float eye;
    private float eyeBefore;

    public Deepwright(EntityType<? extends Deepwright> type, Level level) {
        super(type, level);
        dice = new SplittableRandom(random.nextLong());
        xpReward = 0;
        setNoGravity(true);
        bar = new ServerBossEvent(getUUID(), getType().getDescription(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    }

    /** Where it hangs, and how hard a fight it will be. */
    public void settle(Vec3 middle, int strength) {
        this.home = middle;
        this.strength = strength;
        this.mind = new BossMind(strength);
        setHealth(getMaxHealth());
        snapTo(middle.x, middle.y - getBbHeight() / 2, middle.z, 0.0f, 0.0f);
        setYBodyRot(0.0f);
        setYHeadRot(0.0f);
    }

    /** In our points, of {@link BossRules#health}. The host's setting doesn't show here: it makes hits count for less. */
    public double health() {
        return getHealth() * pointsEach();
    }

    /** What the entity has is only a share of its health: Minecraft by itself lets nothing have more than 1024. */
    private double pointsEach() {
        return BossRules.health(strength) / getMaxHealth();
    }

    public void wake() {
        if (!isAwake()) {
            show(AWAKE, true);
            playSound(SoundEvents.WARDEN_ROAR, 3.0f, 0.7f);
        }
    }

    public Vec3 home() {
        return home == null ? middle() : home;
    }

    /** What it means to do; for tests and the command. */
    public BossMind mind() {
        return mind;
    }

    @Override
    public Herd herd() {
        return Herd.BLOATS;
    }

    // ------------------------------------------------------------------------------------------------- known everywhere

    public boolean isAwake() {
        return shows(AWAKE);
    }

    public boolean isShielded() {
        return shows(SHIELD);
    }

    public boolean isRaging() {
        return shows(RAGING);
    }

    public boolean isDying() {
        return shows(DYING);
    }

    /** Client: how far its shutters are open. */
    public float eye(float partialTick) {
        return eyeBefore + (eye - eyeBefore) * partialTick;
    }

    private boolean shows(int what) {
        return (entityData.get(LOOKS) & what) != 0;
    }

    private void show(int what, boolean on) {
        byte now = entityData.get(LOOKS);
        entityData.set(LOOKS, (byte) (on ? now | what : now & ~what));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(LOOKS, (byte) 0);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        Vec3 at = home();
        output.putDouble("home_x", at.x);
        output.putDouble("home_y", at.y);
        output.putDouble("home_z", at.z);
        output.putInt("strength", strength);
        output.putBoolean("awake", isAwake());
        output.putBoolean("raging", mind.raging());
        output.putBoolean("digging", mind.digging());
        output.putInt("dying", dying);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        Vec3 here = middle();
        home = new Vec3(input.getDoubleOr("home_x", here.x), input.getDoubleOr("home_y", here.y), input.getDoubleOr("home_z", here.z));
        strength = input.getIntOr("strength", 0);
        mind = new BossMind(strength, input.getBooleanOr("raging", false), input.getBooleanOr("digging", false));
        dying = input.getIntOr("dying", 0);
        show(AWAKE, input.getBooleanOr("awake", false));
        show(RAGING, mind.raging());
        show(DYING, dying > 0);
    }

    // ------------------------------------------------------------------------------------------------------- behaviour

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (home == null) {
            home = middle();
        }
        showHealth(level);
        if (!isAwake()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        if (dying > 0) {
            die(level);
            return;
        }
        ServerPlayer target = nearest(level);
        setTarget(target);
        slam(level);
        cleanse(level);
        if (target == null) {
            glide(home, FOLLOWS);
            return;
        }
        Vec3 them = target.getBoundingBox().getCenter();
        int helpers = level.getEntitiesOfClass(ArcanaEnemy.class, getBoundingBox().inflate(48.0),
                e -> e.kind() == EnemyType.WRIGHTLING && e.isAlive()).size();
        boolean had = mind.shielded();
        for (BossMind.Order order : mind.tick(new BossMind.Senses(them.distanceTo(middle()), health(), BossRules.health(strength),
                helpers), dice)) {
            perform(level, order, them);
        }
        if (mind.shielded() && !had) {
            shieldLeft = BossRules.SHIELD_SHOTS;
            playSound(SoundEvents.BEACON_ACTIVATE, 2.0f, 1.5f);
        }
        show(EYE, mind.eyeOpen());
        show(SHIELD, mind.shielded());
        show(RAGING, mind.raging());
        if (mind.shielded()) {
            guard(level);
        }
        switch (mind.move()) {
            case FOLLOW -> glide(them, FOLLOWS);
            case CHASE -> glide(them, CHASES);
            case HOME -> glide(home, RETURNS);
            case DODGE -> glide(dodgeTo == null ? home : dodgeTo, DODGES);
        }
        if (mind.digging() && tickCount % DIGS_EVERY == 0 && level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            dig(level);
        }
        face(them);
    }

    private ServerPlayer nearest(ServerLevel level) {
        return level.players().stream().filter(p -> p.isAlive() && p.canBeSeenAsEnemy() && p.distanceToSqr(this) < SEES * SEES)
                .min(Comparator.comparingDouble(p -> p.distanceToSqr(this))).orElse(null);
    }

    private void glide(Vec3 to, double fastest) {
        Vec3 way = to.subtract(middle());
        double far = way.length();
        Vec3 want = far < 0.05 ? Vec3.ZERO : way.scale(Math.min(fastest, far * 0.2) / far);
        setDeltaMovement(getDeltaMovement().lerp(want, 0.2));
        needsSync = true;
    }

    /** It goes where it wants, and neither water nor air slows it down. */
    @Override
    public void travel(Vec3 input) {
        if (!isDeadOrDying()) {
            move(MoverType.SELF, getDeltaMovement());
        }
    }

    private void face(Vec3 them) {
        Vec3 way = them.subtract(middle());
        float yaw = (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0f;
        float turned = getYRot() + Math.clamp(Mth.wrapDegrees(yaw - getYRot()), -8.0f, 8.0f);
        setYRot(turned);
        yBodyRot = turned;
        setYHeadRot(turned);
        setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    /** One thing it does, now. */
    private void perform(ServerLevel level, BossMind.Order order, Vec3 them) {
        Vec3 from = middle();
        switch (order.act()) {
            case RING -> {
                ring(from, them, order.count(), order.turn(), 1.0);
                playSound(SoundEvents.EVOKER_CAST_SPELL, 2.0f, 1.4f);
            }
            case SPRAY -> {
                for (int i = 0; i < order.count(); i++) {
                    ring(from, them, 1, dice.nextDouble() * 360.0, SPRAY_FASTER);
                }
                playSound(SoundEvents.EVOKER_CAST_SPELL, 2.0f, 1.8f);
            }
            case FOUNTAIN -> {
                for (int i = 0; i < order.count(); i++) {
                    double way = dice.nextDouble() * Math.PI * 2;
                    double out = 0.08 + dice.nextDouble() * 0.27;
                    Shots.launch(this, EnemyShot.EMBERFALL, from.add(0.0, 1.0, 0.0),
                            new Vec3(Math.cos(way) * out, 0.5 + dice.nextDouble() * 0.2, Math.sin(way) * out));
                }
                playSound(SoundEvents.BLAZE_SHOOT.value(), 2.5f, 0.6f);
            }
            case SEEKER -> {
                Shots.fire(this, EnemyShot.SEEKER, from.add(0.0, 1.0, 0.0), from.add(dice.nextDouble() * 4 - 2, 6.0, dice.nextDouble() * 4 - 2));
                playSound(EnemySounds.fire(EnemyShot.SEEKER), 1.5f, 1.2f);
            }
            case HELPER -> {
                Hatchlings.wrightling(level, this, from);
                playSound(SoundEvents.ANVIL_USE, 1.5f, 1.5f);
            }
            case SLAM -> {
                slamAt = from;
                slamIn = EnemyShot.SLAM.flight().lifeTicks() + 2; // right after the blast, never before it
                slamOrbs = order.count();
                Shots.launch(this, EnemyShot.SLAM, from, Vec3.ZERO);
                Vec3 away = from.subtract(them).multiply(1.0, 0.0, 1.0).normalize();
                dodgeTo = from.add(away.scale(6.0)).add(0.0, 5.0, 0.0);
                playSound(SoundEvents.WARDEN_SONIC_CHARGE, 3.0f, 1.2f);
            }
            case CLEANSE -> {
                cleansing = -BossRules.CLEANSES;
                cleanseAt = BlockPos.containing(from);
                playSound(SoundEvents.CONDUIT_ACTIVATE, 2.0f, 0.8f);
            }
            case RAGE -> {
                level.sendParticles(ParticleTypes.EXPLOSION, from.x, from.y, from.z, 6, 1.0, 1.0, 1.0, 0.0);
                level.sendParticles(BLOOD, from.x, from.y, from.z, 120, 1.0, 1.0, 1.0, 0.2);
                playSound(SoundEvents.ITEM_BREAK.value(), 3.0f, 0.5f);
                playSound(SoundEvents.WARDEN_ROAR, 3.0f, 1.2f);
            }
        }
    }

    /**
     * Orbs all round, in the one plane that holds both {@code them} and the horizon beside them: Noita's ring in a world
     * with one direction more. A step up or down gets out of it as well as a gap does.
     */
    private void ring(Vec3 from, Vec3 them, int count, double turn, double faster) {
        Vec3 ahead = them.subtract(from);
        ahead = ahead.lengthSqr() < 1.0e-4 ? getLookAngle() : ahead.normalize();
        Vec3 side = ahead.cross(new Vec3(0.0, 1.0, 0.0));
        side = side.lengthSqr() < 1.0e-4 ? new Vec3(1.0, 0.0, 0.0) : side.normalize();
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(turn + i * 360.0 / count);
            Vec3 way = ahead.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
            Shots.launch(this, EnemyShot.ORB, from.add(way), way.scale(EnemyShot.ORB.flight().speed() * faster));
        }
    }

    /** What it left hanging gathers for a moment, in plain sight, goes off, and a ring of orbs comes out. */
    private void slam(ServerLevel level) {
        if (slamAt == null) {
            return;
        }
        double r = EnemyShot.SLAM.blast().radius();
        for (int i = 0; i < 16; i++) {
            double a = (i + tickCount * 0.35) * Math.PI / 8;
            level.sendParticles(WARNING, slamAt.x + Math.cos(a) * r, slamAt.y, slamAt.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            double tilt = i % 2 == 0 ? 1.0 : -1.0;
            level.sendParticles(WARNING, slamAt.x + Math.cos(a) * r * 0.7, slamAt.y + Math.sin(a) * r,
                    slamAt.z + Math.cos(a) * r * 0.7 * tilt, 1, 0.0, 0.0, 0.0, 0.0);
        }
        if (--slamIn <= 0) {
            LivingEntity target = getTarget();
            ring(slamAt, target == null ? slamAt.add(1.0, 0.0, 0.0) : target.getBoundingBox().getCenter(), slamOrbs,
                    dice.nextDouble() * 360.0, 1.0);
            slamAt = null;
        }
    }

    /** One slice a tick: it is a large ball. */
    private void cleanse(ServerLevel level) {
        int r = BossRules.CLEANSES;
        if (cleansing > r) {
            return;
        }
        int x = cleansing++;
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return;
        }
        for (BlockPos p : BlockPos.betweenClosed(cleanseAt.offset(x, -r, -r), cleanseAt.offset(x, r, r))) {
            BlockState state = level.getBlockState(p);
            if (!state.isAir() && p.distSqr(cleanseAt) <= r * r && isFoul(state)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (dice.nextInt(12) == 0) {
                    level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.02);
                }
            }
        }
    }

    private static boolean isFoul(BlockState state) {
        if (state.is(Blocks.LAVA) || state.getBlock() instanceof BaseFireBlock) {
            return true;
        }
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return id.getNamespace().equals("arcana_materials") && FOUL.contains(id.getPath());
    }

    /** Through whatever is not too hard for a big worm either. */
    private void dig(ServerLevel level) {
        Vec3 at = middle().add(getDeltaMovement().scale(DIGS_EVERY));
        double r = BossRules.DIGS;
        boolean crumbs = true;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at.subtract(r, r, r)), BlockPos.containing(at.add(r, r, r)))) {
            if (Vec3.atCenterOf(p).distanceToSqr(at) > r * r) {
                continue;
            }
            BlockState state = level.getBlockState(p);
            if (state.isAir() || state.hasBlockEntity() || state.getCollisionShape(level, p).isEmpty()
                    || Burrow.stoppedBy(state.getDestroySpeed(level, p))) {
                continue;
            }
            if (crumbs) {
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, p.immutable(), Block.getId(state));
                crumbs = false;
            }
            level.removeBlock(p, false);
        }
    }

    // ---------------------------------------------------------------------------------------------------------- shield

    /** Stops what comes in from outside. In a harder fight it makes an orb of its own out of it. */
    private void guard(ServerLevel level) {
        Vec3 at = middle();
        for (AirShot shot : Shots.near(level, at, BossRules.SHIELD + 3.0)) {
            if (!Shots.sameSide(this, shot.shooter()) && enters(shot.pos().subtract(at), shot.velocity())) {
                Vec3 pos = shot.pos();
                shot.stop();
                if (caught(level, pos, shot.shooter())) {
                    return;
                }
            }
        }
        for (Incoming.Bolt bolt : Incoming.get().near(level, at, BossRules.SHIELD + FASTEST_BOLT)) {
            if (enters(bolt.pos().subtract(at), bolt.velocity())) {
                bolt.stop().run();
                if (caught(level, bolt.pos(), bolt.from())) {
                    return;
                }
            }
        }
    }

    private static boolean enters(Vec3 from, Vec3 velocity) {
        return BossRules.entersShield(from.x, from.y, from.z, velocity.x, velocity.y, velocity.z);
    }

    /** Returns true if that was the last it could take. */
    private boolean caught(ServerLevel level, Vec3 pos, Entity from) {
        level.sendParticles(SPARK, pos.x, pos.y, pos.z, 14, 0.25, 0.25, 0.25, 0.1);
        if (!BossRules.shieldBursts(strength)) {
            playSound(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.0f, 1.8f);
            if (from != null) {
                Vec3 way = from.getBoundingBox().getCenter().subtract(pos).normalize();
                Shots.launch(this, EnemyShot.ORB, pos, way.scale(EnemyShot.ORB.flight().speed()));
            }
            return false;
        }
        playSound(SoundEvents.SHIELD_BLOCK.value(), 1.0f, 1.6f);
        if (--shieldLeft > 0) {
            return false;
        }
        mind.shieldBurst();
        show(SHIELD, false);
        Vec3 at = middle();
        level.sendParticles(SPARK, at.x, at.y, at.z, 200, BossRules.SHIELD * 0.6, BossRules.SHIELD * 0.6, BossRules.SHIELD * 0.6, 0.2);
        playSound(SoundEvents.SHIELD_BREAK.value(), 2.0f, 0.8f);
        return true;
    }

    // ---------------------------------------------------------------------------------------------------------- damage

    /**
     * Every hit counts in our points and then its own resistances. Nothing touches it while it works. It doesn't die of the
     * last hit either: that is only the beginning of its end ({@link #die(ServerLevel)}).
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurtServer(level, source, amount);
        }
        if (!isAwake() || dying > 0 || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)) {
            return false;
        }
        double points = HitRules.onOurScale(source) ? amount : PlayerRules.fromVanilla(amount);
        float taken = (float) (points * BossRules.resistances(strength).factor(HitRules.typeOf(source)) / pointsEach()
                / Toughness.times(EnemyHealth.get(level.getServer(), Toughness.Whose.BOSSES)));
        if (amount > 0.0f && taken <= 0.0f) {
            return false;
        }
        boolean last = taken >= getHealth();
        if (!super.hurtServer(level, source, last ? Math.max(0.0f, getHealth() - 1.0f) : taken)) {
            return false;
        }
        Vec3 hit = HitRules.hitPoint(source);
        Vec3 at = hit != null ? hit : middle();
        level.sendParticles(BLOOD, at.x, at.y, at.z, 10, 0.2, 0.2, 0.2, 0.1);
        if (last) {
            dying = 1;
            show(DYING, true);
            show(SHIELD, false);
            slamAt = null;
            playSound(SoundEvents.WARDEN_DEATH, 3.0f, 0.7f);
        }
        return true;
    }

    /** It goes home, comes apart on the way, and is gone. */
    private void die(ServerLevel level) {
        glide(home, RETURNS);
        Vec3 at = middle();
        level.sendParticles(BLOOD, at.x, at.y, at.z, 6 + dying, 1.0, 1.0, 1.0, 0.3);
        if (dying % 6 == 0) {
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1 + dying / 10, 1.2, 1.2, 1.2, 0.0);
            playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.0f + dying * 0.05f, 1.4f - dying * 0.015f);
        }
        if (++dying > DYING_TICKS) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 150, 1.0, 1.0, 1.0, 0.35);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 3.0f, 0.8f);
            discard();
            BossFight.DEFEATED.invoker().onDefeated(level, this, home);
        }
    }

    private void showHealth(ServerLevel level) {
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0.0f, 1.0f));
        if (tickCount % 10 != 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (isAwake() && player.distanceToSqr(this) < SHOWN * SHOWN) {
                bar.addPlayer(player);
            } else {
                bar.removePlayer(player);
            }
        }
    }

    /** Whether this player sees its health. */
    public boolean isShownTo(ServerPlayer player) {
        return bar.getPlayers().contains(player);
    }

    @Override
    public void onRemoval(Entity.RemovalReason reason) {
        super.onRemoval(reason);
        bar.removeAllPlayers();
    }

    // ----------------------------------------------------------------------------------------------------------- others

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide()) {
            eyeBefore = eye;
            eye += Math.clamp((shows(EYE) ? 1.0f : 0.0f) - eye, -0.08f, 0.08f);
        }
    }

    private Vec3 middle() {
        return getBoundingBox().getCenter();
    }

    /** On every difficulty: in a peaceful world Minecraft lets no mob go for a player, and homing shots would lose their way. */
    @Override
    protected LivingEntity asValidTarget(LivingEntity target) {
        return target != null && target.canBeSeenAsEnemy() ? target : null;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isAwake() ? SoundEvents.WARDEN_AMBIENT : SoundEvents.SMITHING_TABLE_USE;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 60;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WARDEN_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WARDEN_DEATH;
    }
}
