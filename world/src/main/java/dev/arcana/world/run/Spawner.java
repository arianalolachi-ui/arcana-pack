package dev.arcana.world.run;

import dev.arcana.bestiary.ArcanaBestiary;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.EnemyTable;
import dev.arcana.world.engine.LayerPlan;
import dev.arcana.world.engine.Rand;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.rest.Goods;
import dev.arcana.world.rest.Pickup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Fills the spots of the layers when a player first comes near, as Noita does. Every spot is used once in a run. */
final class Spawner {

    private static final int CHECK_TICKS = 10;
    private static final double NEAR = 40;

    private Spawner() {
    }

    static void tick(MinecraftServer server, RunPlan plan, List<ServerPlayer> players) {
        if (server.getTickCount() % CHECK_TICKS != 0) {
            return;
        }
        ServerLevel level = Runs.level(server);
        RunState state = Runs.state(server);
        for (int i = 0; i < Descent.LAYERS; i++) {
            LayerPlan layer = plan.layer(i);
            double low = Descent.layerBottom(i) - NEAR;
            double high = Descent.layerTop(i) + NEAR;
            if (players.stream().noneMatch(p -> p.getY() > low && p.getY() < high)) {
                continue;
            }
            for (Spot spot : layer.spots()) {
                if (state.isUsed(i, spot.index())) {
                    continue;
                }
                Vec3 at = Runs.at(server, spot.x(), spot.y(), spot.z());
                if (players.stream().anyMatch(p -> p.position().distanceToSqr(at) < NEAR * NEAR)
                        && level.isPositionEntityTicking(BlockPos.containing(at)) && fill(level, i, spot, at)) {
                    state.use(i, spot.index());
                }
            }
        }
    }

    /** False if the spot should stay for later. */
    private static boolean fill(ServerLevel level, int layer, Spot spot, Vec3 at) {
        if (spot.kind() == Spot.Kind.STAFF) {
            Rand r = new Rand(spot.seed());
            // Now and then a better one than its layer's.
            int depth = 1 + layer + (r.chance(0.25) ? 1 : 0);
            level.addFreshEntity(Pickup.found(level, Goods.staff(r.nextLong(), depth, r.chance(0.5)), at));
            return true;
        }
        EnemyTable.Group group = EnemyTable.at(layer, spot);
        if (group == null) {
            return true;
        }
        // By name, because the bestiary's entities come after this. Without them the spots simply stay unused.
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(ArcanaBestiary.id(group.type().id())).orElse(null);
        if (type == null) {
            return false;
        }
        Rand r = new Rand(spot.seed() + 1);
        for (int n = 0; n < group.count(); n++) {
            Entity enemy = type.create(level, EntitySpawnReason.STRUCTURE);
            if (enemy == null) {
                continue;
            }
            // Close enough together that all of them stand on the ground the spot was chosen for.
            double off = group.count() == 1 ? 0 : 0.7;
            enemy.snapTo(at.x + r.between(-off, off), at.y, at.z + r.between(-off, off), (float) r.between(-180, 180), 0);
            if (enemy instanceof Mob mob) {
                mob.setPersistenceRequired();
            }
            level.addFreshEntity(enemy);
        }
        return true;
    }
}
