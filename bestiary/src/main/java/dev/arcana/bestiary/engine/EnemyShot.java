package dev.arcana.bestiary.engine;

/**
 * What enemies fire or throw, and how much it hurts. How each one flies comes with the shot simulation (a later step).
 *
 * @see Attack#shoot
 */
public enum EnemyShot {
    /** Bounces and rolls until its fuse runs out, so only the blast hurts. */
    BOMB(0.0, DamageType.PROJECTILE, 45.0, 2.3, false),
    PELLET(7.0, DamageType.PROJECTILE, 0.0, 0.0, false),
    /** A small burn on contact, then a blast that leaves fire behind. */
    FIREBALL(6.0, DamageType.FIRE, 40.0, 1.7, true);

    private final double hitDamage;
    private final DamageType hitType;
    private final double blastDamage;
    private final double blastRadius;
    private final boolean leavesFire;

    EnemyShot(double hitDamage, DamageType hitType, double blastDamage, double blastRadius, boolean leavesFire) {
        this.hitDamage = hitDamage;
        this.hitType = hitType;
        this.blastDamage = blastDamage;
        this.blastRadius = blastRadius;
        this.leavesFire = leavesFire;
    }

    /** Damage of the shot itself where it hits. */
    public double hitDamage() {
        return hitDamage;
    }

    public DamageType hitType() {
        return hitType;
    }

    /** Explosion damage at the centre of the blast, before resistances (0 = no blast). */
    public double blastDamage() {
        return blastDamage;
    }

    /** Blast radius in blocks. */
    public double blastRadius() {
        return blastRadius;
    }

    public boolean leavesFire() {
        return leavesFire;
    }
}
