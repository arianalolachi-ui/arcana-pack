package dev.arcana.materials.compat;

import dev.arcana.materials.sim.Power;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Powers;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.staves.cast.Conditions;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.Condition;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.network.SparkArcPayload;
import dev.arcana.staves.rules.Levitation;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What the materials and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    /** How much of a creature one hit covers. */
    private static final double SPLASH = 0.5;

    private StavesHooks() {
    }

    public static void init() {
        // Some spells land critical hits on creatures with a certain stain, or put one on them.
        Conditions.set((creature, condition) -> {
            Stain stain = stain(condition);
            return stain != null && StainEffects.of(creature).has(stain);
        }, (creature, condition) -> {
            Stain stain = stain(condition);
            if (stain != null) {
                StainEffects.splash(creature, stain, SPLASH);
            }
        });
        Conditions.setRage((creature, ticks) -> Powers.grant(creature, Power.RAGE, ticks));
    }

    /** Adds to how fast a player rises when they levitate; 0 takes it away. */
    public static void lift(LivingEntity creature, Identifier id, double share) {
        StainEffects.set(creature, Levitation.SPEED, id, share);
    }

    /** A small streak of lightning, drawn by each client. */
    public static void arc(ServerLevel level, Vec3 from, Vec3 to) {
        SparkArcPayload.send(level, from, to, false);
    }

    /** Gives all staffs a player carries the mana they gain in this many seconds. */
    public static void charge(ServerPlayer player, double seconds) {
        long time = player.level().getGameTime();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack staff = inventory.getItem(i);
            if (!(staff.getItem() instanceof StaffItem)) {
                continue;
            }
            StaffStats stats = StaffStack.stats(staff);
            StaffData data = StaffStack.data(staff);
            double mana = data.manaNow(stats, time);
            if (mana < stats.manaMax()) {
                StaffStack.setData(staff, data.withMana(
                        Math.min(stats.manaMax(), mana + stats.manaChargePerSec() * seconds), time));
            }
        }
    }

    private static Stain stain(Condition condition) {
        return switch (condition) {
            case WET -> Stain.SOAKED;
            case OILY -> Stain.OILY;
            case BLOODY -> Stain.BLOODIED;
            case OOZY -> Stain.OOZY;
            case BLIGHTED -> Stain.BLIGHTED;
            case TIPSY -> Stain.TIPSY;
            case BURNING -> null; // the staves mod sees fire itself
        };
    }
}
