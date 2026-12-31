package dev.arcana.bestiary.api;

import dev.arcana.bestiary.engine.Herd;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

/** What another mod may change about enemies; the perks mod does. */
public final class EnemyHooks {

    private static ToIntFunction<ServerLevel> mood = level -> 0;

    private static BiPredicate<ServerLevel, Herd> tame = (level, herd) -> false;

    /** Finds a staff within reach that is no ordinary dropped item, and takes it away from there. */
    public interface StaffPlace {
        /** The staff, now the enemy's, or an empty stack if there is none in {@code reach}. */
        ItemStack take(ServerLevel level, AABB reach);
    }

    private static final List<StaffPlace> STAFF_PLACES = new ArrayList<>();

    private EnemyHooks() {
    }

    private static Predicate<LivingEntity> away = who -> false;

    /** Whether someone isn't there at all for now: enemies neither see nor remember them. */
    public static boolean isAway(LivingEntity who) {
        return away.test(who);
    }

    /** For one mod, while the game starts. */
    public static void setAway(Predicate<LivingEntity> who) {
        away = who;
    }

    /** Whether a herd leaves players alone here, as long as they don't hurt it. */
    public static boolean isTame(ServerLevel level, Herd herd) {
        return tame.test(level, herd);
    }

    /** For one mod, while the game starts. */
    public static void setTame(BiPredicate<ServerLevel, Herd> herds) {
        tame = herds;
    }

    /** For mods in which staffs lie about in their own way, while the game starts: enemies pick those up too. */
    public static void addStaffPlace(StaffPlace place) {
        STAFF_PLACES.add(place);
    }

    public static ItemStack takeStaff(ServerLevel level, AABB reach) {
        for (StaffPlace place : STAFF_PLACES) {
            ItemStack staff = place.take(level, reach);
            if (!staff.isEmpty()) {
                return staff;
            }
        }
        return ItemStack.EMPTY;
    }

    /** Something worms keep away from, such as the crystals under Noita's Holy Mountains. */
    public interface WormWard {
        /** The middle of the nearest one that reaches this place, or null. Every worm asks every tick. */
        Vec3 near(ServerLevel level, Vec3 at);
    }

    private static WormWard wormWard = (level, at) -> null;

    /** For one mod, while the game starts. */
    public static void setWormWard(WormWard ward) {
        wormWard = ward;
    }

    public static Vec3 wormWard(ServerLevel level, Vec3 at) {
        return wormWard.near(level, at);
    }

    /** How the herds feel about each other here: 0 as usual, less = more hatred ({@code engine/Herd}). */
    public static int mood(ServerLevel level) {
        return mood.applyAsInt(level);
    }

    /** For one mod, while the game starts. */
    public static void setMood(ToIntFunction<ServerLevel> changed) {
        mood = changed;
    }
}
