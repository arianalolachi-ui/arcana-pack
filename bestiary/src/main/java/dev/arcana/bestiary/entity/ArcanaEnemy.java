package dev.arcana.bestiary.entity;

import dev.arcana.bestiary.combat.Polymorph;
import dev.arcana.bestiary.health.PlayerShape;
import net.minecraft.nbt.CompoundTag;
import dev.arcana.bestiary.engine.Burrow;
import dev.arcana.bestiary.engine.Depth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.api.GoldHooks;
import dev.arcana.bestiary.api.Guardians;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Hatchlings;
import dev.arcana.bestiary.combat.HerdMember;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.combat.Staffs;
import dev.arcana.bestiary.engine.Attack;
import dev.arcana.bestiary.engine.Brain;
import dev.arcana.bestiary.engine.Brood;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.engine.GoldRules;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.engine.PlayerRules;
import dev.arcana.bestiary.engine.Toughness;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.health.EnemyHealth;
import dev.arcana.bestiary.health.HitRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * One enemy of the pack. What it is comes from its {@link EnemyType}; what it decides comes from its {@link Brain}. This
 * class is its eyes, legs and hands. It uses none of Minecraft's goals.
 */
public class ArcanaEnemy extends Monster implements HerdMember {

    /** The attack it is busy with, as its place in the type's list plus one; 0 = none. The client animates from it. */
    private static final EntityDataAccessor<Integer> ATTACK =
            SynchedEntityData.defineId(ArcanaEnemy.class, EntityDataSerializers.INT);

    /** It fights for the players. */
    private static final EntityDataAccessor<Boolean> FRIEND =
            SynchedEntityData.defineId(ArcanaEnemy.class, EntityDataSerializers.BOOLEAN);

    /** Whom a Longshot aims at, as an entity id plus one; 0 = nobody. The client draws the line to them. */
    private static final EntityDataAccessor<Integer> AIMED_AT =
            SynchedEntityData.defineId(ArcanaEnemy.class, EntityDataSerializers.INT);

    /** Which of a guardian's shields are up, one bit each. The client draws them. */
    private static final EntityDataAccessor<Integer> SHIELDS =
            SynchedEntityData.defineId(ArcanaEnemy.class, EntityDataSerializers.INT);

    /** Shots to this top part of the body hit the head. */
    private static final double HEAD_PART = 0.24;
    /** It walks around walls it did not see, so it plans paths a little past what it sees. */
    private static final int REPATH_TICKS = 10;
    /** How many candidates one look around checks for a clear line, at most. */
    private static final int MAX_LOOKS = 4;
    private static final int WET_EVERY = 10;
    /** A Scorchskull drops a flame this often, if there is a place for one, and burns whoever it touches for so long. */
    private static final int FLAME_EVERY = 10;
    private static final float TOUCH_BURNS = 2.0f;
    private static final int WANDER_CHANCE = 100;
    private static final double WANDER_SPEED = 0.6;
    /** Nothing here is hurt by falling, so it drops further after a target than Minecraft's mobs do. */
    private static final int MAX_DROP = 10;

    /** A friend with nothing to do stays this close to a player, and turns up beside them when it is lost. */
    private static final double FRIEND_NEAR = 5.0;
    private static final double FRIEND_LOST = 24.0;

    private static final int LUNGE_TICKS = 12;
    private static final double LUNGE_PER_BLOCK = 0.21;
    private static final double LUNGE_MIN = 0.35;
    private static final double LUNGE_MAX = 1.15;
    private static final double LUNGE_UP = 0.36;
    private static final double AIR_DRAG = 0.95;

    /** How far a bomb still rolls after it lands. */
    private static final double BOMB_ROLL = 1.3;

    /** A hit Rimeskull sends out this many shards, this often at most. */
    private static final int RING = 12;
    private static final int RING_EVERY = 4;
    /** How quickly a Longshot brings its rifle to bear on someone who moves, per tick. */
    private static final double AIM_TURN = 0.3;
    /** And how slowly a Treadhulk's gun comes round: someone who keeps running stays ahead of it. */
    private static final double TURRET_TURN = 0.08;

    /** A Frost Adept freezes what is this close, this often. */
    private static final int FROST_REACH = 4;
    private static final int FROST_EVERY = 10;

    private static final int STAFF_LOOK_EVERY = 10;
    /** Once its staff is kicked out of its hand it takes this long to pick one up again. */
    private static final int STAFF_LOST_TICKS = 60;

    private static final DustParticleOptions LASER = new DustParticleOptions(0xFF2A20, 0.35f);

    private final EnemyType kind;
    private final SplittableRandom dice;
    private final Brain mind;

    /** Null for all but the worms. */
    private final Burrowing burrowing;
    /** Null for all but the guardians. */
    private final Guarding guarding;
    /** Client: the way a worm has come. */
    private final Trail trail = new Trail();

    /** Ticks a friend still has, 0 = no end. */
    private int friendFor;
    /** Ticks a charm still holds, 0 = it isn't charmed. */
    private int charmedFor;
    private int layer;
    private LivingEntity prey;
    private Vec3 lastSeen;
    /** Where whoever hurt it last stood. */
    private Vec3 hurtFrom;
    /** Someone hurt it since the last tick. */
    private boolean wasHurt;
    private int repathIn;
    /** The lunge it is in the air with, and the ticks that can still hurt. */
    private Attack lunge;
    private int lungeLeft;
    /** Ticks left of the attack it fires a staff in: the staff itself knows how often it can. */
    private int staffTicks;
    private CompoundTag was;
    private int changedFor;
    /** The layer the staff of one that brings its own is from. */
    private static final int OWN_STAFF = 3;
    private boolean hadStaff;
    private int noStaffFor;
    private int nextRing;
    /** Where a Longshot aims, a little behind who it aims at; null while it doesn't. */
    private Vec3 aim;
    /** Client: when the running attack started, in this entity's ticks. */
    private int attackStart;

    public ArcanaEnemy(EntityType<? extends ArcanaEnemy> type, Level level, EnemyType kind) {
        super(type, level);
        this.kind = kind;
        this.dice = new SplittableRandom(random.nextLong());
        this.mind = new Brain(kind.stats(), dice);
        this.xpReward = 0;
        if (airborne()) {
            this.moveControl = new FlyControl(this);
            this.navigation = new AirNavigation(this, level);
            setNoGravity(true);
        }
        burrowing = kind.burrow() == null ? null : new Burrowing(this, kind.burrow(), dice);
        if (burrowing != null) {
            noPhysics = true;
            setNoGravity(true);
        }
        guarding = kind.guards() ? new Guarding(this, dice) : null;
        getNavigation().setCanFloat(true);
        if (kind.stats().wetDamagePerSec() > 0.0) {
            setPathfindingMalus(PathType.WATER, -1.0f);
            setPathfindingMalus(PathType.WATER_BORDER, 16.0f);
        }
        if (kind.herd() == Herd.FRIENDS) {
            befriend(0);
        }
        if (type.fireImmune()) {
            setPathfindingMalus(PathType.FIRE, 0.0f);
            setPathfindingMalus(PathType.FIRE_IN_NEIGHBOR, 0.0f);
            setPathfindingMalus(PathType.LAVA, 8.0f);
        }
    }

    /** Whether it moves through the air: on wings all the time, with a jetpack only on its way somewhere. */
    private boolean airborne() {
        return kind.flies() || kind.jets();
    }

    public EnemyType kind() {
        return kind;
    }

    /**
     * Gives it the health its kind has in this layer of the descent ({@link Depth}), and fills it up. For whoever puts an
     * enemy into a layer; one that never hears of a layer is one of the first. What it calls or bears later is of the same layer.
     *
     * @param layer 0 for the first
     */
    public void fromLayer(int layer) {
        this.layer = layer;
        AttributeInstance full = getAttribute(Attributes.MAX_HEALTH);
        full.setBaseValue(Depth.health(kind, layer));
        setHealth(getMaxHealth());
    }

    /**
     * What each point of damage and healing is divided by, see {@link Toughness}. Whoever is on the players' side for good
     * gets nothing from the host's setting; someone charmed for a while does, or that would be the way to kill them.
     */
    public double toughness() {
        boolean ally = isFriend() && charmedFor == 0;
        return level() instanceof ServerLevel level ? Toughness.divisor(getAttributeBaseValue(Attributes.MAX_HEALTH), getMaxHealth(),
                ally ? 1.0 : Toughness.times(EnemyHealth.get(level.getServer(), Toughness.Whose.of(kind)))) : 1.0;
    }

    @Override
    public void heal(float amount) {
        super.heal((float) (amount / toughness()));
    }

    /** For a guardian: it isn't there yet, only the light it comes out of. */
    public void arrive() {
        guarding.arrive();
    }

    public boolean isArriving() {
        return guarding != null && guarding.isArriving();
    }

    /** Which of its shields are up, one bit each, the outer one first. Known on the client too. */
    public int shieldsUp() {
        return entityData.get(SHIELDS);
    }

    /** The layer of the descent it comes from, 0 for the first. */
    public int layer() {
        return layer;
    }

    @Override
    public Herd herd() {
        return isFriend() ? Herd.FRIENDS : kind.herd();
    }

    /** Known on the client too. */
    public boolean isFriend() {
        return entityData.get(FRIEND);
    }

    /** From now on it fights for the players and leaves no gold. @param ticks how long it stays, 0 = no end */
    public void befriend(int ticks) {
        entityData.set(FRIEND, true);
        friendFor = ticks;
    }

    /** It fights for the players for a while, then against them again. Unlike a friend it stays its own master. */
    public void charm(int ticks) {
        if (isFriend() && charmedFor == 0) {
            return; // a friend already
        }
        entityData.set(FRIEND, true);
        charmedFor = ticks;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("friend_for", isFriend() && charmedFor == 0 ? friendFor : -1);
        output.putInt("charmed_for", charmedFor);
        output.putInt("layer", layer);
        if (was != null) {
            output.store("was", CompoundTag.CODEC, was);
            output.putInt("changed_for", changedFor);
        }
        if (guarding != null) {
            guarding.save(output);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        layer = input.getIntOr("layer", 0); // its health is saved with it
        if (guarding != null) {
            guarding.load(input);
        }
        input.read("was", CompoundTag.CODEC).ifPresent(who -> wasOnce(who, input.getIntOr("changed_for", 1)));
        int ticks = input.getIntOr("friend_for", -1);
        if (ticks >= 0) {
            befriend(ticks);
        }
        int charm = input.getIntOr("charmed_for", 0);
        if (charm > 0) {
            charm(charm);
        }
    }

    /** It is only what someone has been turned into ({@link Polymorph}): this one, for so many more ticks. */
    public void wasOnce(CompoundTag who, int ticks) {
        was = who;
        changedFor = ticks;
    }

    public boolean isChanged() {
        return was != null;
    }

    /** What it is doing, for tests and the command. */
    public Brain.State mindState() {
        return mind.state();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        super.defineSynchedData(entityData);
        entityData.define(ATTACK, 0);
        entityData.define(FRIEND, false);
        entityData.define(AIMED_AT, 0);
        entityData.define(SHIELDS, 0);
    }

    // ------------------------------------------------------------------------------------------------------- behaviour

    @Override
    protected void customServerAiStep(ServerLevel level) {
        if (was != null && --changedFor <= 0) {
            Polymorph.back(level, this, was);
            return;
        }
        if (burrowing != null) {
            burrowing.tick(level);
            return;
        }
        if (guarding != null) {
            boolean here = guarding.tick(level);
            entityData.set(SHIELDS, here ? guarding.shieldsUp() : 0);
            if (!here) {
                return;
            }
        }
        if (isInWater() || isInLava()) {
            getJumpControl().jump();
        }
        if (prey != null && !(kind.mends() ? canMend(prey) : fair(prey))) {
            prey = null;
        }
        boolean clear = mind.willLook() && lookAround(level);
        Brain.Senses senses = prey == null ? new Brain.Senses(false, 0.0, 0.0, false, wasHurt) : sense(clear);
        wasHurt = false;
        if (clear) {
            lastSeen = prey.position();
        }

        Brain.Action action = mind.tick(senses);
        if (action.noticed()) {
            playSound(EnemySounds.notice(kind), getSoundVolume(), getVoicePitch());
        }
        if (action.windup() != null) {
            entityData.set(ATTACK, kind.stats().attacks().indexOf(action.windup()) + 1);
            windUp(action.windup());
        } else if (action.state() != Brain.State.ATTACK) {
            entityData.set(ATTACK, 0);
        }
        if (action.strike() != null) {
            strike(level, action.strike(), action.inReach());
        }
        takeAim(action.state());
        flyAtPrey(level);
        handleStaff(level);
        go(kind.helpless() && action.move() != Brain.Move.WANDER ? Brain.Move.AWAY : action.move());
        if (prey != null && action.state() != Brain.State.IDLE && action.state() != Brain.State.FLEE) {
            getLookControl().setLookAt(prey, 40.0f, 60.0f);
            if (action.state() == Brain.State.ATTACK) {
                faceAim();
            }
        }
        if (action.state() == Brain.State.IDLE) {
            prey = null;
        }
        // Minecraft and the other mods take a target for someone it means to hurt.
        setTarget(kind.mends() ? null : prey);
        setAggressive(action.state() == Brain.State.CHASE || action.state() == Brain.State.ATTACK);
    }

    private Brain.Senses sense(boolean clear) {
        Vec3 to = middle(prey).subtract(middle(this));
        double slope = Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        return new Brain.Senses(true, to.length(), slope, clear, wasHurt);
    }

    /**
     * Looks for the nearest target it can see. Returns whether it sees the one it ends up with; without a better one it
     * stays with the one it had.
     */
    private boolean lookAround(ServerLevel level) {
        double range = kind.stats().sightRange();
        List<LivingEntity> near = new ArrayList<>();
        if (prey instanceof Player player && PlayerShape.isChanged(player) && !hunts(level, player)) {
            prey = null; // whoever it was after is gone, and there is a sheep
        }
        if (kind.mends()) {
            near.addAll(level.getEntitiesOfClass(ArcanaEnemy.class, getBoundingBox().inflate(range, 8.0, range), this::canMend));
        }
        for (Player player : level.players()) {
            if (!kind.mends() && hunts(level, player) && distanceToSqr(player) <= range * range) {
                near.add(player);
            }
        }
        int mood = EnemyHooks.mood(level);
        for (Herd other : Herd.values()) {
            if (!kind.mends() && herd().attacks(other, mood)) {
                near.addAll(level.getEntitiesOfClass(ArcanaEnemy.class, getBoundingBox().inflate(range, 8.0, range),
                        e -> e.herd() == other && fair(e)));
            }
        }
        // Someone who hurt it, and whom it would not go for by itself.
        if (prey != null && !near.contains(prey)) {
            near.add(prey);
        }
        near.sort(Comparator.comparingDouble(this::distanceToSqr));
        for (LivingEntity candidate : near.subList(0, Math.min(MAX_LOOKS, near.size()))) {
            Vec3 to = middle(candidate).subtract(middle(this));
            double slope = Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
            if (kind.stats().canSee(to.length(), slope, true) && hasLineOfSight(candidate)) {
                prey = candidate;
                return true;
            }
        }
        return false;
    }

    /** Whether it goes for this one by itself. */
    boolean hunts(ServerLevel level, LivingEntity other) {
        if (!fair(other)) {
            return false;
        }
        if (other instanceof Player player) {
            EnemyType shape = PlayerShape.of(player);
            if (shape != null && !herd().attacks(shape.herd(), EnemyHooks.mood(level))) {
                return false; // raiders don't care for sheep, whoever it is
            }
            return !isFriend() && !kind.helpless() && !EnemyHooks.isTame(level, herd());
        }
        return other instanceof ArcanaEnemy enemy && herd().attacks(enemy.herd(), EnemyHooks.mood(level));
    }

    /** Client: where the parts of a worm's body are, behind a head at {@code head}. */
    public Vec3[] bodyBehind(Vec3 head, Vec3 back) {
        return trail.parts(head, back, Burrow.PARTS, kind.burrow().spacing());
    }

    /** Whether it may go for someone at all: alive, here, and not in Creative or Spectator. */
    boolean fair(LivingEntity other) {
        return other.isAlive() && !other.isRemoved() && other.level() == level() && other.canBeSeenAsEnemy() && !EnemyHooks.isAway(other)
                && !(isFriend() && other instanceof Player);
    }

    /** Whether a Mender has work with this one. */
    private boolean canMend(LivingEntity other) {
        return other != this && other instanceof ArcanaEnemy friend && kind.mends(friend.herd()) && fair(friend)
                && friend.getHealth() < friend.getMaxHealth();
    }

    private void go(Brain.Move move) {
        repathIn = Math.max(0, repathIn - 1);
        if (lunge != null || kind.rooted() || isRushing()) {
            getNavigation().stop();
            return;
        }
        switch (move) {
            case STAY -> getNavigation().stop();
            case WANDER -> {
                if (isFriend() && charmedFor == 0 && followPlayer()) {
                    return;
                }
                if (getNavigation().isDone() && dice.nextInt(WANDER_CHANCE) == 0) {
                    walk(airborne() ? airNearby(Vec3.ZERO) : DefaultRandomPos.getPos(this, 6, 3), WANDER_SPEED);
                }
            }
            case TOWARD -> {
                if (prey != null && (repathIn == 0 || getNavigation().isDone() && repathIn < REPATH_TICKS / 2)) {
                    if (airborne()) {
                        walk(prey.getEyePosition(), 1.0);
                    } else {
                        getNavigation().moveTo(prey, 1.0);
                    }
                    repathIn = REPATH_TICKS + dice.nextInt(5);
                }
            }
            case LAST_SEEN -> {
                if (lastSeen != null && repathIn == 0) {
                    walk(lastSeen, 1.0);
                    repathIn = REPATH_TICKS * 2;
                }
            }
            case AWAY -> {
                Vec3 danger = kind.mends() ? hurtFrom : prey != null ? prey.position() : lastSeen;
                if (danger != null && getNavigation().isDone() && repathIn == 0) {
                    walk(airborne() ? airNearby(position().subtract(danger).normalize().scale(8.0))
                            : DefaultRandomPos.getPosAway(this, 12, 5, danger), 1.0);
                    repathIn = REPATH_TICKS / 2;
                }
            }
        }
    }

    /** Goes after the nearest player if they are not close. Returns false if there is nothing to follow. */
    private boolean followPlayer() {
        Player player = level().getNearestPlayer(this, -1.0);
        if (player == null || player.isSpectator() || distanceToSqr(player) <= FRIEND_NEAR * FRIEND_NEAR) {
            return false;
        }
        if (distanceToSqr(player) > FRIEND_LOST * FRIEND_LOST) {
            snapTo(player.position().add(0.0, kind.flies() ? 1.0 : 0.0, 0.0), getYRot(), 0.0f);
            getNavigation().stop();
        } else if (repathIn == 0) {
            walk(kind.flies() ? player.getEyePosition() : player.position(), 1.0);
            repathIn = REPATH_TICKS;
        }
        return true;
    }

    /** A friend is told from an enemy by its sparkle, and it goes when its time is up. */
    private void befriended() {
        if (level() instanceof ServerLevel level) {
            if (charmedFor > 0) {
                if (--charmedFor == 0) {
                    entityData.set(FRIEND, false);
                }
            } else if (friendFor > 0 && --friendFor == 0) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 8, 0.2, 0.2, 0.2, 0.02);
                discard();
            }
        } else if (tickCount % 8 == 0) {
            level().addParticle(ParticleTypes.HAPPY_VILLAGER, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0.0, 0.0, 0.0);
        }
    }

    /** A free spot in the air around {@code off} from here and not far above the ground, or null if it found none. */
    private Vec3 airNearby(Vec3 off) {
        for (int tries = 0; tries < 6; tries++) {
            BlockPos at = BlockPos.containing(position().add(off).add(dice.nextDouble(-5.0, 5.0), dice.nextDouble(-2.0, 3.0),
                    dice.nextDouble(-5.0, 5.0)));
            for (int down = 0; down < 4 && level().isEmptyBlock(at.below(2)); down++) {
                at = at.below();
            }
            if (level().isEmptyBlock(at)) {
                return Vec3.atCenterOf(at);
            }
        }
        return null;
    }

    /** A Wroth Keeper on its straight way to someone. */
    boolean isRushing() {
        return guarding != null && guarding.isRushing();
    }

    boolean isLunging() {
        return lunge != null;
    }

    /** Flyers glide on their own speed; {@link FlyControl} sets it. A dead one drops. */
    @Override
    public void travel(Vec3 input) {
        if (burrowing != null) {
            // Dead, it stays where it died: nothing holds up what passes through the ground.
            if (!isDeadOrDying()) {
                move(MoverType.SELF, getDeltaMovement());
            }
            return;
        }
        if (!airborne() || isDeadOrDying()) {
            setNoGravity(false);
            super.travel(input);
            return;
        }
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(AIR_DRAG));
    }

    private void walk(Vec3 to, double speed) {
        if (to != null) {
            getNavigation().moveTo(to.x, to.y, to.z, speed);
        }
    }

    /** Turns its whole body to the target, so that hands and muzzles point where the attack goes. */
    private void faceAim() {
        Vec3 to = prey.position().subtract(position());
        float yaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0f;
        float turned = Mth.approachDegrees(getYRot(), yaw, 30.0f);
        setYRot(turned);
        yBodyRot = turned;
    }

    // --------------------------------------------------------------------------------------------------------- attacks

    private void windUp(Attack attack) {
        if (attack.kind() == Attack.Kind.SHOOT && attack.shot().rolls()) {
            playSound(SoundEvents.TNT_PRIMED, 0.6f, 1.4f);
        } else if (attack.shot() == EnemyShot.PELLET) {
            playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 0.8f, 0.7f);
        }
    }

    private void strike(ServerLevel level, Attack attack, boolean inReach) {
        switch (attack.kind()) {
            case MELEE -> {
                if (prey != null && inReach && hasLineOfSight(prey)) {
                    blow(level, attack);
                }
                playSound(EnemySounds.blow(kind), 0.7f, getVoicePitch());
            }
            case LUNGE -> {
                Vec3 to = prey == null ? getLookAngle().scale(attack.maxRange()) : prey.position().subtract(position());
                double flat = Math.max(1.0e-3, to.horizontalDistance());
                double speed = Math.clamp(flat * LUNGE_PER_BLOCK, LUNGE_MIN, LUNGE_MAX);
                double up = kind.flies() ? Math.clamp((to.y + 0.8) / flat * speed, -0.6, 0.6)
                        : LUNGE_UP + Math.clamp(to.y * 0.12, 0.0, 0.25);
                setDeltaMovement(to.x / flat * speed, up, to.z / flat * speed);
                needsSync = true;
                lunge = attack;
                lungeLeft = LUNGE_TICKS;
                playSound(EnemySounds.blow(kind), 0.7f, getVoicePitch() * 1.2f);
            }
            case SHOOT -> {
                if (Staffs.get().canFire(getMainHandItem())) {
                    staffTicks = attack.holdTicks() - attack.windupTicks();
                    return;
                }
                if (kind.bringsStaff()) {
                    return; // it has nothing else
                }
                Vec3 from = muzzle(level);
                Vec3 at = prey == null ? from.add(getLookAngle().scale(8.0))
                        : attack.shot().rolls() ? beforeFeet(prey) : aim != null ? aim : middle(prey);
                int shots = attack.rollShots(dice);
                for (int i = 0; i < shots; i++) {
                    Shots.fire(this, attack.shot(), from, at);
                }
                if (attack.shot() == EnemyShot.FLAME && tickCount % 6 >= 3) {
                    return; // a roar, not a rattle
                }
                playSound(EnemySounds.fire(attack.shot()), attack.shot() == EnemyShot.FLAME ? 0.4f : 0.9f, EnemySounds.firePitch(attack.shot(), random.nextFloat()));
                if (attack.shot() == EnemyShot.PELLET || attack.shot() == EnemyShot.RIFLE_ROUND) {
                    level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 8, 0.06, 0.06, 0.06, 0.03);
                    level.sendParticles(ParticleTypes.FLAME, from.x, from.y, from.z, 3, 0.03, 0.03, 0.03, 0.02);
                }
            }
        }
    }

    private void takeAim(Brain.State state) {
        if (kind != EnemyType.LONGSHOT && kind != EnemyType.TREADHULK) {
            return;
        }
        boolean aiming = prey != null && state == Brain.State.ATTACK;
        if (kind == EnemyType.LONGSHOT) {
            entityData.set(AIMED_AT, aiming ? prey.getId() + 1 : 0);
        }
        follow(aiming ? prey : null);
    }

    /** Both sides work the point out the same way, so that the line shows where the shot will go. */
    private void follow(LivingEntity target) {
        aim = target == null ? null : aim == null ? middle(target) : aim.lerp(middle(target), kind == EnemyType.TREADHULK ? TURRET_TURN : AIM_TURN);
    }

    /** Hit, it bursts into splinters all around. */
    private void shatter() {
        if (tickCount < nextRing) {
            return;
        }
        nextRing = tickCount + RING_EVERY;
        Vec3 from = middle(this);
        for (int i = 0; i < RING; i++) {
            double turn = i * Math.PI * 2 / RING;
            Shots.fire(this, EnemyShot.ICE_SHARD, from, from.add(Math.cos(turn) * 8.0, 0.0, Math.sin(turn) * 8.0));
        }
    }

    /** Picks up a staff it walks over, and keeps firing the one it holds while it is at it. */
    private void handleStaff(ServerLevel level) {
        if (!kind.bringsStaff() && (!kind.takesStaffs() || isFriend())) {
            return;
        }
        if (kind.bringsStaff() && !Staffs.get().isStaff(getMainHandItem())) {
            ItemStack own = hadStaff ? ItemStack.EMPTY : Staffs.get().found(random.nextLong(), OWN_STAFF);
            if (own.isEmpty()) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY(0.5), getZ(), 8, 0.2, 0.2, 0.2, 0.02);
                discard();
                return;
            }
            setItemSlot(EquipmentSlot.MAINHAND, own);
        }
        boolean has = Staffs.get().isStaff(getMainHandItem());
        if (hadStaff && !has) {
            noStaffFor = STAFF_LOST_TICKS;
        }
        hadStaff = has;
        noStaffFor = Math.max(0, noStaffFor - 1);
        if (has && staffTicks > 0) {
            staffTicks--;
            if (prey != null) {
                Staffs.get().fire(this, getMainHandItem(), muzzle(level), middle(prey));
            }
        } else if (!has) {
            staffTicks = 0;
            if (noStaffFor == 0 && tickCount % STAFF_LOOK_EVERY == 0 && getMainHandItem().isEmpty()
                    && level.getGameRules().get(GameRules.MOB_GRIEFING)) {
                pickUpStaff(level);
            }
        }
    }

    private void pickUpStaff(ServerLevel level) {
        AABB reach = getBoundingBox().inflate(0.4, 0.2, 0.4);
        ItemStack staff = ItemStack.EMPTY;
        for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, reach,
                e -> e.isAlive() && !e.hasPickUpDelay() && Staffs.get().isStaff(e.getItem()))) {
            staff = lying.getItem().copy();
            take(lying, 1);
            lying.discard();
            break;
        }
        if (staff.isEmpty()) {
            staff = EnemyHooks.takeStaff(level, reach);
        }
        if (!staff.isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, staff);
            playSound(SoundEvents.ITEM_PICKUP, 0.6f, 0.7f);
        }
    }

    /** It touches its prey, and whoever is made of fire sets it alight. */
    private void blow(ServerLevel level, Attack attack) {
        if (prey.hurtServer(level, EnemyDamage.blow(level, this), (float) attack.rollDamage(dice))
                && kind == EnemyType.SCORCHSKULL) {
            prey.igniteForSeconds(TOUCH_BURNS);
        }
    }

    /** While it leaps, the first touch hurts. */
    private void flyAtPrey(ServerLevel level) {
        if (lunge == null) {
            return;
        }
        if (prey != null && getBoundingBox().inflate(0.2).intersects(prey.getBoundingBox())) {
            blow(level, lunge);
            lunge = null;
        } else if (--lungeLeft <= 0 || lungeLeft < LUNGE_TICKS - 3 && onGround()) {
            lunge = null;
        }
    }

    /** Where its shots leave it: in front of its right hand, or at its eye if a block is in the way. */
    private Vec3 muzzle(ServerLevel level) {
        double yaw = Math.toRadians(getYRot());
        Vec3 ahead = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        Vec3 right = new Vec3(-ahead.z, 0.0, ahead.x);
        Vec3 eye = getEyePosition();
        if (kind.flies() || kind.rooted() || kind == EnemyType.TREADHULK) {
            return eye;
        }
        Vec3 hand = eye.add(0.0, -getBbHeight() * 0.14, 0.0).add(ahead.scale(getBbWidth() * 0.5 + 0.35))
                .add(right.scale(getBbWidth() * 0.45));
        HitResult wall = level.clip(new ClipContext(eye, hand, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return wall.getType() == HitResult.Type.MISS ? hand : eye;
    }

    /** Where to throw a bomb so that it rolls up to the target: on the ground, a bit short. */
    private Vec3 beforeFeet(LivingEntity target) {
        Vec3 back = position().subtract(target.position());
        double flat = back.horizontalDistance();
        double shorter = Math.min(BOMB_ROLL, flat * 0.4) / Math.max(1.0e-3, flat);
        return target.position().add(back.x * shorter, 0.1, back.z * shorter);
    }

    private static Vec3 middle(LivingEntity entity) {
        return entity.getBoundingBox().getCenter();
    }

    // ---------------------------------------------------------------------------------------------------------- damage

    /** Every hit counts in our points, whoever deals it, and then its own resistances. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (isArriving() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        boolean ours = HitRules.onOurScale(source);
        double points = ours ? amount : PlayerRules.fromVanilla(amount);
        Vec3 at = HitRules.hitPoint(source);
        boolean head = at != null && at.y >= getY() + getBbHeight() * (1.0 - HEAD_PART);
        float taken = (float) kind.stats().damageTaken(HitRules.typeOf(source), points, head);
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            taken /= (float) toughness();
        }
        if (amount > 0.0f && taken <= 0.0f) {
            return false;
        }
        float before = getHealth();
        if (!super.hurtServer(level, source, taken)) {
            return false;
        }
        // After super, so that if this killed it, its own burst doesn't take the small ones along.
        if (Brood.splits(kind, before, getHealth())) {
            Hatchlings.litter(level, this);
        }
        if (source.getEntity() != this) {
            Hatchlings.callHelp(level, this, before);
        }
        if (kind == EnemyType.RIMESKULL && source.getEntity() != null && source.getEntity() != this) {
            shatter();
        }
        bleed(level, at, head && kind.stats().headMultiplier() > 1.0);
        if (source.getEntity() instanceof LivingEntity attacker && attacker != this) {
            wasHurt = true;
            lastSeen = hurtFrom = attacker.position();
            boolean outsider = !(attacker instanceof HerdMember other) || other.herd() != herd();
            if (outsider && burrowing != null && fair(attacker)) {
                burrowing.provoke(attacker);
            }
            if (outsider && !kind.mends() && fair(attacker) && (prey == null || !(prey instanceof Player))) {
                prey = attacker;
            }
        }
        return true;
    }

    private void bleed(ServerLevel level, Vec3 at, boolean critical) {
        Vec3 from = at != null ? at : middle(this);
        level.sendParticles(new DustParticleOptions(EnemySounds.blood(kind), 0.9f), from.x, from.y, from.z,
                critical ? 24 : 8, 0.15, 0.15, 0.15, 0.1);
        if (critical) {
            level.sendParticles(ParticleTypes.CRIT, from.x, from.y, from.z, 14, 0.15, 0.15, 0.15, 0.35);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (isFriend() && isAlive()) {
            befriended();
        }
        if (kind == EnemyType.SCORCHSKULL && isAlive()) {
            smoulder();
        }
        if (kind == EnemyType.WRIGHTLING && level().isClientSide() && isAlive() && random.nextInt(3) == 0) {
            level().addParticle(ParticleTypes.ELECTRIC_SPARK, getRandomX(0.6), getY() + 0.2, getRandomZ(0.6), 0.0, -0.05, 0.0);
        }
        if (kind == EnemyType.FROST_ADEPT && isAlive() && tickCount % FROST_EVERY == 0) {
            freezeAround();
        }
        if (burrowing != null && level().isClientSide()) {
            trail.add(getBoundingBox().getCenter());
        }
        if (level().isClientSide() && isAlive()) {
            showGear();
        }
        double wet = kind.stats().wetDamagePerSec();
        if (wet > 0.0 && level() instanceof ServerLevel level && isAlive() && tickCount % WET_EVERY == 0
                && isInWaterOrRain()) {
            hurtServer(level, EnemyDamage.wet(level), (float) (wet * WET_EVERY / 20.0));
            level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + getBbHeight() * 0.6, getZ(), 6, 0.3, 0.4, 0.3, 0.02);
            playSound(SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.3f);
        }
    }

    @Override
    public void die(DamageSource source) {
        boolean first = !dead;
        super.die(source);
        if (first && guarding != null && level() instanceof ServerLevel level) {
            Guardians.DEFEATED.invoker().onDefeated(level, this, kind == EnemyType.WROTH_KEEPER, middle(this));
        }
        if (first && kind == EnemyType.BROOD_BLOAT && level() instanceof ServerLevel level) {
            Shots.burst(level, this, EnemyShot.ACID_BURST, middle(this));
        }
    }

    /** Client: a jetpack's flame, and the line along which a Longshot aims. */
    private void showGear() {
        if (kind.jets() && !onGround() && !isNoAi()) {
            double yaw = Math.toRadians(yBodyRot);
            double x = getX() + Math.sin(yaw) * 0.32;
            double z = getZ() - Math.cos(yaw) * 0.32;
            level().addParticle(ParticleTypes.FLAME, x, getY() + 0.65, z, 0.0, -0.12, 0.0);
            if (tickCount % 2 == 0) {
                level().addParticle(ParticleTypes.SMOKE, x, getY() + 0.5, z, 0.0, -0.08, 0.0);
            }
        }
        if (kind != EnemyType.LONGSHOT) {
            return;
        }
        follow(entityData.get(AIMED_AT) > 0 && level().getEntity(entityData.get(AIMED_AT) - 1) instanceof LivingEntity target
                ? target : null);
        Attack busy = attack();
        if (aim != null && busy != null && busy.kind() == Attack.Kind.SHOOT && attackAge(0) < busy.windupTicks()
                && getMainHandItem().isEmpty()) {
            Vec3 from = getEyePosition().add(0.0, -0.25, 0.0);
            Vec3 along = aim.subtract(from).normalize();
            Vec3 end = level().clip(new ClipContext(from, from.add(along.scale(busy.maxRange())), ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this)).getLocation();
            double length = end.distanceTo(from);
            for (double d = 0.8 + random.nextDouble(); d < length; d += 0.8) {
                Vec3 at = from.add(along.scale(d));
                level().addParticle(LASER, at.x, at.y, at.z, 0.0, 0.0, 0.0);
            }
        }
    }

    /** Flames lick around a Scorchskull, and some stay behind. */
    private void smoulder() {
        if (level() instanceof ServerLevel level) {
            if (tickCount % FLAME_EVERY == 0 && level.getGameRules().get(GameRules.MOB_GRIEFING)) {
                BlockPos at = blockPosition().offset(dice.nextInt(-1, 2), dice.nextInt(-1, 1), dice.nextInt(-1, 2));
                if (level.getBlockState(at).isAir()) {
                    BlockState flame = BaseFireBlock.getState(level, at);
                    if (flame.canSurvive(level, at)) {
                        level.setBlockAndUpdate(at, flame);
                    }
                }
            }
            return;
        }
        for (int i = 0; i < 2; i++) {
            level().addParticle(i == 0 ? ParticleTypes.FLAME : ParticleTypes.SMOKE, getRandomX(0.6),
                    getY() + getBbHeight() * (0.4 + 0.7 * random.nextDouble()), getRandomZ(0.6), 0.0, 0.03, 0.0);
        }
    }

    /** Around a Frost Adept water turns to ice and lava to stone, and fires go out. */
    private void freezeAround() {
        if (!(level() instanceof ServerLevel level)) {
            for (int i = 0; i < 4; i++) {
                level().addParticle(ParticleTypes.SNOWFLAKE, getRandomX(1.5), getRandomY(), getRandomZ(1.5), 0.0, -0.02, 0.0);
            }
            return;
        }
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
            return;
        }
        BlockPos here = blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(here.offset(-FROST_REACH, -FROST_REACH, -FROST_REACH),
                here.offset(FROST_REACH, FROST_REACH, FROST_REACH))) {
            if (at.distSqr(here) > FROST_REACH * FROST_REACH) {
                continue;
            }
            BlockState state = level.getBlockState(at);
            if (state.is(Blocks.WATER)) {
                level.setBlockAndUpdate(at, state.getFluidState().isSource() ? Blocks.ICE.defaultBlockState()
                        : Blocks.AIR.defaultBlockState());
            } else if (state.is(Blocks.LAVA)) {
                level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            } else if (state.getBlock() instanceof BaseFireBlock) {
                level.removeBlock(at, false);
            } else {
                BlockState frozen = Frost.freeze(state, dice.nextDouble());
                if (frozen != null) {
                    level.setBlockAndUpdate(at, frozen);
                }
            }
        }
    }

    /** On every difficulty: in a peaceful world Minecraft lets no mob go for a player, and homing shots would lose their way. */
    @Override
    protected LivingEntity asValidTarget(LivingEntity target) {
        return target != null && target.canBeSeenAsEnemy() ? target : null;
    }

    @Override
    public boolean isPushable() {
        return !kind.rooted() && super.isPushable();
    }

    @Override
    public int getMaxFallDistance() {
        return MAX_DROP;
    }

    /** It leaves nothing Minecraft-like behind: no experience, no loot table (its type has none). */
    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    /** Every kill pays, whoever made it. */
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
        if (kind.bringsStaff()) {
            dropStaff(level);
        }
        if (isFriend() && charmedFor == 0 || kind.summoned()) {
            return;
        }
        boolean trick = GoldHooks.isTrick(source);
        GoldNugget.drop(level, middle(this), GoldRules.worth(getAttributeBaseValue(Attributes.MAX_HEALTH))
                * Gold.hooks().killFactor(level, trick), Gold.hooks().bloodMoney(level, trick));
        dropStaff(level);
    }

    /** Its staff is anyone's again. */
    private void dropStaff(ServerLevel level) {
        ItemStack held = getMainHandItem();
        if (!held.isEmpty()) {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            spawnAtLocation(level, held);
        }
    }

    /** Nothing here spawns by itself, so nothing may vanish by itself either. */
    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    // ---------------------------------------------------------------------------------------------------- what is seen

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (ATTACK.equals(accessor)) {
            attackStart = tickCount;
        }
    }

    /** The attack it is busy with, or null. Known on the client too. */
    public Attack attack() {
        int i = entityData.get(ATTACK);
        List<Attack> attacks = kind.stats().attacks();
        return i > 0 && i <= attacks.size() ? attacks.get(i - 1) : null;
    }

    /** Ticks since that attack started, as far as the client knows. */
    public float attackAge(float partialTick) {
        return tickCount - attackStart + partialTick;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return EnemySounds.ambient(kind);
    }

    @Override
    public int getAmbientSoundInterval() {
        return 160;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return EnemySounds.hurt(kind);
    }

    @Override
    protected SoundEvent getDeathSound() {
        return EnemySounds.death(kind);
    }

    @Override
    public float getVoicePitch() {
        return EnemySounds.pitch(kind) * (0.9f + random.nextFloat() * 0.2f);
    }
}
