package dev.arcana.bestiary.gold;

import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.GoldRules;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Gold on the ground. Whoever walks over it first puts it into the purse everyone shares; if nobody does, it is gone after 15 seconds. */
public final class GoldNugget extends Entity implements ItemSupplier {

    private static final EntityDataAccessor<Integer> AMOUNT =
            SynchedEntityData.defineId(GoldNugget.class, EntityDataSerializers.INT);
    /** Blood money: it heals too. */
    private static final EntityDataAccessor<Boolean> BLOOD =
            SynchedEntityData.defineId(GoldNugget.class, EntityDataSerializers.BOOLEAN);
    /** It doesn't run out. */
    private static final EntityDataAccessor<Boolean> LASTS =
            SynchedEntityData.defineId(GoldNugget.class, EntityDataSerializers.BOOLEAN);
    /** It can be picked up only after this, so that you see it fall. */
    private static final int PICKUP_DELAY = 6;
    private static final double REACH = 0.45;
    private static final double GRAVITY = 0.04;
    /** Blinks for this long before it goes. */
    private static final int WARNING_TICKS = 60;
    private static final DustParticleOptions GLITTER = new DustParticleOptions(0xFFE27A, 0.5f);

    private int age;

    public GoldNugget(EntityType<? extends GoldNugget> type, Level level) {
        super(type, level);
    }

    /** Scatters an amount of gold around a spot. */
    public static void drop(ServerLevel level, Vec3 at, int amount) {
        drop(level, at, amount, false);
    }

    public static void drop(ServerLevel level, Vec3 at, int amount, boolean blood) {
        for (int size : GoldRules.nuggets(amount, blood)) {
            GoldNugget nugget = new GoldNugget(BestiaryEntities.GOLD, level);
            nugget.entityData.set(AMOUNT, size);
            nugget.entityData.set(BLOOD, blood);
            nugget.entityData.set(LASTS, Gold.hooks().lasts(level));
            nugget.setPos(at);
            nugget.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.24, 0.2 + level.getRandom().nextDouble() * 0.12,
                    (level.getRandom().nextDouble() - 0.5) * 0.24);
            level.addFreshEntity(nugget);
        }
    }

    public int amount() {
        return entityData.get(AMOUNT);
    }

    public boolean isBloodMoney() {
        return entityData.get(BLOOD);
    }

    /** Whether to draw it now: it blinks when it is about to vanish. */
    public boolean shown() {
        return entityData.get(LASTS) || age < GoldRules.LIFE_TICKS - WARNING_TICKS || age / 4 % 2 == 0;
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(BestiaryEntities.goldItem(amount(), isBloodMoney()));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder entityData) {
        entityData.define(AMOUNT, GoldRules.SMALLEST);
        entityData.define(BLOOD, false);
        entityData.define(LASTS, false);
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        Vec3 v = getDeltaMovement().add(0.0, -GRAVITY, 0.0);
        if (isInWater()) {
            v = v.scale(0.85);
        }
        setDeltaMovement(v);
        move(MoverType.SELF, v);
        v = getDeltaMovement();
        setDeltaMovement(v.multiply(onGround() ? 0.6 : 0.98, 0.98, onGround() ? 0.6 : 0.98));
        if (level() instanceof ServerLevel level) {
            if (age > GoldRules.LIFE_TICKS && !entityData.get(LASTS)) {
                discard();
                Gold.hooks().gone(level, this, null);
            } else if (age > PICKUP_DELAY) {
                Gold.hooks().lying(level, this);
                if (!isRemoved()) {
                    pickUp(level);
                }
            }
        } else if (random.nextInt(12) == 0) {
            level().addParticle(GLITTER, getRandomX(0.8), getRandomY(), getRandomZ(0.8), 0.0, 0.02, 0.0);
        }
    }

    private void pickUp(ServerLevel level) {
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(REACH),
                p -> p.isAlive() && !p.isSpectator())) {
            Gold.add(player, Gold.hooks().value(player, amount()));
            if (isBloodMoney()) {
                // One of our points is a hundredth of what every player starts with.
                double point = player.getAttributeBaseValue(Attributes.MAX_HEALTH) / 100.0;
                player.setHealth(player.getHealth() + (float) (GoldRules.bloodHeals(amount()) * point));
            }
            float pitch = amount() >= 1000 ? 0.7f : amount() > GoldRules.SMALLEST ? 1.0f : 1.4f;
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.35f,
                    pitch + random.nextFloat() * 0.2f);
            level.sendParticles(GLITTER, getX(), getY() + 0.2, getZ(), 6, 0.15, 0.15, 0.15, 0.05);
            discard();
            Gold.hooks().gone(level, this, player);
            return;
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        age = input.getIntOr("age", 0);
        entityData.set(BLOOD, input.getBooleanOr("blood", false));
        entityData.set(LASTS, input.getBooleanOr("lasts", false));
        entityData.set(AMOUNT, Math.max(GoldRules.SMALLEST, input.getIntOr("amount", GoldRules.SMALLEST)));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("age", age);
        output.putInt("amount", amount());
        output.putBoolean("blood", isBloodMoney());
        output.putBoolean("lasts", entityData.get(LASTS));
    }
}
