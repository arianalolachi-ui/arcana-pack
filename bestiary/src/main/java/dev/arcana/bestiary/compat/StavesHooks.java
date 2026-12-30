package dev.arcana.bestiary.compat;

import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.combat.Staffs;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.health.HitRules;
import dev.arcana.staves.cast.AirBolt;
import dev.arcana.staves.cast.BoltHit;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.cast.OtherShots;
import dev.arcana.staves.cast.Incoming;
import dev.arcana.staves.cast.Purse;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.rules.Kick;
import net.minecraft.server.level.ServerPlayer;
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
        });
        // A kick sends an enemy's bomb back.
        Kick.EXTRAS.add(Shots::kick);
        // Enemies fire staffs, and bolts pass their caster's own side: a herd's, or the players' friends. Player against player is up to staves.
        CasterRules.sparing((caster, target) -> !(caster instanceof Player && target instanceof Player)
                && Shots.sameSide(caster, target));
        // Spells that stop or bend shots do so to an enemy's as well.
        OtherShots.set((level, at, radius) -> Shots.near(level, at, radius).stream().map(StavesHooks::seen).toList());
        // A spell can carry a shield against enemies' shots.
        Incoming.set((level, at, radius) -> Shots.near(level, at, radius).stream()
                .filter(s -> !(s.shooter() instanceof Player)).map(s -> (AirBolt) new InTheAir(s)).toList());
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
            public void send(Vec3 velocity) {
                shot.redirect(shot.pos(), velocity);
            }

            @Override
            public void stop() {
                shot.stop();
            }
        };
    }

    /** An enemy's shot as the staves mod sees it. */
    private record InTheAir(AirShot shot) implements AirBolt {
        @Override
        public Vec3 pos() {
            return shot.pos();
        }

        @Override
        public Vec3 velocity() {
            return shot.velocity();
        }

        @Override
        public void redirect(Vec3 pos, Vec3 velocity) {
            shot.redirect(pos, velocity);
        }

        @Override
        public void stop() {
            shot.stop();
        }
    }
}
