package dev.arcana.bestiary.compat;

import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.combat.Hatchlings;
import dev.arcana.bestiary.combat.Incoming;
import dev.arcana.bestiary.combat.Polymorph;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.combat.Staffs;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.entity.Risen;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.bestiary.health.PlayerShape;
import dev.arcana.staves.cast.Absence;
import dev.arcana.staves.cast.BoltHit;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.cast.OtherShots;
import dev.arcana.staves.cast.Purse;
import dev.arcana.staves.cast.Thralls;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.rules.Kick;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** What the bestiary and the staves mod do together. Only loaded when that mod is there. */
public final class StavesHooks {

    private StavesHooks() {
    }

    public static void init() {
        // A bolt knows where it struck, which makes head shots possible.
        HitRules.hitPoints = source -> source instanceof BoltHit bolt ? bolt.at() : null;
        Staffs.set(new Staffs() {
            @Override
            public boolean isStaff(ItemStack stack) {
                return stack.getItem() instanceof StaffItem;
            }

            @Override
            public boolean canFire(ItemStack staff) {
                return isStaff(staff) && StaffStack.loadout(staff).canFire();
            }

            @Override
            public boolean fire(ArcanaEnemy caster, ItemStack staff, Vec3 from, Vec3 at) {
                return CastManager.tryFire(caster, staff, from, at);
            }

            @Override
            public ItemStack found(long seed, int level) {
                return StaffStack.found(seed, level, false);
            }
        });
        EnemyHooks.setAway(Absence::isAway);
        // A kick sends an enemy's bomb back.
        Kick.EXTRAS.add(Shots::kick);
        Kick.holdsTight = mob -> mob instanceof ArcanaEnemy enemy && enemy.kind().bringsStaff();
        // Enemies fire staffs, and bolts pass their caster's own side: a herd's, or the players' friends. Player against player is up to staves.
        CasterRules.sparing((caster, target) -> !(caster instanceof Player && target instanceof Player)
                && Shots.sameSide(caster, target));
        // Spells that stop or bend shots do so to an enemy's as well.
        OtherShots.set((level, at, radius) -> Shots.near(level, at, radius).stream().map(StavesHooks::seen).toList());
        // The shields of the Deepwright and the guardians stop bolts.
        Incoming.set((level, at, radius) -> level.players().stream().flatMap(player -> CastManager.near(player, at, radius).stream()
                .map(bolt -> new Incoming.Bolt(player, bolt.pos(), bolt.velocity(), bolt.damage(), bolt::stop))).toList());
        // Spells that win enemies over.
        Thralls.set(new Thralls.Source() {
            @Override
            public void charm(LivingEntity who, int ticks) {
                if (who instanceof ArcanaEnemy enemy) {
                    enemy.charm(ticks);
                }
            }

            @Override
            public void haunt(LivingEntity who, int ticks) {
                if (who instanceof ArcanaEnemy enemy) {
                    Risen.haunt(enemy, ticks);
                }
            }

            @Override
            public void call(ServerLevel level, Vec3 at, Thralls.Who who) {
                switch (who) {
                    case HATCHLING -> Hatchlings.friend(level, at);
                    case COBBLING -> Hatchlings.friend(level, EnemyType.COBBLING, at);
                    case WRAITH -> Hatchlings.friend(level, EnemyType.STAFFWRAITH, at);
                    case GREAT_WORM -> Hatchlings.greatWorm(level, at);
                    case ANIMAL -> Hatchlings.animal(level, at);
                }
            }

            @Override
            public void change(LivingEntity who, Thralls.Shape into, int ticks) {
                EnemyType shape = into == Thralls.Shape.SHEEP ? Polymorph.sheep(who.level().getRandom())
                        : Polymorph.anything(who.level().getRandom());
                if (!(who instanceof ServerPlayer player)) {
                    Polymorph.change(who, shape, ticks);
                } else if (!Absence.isAway(player)) {
                    PlayerShape.change(player, shape, ticks);
                }
            }

            @Override
            public boolean isChanged(Player who) {
                return PlayerShape.isChanged(who);
            }
        });
        // Some spells turn gold into damage.
        Purse.set(new Purse.Source() {
            @Override
            public int get(Player player) {
                return Gold.get(player);
            }

            @Override
            public void spend(ServerPlayer player, int gold) {
                Gold.spend(player, gold);
            }

            @Override
            public void drop(ServerLevel level, Vec3 at, int gold) {
                GoldNugget.drop(level, at, gold);
            }
        });
    }

    private static OtherShots.Shot seen(AirShot shot) {
        return new OtherShots.Shot() {
            @Override
            public Vec3 pos() {
                return shot.pos();
            }

            @Override
            public Vec3 velocity() {
                return shot.velocity();
            }

            @Override
            public double damage() {
                EnemyShot kind = shot.kind();
                return kind.hit().damage() + (kind.blast() == null ? 0.0 : kind.blast().damage());
            }

            @Override
            public boolean by(UUID shooter) {
                return shot.shooter() != null && shot.shooter().getUUID().equals(shooter);
            }

            @Override
            public Entity shooter() {
                return shot.shooter();
            }

            @Override
            public boolean isFriendOf(Entity who) {
                Entity from = shot.shooter();
                return from != null && (from == who || from instanceof Player && who instanceof Player
                        || Shots.sameSide(from, who));
            }

            @Override
            public void send(Vec3 velocity) {
                shot.redirect(shot.pos(), velocity);
            }

            @Override
            public void stop() {
                shot.stop();
            }
        };
    }
}
