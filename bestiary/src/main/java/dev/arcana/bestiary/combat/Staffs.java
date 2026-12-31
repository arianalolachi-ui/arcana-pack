package dev.arcana.bestiary.combat;

import dev.arcana.bestiary.entity.ArcanaEnemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What an enemy can do with a staff. Without the staves mod there are none; compat/StavesHooks fills this in. */
public interface Staffs {

    boolean isStaff(ItemStack stack);

    /** Whether it has a spell left to cast; how much mana it has at the moment doesn't matter. */
    boolean canFire(ItemStack staff);

    /** Fires if the staff is ready. True if it did. */
    boolean fire(ArcanaEnemy caster, ItemStack staff, Vec3 from, Vec3 at);

    /** A staff as it lies in this layer, 1 for the first; nothing without the staves mod. */
    ItemStack found(long seed, int level);

    Staffs NONE = new Staffs() {
        @Override
        public boolean isStaff(ItemStack stack) {
            return false;
        }

        @Override
        public boolean canFire(ItemStack staff) {
            return false;
        }

        @Override
        public boolean fire(ArcanaEnemy caster, ItemStack staff, Vec3 from, Vec3 at) {
            return false;
        }

        @Override
        public ItemStack found(long seed, int level) {
            return ItemStack.EMPTY;
        }
    };

    static Staffs get() {
        return Holder.staffs;
    }

    static void set(Staffs staffs) {
        Holder.staffs = staffs;
    }

    final class Holder {
        private static Staffs staffs = NONE;

        private Holder() {
        }
    }
}
