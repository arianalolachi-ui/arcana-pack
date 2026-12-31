package dev.arcana.bestiary.engine;

import java.util.List;
import java.util.random.RandomGenerator;

/**
 * What enemies fire or throw: how much it hurts and how it flies. Speeds are in blocks per tick, gravity in blocks per
 * tick per tick. The shapes are Noita's (docs/DESIGN.md section 9): a bomb is an object that bounces and rolls until
 * its fuse runs out, pellets fly straight and glance off at a shallow angle, a fireball is lobbed and bursts on
 * whatever it touches. The numbers are ours.
 *
 * @see Attack#shoot
 */
public enum EnemyShot {
    /** Bounces and rolls until its fuse runs out, so only the blast hurts. Its thrower is not safe from it. */
    BOMB(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(45.0, 2.3, 3.0, false, false),
            new Flight(0.75, 0.05, 24, 3.0, -1, 90.0, 0.3, 0.3)),
    PELLET(new Hit(7.0, DamageType.PROJECTILE, 0.12), null,
            new Flight(1.6, 0.0, 14, 7.0, 1, 25.0, 0.9, 0.95)),
    /** A small burn on contact, then a blast that leaves fire behind. */
    FIREBALL(new Hit(6.0, DamageType.FIRE, 0.3), new Blast(40.0, 1.7, 0.6, true, true),
            new Flight(0.9, 0.03, 24, 2.0, 0, 0.0, 0.0, 0.0)),
    /** A slow blob of poison that splatters and leaves some behind. */
    SLUDGE(new Hit(8.0, DamageType.PROJECTILE, 0.2), null,
            new Flight(0.55, 0.004, 60, 3.0, 0, 0.0, 0.0, 0.0), new Splash("blight_sludge", 1, 6.0, 1.2)),
    /** As slow, but what it leaves eats the ground. */
    ACID(new Hit(6.0, DamageType.PROJECTILE, 0.15), null,
            new Flight(0.55, 0.004, 60, 3.0, 0, 0.0, 0.0, 0.0), new Splash("acid", 1, 0.0, 0.0)),
    /** A little flame that flies straight, goes out in water and sets alight what it hits. */
    EMBER(new Hit(5.0, DamageType.FIRE, 0.1), null,
            new Flight(0.6, 0.0, 23, 3.0, 0, 0.0, 0.0, 0.0), new Splash("fire", 1, 0.0, 0.0)),
    /** An ember's big sister: it hurts on contact and bursts into flames, a burst that burns rather than breaks. */
    FLARE(new Hit(12.0, DamageType.FIRE, 0.3), new Blast(0.0, 1.2, 0.6, true, false),
            new Flight(0.95, 0.0, 23, 3.0, 0, 0.0, 0.0, 0.0)),
    /** A Duskwing on its way: where it runs into something, there it is. */
    BROOD(new Hit(0.0, DamageType.PROJECTILE, 0.0), null,
            new Flight(0.55, 0.0, 33, 2.0, 0, 0.0, 0.0, 0.0)),
    /** Smaller than a {@link #BOMB}, thrown harder and sooner off. */
    GLITTERBOMB(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(25.0, 1.8, 1.5, false, false),
            new Flight(0.95, 0.05, 17, 3.0, -1, 90.0, 0.35, 0.4)),
    /** A slow splinter of ice that stiffens whoever it hits. */
    ICE_SHARD(new Hit(10.0, DamageType.PROJECTILE, 0.2), null,
            new Flight(0.45, 0.002, 40, 4.0, 0, 0.0, 0.0, 0.0)),
    /** One heavy bullet, there almost at once. */
    RIFLE_ROUND(new Hit(25.0, DamageType.PROJECTILE, 0.8), null,
            new Flight(4.0, 0.0, 14, 0.4, 0, 0.0, 0.0, 0.0)),
    /** Next to nothing by itself; there are always more. */
    SLUG(new Hit(5.0, DamageType.PROJECTILE, 0.06), null,
            new Flight(1.4, 0.0, 16, 8.0, 0, 0.0, 0.0, 0.0)),
    /** Hurts whoever it hits, not whoever stands by; skips off walls four times, then pops. */
    GRENADE(new Hit(28.0, DamageType.PROJECTILE, 0.45), new Blast(0.0, 1.4, 1.5, false, false),
            new Flight(0.8, 0.04, 80, 3.0, 4, 90.0, 0.5, 0.75)),
    /** A ball of lightning that goes off wide and tears rock out. Its caster is not safe from it. */
    STORM_ORB(new Hit(15.0, DamageType.PROJECTILE, 0.5), new Blast(45.0, 3.0, 3.0, false, false),
            new Flight(0.6, 0.0, 33, 2.0, 0, 0.0, 0.0, 0.0)),
    /** A rock the size of a head, thrown in an arc. */
    BOULDER(new Hit(30.0, DamageType.PROJECTILE, 0.9), null,
            new Flight(0.9, 0.05, 40, 3.0, 0, 0.0, 0.0, 0.0)),
    /** Fired ten at a time in every direction; each then bends towards the target. */
    SEED(new Hit(3.0, DamageType.PROJECTILE, 0.03), null,
            new Flight(0.3, 0.0, 45, 360.0, 1, 90.0, 0.8, 1.0)),
    /** A grenade in a high arc that does go off: the hit and the blast are worth about the same. */
    SHELL(new Hit(12.0, DamageType.PROJECTILE, 0.4), new Blast(12.0, 1.4, 1.5, false, false),
            new Flight(0.65, 0.04, 100, 4.0, 4, 90.0, 0.5, 0.75)),
    /** Hurts nobody. It heals whoever it hits, you too. */
    HEAL(new Hit(0.0, DamageType.PROJECTILE, 0.0), null,
            new Flight(0.9, 0.0, 20, 1.0, 0, 0.0, 0.0, 0.0)),
    /** One lick of a flamethrower. */
    FLAME(new Hit(3.0, DamageType.FIRE, 0.02), null,
            new Flight(0.6, 0.0, 8, 14.0, 0, 0.0, 0.0, 0.0)),
    /** A fireball's opposite: whoever it hits is stiff for a moment, and its burst breaks more than it burns. */
    FROST_BALL(new Hit(8.0, DamageType.PROJECTILE, 0.3), new Blast(40.0, 1.7, 0.6, false, false),
            new Flight(1.1, 0.03, 24, 2.0, 0, 0.0, 0.0, 0.0)),
    /** It leaves the hand slowly and gets faster. Whoever it hits has a rain cloud over their head for a while. */
    CURSE(new Hit(15.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.35, 0.0, 40, 17.0, 2, 90.0, 0.5, 1.0)),
    /** A bottle of fire. Its thrower is not safe from it, but stands more of it than most. */
    COCKTAIL(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(45.0, 1.7, 0.3, true, false),
            new Flight(0.7, 0.04, 60, 3.0, 0, 0.0, 0.0, 0.0), new Splash("fire", 4, 0.0, 0.0)),
    /** A flask, and nobody knows what is in it. The glass hardly hurts. */
    FLASK(new Hit(3.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.7, 0.04, 60, 3.0, 0, 0.0, 0.0, 0.0), new Splash(EnemyShot.ANY_BREW, 6, 0.0, 0.0)),
    /** A Wrightling's torch: no reach at all, and plenty of it. */
    WELD(new Hit(10.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.5, 0.0, 9, 10.0, 0, 0.0, 0.0, 0.0)),
    /** The Deepwright's, in rings. Slow, and no wall stops it. */
    ORB(new Hit(16.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.27, 0.0, 83, 0.0, 0, 0.0, 0.0, 0.0)),
    /** The Deepwright's: a lump of fire that goes up, comes down, and sends two {@link #SPOUT}s up from there. */
    EMBERFALL(new Hit(18.0, DamageType.FIRE, 0.2), null,
            new Flight(0.6, 0.04, 100, 0.0, 0, 0.0, 0.0, 0.0), new Splash("fire", 1, 0.0, 0.0)),
    SPOUT(new Hit(18.0, DamageType.FIRE, 0.2), null,
            new Flight(0.45, 0.04, 60, 0.0, 0, 0.0, 0.0, 0.0), new Splash("fire", 1, 0.0, 0.0)),
    /** The Deepwright's: it finds its way round corners, and falls into four {@link #SPARKLET}s. */
    SEEKER(new Hit(4.0, DamageType.PROJECTILE, 0.2), new Blast(6.0, 1.2, 0.6, false, true),
            new Flight(0.35, 0.0, 133, 0.0, 20, 90.0, 1.0, 1.0)),
    SPARKLET(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(12.0, 1.0, 0.0, false, true),
            new Flight(0.3, 0.0, 20, 0.0, 0, 0.0, 0.0, 0.0)),
    /** The Deepwright's blow. It hangs where it was made and gathers; then get out of there. A ring of {@link #ORB}s follows. */
    SLAM(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(180.0, 4.0, 3.0, false, true),
            new Flight(0.01, 0.0, 27, 0.0, 0, 0.0, 0.0, 0.0)),
    /** A Keeper's, up close: a small quick light, and the next one right behind it. */
    BEAD(new Hit(18.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.6, 0.0, 9, 0.0, 0, 0.0, 0.0, 0.0)),
    /** A Keeper's: it bends towards you and goes off wide. */
    GRUDGE(new Hit(18.0, DamageType.PROJECTILE, 0.3), new Blast(25.0, 3.0, 3.0, false, true),
            new Flight(0.6, 0.0, 33, 0.0, 0, 0.0, 0.0, 0.0)),
    /** A Wroth Keeper's, up close. */
    WROTH_BEAD(new Hit(32.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(1.0, 0.0, 16, 0.0, 0, 0.0, 0.0, 0.0)),
    /** A Wroth Keeper's, two at a time and off to the sides. Each ends in a ring of {@link #WROTH_SPLINTER}s. */
    WRATH(new Hit(22.0, DamageType.PROJECTILE, 0.3), new Blast(35.0, 3.0, 3.0, false, true),
            new Flight(0.5, 0.0, 33, 80.0, 0, 0.0, 0.0, 0.0)),
    WROTH_SPLINTER(new Hit(15.0, DamageType.PROJECTILE, 0.1), null,
            new Flight(0.28, 0.0, 33, 0.0, 1, 90.0, 0.8, 1.0)),
    /** Not fired at anyone: how a Brood Bloat ends. */
    ACID_BURST(new Hit(0.0, DamageType.PROJECTILE, 0.0), new Blast(60.0, 3.2, 0.6, false, false),
            new Flight(0.5, 0.0, 2, 2.0, 0, 0.0, 0.0, 0.0), new Splash("acid", 10, 0.0, 0.0));

    /** What a {@link #FLASK} spills: one of {@link #BREWS}, picked when it breaks. */
    public static final String ANY_BREW = "any brew";
    /** Good and bad ones, as in Noita: many of them hurt the thrower's friends as much as you. */
    public static final List<String> BREWS = List.of("flowing_water", "molten_rock", "blood", "spirits", "oil", "ooze", "acid",
            "blight_sludge", "black_powder", "venom", "fire");

    /**
     * What touching it does.
     *
     * @param damage 0 = touching it doesn't hurt
     * @param push   knockback, where a Minecraft punch is 0.4
     */
    public record Hit(double damage, DamageType type, double push) {
    }

    /**
     * Its explosion.
     *
     * @param damage       at the centre, before resistances
     * @param radius       in blocks; nothing is hurt beyond it
     * @param digs         hardest block it breaks, on Minecraft's scale (dirt 0.5, stone 1.5, deepslate 3)
     * @param leavesFire   sets the ground around it on fire
     * @param sparesSource it doesn't hurt whoever fired it
     */
    public record Blast(double damage, double radius, double digs, boolean leavesFire, boolean sparesSource) {
    }

    /**
     * What it spills where it ends.
     *
     * @param material a block of the materials mod by name, or "fire"
     * @param cells    how many blocks of it
     * @param damage   to whoever stands close, at the centre; the one it hit is spared this
     * @param radius   how far that reaches, in blocks
     */
    public record Splash(String material, int cells, double damage, double radius) {
    }

    /**
     * How it moves.
     *
     * @param speed         how fast it covers the distance to what it is aimed at
     * @param lifeTicks     it is gone after this long; what explodes then explodes
     * @param spreadDeg     full angle of the cone its direction is picked from
     * @param bounces       how many times it can bounce off blocks (-1 = always)
     * @param bounceMaxDeg  it bounces only when it comes in at this angle to the surface or less
     * @param bounceKeep    share of its speed straight at the surface that comes back
     * @param slideKeep     share of its speed along the surface that is left
     */
    public record Flight(double speed, double gravity, int lifeTicks, double spreadDeg, int bounces,
                         double bounceMaxDeg, double bounceKeep, double slideKeep) {

        /** How far it gets before its time is up, on level ground. */
        public double range() {
            return speed * lifeTicks;
        }
    }

    /** A velocity, in blocks per tick. */
    public record Velocity(double x, double y, double z) {
        public double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }
    }

    private final Hit hit;
    private final Blast blast;
    private final Flight flight;
    private final Splash splash;

    EnemyShot(Hit hit, Blast blast, Flight flight) {
        this(hit, blast, flight, null);
    }

    EnemyShot(Hit hit, Blast blast, Flight flight, Splash splash) {
        this.hit = hit;
        this.blast = blast;
        this.flight = flight;
        this.splash = splash;
    }

    public Hit hit() {
        return hit;
    }

    /** Its explosion, or null if it has none. */
    public Blast blast() {
        return blast;
    }

    public Flight flight() {
        return flight;
    }

    /** Whether it lies around until its fuse runs out, as bombs do. Nobody stops such a thing by standing in its way. */
    public boolean rolls() {
        return flight.bounces < 0;
    }

    /** How far it turns towards whoever its shooter is after, in degrees per tick. */
    public double turnDeg() {
        return this == SEED ? 2.6 : this == SEEKER || this == GRUDGE || this == WRATH ? 5.0 : 0.0;
    }

    /** Whether walls are nothing to it. */
    public boolean ghostly() {
        return this == ORB || this == SLAM;
    }

    /** Whether it can hit someone on its way at all. */
    public boolean touches() {
        return !rolls() && this != SLAM;
    }

    /** For how many ticks whoever it hits can hardly move. */
    public int chillTicks() {
        return this == ICE_SHARD ? 20 : this == FROST_BALL ? 30 : 0;
    }

    /** Points it gives back to whoever it hits. */
    public double heals() {
        return this == HEAL ? 5.0 : 0.0;
    }

    /** For how many seconds whoever it hits burns. */
    public int burnSeconds() {
        return this == FLAME ? 1 : 0;
    }

    /** The speed it works itself up to, or 0 if it flies as it was fired. */
    public double speedsUpTo() {
        return this == CURSE ? 0.8 : 0.0;
    }

    /** For how many ticks a cloud then rains on whoever it hits. */
    public int rainTicks() {
        return this == CURSE ? 200 : 0;
    }

    /** Whether being hit by it is a shock (its explosion isn't). */
    public boolean electric() {
        return this == STORM_ORB;
    }

    /** What it spills, or null if nothing. */
    public Splash splash() {
        return splash;
    }

    /** What its splash does to a body this far from where it ended: less with distance, nothing at the radius. */
    public double splashDamage(double distance) {
        return splash == null || distance >= splash.radius ? 0.0
                : splash.damage * (1.0 - Math.max(0.0, distance) / splash.radius);
    }

    /**
     * How to fire it at something this far away: straight at it, and just enough higher that gravity brings it down on
     * the spot. The simulation moves first and applies gravity after, so after n ticks it has dropped n(n-1)/2 times
     * the gravity.
     */
    public Velocity launch(double dx, double dy, double dz) {
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double ticks = Math.max(1.0, distance / flight.speed);
        return new Velocity(dx / ticks, dy / ticks + flight.gravity * (ticks - 1.0) / 2.0, dz / ticks);
    }

    /** {@link #launch} with its spread: the direction turned by a random angle inside the cone. */
    public Velocity launch(double dx, double dy, double dz, RandomGenerator random) {
        return scatter(launch(dx, dy, dz), flight.spreadDeg, random);
    }

    static Velocity scatter(Velocity v, double coneDeg, RandomGenerator random) {
        double speed = v.length();
        if (coneDeg <= 0.0 || speed < 1e-9) {
            return v;
        }
        double[] d = {v.x / speed, v.y / speed, v.z / speed};
        // Two directions square to it: cross products with whichever axis it is least along.
        double[] axis = Math.abs(d[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0};
        double[] a = cross(d, axis);
        double n = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        a = new double[]{a[0] / n, a[1] / n, a[2] / n};
        double[] b = cross(d, a);
        double off = Math.toRadians(coneDeg / 2.0) * Math.sqrt(random.nextDouble());
        double turn = random.nextDouble() * Math.PI * 2.0;
        double along = Math.cos(off) * speed;
        double sideA = Math.sin(off) * Math.cos(turn) * speed;
        double sideB = Math.sin(off) * Math.sin(turn) * speed;
        return new Velocity(d[0] * along + a[0] * sideA + b[0] * sideB, d[1] * along + a[1] * sideA + b[1] * sideB,
                d[2] * along + a[2] * sideA + b[2] * sideB);
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    /**
     * Whether it bounces off a surface it runs into.
     *
     * @param v           its velocity
     * @param into        the part of that velocity that points straight into the surface (0 or more)
     * @param bouncesLeft -1 = no limit
     */
    public boolean bounces(Velocity v, double into, int bouncesLeft) {
        if (bouncesLeft == 0) {
            return false;
        }
        double speed = v.length();
        double angle = speed < 1e-9 ? 0.0 : Math.toDegrees(Math.asin(Math.min(1.0, Math.max(0.0, into) / speed)));
        return angle <= flight.bounceMaxDeg;
    }

    /** Its velocity after bouncing off a surface whose normal (length 1) is {@code nx, ny, nz}. */
    public Velocity bounced(Velocity v, double nx, double ny, double nz) {
        double into = -(v.x * nx + v.y * ny + v.z * nz);
        double back = into * flight.bounceKeep;
        return new Velocity((v.x + nx * into) * flight.slideKeep + nx * back, (v.y + ny * into) * flight.slideKeep + ny * back,
                (v.z + nz * into) * flight.slideKeep + nz * back);
    }

    /**
     * What its explosion does to a body this far from the centre, before resistances: all of it up close, falling off
     * evenly to nothing at the radius.
     *
     * @param distance from the centre to the nearest point of the body
     * @param seen     share of the body that is not behind blocks, 0 to 1
     */
    public double blastDamage(double distance, double seen) {
        if (blast == null || distance >= blast.radius) {
            return 0.0;
        }
        return blast.damage * (1.0 - Math.max(0.0, distance) / blast.radius) * Math.max(0.0, Math.min(1.0, seen));
    }
}
