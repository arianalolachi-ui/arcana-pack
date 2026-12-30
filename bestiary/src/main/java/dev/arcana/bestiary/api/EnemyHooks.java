package dev.arcana.bestiary.api;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;

/** What another mod may change about enemies; the perks mod does. */
public final class EnemyHooks {

    private static ToIntFunction<ServerLevel> mood = level -> 0;

    /** Finds a staff within reach that is no ordinary dropped item, and takes it away from there. */
    public interface StaffPlace {
        /** The staff, now the enemy's, or an empty stack if there is none in {@code reach}. */
        ItemStack take(ServerLevel level, AABB reach);
    }

    private static final List<StaffPlace> STAFF_PLACES = new ArrayList<>();

    private EnemyHooks() {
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

    /** How the herds feel about each other here: 0 as usual, less = more hatred ({@code engine/Herd}). */
    public static int mood(ServerLevel level) {
        return mood.applyAsInt(level);
    }

    /** For one mod, while the game starts. */
    public static void setMood(ToIntFunction<ServerLevel> changed) {
        mood = changed;
    }
}
