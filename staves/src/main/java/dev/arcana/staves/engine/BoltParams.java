package dev.arcana.staves.engine;

import java.util.function.UnaryOperator;

/**
 * Base numbers for a bolt-style projectile. Pure data: the Minecraft side turns these into a
 * server-simulated bolt drawn with particles (no custom entity or renderer).
 *
 * @param speed           blocks per tick
 * @param lifetimeTicks   ticks before the bolt fizzles out
 * @param damage          base damage in half-hearts
 * @param gravity         downward acceleration per tick (0 = flies straight)
 * @param igniteSeconds   seconds of burning applied to what it hits (0 = none)
 * @param particle        key mapped to a vanilla particle in the Minecraft glue
 * @param bounces         times it bounces off blocks before stopping on one
 * @param explosion       explosion radius in blocks on impact (0 = none)
 * @param explodeOnExpire also explodes when its lifetime runs out (a bomb's fuse)
 * @param effect          what else it does where it lands
 * @param effectPower     strength of the effect (for DIG: radius in blocks)
 * @param blastHurtsCaster its explosion, one added by a modifier included, also hurts and pushes its caster (as in
 *                        Noita, where each projectile decides this: bombs and fire bolts do, most bolts don't)
 * @param flight          how it flies and touches things beyond that
 * @param area            what it does to everything around it as long as it lives
 * @param shards          what it bursts into when it explodes, or null
 */
public record BoltParams(double speed, int lifetimeTicks, double damage, double gravity, int igniteSeconds,
                         String particle, int bounces, double explosion, boolean explodeOnExpire, Effect effect,
                         double effectPower, boolean blastHurtsCaster, Flight flight, Area area, Shards shards,
                         Matter matter) {

    /** Something a bolt does besides damage. */
    public enum Effect {
        NONE,
        /** Breaks soft blocks (not harder than deepslate) within effectPower blocks of where it lands. */
        DIG,
        /** The same, and hard rock too (the block tag {@code hard_rock}): what no other spell gets through. */
        DIG_HARD,
        /** Moves the caster to where it lands (or where it fizzles out). */
        TELEPORT,
        /** Sets off whatever its caster has lying in wait within effectPower blocks of where it ends. */
        DETONATE,
        /** Leaps from what it hit to the nearest other creature within effectPower blocks, as often as it can pierce. */
        LEAP,
        /** Slows and chills what it hits, and what its blast reaches, for effectPower ticks. */
        FREEZE,
        /** Heals what it hits by effectPower, friend or foe. */
        HEAL,
        /** Its caster and what it hits change places. */
        SWAP,
        /** Brings what it hits to its caster. */
        FETCH,
        /** Pulls its caster toward where it lands, at effectPower blocks a tick. */
        GRAPPLE,
        /** Loosens the ground within effectPower blocks of where it lands, so that it falls. */
        CRUMBLE,
        /** Ends at a random foe within effectPower blocks of where it is, for what it releases there. */
        SEEK,
        /** Puts up a wall that stands for a few seconds where it ends, across the way it was cast. */
        WALL,
        /** The same, a level platform. */
        PLATFORM,
        /** As long as it lasts its caster is not of this world: unseen and out of reach. */
        VANISH,
        /** Everything there is, one thing after another ({@code cast/Finale}). */
        FINALE,
        /** A blast of effectPower blocks where it ends, too large for one tick (cast/HugeBlasts). */
        HUGE_BLAST,
        /** Ends every foe within effectPower blocks, and takes some of its caster's health. */
        ERASE,
        /** Buzzes round its caster, or after the foe nearest them within effectPower blocks if that isn't 0. */
        SWARM,
        /** An egg: something hatches where it breaks, a friend (cast/Thralls). */
        HATCH,
        /** Where it ends a small rock stays with you, a friend. */
        COBBLING,
        /** Where it ends a ghost with a staff appears, a friend. */
        WRAITH,
        /** Everyone within effectPower blocks is a sheep for a while. */
        SHEEP
    }

    public BoltParams(double speed, int lifetimeTicks, double damage, double gravity, int igniteSeconds,
                      String particle) {
        this(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, 0, 0.0, false, Effect.NONE, 0.0, false,
                Flight.PLAIN, Area.NONE, null, null);
    }

    public BoltParams bounce(int n) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, n, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, flight, area, shards, matter);
    }

    public BoltParams explode(double radius, boolean onExpire) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, radius,
                onExpire, effect, effectPower, blastHurtsCaster, flight, area, shards, matter);
    }

    public BoltParams effect(Effect e, double power) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, e, power, blastHurtsCaster, flight, area, shards, matter);
    }

    /** Its explosion hurts its caster too. */
    public BoltParams hurtsCaster() {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, true, flight, area, shards, matter);
    }

    /** Changes how it flies: {@code flight(f -> f.accel(0.9).knockback(0.5))}. */
    public BoltParams flight(UnaryOperator<Flight> change) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, change.apply(flight), area, shards, matter);
    }

    /** Does this to everything within {@code radius} blocks, every {@code every} ticks. */
    public BoltParams area(Area.Kind kind, double radius, int every, double power) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, flight, new Area(kind, radius, every, power, 0.0),
                shards, matter);
    }

    /** Cuts away soft ground within {@code blocks} of its path, every {@code every} ticks; keeps the rest of its area. */
    public BoltParams eats(double blocks, int every) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, flight,
                new Area(area.kind(), area.radius(), every, area.power(), blocks), shards, matter);
    }

    public BoltParams shards(int count, BoltParams bolt) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, flight, area, new Shards(count, bolt), matter);
    }

    /** Does something with a material (null = nothing). */
    public BoltParams matter(String block, Matter.How how, double cells, double radius, int every) {
        return new BoltParams(speed, lifetimeTicks, damage, gravity, igniteSeconds, particle, bounces, explosion,
                explodeOnExpire, effect, effectPower, blastHurtsCaster, flight, area, shards,
                new Matter(block, how, cells, radius, every));
    }

    /** Leaves this many blocks of a material where it ends. */
    public BoltParams splash(String block, double cells) {
        return matter(block, Matter.How.SPLASH, cells, 0.0, 1);
    }
}
