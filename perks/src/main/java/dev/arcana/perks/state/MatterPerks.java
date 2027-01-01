package dev.arcana.perks.state;

import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.Shocks;
import dev.arcana.materials.world.Spray;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.perks.engine.MatterRules;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.Perks;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The perks about materials: what a player bleeds, Blood Drinker, the fields that change materials around them (Frost
 * Step, Dustbane, Kindled Air), Storm Within and Harvest. Their protections are in {@link PerkEffects}.
 *
 * <p>A field looks at the few blocks around the player every {@link MatterRules#FIELD_TICKS} ticks and changes a limited
 * number of them.
 */
public final class MatterPerks {

    private static final Map<ServerPlayer, Integer> HARVEST_UNTIL = new WeakHashMap<>();

    private MatterPerks() {
    }

    static void clear() {
        HARVEST_UNTIL.clear();
    }

    public static boolean isClean(LivingEntity creature) {
        return !StainEffects.of(creature).any();
    }

    public static boolean isBloodied(LivingEntity creature) {
        return StainEffects.of(creature).has(Stain.BLOODIED);
    }

    /** How many times the usual amount this creature bleeds: Red Tide for everyone, changed veins for their owner. */
    public static double bleeds(LivingEntity creature) {
        if (!(creature.level() instanceof ServerLevel level)) {
            return 1.0;
        }
        boolean changed = creature instanceof Player player && MatterRules.veins(PerkManager.taken(player)) != null;
        return MatterRules.bleeds(changed, PerkManager.run(level.getServer()).count(Perks.RED_TIDE));
    }

    /** Makes a player bleed what their perks say. Cheap to repeat. */
    static void refresh(ServerPlayer player, List<String> taken) {
        Perk veins = MatterRules.veins(taken);
        Bleeding.change(player, veins == Perks.OOZE_VEINS ? Material.SLIME : veins == Perks.OIL_VEINS ? Material.OIL
                : veins == Perks.FUME_VEINS ? Material.FUMES : null);
    }

    public static void tick(ServerPlayer player, int now) {
        if (!player.isAlive() || player.isSpectator()) {
            return;
        }
        if (now % MatterRules.GULP_TICKS == 0 && player.isShiftKeyDown() && PerkManager.has(player, Perks.BLOOD_DRINKER)) {
            drink(player);
        }
        if (now % MatterRules.HARVEST_EVERY == 0 && HARVEST_UNTIL.getOrDefault(player, -1) >= now) {
            charge(player);
        }
        if (now % MatterRules.STORM_TICKS == 0 && PerkManager.has(player, Perks.STORM_WITHIN)) {
            Shocks.near(player.level(), player.getBoundingBox().getCenter(), MatterRules.STORM_RADIUS, Shocks.WEAK, player);
        }
        if (now % MatterRules.FIELD_TICKS == 0) {
            if (PerkManager.has(player, Perks.FROST_STEP)) {
                player.clearFire();
                field(player, MatterRules.DOUSE_RADIUS, 1.0, MatterPerks::frozen);
            }
            if (PerkManager.has(player, Perks.DUSTBANE)) {
                field(player, MatterRules.DUST_RADIUS, MatterRules.DUST_CHANCE, (state, distance) ->
                        material(state).kind() == Material.Kind.POWDER ? Blocks.AIR.defaultBlockState() : null);
            }
            if (PerkManager.has(player, Perks.KINDLED_AIR)) {
                field(player, MatterRules.KINDLE_RADIUS, MatterRules.KINDLE_CHANCE, (state, distance) -> kindled(state));
            }
        }
    }

    // ---- Fields ----

    private interface Change {
        /** What a block becomes this far from the player's middle, or null to leave it. */
        BlockState of(BlockState now, double distance);
    }

    private static void field(ServerPlayer player, double radius, double chance, Change change) {
        ServerLevel level = player.level();
        AABB body = player.getBoundingBox();
        int left = MatterRules.MOST_CHANGES;
        AABB reach = body.inflate(radius);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(reach.getMinPosition()),
                BlockPos.containing(reach.getMaxPosition()))) {
            if (left == 0) {
                return;
            }
            BlockState now = level.getBlockState(pos);
            if (now.isAir()) {
                continue;
            }
            double distance = Math.sqrt(body.distanceToSqr(Vec3.atCenterOf(pos)));
            BlockState then = distance > radius ? null : change.of(now, distance);
            // Nobody is frozen in: a block a creature is in stays as it is.
            if (then != null && player.getRandom().nextDouble() < chance
                    && level.isUnobstructed(then, pos, CollisionContext.empty())) {
                level.setBlock(pos.immutable(), then, Block.UPDATE_ALL);
                left--;
            }
        }
    }

    private static BlockState frozen(BlockState now, double distance) {
        Material m = material(now);
        if (m == Material.FLAME || now.getBlock() instanceof BaseFireBlock) {
            return Blocks.AIR.defaultBlockState();
        }
        if (distance > MatterRules.FROST_RADIUS) {
            return null;
        }
        if (m == Material.LAVA || now.is(Blocks.LAVA)) {
            return set(now, ModBlocks.state(Material.ROCK.id()));
        }
        // Oil doesn't freeze, as in Noita.
        return m.kind() == Material.Kind.LIQUID && m != Material.OIL || now.is(Blocks.WATER)
                ? set(now, Blocks.PACKED_ICE.defaultBlockState()) : null;
    }

    /** A liquid as a solid: half a block of it or more makes one, less than that none. */
    private static BlockState set(BlockState liquid, BlockState solid) {
        int eighths = ModBlocks.isMaterial(liquid) ? Cells.amount(ModBlocks.cell(liquid)) : liquid.getFluidState().getAmount();
        return MatterRules.sets(eighths) ? solid : Blocks.AIR.defaultBlockState();
    }

    /** Smoke and steam are left out: they come from fire, which would then never end. */
    private static BlockState kindled(BlockState now) {
        Material m = material(now);
        return m == Material.TOXIC_GAS || m == Material.FUMES ? ModBlocks.state(Material.FLAME.id()) : null;
    }

    private static Material material(BlockState state) {
        return Material.byId(ModBlocks.materialId(state));
    }

    // ---- Blood Drinker ----

    /** One gulp for someone who crouches in blood. */
    private static void drink(ServerPlayer player) {
        if (player.getHealth() >= player.getMaxHealth()) {
            return;
        }
        ServerLevel level = player.level();
        int drunk = take(level, player.getBoundingBox().inflate(0.1), Material.BLOOD, MatterRules.GULP);
        if (drunk > 0) {
            swallowed(player, Material.BLOOD, drunk);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_DRINK.value(),
                    SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /** Blood heals a Blood Drinker, out of a puddle or a flask. */
    public static void swallowed(ServerPlayer player, Material what, int eighths) {
        if (what == Material.BLOOD && PerkManager.has(player, Perks.BLOOD_DRINKER)) {
            player.setHealth(player.getHealth() + (float) (MatterRules.bloodHeals(eighths) * PerkEffects.point(player)));
        }
    }

    /** Takes up to {@code most} eighths of a liquid out of a box, and returns how much there was. */
    static int take(ServerLevel level, AABB box, Material liquid, int most) {
        int left = most;
        for (BlockPos pos : BlockPos.betweenClosed(box)) {
            byte cell = ModBlocks.cell(level.getBlockState(pos));
            if (left > 0 && Cells.material(cell) == liquid) {
                int some = Math.min(left, Cells.amount(cell));
                Spray.set(level, pos.immutable(), Cells.of(liquid, Cells.amount(cell) - some));
                left -= some;
            }
        }
        return most - left;
    }

    /** How much of a liquid is in a box, in eighths of a block. */
    static int amount(ServerLevel level, AABB box, Material liquid) {
        int all = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box)) {
            byte cell = ModBlocks.cell(level.getBlockState(pos));
            all += Cells.material(cell) == liquid ? Cells.amount(cell) : 0;
        }
        return all;
    }

    // ---- Harvest ----

    static void died(ServerLevel level, LivingEntity foe) {
        for (ServerPlayer player : level.players()) {
            if (PerkManager.has(player, Perks.HARVEST)
                    && player.distanceToSqr(foe) <= MatterRules.HARVEST_RANGE * MatterRules.HARVEST_RANGE) {
                HARVEST_UNTIL.put(player, level.getServer().getTickCount() + MatterRules.HARVEST_TICKS);
            }
        }
    }

    private static void charge(ServerPlayer player) {
        ServerLevel level = player.level();
        long time = level.getGameTime();
        for (ItemStack staff : StaffUpgrades.carried(player)) {
            StaffStats stats = StaffStack.stats(staff);
            StaffData data = StaffStack.data(staff);
            double mana = data.manaNow(stats, time);
            if (mana < stats.manaMax()) {
                StaffStack.setData(staff, data.withMana(Math.min(stats.manaMax(),
                        mana + MatterRules.harvest(stats.manaChargePerSec())), time));
            }
        }
        level.sendParticles(ParticleTypes.ENCHANT, player.getX(), player.getY(1.0), player.getZ(), 6, 0.4, 0.4, 0.4, 0.2);
    }
}
