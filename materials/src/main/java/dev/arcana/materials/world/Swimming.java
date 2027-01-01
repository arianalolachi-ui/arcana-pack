package dev.arcana.materials.world;

import dev.arcana.materials.compat.BestiaryHooks;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Swim;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Our liquids slow whoever is in them, hold them up and carry them along ({@link Swim}). Runs wherever the body is moved: a
 * player's own game for the player, the server for everyone else. So it only goes by blocks, which both sides know.
 */
public final class Swimming {
    private static final boolean BESTIARY = FabricLoader.getInstance().isModLoaded("arcana_bestiary");
    /** Bodies taller than this many blocks are only looked at up to there. */
    private static final int MOST_BLOCKS = 6;
    /** As in Minecraft's water: up the edge, if there is room for the body this much higher. */
    private static final double EDGE = 0.6;
    private static final double OUT = 0.3;
    /** What Minecraft's air leaves of the upward speed, gravity included. */
    private static final double AIR = 0.98;

    /** Blocks to look along for where a liquid runs. */
    private static final int LOOKS_ALONG = 8;
    private static final Vec3 STUCK = new Vec3(Swim.STICKS, Swim.STICKS_UP, Swim.STICKS);

    private Swimming() {
    }

    /** From the mixin: the end of a creature's own movement this tick. */
    public static void tick(LivingEntity creature) {
        if (creature.isSpectator() || creature.noPhysics || creature.isPassenger()
                || creature instanceof Player player && player.getAbilities().flying) {
            return;
        }
        if (sticks(creature)) {
            // Minecraft's own way of being caught in a cobweb: it acts on the next move, and on both sides alike.
            creature.makeStuckInBlock(ModBlocks.state(Material.GLUE.id()), STUCK);
            return;
        }
        double share = share(creature);
        if (share < Swim.LEAST) {
            return;
        }
        creature.resetFallDistance();
        if (!creature.isLocalInstanceAuthoritative()) {
            return;
        }
        boolean falls = !creature.isNoGravity();
        double lift = falls ? Swim.lift(share, creature.getGravity() * AIR, floats(creature)) : 0.0;
        Vec3 speed = creature.getDeltaMovement().add(0.0, lift, 0.0).scale(Swim.keeps(share)).add(flow(creature));
        if (falls) {
            if (creature.horizontalCollision && Swim.climbs(share, creature.onGround()) && creature.isFree(speed.x, speed.y + EDGE, speed.z)) {
                speed = new Vec3(speed.x, Math.max(speed.y, OUT), speed.z);
            }
        }
        creature.setDeltaMovement(speed);
    }

    /** Whether there is glue on it anywhere, be it a film on the ground. */
    public static boolean sticks(LivingEntity creature) {
        Level level = creature.level();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int y0 = Mth.floor(creature.getY());
        int y1 = Math.min(Mth.floor(creature.getY(1.0)), y0 + MOST_BLOCKS);
        for (int y = y0; y <= y1; y++) {
            BlockState state = level.getBlockState(pos.set(creature.getX(), y, creature.getZ()));
            if (ModBlocks.of(state) == Material.GLUE
                    && y + Cells.amount(ModBlocks.cell(state)) / (double) Cells.FULL > creature.getY()) {
                return true;
            }
        }
        return false;
    }

    private static double floats(LivingEntity creature) {
        if (creature instanceof Player) {
            return creature.isShiftKeyDown() ? Swim.DIVES : Swim.FLOATS;
        }
        return BESTIARY && BestiaryHooks.isMage(creature) ? Swim.HOVERS : Swim.SINKS;
    }

    /** How much of a creature's height is in our liquids, along its middle. */
    public static double share(LivingEntity creature) {
        Level level = creature.level();
        double low = creature.getY();
        double high = low + creature.getBbHeight();
        double in = 0.0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int y1 = Math.min(Mth.floor(high), Mth.floor(low) + MOST_BLOCKS);
        for (int y = Mth.floor(low); y <= y1; y++) {
            int amount = liquid(level.getBlockState(pos.set(creature.getX(), y, creature.getZ())));
            if (amount > 0) {
                in += Math.max(0.0, Math.min(high, y + amount / (double) Cells.FULL) - Math.max(low, y));
            }
        }
        return in / Math.max(0.1, creature.getBbHeight());
    }

    /** Toward where the liquid around it runs: beside it to emptier places, and down where it falls. */
    private static Vec3 flow(LivingEntity creature) {
        Level level = creature.level();
        double x = 0.0;
        double y = 0.0;
        double z = 0.0;
        int cells = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos next = new BlockPos.MutableBlockPos();
        int y1 = Math.min(Mth.floor(creature.getY(1.0)), Mth.floor(creature.getY()) + MOST_BLOCKS);
        for (int at = Mth.floor(creature.getY()); at <= y1; at++) {
            int amount = liquid(level.getBlockState(pos.set(creature.getX(), at, creature.getZ())));
            if (amount <= 0) {
                continue;
            }
            cells++;
            for (Direction way : Direction.values()) {
                if (way == Direction.UP) {
                    continue;
                }
                double push = push(level, pos, next, way, amount);
                if (way == Direction.DOWN) {
                    y -= push;
                } else {
                    x += push * way.getStepX();
                    z += push * way.getStepZ();
                }
            }
        }
        return cells == 0 ? Vec3.ZERO : new Vec3(x / cells, y / cells, z / cells);
    }

    /**
     * The push one way. A stream falls by an eighth every few blocks, no more than resting liquid may from one block to the next;
     * but further along, as far as the liquid itself looks, only running liquid is lower by two.
     */
    private static double push(Level level, BlockPos from, BlockPos.MutableBlockPos next, Direction way, int amount) {
        int far = way == Direction.DOWN ? 1 : Math.min(LOOKS_ALONG, ModBlocks.of(level.getBlockState(from)).spread());
        next.set(from);
        for (int i = 0; i < far; i++) {
            int there = liquid(level.getBlockState(next.move(way)));
            double push = Swim.push(amount, there);
            if (push > 0.0 || there <= 0) {
                return push;
            }
        }
        return 0.0;
    }

    /** How full of liquid it is in eighths: 0 for nothing or gas, -1 for whatever a liquid can't run into. */
    private static int liquid(BlockState state) {
        Material material = ModBlocks.of(state);
        return switch (material.kind()) {
            case LIQUID -> Cells.amount(ModBlocks.cell(state));
            case EMPTY, GAS, FIRE -> 0;
            default -> -1;
        };
    }
}
