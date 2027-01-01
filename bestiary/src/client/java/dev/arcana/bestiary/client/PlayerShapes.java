package dev.arcana.bestiary.client;

import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.health.PlayerShape;
import dev.arcana.bestiary.registry.BestiaryEntities;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** The animals that are drawn in place of players who have been changed. They are in no world. */
public final class PlayerShapes {

    private static final Map<Player, ArcanaEnemy> SHAPES = new WeakHashMap<>();

    private PlayerShapes() {
    }

    /** What to draw for this player, standing and looking as they do, or null for the player. */
    public static ArcanaEnemy of(Player player) {
        EnemyType kind = PlayerShape.of(player);
        if (kind == null) {
            SHAPES.remove(player);
            return null;
        }
        ArcanaEnemy shape = SHAPES.get(player);
        if (shape == null || shape.kind() != kind || shape.level() != player.level()) {
            shape = BestiaryEntities.of(kind).create(player.level(), EntitySpawnReason.CONVERSION);
            if (shape == null) {
                return null;
            }
            shape.setId(player.getId()); // the game draws nobody without one
            SHAPES.put(player, shape);
        }
        if (shape.tickCount != player.tickCount) {
            double x = player.getX() - player.xo;
            double z = player.getZ() - player.zo;
            shape.walkAnimation.update(Math.min((float) Math.sqrt(x * x + z * z) * 8.0f, 1.0f), 0.4f, 1.0f);
            shape.tickCount = player.tickCount;
        }
        shape.setPos(player.position());
        shape.xo = shape.xOld = player.xOld;
        shape.yo = shape.yOld = player.yOld;
        shape.zo = shape.zOld = player.zOld;
        shape.setYRot(player.getYRot());
        shape.yRotO = player.yRotO;
        shape.setXRot(player.getXRot());
        shape.xRotO = player.xRotO;
        shape.yBodyRot = player.yBodyRot;
        shape.yBodyRotO = player.yBodyRotO;
        shape.yHeadRot = player.yHeadRot;
        shape.yHeadRotO = player.yHeadRotO;
        shape.hurtTime = player.hurtTime;
        shape.deathTime = player.deathTime;
        shape.setOnGround(player.onGround());
        return shape;
    }
}
