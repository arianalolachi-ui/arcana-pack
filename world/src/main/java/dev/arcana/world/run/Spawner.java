package dev.arcana.world.run;

import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.materials.flask.FlaskItem;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.EnemyTable;
import dev.arcana.world.engine.LayerPlan;
import dev.arcana.world.engine.LayerStyle;
import dev.arcana.world.engine.Rand;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.rest.Goods;
import dev.arcana.world.rest.Pickup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Fills the spots of the layers when a player first comes near, as Noita does. Every spot is used once in a run,
 * in each of its worlds. */
final class Spawner {

    private static final int CHECK_TICKS = 10;
    static final double NEAR = 40;

    private Spawner() {
    }

    static void tick(MinecraftServer server, List<ServerPlayer> players) {
        if (server.getTickCount() % CHECK_TICKS == 0) {
            Runs.worlds(players, NEAR).forEach(world -> tick(server, world, Runs.plan(server, world), players));
        }
    }

    private static void tick(MinecraftServer server, int world, RunPlan plan, List<ServerPlayer> players) {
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
                if (state.isUsed(world, i, spot.index())) {
                    continue;
                }
                Vec3 at = Runs.at(server, world, spot.x(), spot.y(), spot.z());
                if (players.stream().anyMatch(p -> p.position().distanceToSqr(at) < NEAR * NEAR)
                        && level.isPositionEntityTicking(BlockPos.containing(at))) {
                    state.use(world, i, spot.index());
                    fill(level, i, spot, at);
                }
            }
        }
    }

    private static void fill(ServerLevel level, int layer, Spot spot, Vec3 at) {
        if (spot.kind() == Spot.Kind.STAFF) {
            Rand r = new Rand(spot.seed());
            // Now and then a better one than its layer's.
            int depth = LayerStyle.ALL.get(layer).staffs() + (r.chance(0.25) ? 1 : 0);
            level.addFreshEntity(Pickup.found(level, Goods.staff(r.nextLong(), depth, r.chance(0.5)), at));
            return;
        }
        if (spot.kind() == Spot.Kind.FLASK) {
            level.addFreshEntity(Pickup.found(level, FlaskItem.found(RandomSource.create(spot.seed())), at));
            return;
        }
        if (spot.kind() == Spot.Kind.HEART) {
            level.addFreshEntity(Pickup.heart(level, at));
            return;
        }
        EnemyTable.Group group = EnemyTable.at(layer, spot);
        if (group == null) {
            return;
        }
        Rand r = new Rand(spot.seed() + 1);
        for (int n = 0; n < group.count(); n++) {
            ArcanaEnemy enemy = BestiaryEntities.of(group.type()).create(level, EntitySpawnReason.STRUCTURE);
            if (enemy == null) {
                continue;
            }
            enemy.fromLayer(layer); // tougher further down
            // Close enough together that all of them stand on the ground the spot was chosen for.
            double off = group.count() == 1 ? 0 : 0.7;
            enemy.snapTo(at.x + r.between(-off, off), at.y, at.z + r.between(-off, off), (float) r.between(-180, 180), 0);
            level.addFreshEntity(enemy);
        }
    }
}
