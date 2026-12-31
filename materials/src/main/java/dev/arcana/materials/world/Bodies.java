package dev.arcana.materials.world;

import dev.arcana.materials.compat.BestiaryHooks;
import dev.arcana.materials.flask.Flasks;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Contact;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.sim.Stains;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * What materials do to creatures that touch them: stains, burns, fire. Every creature gets a look four times a second,
 * spread over the ticks. Most looks end after reading the two or so blocks the creature stands in.
 */
final class Bodies {
    private static final int EVERY = 5;
    private static final double SECONDS = EVERY / 20.0;
    /** Hits come at every other look: twice a second. */
    private static final int HIT_EVERY = 2;
    /** Rock counts as touched from this far away. */
    private static final double TOUCH = 0.06;
    /** Creatures bigger than this many blocks on a side are only looked at up to there. */
    private static final int MOST_BLOCKS = 6;

    /** As in Minecraft's own fire. The bestiary makes it a quarter for players. */
    private static final double BURNS_SECONDS = 8.0;
    /** Minecraft hurts a burning creature whenever its burning time left can be divided by this. */
    private static final int BURN_BEAT = 20;
    private static final double MOVED = 0.05;
    /** How near a player has to be to gold dust, and the most blocks they take at one look. */
    private static final double GOLD_REACH = 0.4;
    private static final int MOST_GOLD = 8;
    /** How far from its middle a creature full of lightning charges what conducts: about what it touches. */
    private static final double CHARGED_REACH = 1.2;
    private static final boolean BESTIARY = FabricLoader.getInstance().isModLoaded("arcana_bestiary");

    private static final Material[] MATERIALS = Material.values();
    private static final Stain[] STAINS = Stain.values();
    /** Share of the body in each material. Server thread only. */
    private static final double[] SHARE = new double[MATERIALS.length];

    private Bodies() {
    }

    static void tick(ServerLevel level, LevelSim sim) {
        long now = level.getGameTime();
        // All of them first: who dies leaves gold behind, and the level's own list can't take that while it is being read.
        List<Entity> turn = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if ((now + e.getId()) % EVERY == 0 && (e instanceof LivingEntity || e instanceof ItemEntity)) {
                turn.add(e);
            }
        }
        for (Entity e : turn) {
            if (e.isRemoved() || e.level() != level) {
                continue; // because of one before it
            }
            if (e instanceof ItemEntity item) {
                Flasks.lying(level, item, EVERY);
            } else if (e instanceof LivingEntity creature && creature.isAlive() && !creature.isSpectator()) {
                look(level, sim, creature, (now + e.getId()) / EVERY % HIT_EVERY == 0);
                Powers.tick(level, creature, SECONDS);
                if (BESTIARY && creature instanceof ServerPlayer player && creature.isAlive()) {
                    pickUpGold(level, player);
                }
                if (BESTIARY && creature.isAlive() && BestiaryHooks.isCharged(creature)) {
                    Shocks.near(level, creature.getBoundingBox().getCenter(), CHARGED_REACH, Shocks.WEAK, creature);
                } else if (creature.isAlive()) {
                    sim.shocks().look(creature);
                }
            }
        }
    }

    /** Gold dust goes into the purse of whoever touches it. */
    private static void pickUpGold(ServerLevel level, ServerPlayer player) {
        int taken = 0;
        for (BlockPos pos : BlockPos.betweenClosed(player.getBoundingBox().inflate(GOLD_REACH))) {
            if (ModBlocks.of(level.getBlockState(pos)) == Material.GOLD) {
                Loose.put(level, pos, Material.AIR);
                if (++taken == MOST_GOLD) {
                    break;
                }
            }
        }
        if (taken > 0) {
            BestiaryHooks.gold(player, taken * Contact.GOLD_IN_A_BLOCK);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS,
                    0.3F, 0.7F + level.getRandom().nextFloat() * 0.3F);
        }
    }

    private static void look(ServerLevel level, LevelSim sim, LivingEntity creature, boolean hits) {
        boolean touches = measure(level, creature);
        Stains stains = StainEffects.of(creature);
        boolean stained = !stains.isClean();
        if (!touches && !stained) {
            return;
        }
        boolean wet = false;
        for (Stain s : STAINS) {
            double share = SHARE[s.from().id()];
            if (share >= Contact.LEAST) {
                stains.soak(s, share, SECONDS);
                wet = true;
            }
        }
        if (creature.isInWater()) {
            stains.soak(Stain.SOAKED, 1.0, SECONDS);
            wet = true;
        }
        if (!wet) {
            boolean moving = creature.getKnownMovement().horizontalDistance() > MOVED;
            double rate = creature instanceof Player ? creature.getAttributeValue(StainEffects.DRYING) : 1.0;
            stains.dry(SECONDS, moving, rate);
        }
        fire(level, sim, creature, stains);
        StainEffects.wear(creature, stains);
        if (hits) {
            hurt(level, creature, stains);
        }
        if (stains.has(Stain.TIPSY)) {
            StainEffects.sway(creature);
        }
        if (stains.any()) {
            drip(level, creature, stains);
        }
    }

    /** Fills {@link #SHARE}. Returns false if the creature touches no material at all. */
    private static boolean measure(ServerLevel level, LivingEntity creature) {
        AABB body = creature.getBoundingBox();
        AABB skin = body.inflate(TOUCH);
        boolean any = false;
        double volume = body.getXsize() * body.getYsize() * body.getZsize();
        int x0 = Mth.floor(skin.minX);
        int y0 = Mth.floor(skin.minY);
        int z0 = Mth.floor(skin.minZ);
        int x1 = Math.min(Mth.floor(skin.maxX), x0 + MOST_BLOCKS);
        int y1 = Math.min(Mth.floor(skin.maxY), y0 + MOST_BLOCKS);
        int z1 = Math.min(Mth.floor(skin.maxZ), z0 + MOST_BLOCKS);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int z = z0; z <= z1; z++) {
                for (int x = x0; x <= x1; x++) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (!ModBlocks.isMaterial(state)) {
                        continue;
                    }
                    if (!any) {
                        Arrays.fill(SHARE, 0.0);
                        any = true;
                    }
                    byte id = ModBlocks.materialId(state);
                    if (MATERIALS[id].kind() == Material.Kind.SOLID) {
                        SHARE[id] = 1.0; // touching it is enough
                    } else if (volume > 0) {
                        double high = Cells.amount(ModBlocks.cell(state)) / (double) Cells.FULL;
                        SHARE[id] += overlap(body.minX, body.maxX, x)
                                * Math.max(0.0, Math.min(body.maxY, y + high) - Math.max(body.minY, y))
                                * overlap(body.minZ, body.maxZ, z) / volume;
                    }
                }
            }
        }
        if (!any) {
            Arrays.fill(SHARE, 0.0);
        }
        return any;
    }

    private static double overlap(double from, double to, int block) {
        return Math.max(0.0, Math.min(to, block + 1) - Math.max(from, block));
    }

    private static void fire(ServerLevel level, LevelSim sim, LivingEntity creature, Stains stains) {
        boolean inFire = SHARE[Material.FLAME.id()] >= Contact.LEAST || SHARE[Material.LAVA.id()] >= Contact.LEAST;
        if (stains.stopsFire()) {
            if (inFire) {
                stains.heat(SECONDS);
            }
            if (creature.isOnFire()) {
                stains.heat(SECONDS);
                creature.extinguishFire();
            }
            return;
        }
        if (inFire && Bleeding.of(creature) != Material.LAVA) {
            keepBurning(creature, (int) (BURNS_SECONDS * 20 * creature.getAttributeValue(Attributes.BURNING_TIME)));
        }
        if (!creature.isOnFire()) {
            return;
        }
        stains.burnOff(SECONDS);
        if (stains.has(Stain.OILY)) {
            keepBurning(creature, BURN_BEAT);
        }
        // Someone on fire lights what they walk through.
        AABB body = creature.getBoundingBox();
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY - TOUCH, body.minZ),
                BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            if (MATERIALS[ModBlocks.materialId(level.getBlockState(pos))].flammability() > 0) {
                sim.light(pos);
            }
        }
    }

    /** Adds whole beats until this much is left, so the hits keep their rhythm instead of never or always coming. */
    private static void keepBurning(LivingEntity creature, int ticks) {
        int left = Math.max(0, creature.getRemainingFireTicks());
        if (left <= ticks - BURN_BEAT || left == 0) {
            creature.setRemainingFireTicks(left + Math.max(1, (ticks - left) / BURN_BEAT) * BURN_BEAT);
        } else if (left < BURN_BEAT) {
            creature.setRemainingFireTicks(left + BURN_BEAT);
        }
    }

    private static void hurt(ServerLevel level, LivingEntity creature, Stains stains) {
        double seconds = SECONDS * HIT_EVERY;
        Material blood = Bleeding.of(creature); // what is in its veins doesn't hurt it
        hit(level, creature, ModDamage.ACID, blood == Material.ACID ? 0 : (Contact.perSecond(Material.ACID, SHARE[Material.ACID.id()])
                + Contact.perSecond(Material.ACID_ICE, SHARE[Material.ACID_ICE.id()])) * seconds);
        hit(level, creature, ModDamage.MOLTEN_ROCK, blood == Material.LAVA ? 0 : Contact.perSecond(Material.LAVA, SHARE[Material.LAVA.id()]) * seconds);
        double blight = Contact.perSecond(Material.TOXIC_GAS, SHARE[Material.TOXIC_GAS.id()])
                + Contact.perSecond(Material.TAINTED_ROCK, SHARE[Material.TAINTED_ROCK.id()])
                + Contact.perSecond(Material.SLUDGE_ICE, SHARE[Material.SLUDGE_ICE.id()])
                + (stains.has(Stain.BLIGHTED) ? Contact.BLIGHT : 0);
        hit(level, creature, ModDamage.VENOM, blood == Material.VENOM || !stains.has(Stain.ENVENOMED) ? 0 : Contact.VENOM * seconds);
        double chill = blood == Material.RIME ? 0 : Contact.perSecond(Material.RIME, SHARE[Material.RIME.id()])
                + Contact.perSecond(Material.COLD_VAPOUR, SHARE[Material.COLD_VAPOUR.id()]);
        hit(level, creature, ModDamage.COLD, chill * seconds);
        hit(level, creature, ModDamage.BLIGHT, blood == Material.SLUDGE || blood == Material.TOXIC_GAS ? 0 : blight * seconds);
    }

    private static void hit(ServerLevel level, LivingEntity creature, ResourceKey<DamageType> type, double points) {
        if (points > 0 && creature.isAlive()) {
            ModDamage.hurt(level, creature, type, points);
        }
    }

    /** Drops of the strongest stain fall off, so others can see it too. */
    private static void drip(ServerLevel level, LivingEntity creature, Stains stains) {
        Stain most = STAINS[0];
        for (Stain s : STAINS) {
            if (stains.cover(s) > stains.cover(most)) {
                most = s;
            }
        }
        AABB body = creature.getBoundingBox();
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, ModBlocks.state(most.from().id())),
                creature.getX(), body.minY + body.getYsize() * 0.5, creature.getZ(),
                1 + (int) (stains.cover(most) * 2), body.getXsize() * 0.35, body.getYsize() * 0.25,
                body.getZsize() * 0.35, 0);
    }
}
