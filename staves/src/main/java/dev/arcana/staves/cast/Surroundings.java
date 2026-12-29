package dev.arcana.staves.cast;

import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.Loadout;
import dev.arcana.staves.engine.RowEffect;
import dev.arcana.staves.engine.Situation;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.item.StaffItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Looks around a caster for the spells that ask ({@link Situation}). Numbers are ours. */
public final class Surroundings {

    private static final double FOE_RANGE = 12.0;
    private static final int MANY_FOES = 8;
    private static final double PROJECTILE_RANGE = 10.0;
    private static final int MANY_PROJECTILES = 12;
    private static final float WOUNDED = 0.3f;

    private Surroundings() {
    }

    /** @param preview for the aim preview: nothing random, and bolts aren't known to the client, so none count */
    public static Situation of(LivingEntity caster, ItemStack held, Loadout staff, boolean preview) {
        return new Situation(asks(staff, RowEffect.IF_FOES) && foes(caster) >= MANY_FOES,
                asks(staff, RowEffect.IF_PROJECTILES) && !preview && projectiles(caster) >= MANY_PROJECTILES,
                caster.getHealth() < WOUNDED * caster.getMaxHealth(),
                asks(staff, RowEffect.COPY_BORROWED) && caster instanceof Player p ? otherSpells(p, held) : List.of(),
                caster.getHealth() / point(caster), caster instanceof Player p ? Purse.of(p) : 0, preview ? 0L : caster.getRandom().nextLong() | 1L);
    }

    /** One of the pack's health points in the numbers the game keeps: a player has 100, a creature as many as it has. */
    private static double point(LivingEntity caster) {
        return caster instanceof Player ? caster.getAttributeBaseValue(Attributes.MAX_HEALTH) / 100.0 : 1.0;
    }

    /** Takes this many health points for a shot. It isn't a hit: nothing protects from it, and it never kills. */
    static void pay(LivingEntity caster, double points) {
        if (points > 0 && !caster.hasInfiniteMaterials()) {
            caster.setHealth((float) Math.max(Math.min(point(caster), caster.getHealth()), caster.getHealth() - points * point(caster)));
        }
    }

    private static boolean asks(Loadout staff, RowEffect effect) {
        return Stream.concat(staff.row().stream(), staff.alwaysCast().stream()).anyMatch(s -> s.row() == effect);
    }

    private static int foes(LivingEntity caster) {
        return caster.level().getEntities(caster, caster.getBoundingBox().inflate(FOE_RANGE),
                e -> (caster instanceof Player ? e instanceof Mob : e instanceof Player) && e.isAlive()).size();
    }

    private static int projectiles(LivingEntity caster) {
        return CastManager.boltsNear(caster.level(), caster.position(), PROJECTILE_RANGE)
                + caster.level().getEntities(caster, caster.getBoundingBox().inflate(PROJECTILE_RANGE),
                e -> e instanceof Projectile).size();
    }

    /** The spells on the staffs in the caster's hotbar, except the one in their hand. */
    private static List<SpellDef> otherSpells(Player caster, ItemStack held) {
        List<SpellDef> out = new ArrayList<>();
        for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            ItemStack stack = caster.getInventory().getItem(i);
            if (stack != held && stack.getItem() instanceof StaffItem) {
                out.addAll(StaffStack.loadout(stack).row());
            }
        }
        return out;
    }
}
