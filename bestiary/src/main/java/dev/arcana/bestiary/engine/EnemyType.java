package dev.arcana.bestiary.engine;

import java.util.List;

/**
 * The first five enemies, after the roster of Noita's first biome (docs/DESIGN.md section 9). The roles and the order
 * of the numbers follow Noita; the numbers themselves are ours and are waiting for play-testing, speeds most of all.
 */
public enum EnemyType {
    /** Slow walker that lunges the last few blocks. */
    SHAMBLER("shambler", "Shambler", Herd.DEAD, new EnemyStats(6, 0.45, Resistances.BASE, 1.0, 0.0,
            26, 90, 6, 0.35, List.of(
            Attack.melee(1.6, 4, 6, 10, 5, 9),
            Attack.lunge(1.6, 5.5, 5, 12, 40, 6)))),

    /** Tiny, quick and cowardly; dangerous in a swarm. */
    SKITTERLING("skitterling", "Skitterling", Herd.VERMIN, new EnemyStats(3, 0.8, Resistances.BASE, 1.0, 0.0,
            30, 90, 0, 1.0, List.of(
            Attack.melee(1.4, 4, 9, 10, 4, 8),
            Attack.lunge(1.4, 5.5, 5, 12, 40, 5)))),

    /** Slowest of the five. Lobs bombs and shrugs off explosions, its own included. */
    SAPPER("sapper", "Sapper", Herd.RAIDERS, new EnemyStats(12, 0.35, Resistances.BASE.with(DamageType.EXPLOSION, 0.2), 1.0, 0.0,
            32, 90, 4, 0.4, List.of(
            Attack.melee(1.6, 4, 7, 10, 10, 16),
            Attack.shoot(EnemyShot.BOMB, 1, 1, 1.6, 18, 10, 17, 34)))),

    /** Fires a volley of pellets at any range it can see you. A shot to the head all but kills it. */
    SCATTERGUNNER("scattergunner", "Scattergunner", Herd.RAIDERS, new EnemyStats(8, 0.5, Resistances.BASE, 2.5, 0.0,
            40, 60, 10, 0.4, List.of(
            Attack.melee(1.8, 4, 8, 10, 10, 16),
            Attack.shoot(EnemyShot.PELLET, 3, 4, 0, 20, 12, 21, 34)))),

    /** The big one: lobs fireballs fast. Fire can't hurt it, water can. */
    CINDER_ADEPT("cinder_adept", "Cinder Adept", Herd.CASTERS, new EnemyStats(75, 0.45,
            Resistances.BASE.with(DamageType.FIRE, 0.0).with(DamageType.EXPLOSION, 0.4), 1.0, 25.0,
            32, 90, 0, 0.3, List.of(
            Attack.melee(1.6, 4, 11, 12, 10, 16),
            Attack.shoot(EnemyShot.FIREBALL, 1, 1, 1.6, 18, 6, 15, 27))));

    private final String id;
    private final String displayName;
    private final Herd herd;
    private final EnemyStats stats;

    EnemyType(String id, String displayName, Herd herd, EnemyStats stats) {
        this.id = id;
        this.displayName = displayName;
        this.herd = herd;
        this.stats = stats;
    }

    /** Registry path of the entity, e.g. "cinder_adept". */
    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public Herd herd() {
        return herd;
    }

    public EnemyStats stats() {
        return stats;
    }
}
