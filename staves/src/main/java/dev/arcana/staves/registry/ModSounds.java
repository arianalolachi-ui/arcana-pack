package dev.arcana.staves.registry;

import dev.arcana.staves.ArcanaStaves;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Spell sounds. The audio is our own, synthesized by tools/generate_sounds.py (three takes each, listed in
 * sounds.json). Like Noita's per-projectile sound groups, each spell family has a cast and an impact sound, picked
 * by the bolt's particle key. A trigger's payload plays its own cast sound where it is released.
 *
 * <p>Bounded: at most {@link #MAX_PER_TICK} spell sounds start per level tick, so a big multicast or a swarm of
 * bolts hitting at once can't flood the sound engine.
 */
public final class ModSounds {

    public static final SoundEvent SPARK_CAST = register("spell.spark_cast");
    public static final SoundEvent SPARK_IMPACT = register("spell.spark_impact");
    public static final SoundEvent FIRE_CAST = register("spell.fire_cast");
    public static final SoundEvent FIRE_IMPACT = register("spell.fire_impact");
    public static final SoundEvent ARCANE_CAST = register("spell.arcane_cast");
    public static final SoundEvent ARCANE_IMPACT = register("spell.arcane_impact");
    public static final SoundEvent AIR_CAST = register("spell.air_cast");
    public static final SoundEvent AIR_IMPACT = register("spell.air_impact");
    public static final SoundEvent THUNDER_CAST = register("spell.thunder_cast");
    public static final SoundEvent THUNDER_IMPACT = register("spell.thunder_impact");
    public static final SoundEvent VOID_CAST = register("spell.void_cast");
    public static final SoundEvent VOID_IMPACT = register("spell.void_impact");
    public static final SoundEvent FROST_CAST = register("spell.frost_cast");
    public static final SoundEvent FROST_IMPACT = register("spell.frost_impact");
    public static final SoundEvent MEND_CAST = register("spell.mend_cast");
    public static final SoundEvent MEND_IMPACT = register("spell.mend_impact");
    /** The staff's swing on each cast; played quietly on each client (client/StaffSwing). */
    public static final SoundEvent STAFF_SWING = register("spell.staff_swing");

    private static final int MAX_PER_TICK = 8;
    private static long tick = Long.MIN_VALUE;
    private static int playedThisTick;

    private ModSounds() {
    }

    private static SoundEvent register(String name) {
        SoundEvent e = SoundEvent.createVariableRangeEvent(ArcanaStaves.id(name));
        return Registry.register(BuiltInRegistries.SOUND_EVENT, ArcanaStaves.id(name), e);
    }

    /** Loads the class, which registers the events. Call once from the mod initializer. */
    public static void init() {
    }

    public static SoundEvent cast(String particleKey) {
        return switch (particleKey) {
            case "flame", "bomb", "stick", "comet", "star", "lava", "dark" -> FIRE_CAST;
            case "arcane", "arrow", "dig", "teleport", "hammer", "skip", "lance", "glimmer", "crystal",
                 "sleeper", "hallowed", "swell", "hex", "light", "great_ray", "grave", "passing" -> ARCANE_CAST;
            case "gust", "bubble", "seed", "quarrel", "disc", "grapple", "lift", "crate", "goose", "elk", "fish", "shell", "water", "oil", "blood", "acid", "sludge",
                 "ooze", "earth", "smoke", "vacuum", "rock", "spirits",
                 "fly", "wasp", "egg" -> AIR_CAST;
            case "storm", "cloud", "barrier" -> THUNDER_CAST;
            case "void", "overflow" -> VOID_CAST;
            case "rime" -> FROST_CAST;
            case "mend", "bitter", "shield" -> MEND_CAST;
            default -> SPARK_CAST;
        };
    }

    public static SoundEvent impact(String particleKey) {
        return switch (particleKey) {
            case "flame", "bomb", "stick", "comet", "star", "lava", "dark" -> FIRE_IMPACT;
            case "arcane", "arrow", "dig", "teleport", "hammer", "skip", "lance", "glimmer", "crystal",
                 "sleeper", "hallowed", "swell", "hex", "light", "great_ray", "grave", "passing" -> ARCANE_IMPACT;
            case "gust", "bubble", "seed", "quarrel", "disc", "grapple", "lift", "crate", "goose", "elk", "fish", "shell", "water", "oil", "blood", "acid", "sludge",
                 "ooze", "earth", "smoke", "vacuum", "rock", "spirits",
                 "fly", "wasp", "egg" -> AIR_IMPACT;
            case "storm", "cloud", "barrier" -> THUNDER_IMPACT;
            case "void", "overflow" -> VOID_IMPACT;
            case "rime" -> FROST_IMPACT;
            case "mend", "bitter", "shield" -> MEND_IMPACT;
            default -> SPARK_IMPACT;
        };
    }

    /** The sound of a spell with this particle key as it is cast. Notes have their own instrument and pitch. */
    public static void playCast(ServerLevel level, Vec3 at, String key, float volume) {
        if (!key.startsWith("note_")) {
            play(level, at, cast(key), volume);
            return;
        }
        int tone = Integer.parseInt(key.substring(key.lastIndexOf('_') + 1));
        level.playSound(null, at.x, at.y, at.z,
                (key.startsWith("note_pipe") ? SoundEvents.NOTE_BLOCK_FLUTE : SoundEvents.NOTE_BLOCK_HARP).value(),
                SoundSource.PLAYERS, 2.0f, (float) Math.pow(2.0, (tone - 12) / 12.0));
    }

    /** Plays a spell sound for everyone nearby, with a little random pitch, within the per-tick budget. */
    public static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume) {
        long now = level.getGameTime();
        if (now != tick) {
            tick = now;
            playedThisTick = 0;
        }
        if (playedThisTick >= MAX_PER_TICK) {
            return;
        }
        playedThisTick++;
        float pitch = 0.92f + level.getRandom().nextFloat() * 0.16f;
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }
}
