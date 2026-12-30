package dev.arcana.materials.world;

import com.mojang.serialization.Codec;
import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.ToDoubleFunction;

/**
 * Creatures bleed what they are made of, as in Noita: most of it is only drops that fade, a little is real and stays,
 * and it stains whoever is close. What a kind of creature bleeds is an entity type tag,
 * {@code arcana_materials:bleeds/<block name>}; a creature in none of them doesn't bleed. The material in a creature's
 * veins doesn't hurt it either.
 */
public final class Bleeding {
    /** Blocks of real blood in a body as big as a player, over its whole life. */
    private static final double IN_A_BODY = 1.5;
    /** Share of that in the killing blow, on top. */
    private static final double DYING = 0.5;
    private static final double PLAYER_VOLUME = 0.65;
    private static final int MOST_AT_ONCE = 6;
    /** The most in one drop, in eighths of a block. */
    private static final int DROP = 3;
    /** Molten rock is worse to stand in than blood: creatures full of it hold less. */
    private static final double MOLTEN_LESS = 0.6;

    private static final double STAINS_WITHIN = 1.5;
    private static final double MOST_STAIN = 0.4;

    private static final TagKey<DamageType> NO_BLOOD =
            TagKey.create(Registries.DAMAGE_TYPE, ArcanaMaterials.id("draws_no_blood"));
    private static final Map<Material, TagKey<EntityType<?>>> TAGS = new LinkedHashMap<>();

    /** Set by a perk or the like: bleeds this instead of what its kind does. The material's name in lower case. */
    private static final AttachmentType<String> CHANGED = AttachmentRegistry.create(ArcanaMaterials.id("blood"),
            b -> b.persistent(Codec.STRING).copyOnDeath());

    private static ToDoubleFunction<LivingEntity> amount = creature -> 1.0;

    private Bleeding() {
    }

    /** How many times the usual amount a creature bleeds. For one mod, while the game starts; perks does. */
    public static void setAmount(ToDoubleFunction<LivingEntity> changed) {
        amount = changed;
    }

    public static void init() {
        ModBlocks.all().forEach((name, block) -> TAGS.put(block.material(),
                TagKey.create(Registries.ENTITY_TYPE, ArcanaMaterials.id("bleeds/" + name))));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken > 0 && !blocked) {
                bleed(entity, source, taken / entity.getMaxHealth());
            }
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, taken) ->
                !source.is(DamageTypes.IN_WALL) || !breakOut(entity));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> bleed(entity, source, DYING));
    }

    /**
     * Molten rock that cools where a creature stands would wall it in and smother it, most of all one that bleeds it.
     * The rock around it breaks instead.
     *
     * @return true if there was any
     */
    private static boolean breakOut(LivingEntity creature) {
        BlockState rock = ModBlocks.state(Material.ROCK.id());
        boolean any = false;
        for (BlockPos pos : BlockPos.betweenClosed(creature.getBoundingBox().deflate(1.0E-3))) {
            if (creature.level().getBlockState(pos) == rock) {
                any |= creature.level().destroyBlock(pos, false);
            }
        }
        return any;
    }

    /** What a creature bleeds, or null. */
    public static Material of(LivingEntity creature) {
        String changed = creature.getAttached(CHANGED);
        if (changed != null) {
            for (Material m : TAGS.keySet()) {
                if (name(m).equals(changed)) {
                    return m;
                }
            }
        }
        for (Map.Entry<Material, TagKey<EntityType<?>>> e : TAGS.entrySet()) {
            if (creature.getType().builtInRegistryHolder().is(e.getValue())) {
                return e.getKey();
            }
        }
        return null;
    }

    /** Changes what one creature bleeds, for good; null for what its kind does. */
    public static void change(LivingEntity creature, Material blood) {
        if (blood == null) {
            creature.removeAttached(CHANGED);
        } else {
            creature.setAttached(CHANGED, name(blood));
        }
    }

    private static String name(Material m) {
        return m.name().toLowerCase(Locale.ROOT);
    }

    /** @param share how much of its health it lost */
    private static void bleed(LivingEntity creature, DamageSource source, double share) {
        if (!(creature.level() instanceof ServerLevel level) || source.is(NO_BLOOD)) {
            return;
        }
        Material blood = of(creature);
        if (blood == null) {
            return;
        }
        share = Math.min(1.0, share);
        double times = amount.applyAsDouble(creature);
        AABB body = creature.getBoundingBox();
        Vec3 middle = body.getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, ModBlocks.state(blood.id())),
                middle.x, middle.y, middle.z, 3 + (int) (share * 24 * Math.min(4.0, times)), body.getXsize() * 0.4, body.getYsize() * 0.2,
                body.getZsize() * 0.4, 0);

        RandomSource random = level.getRandom();
        double volume = body.getXsize() * body.getYsize() * body.getZsize();
        double blocks = times * share * IN_A_BODY * Math.clamp(volume / PLAYER_VOLUME, 0.3, 4.0)
                * (blood == Material.LAVA ? MOLTEN_LESS : 1.0);
        int left = (int) Math.min((times > 1.0 ? 2 : 1) * MOST_AT_ONCE * Cells.FULL,
                blocks * Cells.FULL + random.nextDouble());
        boolean drops = blood.kind() == Material.Kind.LIQUID;
        if (!drops) { // gas only comes in whole blocks
            left = (left + random.nextInt(Cells.FULL)) / Cells.FULL * Cells.FULL;
        }
        while (left > 0) {
            int drop = drops ? Math.min(left, 1 + random.nextInt(DROP)) : Cells.FULL;
            Loose.fling(level, BlockPos.containing(middle),
                    new Vec3(random.nextDouble() - 0.5, 0, random.nextDouble() - 0.5), 2, Cells.of(blood, drop));
            left -= drop;
        }
        Stain stain = Stain.of(blood);
        if (stain != null) {
            double splash = Math.min(MOST_STAIN, 0.05 + share);
            for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, body.inflate(STAINS_WITHIN))) {
                if (near.isAlive() && !near.isSpectator()) {
                    StainEffects.splash(near, stain, splash);
                }
            }
        }
    }
}
