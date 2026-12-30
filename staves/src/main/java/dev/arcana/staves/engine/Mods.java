package dev.arcana.staves.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Modifiers accumulated from the modifier spells of a shot and applied to every projectile of that shot.
 * Immutable: every method that changes something returns a new instance.
 *
 * <p>To add one: a field with the value that changes nothing, its getter, a method that changes it, and a place in
 * {@link #values}.
 */
public final class Mods {

    /** Changes nothing. */
    public static final Mods NONE = new Mods();

    private double speedMult = 1.0;
    private double damageAdd;
    private double damageMult = 1.0;
    private double spreadAddDeg;
    private double lifetimeMult = 1.0;
    private int pierce;
    private int bounces;
    private double homing;
    private double accel = 1.0;
    private double explosionAdd;
    private double critChance;
    private boolean fireTrail;
    private int lifetimeAdd;
    private double knockback;
    private double returning;
    private double gravityAdd;
    private double patternDeg;
    private double blastScale = 1.0;
    private double blastDamage = 1.0;
    private boolean noOwnBounces;
    private boolean harmless;
    private boolean hitsCaster;
    private double recoil;
    private Set<Path> paths = Set.of();
    private List<Extra> extras = List.of();
    private boolean throughBlocks;
    private int chill;
    private int ignite;
    private Set<Condition> critOn = Set.of();
    private List<Curse> curses = List.of();
    private boolean fromCaster;
    private int charge;
    private int beams;
    private Tint tint;

    private Mods() {
    }

    /** A copy with one change. */
    private Mods with(Consumer<Mods> change) {
        Mods m = new Mods();
        m.speedMult = speedMult;
        m.damageAdd = damageAdd;
        m.damageMult = damageMult;
        m.spreadAddDeg = spreadAddDeg;
        m.lifetimeMult = lifetimeMult;
        m.pierce = pierce;
        m.bounces = bounces;
        m.homing = homing;
        m.accel = accel;
        m.explosionAdd = explosionAdd;
        m.critChance = critChance;
        m.fireTrail = fireTrail;
        m.lifetimeAdd = lifetimeAdd;
        m.knockback = knockback;
        m.returning = returning;
        m.gravityAdd = gravityAdd;
        m.patternDeg = patternDeg;
        m.blastScale = blastScale;
        m.blastDamage = blastDamage;
        m.noOwnBounces = noOwnBounces;
        m.harmless = harmless;
        m.hitsCaster = hitsCaster;
        m.recoil = recoil;
        m.paths = paths;
        m.extras = extras;
        m.throughBlocks = throughBlocks;
        m.chill = chill;
        m.ignite = ignite;
        m.critOn = critOn;
        m.curses = curses;
        m.fromCaster = fromCaster;
        m.charge = charge;
        m.beams = beams;
        m.tint = tint;
        change.accept(m);
        return m;
    }

    private List<Object> values() {
        // Not List.of: the tint may be null.
        return Arrays.asList(speedMult, damageAdd, damageMult, spreadAddDeg, lifetimeMult, pierce, bounces,
                homing, accel, explosionAdd, critChance, fireTrail, lifetimeAdd, knockback,
                returning, gravityAdd, patternDeg, blastScale, blastDamage, noOwnBounces, harmless,
                hitsCaster, recoil, paths, extras, throughBlocks, chill, ignite, critOn, curses, fromCaster,
                charge, beams, tint);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Mods m && values().equals(m.values());
    }

    @Override
    public int hashCode() {
        return values().hashCode();
    }

    @Override
    public String toString() {
        return "Mods" + values();
    }

    /** Multiplies projectile speed (stacks multiplicatively). */
    public double speedMult() {
        return speedMult;
    }

    /** Flat damage added before {@link #damageMult}. */
    public double damageAdd() {
        return damageAdd;
    }

    /** Multiplies damage, blasts included, and widens blasts too (stacks multiplicatively). */
    public double damageMult() {
        return damageMult;
    }

    /** Degrees added to the staff's spread (may be negative; the glue clamps at 0). */
    public double spreadAddDeg() {
        return spreadAddDeg;
    }

    /** Multiplies projectile lifetime. */
    public double lifetimeMult() {
        return lifetimeMult;
    }

    /** How many extra entities a projectile passes through. */
    public int pierce() {
        return pierce;
    }

    /** Extra times a projectile bounces off blocks. */
    public int bounces() {
        return bounces;
    }

    /** How strongly a projectile turns toward the nearest foe (0 = not at all). */
    public double homing() {
        return homing;
    }

    /** Speed multiplier per tick while flying (1 = steady). */
    public double accel() {
        return accel;
    }

    /** Blocks added to the explosion radius (a projectile with any radius explodes on impact). */
    public double explosionAdd() {
        return explosionAdd;
    }

    /** Chance (0..1) that a hit is a critical one. */
    public double critChance() {
        return critChance;
    }

    /** The projectile sets fire along its path. */
    public boolean fireTrail() {
        return fireTrail;
    }

    /** Ticks added to projectile lifetime, after {@link #lifetimeMult}. */
    public int lifetimeAdd() {
        return lifetimeAdd;
    }

    /** Extra push on what a projectile hits (0.5 is about one level of vanilla Knockback). */
    public double knockback() {
        return knockback;
    }

    /** How strongly a projectile is pulled back to its caster, in blocks per tick, every tick (0 = not at all). */
    public double returning() {
        return returning;
    }

    /** Added to projectile gravity, in blocks per tick, every tick (negative = floats up). */
    public double gravityAdd() {
        return gravityAdd;
    }

    /** The shape the projectiles of the shot leave in, see {@link Formation} (0 = all the same way). */
    public double patternDeg() {
        return patternDeg;
    }

    /** Multiplies the explosion radius without weakening the blast (0 = no explosion at all). */
    public double blastScale() {
        return blastScale;
    }

    /** Multiplies explosion damage only. */
    public double blastDamage() {
        return blastDamage;
    }

    /** The projectile's own bounces are gone; only {@link #bounces} count. */
    public boolean noOwnBounces() {
        return noOwnBounces;
    }

    /** Nothing the projectile does hurts anyone, blast and critical hits included. */
    public boolean harmless() {
        return harmless;
    }

    /** The projectile can hit its own caster once it has left them. */
    public boolean hitsCaster() {
        return hitsCaster;
    }

    /** Push on the caster against the aim when the shot leaves, in blocks per tick. */
    public double recoil() {
        return Math.max(0.0, recoil); // less than none doesn't push forward
    }

    /** How the projectile's flight is bent. Adding the same path twice changes nothing. */
    public Set<Path> paths() {
        return paths;
    }

    /** What else the projectile does. Unlike paths these add up: the same one twice happens twice. */
    public List<Extra> extras() {
        return extras;
    }

    /** It passes through blocks, slowing down in them. */
    public boolean throughBlocks() {
        return throughBlocks;
    }

    /** Ticks that whatever it hits is slowed and chilled. */
    public int chill() {
        return chill;
    }

    /** Seconds of burning for whatever it hits. */
    public int ignite() {
        return ignite;
    }

    /** Hits on creatures in one of these states are always critical. */
    public Set<Condition> critOn() {
        return critOn;
    }

    /** What a hit leaves on a creature; the same one twice counts twice. */
    public List<Curse> curses() {
        return curses;
    }

    /** Starts at its caster, wherever it is cast. */
    public boolean fromCaster() {
        return fromCaster;
    }

    /** How many more creatures a hit jumps to as lightning; each also adds a little damage. */
    public int charge() {
        return charge;
    }

    /** Its colour, or null for the spell's own. */
    public Tint tint() {
        return tint;
    }

    /** How many steps wider, longer and stronger the rays of a beam are. */
    public int beams() {
        return beams;
    }

    public Mods widerBeams() {
        return with(m -> m.beams++);
    }

    public Mods addCharge(int by) {
        return with(m -> m.charge += by);
    }

    public Mods withTint(Tint colour) {
        return with(m -> m.tint = colour);
    }

    public Mods addCurse(Curse curse) {
        List<Curse> all = new ArrayList<>(curses);
        all.add(curse);
        return with(m -> m.curses = List.copyOf(all));
    }

    public Mods withFromCaster() {
        return with(m -> m.fromCaster = true);
    }

    public Mods addIgnite(int seconds) {
        return with(m -> m.ignite += seconds);
    }

    public Mods addCritOn(Condition condition) {
        EnumSet<Condition> all = EnumSet.of(condition);
        all.addAll(critOn);
        return with(m -> m.critOn = Collections.unmodifiableSet(all));
    }

    public Mods addExtra(Extra extra) {
        List<Extra> all = new ArrayList<>(extras);
        if (extra.atBounce()) {
            all.removeIf(Extra::atBounce);
        }
        all.add(extra);
        return with(m -> m.extras = List.copyOf(all));
    }

    public Mods withThroughBlocks() {
        return with(m -> m.throughBlocks = true);
    }

    public Mods addChill(int ticks) {
        return with(m -> m.chill += ticks);
    }

    public Mods addPath(Path path) {
        EnumSet<Path> all = EnumSet.of(path);
        all.addAll(paths);
        return with(m -> m.paths = Collections.unmodifiableSet(all));
    }

    public Mods scaleSpeed(double f) {
        return with(m -> m.speedMult *= f);
    }

    public Mods addDamage(double d) {
        return with(m -> m.damageAdd += d);
    }

    public Mods scaleDamage(double f) {
        return with(m -> m.damageMult *= f);
    }

    public Mods addSpread(double deg) {
        return with(m -> m.spreadAddDeg += deg);
    }

    public Mods scaleLifetime(double f) {
        return with(m -> m.lifetimeMult *= f);
    }

    public Mods addPierce(int n) {
        return with(m -> m.pierce += n);
    }

    public Mods addBounces(int n) {
        return with(m -> m.bounces += n);
    }

    public Mods addHoming(double h) {
        return with(m -> m.homing += h);
    }

    public Mods scaleAccel(double f) {
        return with(m -> m.accel *= f);
    }

    public Mods addExplosion(double r) {
        return with(m -> m.explosionAdd += r);
    }

    /** Takes this off the radius other modifiers added, never off the projectile's own. */
    public Mods shrinkAddedBlast(double r) {
        return with(m -> m.explosionAdd = Math.max(0.0, explosionAdd - r));
    }

    public Mods addCrit(double c) {
        return with(m -> m.critChance += c);
    }

    public Mods withFireTrail() {
        return with(m -> m.fireTrail = true);
    }

    public Mods addLifetime(int ticks) {
        return with(m -> m.lifetimeAdd += ticks);
    }

    public Mods addKnockback(double k) {
        return with(m -> m.knockback += k);
    }

    public Mods addReturning(double pull) {
        return with(m -> m.returning += pull);
    }

    public Mods addGravity(double g) {
        return with(m -> m.gravityAdd += g);
    }

    public Mods withPattern(double deg) {
        return with(m -> m.patternDeg = deg);
    }

    public Mods scaleBlast(double f) {
        return with(m -> m.blastScale *= f);
    }

    public Mods scaleBlastDamage(double f) {
        return with(m -> m.blastDamage *= f);
    }

    /** No bounces, the projectile's own included. Bounces added after this still count. */
    public Mods withoutBounces() {
        return with(m -> {
            m.bounces = 0;
            m.noOwnBounces = true;
        });
    }

    public Mods withoutDamage() {
        return with(m -> m.harmless = true);
    }

    public Mods withSelfHits() {
        return with(m -> m.hitsCaster = true);
    }

    public Mods addRecoil(double push) {
        return with(m -> m.recoil += push);
    }
}
