package dev.arcana.materials.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Creatures to try things on. The bestiary only lets in those of Minecraft's that a command summons. */
final class Creatures {

    private Creatures() {
    }

    static LivingEntity pig(GameTestHelper helper, BlockPos at) {
        return still(helper, EntityTypes.PIG, Vec3.atBottomCenterOf(at));
    }

    /** One that stays where it is, as far as it can. */
    static <M extends Mob> M still(GameTestHelper helper, EntityType<M> type, Vec3 at) {
        M creature = type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
        creature.setPos(helper.absoluteVec(at));
        creature.setPersistenceRequired();
        creature.removeFreeWill();
        creature.addTag("arcana_bestiary.summoned");
        helper.getLevel().addFreshEntity(creature);
        return creature;
    }
}
