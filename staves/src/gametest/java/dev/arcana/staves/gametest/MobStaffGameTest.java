package dev.arcana.staves.gametest;

import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Creatures that fire a staff they carry. */
public class MobStaffGameTest {

    private static final StaffStats STRAIGHT = new StaffStats(3, 100, 10, 3, 20, 0.0);

    @GameTest
    public void aCreaturesBoltsHurtPlayers(GameTestHelper t) {
        Husk caster = husk(t, 1.5);
        ServerPlayer player = SpellGameTest.join(t);
        Vec3 at = t.absoluteVec(new Vec3(3.5, 2.0, 5.5));
        player.snapTo(at.x, at.y, at.z, 180.0f, 0.0f);
        float before = player.getHealth();
        ItemStack staff = staff("spark_bolt", "spark_bolt");
        t.assertTrue(fire(caster, staff, player), "it fires");
        t.assertFalse(fire(caster, staff, player), "not again before the cast delay is over");
        t.assertTrue(StaffStack.data(staff).mana() < 100, "it costs the staff's mana");
        t.runAfterDelay(12, () -> {
            float after = player.getHealth();
            boolean fired = fire(caster, staff, player);
            t.assertTrue(after < before, "the player is hurt: " + before + " to " + after);
            t.assertTrue(fired, "it fires again after the wait");
            SpellGameTest.leave(t, player);
        });
    }

    @GameTest
    public void aCreaturesBoltsPassThoseItSpares(GameTestHelper t) {
        Husk caster = husk(t, 1.5);
        Husk friend = husk(t, 3.5);
        Husk foe = husk(t, 5.5);
        CasterRules.sparing((from, to) -> from == caster && to == friend);
        t.assertTrue(fire(caster, staff("spark_bolt"), foe), "it fires");
        t.runAfterDelay(12, () -> {
            CasterRules.sparing((from, to) -> false);
            t.assertValueEqual(friend.getHealth(), friend.getMaxHealth(), "health of the one it spares");
            t.assertTrue(foe.getHealth() < foe.getMaxHealth(), "the one behind is hit");
            t.succeed();
        });
    }

    @GameTest(maxTicks = 80)
    public void aCreatureTeleportsWithItsBoltAndRunsOutOfUses(GameTestHelper t) {
        Husk caster = husk(t, 1.5);
        Vec3 start = caster.position();
        Vec3 far = t.absoluteVec(new Vec3(3.5, 2.6, 6.5));
        t.assertTrue(CastManager.tryFire(caster, staff("teleport_bolt"), hand(caster), far), "it fires");
        ItemStack bombs = staff("bomb");
        StaffStack.setData(bombs, StaffStack.data(bombs).withSpells(List.of("bomb"), List.of(0)));
        t.assertFalse(CastManager.tryFire(caster, bombs, hand(caster), far), "a used up staff fires nothing");
        t.runAfterDelay(40, () -> {
            t.assertTrue(caster.position().distanceTo(start) > 2.0, "it moved to where the bolt ended");
            t.succeed();
        });
    }

    private static boolean fire(Husk caster, ItemStack staff, LivingEntity at) {
        return CastManager.tryFire(caster, staff, hand(caster), at.getBoundingBox().getCenter());
    }

    private static Vec3 hand(Husk caster) {
        return caster.position().add(0.0, 1.2, 0.0);
    }

    private static Husk husk(GameTestHelper t, double z) {
        return t.spawnWithNoFreeWill(EntityTypes.HUSK, new Vec3(3.5, 2.0, z));
    }

    private static ItemStack staff(String... spells) {
        ItemStack staff = StaffGameTest.staff(StaffTier.APPRENTICE, spells);
        StaffStack.setStats(staff, STRAIGHT);
        return staff;
    }
}
