package dev.arcana.world.run;

import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.world.ArcanaWorld;
import dev.arcana.world.engine.Descent;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * The wall between two parallel worlds eats at everything alive in it or right beside it, at any height, as in Noita: so
 * going through takes more than a full life, or something quicker than walking.
 */
final class Curse {

    private static final ResourceKey<DamageType> CURSED_ROCK =
            ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaWorld.id("cursed_rock"));

    /** Health points a hit, twice a second. A player has 100. */
    static final float DAMAGE = 5.0F;
    private static final int EVERY_TICKS = 10;
    /** Enemies are only looked for this far from a player. */
    private static final double ENEMIES_NEAR = 32;

    private Curse() {
    }

    static void tick(MinecraftServer server, List<ServerPlayer> players) {
        if (server.getTickCount() % EVERY_TICKS != 0) {
            return;
        }
        ServerLevel level = Runs.level(server);
        DamageSource source = level.damageSources().source(CURSED_ROCK);
        for (ServerPlayer player : players) {
            if (Descent.cursed(player.getX())) {
                player.hurtServer(level, source, DAMAGE);
            }
        }
        players.stream().filter(p -> Descent.cursed(p.getX() - ENEMIES_NEAR) || Descent.cursed(p.getX() + ENEMIES_NEAR)
                        || Descent.cursed(p.getX()))
                .flatMap(p -> level.getEntitiesOfClass(ArcanaEnemy.class, AABB.ofSize(p.position(), 2 * ENEMIES_NEAR,
                        2 * ENEMIES_NEAR, 2 * ENEMIES_NEAR), e -> Descent.cursed(e.getX())).stream())
                .distinct().toList().forEach(enemy -> enemy.hurtServer(level, source, DAMAGE));
    }
}
