package dev.arcana.staves.cast;

import dev.arcana.staves.engine.Condition;
import net.minecraft.world.entity.LivingEntity;

import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** Whether a creature is burning, wet and so on. What clings to creatures is another mod's (materials): the hook. */
public final class Conditions {

    private static BiPredicate<LivingEntity, Condition> stains = (creature, condition) -> false;

    private static BiConsumer<LivingEntity, Condition> splash = (creature, condition) -> {
    };

    private Conditions() {
    }

    /** Sets the one source of stains, and what puts one on a creature. Call it from a mod initializer. */
    public static void set(BiPredicate<LivingEntity, Condition> source, BiConsumer<LivingEntity, Condition> cover) {
        stains = source;
        splash = cover;
    }

    static void cover(LivingEntity creature, Condition with) {
        splash.accept(creature, with);
    }

    static boolean on(LivingEntity creature, Condition condition) {
        return condition == Condition.BURNING && creature.isOnFire()
                || condition == Condition.WET && creature.isInWaterOrRain()
                || stains.test(creature, condition);
    }
}
