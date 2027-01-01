package dev.arcana.staves.cast;

import dev.arcana.staves.registry.ModSounds;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.BoltParams;
import dev.arcana.staves.engine.Emission;
import dev.arcana.staves.engine.Extra;
import dev.arcana.staves.engine.Loadout;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.Shot;
import dev.arcana.staves.engine.ShotResult;
import dev.arcana.staves.engine.ShotRules;
import dev.arcana.staves.engine.SpellDef;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.TriggerKind;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Server-side driver: turns trigger pulls into bolts and advances every live bolt once per server tick.
 *
 * <p>A pull of the trigger is one {@link Shot}: it fires the next spell(s) in the staff's row and the
 * staff remembers where it is (see {@link StaffData}). Holding the use button simply pulls again
 * whenever the staff is ready, so there is no per-player session state on the server.
 *
 * <p>Performance notes: no entities, a hard cap on live bolts, particle output proportional to bolt
 * travel distance, and one small component write per shot (mana regenerates lazily from a timestamp).
 */
public final class CastManager {
    /** Hard cap on live bolts across the whole server. Extra bolts are simply not created. */
    public static final int MAX_BOLTS = 300;
    /** How many of them may be endless ({@code engine/Lifetime}), and how far from every player those may get. */
    static final int MAX_ENDLESS = 60;
    private static final double ENDLESS_RANGE = 160.0;
    /** Players' bolts never hurt other players unless this is switched on (co-op default). */
    public static final boolean FRIENDLY_FIRE = false;

    private static final List<Bolt> BOLTS = new ArrayList<>();
    /** How many bolts one spell turns into something small, and into something that breaks a lot of ground. */
    private static final int BECOME_SMALL = 80;
    private static final int BECOME_LARGE = 8;

    private CastManager() {
    }

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(CastManager::tick);
        Absence.init();
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Glow.clear();
            Absence.clear();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> clearAll());
    }

    /** How many bolts are in the air around a point. */
    static int boltsNear(Level level, Vec3 at, double range) {
        return (int) BOLTS.stream().filter(b -> b.isNear(level, at, range)).count();
    }

    /** Takes away the caster's other bolts near this one. Returns the damage they would have done. */
    static double devour(Bolt self, double range) {
        return BOLTS.stream().mapToDouble(b -> b.devouredBy(self, range)).sum();
    }

    /** Turns every other bolt and enemies' shot near this one into another kind. */
    static void turn(Bolt self, BoltParams into, double range, List<Bolt> out) {
        int most = into.explosion() > 4.0 || into.area().eats() > 0 ? BECOME_LARGE : BECOME_SMALL;
        for (Bolt b : BOLTS) {
            if (most > 0 && b.become(into, self, range, out)) {
                most--;
            }
        }
        for (OtherShots.Shot shot : OtherShots.near(self.level(), self.pos(), range)) {
            if (most > 0 && self.replace(shot, into, out)) {
                most--;
            }
        }
    }

    /** Everything in the air near a point that comes from the other side. */
    static List<OtherShots.Shot> hostile(ServerLevel level, Entity caster, Vec3 at, double range) {
        return shots(level, null, at, range).stream().filter(s -> !s.isFriendOf(caster)).toList();
    }

    /** Other bolts of the same caster nearby that do the same; each pair comes up for only one of the two. */
    static List<Bolt> partners(Bolt self, Extra kind, double range) {
        return BOLTS.stream().skip(BOLTS.indexOf(self) + 1L).filter(b -> b.isPartner(self, kind, range)).toList();
    }

    /** Whether something of this kind clings to a creature already. */
    static boolean clings(LivingEntity to, Extra kind) {
        return BOLTS.stream().anyMatch(b -> b.extras().clings(to, kind));
    }

    static boolean hasRoom(int pending) {
        return BOLTS.size() + pending < MAX_BOLTS;
    }

    /**
     * Pulls the trigger once on {@code stack}. Does nothing if the staff is still waiting out its cast
     * delay or recharge, or has no spells. Returns true if a shot was taken (even one where every spell
     * was skipped for lack of mana, which still moves the staff along its row).
     */
    public static boolean tryFire(ServerPlayer player, ItemStack stack) {
        if (Absence.isAway(player) || Thralls.isChanged(player)) {
            return false;
        }
        ServerLevel level = player.level();
        long now = level.getGameTime();
        StaffStack.shuffleOnce(stack);
        StaffData data = StaffStack.data(stack);
        if (!data.isReady(now)) {
            return false;
        }
        Loadout staff = StaffStack.loadout(stack);
        ShotRules rules = CasterRules.of(player, false);
        if (rules.unlimitedUses()) {
            staff = staff.unlimited();
        }
        if (!staff.canFire()) {
            return false;
        }
        StaffStats stats = staff.stats();
        ShotResult result = Shot.fire(staff, data.wandState(), data.manaNow(stats, now), rules,
                Surroundings.of(player, stack, staff, false));
        StaffStack.setData(stack, data.afterShot(result, now));
        Surroundings.pay(player, result.healthSpent());
        Purse.spend(player, result.goldSpent());
        List<SpellDef> row = staff.row();
        if (result.emissions().isEmpty() && result.castSlots().stream().anyMatch(i -> row.get(i).row() != null)) {
            player.sendOverlayMessage(Component.literal(status(staff, result))); // a refresh, say: it did its work
            return true;
        }
        if (result.emissions().isEmpty()) {
            // Every spell this pull reached was skipped for lack of mana (or there was nothing for a modifier to
            // change): the staff moved on but nothing flew.
            refuse(player, result.fizzles() == 0 ? "Nothing to cast"
                    : "Not enough mana (" + Math.round(result.manaLeft()) + "/" + Math.round(stats.manaMax()) + ")");
            return true;
        }

        // Bolts leave the staff's crystal and head for what the crosshair is on (StaffGeometry).
        Vec3 origin = StaffGeometry.castOrigin(player);
        Vec3 aim = StaffGeometry.aimFrom(player, origin);
        List<Emission> shot = result.emissions();
        launch(level, player, origin, aim, stats, shot);
        double recoil = shot.getFirst().mods().recoil(); // the same for the whole shot
        if (recoil != 0) {
            player.setDeltaMovement(player.getDeltaMovement().add(aim.normalize().scale(-recoil)));
            player.connection.send(new ClientboundSetEntityMotionPacket(player)); // their own client moves them
        }
        CasterRules.fired(player, result.emissions(), aim);

        // The swing on each cast needs nothing here: afterShot() counts the cast and stamps its time on the
        // staff, the item component reaches every client, and the client plays the next of three swings
        // (client/StaffSwing).

        player.sendOverlayMessage(Component.literal(status(staff, result)));
        return true;
    }

    /**
     * A creature pulls the trigger on a staff it carries, as Noita's enemies do with wands they pick up: the staff's own
     * mana, waits and uses count, perks don't. Its bolts hurt players.
     *
     * @param origin where the bolts start: the staff's crystal
     * @param target the point it aims at
     * @return true if a shot was taken; false while the staff waits or has nothing left to cast
     */
    public static boolean tryFire(Mob caster, ItemStack stack, Vec3 origin, Vec3 target) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return false;
        }
        long now = level.getGameTime();
        StaffStack.shuffleOnce(stack);
        StaffData data = StaffStack.data(stack);
        Loadout staff = StaffStack.loadout(stack);
        if (!data.isReady(now) || !staff.canFire()) {
            return false;
        }
        ShotResult result = Shot.fire(staff, data.wandState(), data.manaNow(staff.stats(), now), ShotRules.NONE,
                Surroundings.of(caster, stack, staff, false));
        StaffStack.setData(stack, data.afterShot(result, now));
        Surroundings.pay(caster, result.healthSpent());
        Vec3 aim = target.subtract(origin);
        aim = aim.lengthSqr() < 1.0e-6 ? caster.getLookAngle() : aim.normalize();
        if (!result.emissions().isEmpty()) {
            launch(level, caster, origin, aim, staff.stats(), result.emissions());
            Areas.shove(caster, aim.scale(-result.emissions().getFirst().mods().recoil()));
        }
        return true;
    }

    /** Sends a shot's bolts off, with one cast sound per spell family (a multicast of three sparks zaps once). */
    private static void launch(ServerLevel level, Entity caster, Vec3 origin, Vec3 aim, StaffStats stats,
                               List<Emission> shot) {
        List<String> families = new ArrayList<>();
        for (int i = 0; i < shot.size(); i++) {
            Bolt.spawn(level, caster, origin, Aim.of(aim, shot, i), shot.get(i), stats.spreadDeg(), BOLTS);
            BoltParams bolt = shot.get(i).spell().bolt();
            if (bolt != null && !families.contains(bolt.particle())) {
                families.add(bolt.particle());
                ModSounds.playCast(level, origin, bolt.particle(), 0.8f);
            }
        }
    }

    /** Whether a caster's blasts leave someone unhurt: players spare each other, unless friendly fire is on. */
    static boolean blastSpares(Entity caster, Entity target) {
        return caster != target && !FRIENDLY_FIRE && caster instanceof Player && target instanceof Player;
    }

    /** The same for bolts and areas, which also pass a creature's own kind ({@link CasterRules#sparing}). */
    static boolean spares(Entity caster, Entity target) {
        return blastSpares(caster, target) || caster != null && caster != target && CasterRules.spares(caster, target);
    }

    /** Live bolts this player has cast. */
    public static int countOf(ServerPlayer caster) {
        return (int) BOLTS.stream().filter(b -> b.castBy(caster)).count();
    }

    /** Fires one plain spell for a player from somewhere other than their staff: no mana, modifiers or spread. */
    public static void fireFrom(ServerPlayer caster, Vec3 origin, Vec3 aim, SpellDef spell) {
        fireFrom(caster, origin, aim, spell, Mods.NONE);
    }

    /** The same, with modifiers. */
    public static void fireFrom(ServerPlayer caster, Vec3 origin, Vec3 aim, SpellDef spell, Mods mods) {
        List<Bolt> fresh = new ArrayList<>();
        Bolt.spawn(caster.level(), caster, origin, aim, new Emission(spell, mods, TriggerKind.NONE, List.of()), 0.0,
                fresh);
        BOLTS.addAll(fresh);
    }

    /**
     * The casting button is down on this staff: fires if it can. {@code fresh} is true for a new press, which says why
     * if it can't; while the button is held it just keeps trying, so the message and click come once per press.
     */
    public static void pull(ServerPlayer player, ItemStack stack, boolean fresh) {
        String blocked = blockedReason(player, stack);
        if (blocked == null) {
            tryFire(player, stack);
        } else if (fresh) {
            refuse(player, blocked);
        }
    }

    /** Why this staff can't fire right now, or null if it can. */
    private static String blockedReason(ServerPlayer player, ItemStack stack) {
        Loadout staff = StaffStack.loadout(stack);
        if (!staff.hasSpells()) {
            return "This staff has no spells. Press I to add some.";
        }
        if (!staff.canFire() && !CasterRules.of(player, true).unlimitedUses()) {
            return "Every spell on this staff is used up";
        }
        StaffData data = StaffStack.data(stack);
        long now = player.level().getGameTime();
        if (data.isReady(now)) {
            return null;
        }
        String secs = String.format(java.util.Locale.ROOT, "%.1f s", (data.readyTick() - now) / 20.0);
        // After the last spell the staff goes back to its first slot and waits out the recharge; any other wait is
        // the cast delay between spells.
        return data.recharging() ? "Recharging: " + secs : "Cast delay: " + secs;
    }

    /** A refused pull: a red line where the mana line shows, and a short dull click only this player hears. */
    public static void refuse(ServerPlayer player, String reason) {
        player.sendOverlayMessage(Component.literal(reason).withStyle(ChatFormatting.RED));
        player.connection.send(new ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.DISPENSER_FAIL), SoundSource.PLAYERS,
                player.getX(), player.getY(), player.getZ(), 0.35f, 1.7f, player.getRandom().nextLong()));
    }

    /**
     * "Mana 45/100 | next: Fire Bolt", with "(out of mana)" or "(recharging)" where it applies. A shuffle staff doesn't
     * give away what comes next.
     */
    private static String status(Loadout staff, ShotResult result) {
        StringBuilder sb = new StringBuilder("Mana ")
                .append(Math.round(result.manaLeft())).append('/').append(Math.round(staff.stats().manaMax()));
        if (result.reloaded()) {
            sb.append(" | recharging");
        } else if (!staff.stats().shuffle()) {
            int next = result.next().pos(); // never a spent spell, and in slot order the place is the row index
            sb.append(" | next: ").append(staff.row().get(next).displayName());
        }
        if (result.fizzles() > 0) {
            sb.append(" (out of mana)");
        }
        return sb.toString();
    }

    /**
     * A kick (rules/Kick) sends every fused bomb within {@code radius} of {@code foot} flying. Other bolts are magic,
     * not objects, and ignore it. Returns true if there was one.
     */
    public static boolean kickBombs(ServerLevel level, Vec3 foot, double radius, Vec3 velocity) {
        boolean any = false;
        for (Bolt bolt : BOLTS) {
            any |= bolt.kick(level, foot, radius, velocity);
        }
        return any;
    }

    /** Sets off everything lying in wait within {@code radius} of {@code at}; {@code onlyOf} limits it to one caster's. */
    static void setOff(ServerLevel level, Vec3 at, double radius, UUID onlyOf) {
        for (Bolt bolt : BOLTS) {
            bolt.setOff(level, at, radius, onlyOf);
        }
    }

    /** Puts every other bolt within {@code radius} at {@code at}. */
    static void gather(ServerLevel level, Bolt self, Vec3 at, double radius) {
        for (Bolt bolt : BOLTS) {
            if (bolt != self) {
                bolt.gather(level, at, radius);
            }
        }
    }

    /** Bends the way of every other bolt within {@code radius} ({@link Areas#pull}). */
    static void drag(ServerLevel level, Bolt self, Vec3 at, double radius, double strength) {
        for (Bolt bolt : BOLTS) {
            if (bolt != self) {
                bolt.drag(level, at, radius, strength);
            }
        }
    }

    /** This caster's bolts in the air within {@code radius} of {@code at}. */
    public static List<AirBolt> near(ServerPlayer caster, Vec3 at, double radius) {
        return BOLTS.stream().filter(b -> b.castBy(caster) && b.isLoose(caster.level(), at, radius))
                .map(b -> (AirBolt) b).toList();
    }

    /** Where this world's bombs are: what {@link #kickBombs} can move. */
    public static List<Vec3> bombs(ServerLevel level) {
        return BOLTS.stream().filter(b -> b.isBombIn(level)).map(Bolt::pos).toList();
    }

    private static void clearAll() {
        BOLTS.clear();
        HugeBlasts.clear();
        Curses.clear();
    }

    /** Everything in the air around a point that a spell can stop or bend: bolts, and other mods' shots. */
    static List<OtherShots.Shot> shots(ServerLevel level, Bolt self, Vec3 at, double radius) {
        List<OtherShots.Shot> found = new ArrayList<>(OtherShots.near(level, at, radius));
        for (Bolt bolt : BOLTS) {
            if (bolt != self && bolt.isIn(level) && bolt.pos().distanceToSqr(at) <= radius * radius) {
                OtherShots.Shot shot = bolt.asShot();
                if (shot != null) {
                    found.add(shot);
                }
            }
        }
        return found;
    }


    /** The oldest endless bolts make room for new ones, so that everybody can still cast. */
    private static void limitEndless() {
        List<Bolt> endless = BOLTS.stream().filter(Bolt::isEndless).toList();
        for (int i = 0; i < endless.size(); i++) {
            if (i < endless.size() - MAX_ENDLESS || endless.get(i).isForgotten(ENDLESS_RANGE)) {
                endless.get(i).drop();
            }
        }
    }

    private static void tick(MinecraftServer server) {
        HugeBlasts.tick();
        List<Bolt> spawned = new ArrayList<>();
        Iterator<Bolt> bolts = BOLTS.iterator();
        while (bolts.hasNext()) {
            if (bolts.next().tick(spawned)) {
                bolts.remove();
            }
        }
        BOLTS.addAll(spawned);
        limitEndless();
        Curses.tick();
        Absence.tick();
        Passives.tick(server);
        Glow.tick();

        // Held-staff sparkles are client-side (client/StaffAmbient): no packets for them.
    }
}
