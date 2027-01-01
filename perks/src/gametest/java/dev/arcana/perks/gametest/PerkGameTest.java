package dev.arcana.perks.gametest;

import dev.arcana.materials.world.Shocks;
import dev.arcana.perks.spirit.SmallSpirit;
import net.minecraft.world.entity.LivingEntity;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.bestiary.engine.EnemyType;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.arcana.materials.flask.Flasks;
import dev.arcana.materials.flask.Drinking;
import dev.arcana.materials.sim.Cells;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import dev.arcana.bestiary.api.AirShot;
import dev.arcana.bestiary.api.EnemyHooks;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.materials.sim.Stomach;
import dev.arcana.perks.engine.BellyRules;
import dev.arcana.perks.state.BellyPerks;
import dev.arcana.perks.state.BombThrows;
import dev.arcana.perks.state.PerkBlasts;
import dev.arcana.perks.state.GoldPerks;
import dev.arcana.bestiary.gold.GoldNugget;
import dev.arcana.bestiary.api.GoldHooks;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.combat.EnemyDamage;
import dev.arcana.bestiary.combat.Shots;
import dev.arcana.bestiary.engine.EnemyShot;
import dev.arcana.bestiary.engine.Herd;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.perks.engine.AllyRules;
import dev.arcana.perks.registry.PerkItems;
import dev.arcana.perks.spirit.Weaver;
import dev.arcana.perks.state.Allies;
import dev.arcana.perks.state.Legs;
import dev.arcana.perks.state.SkyBeam;
import dev.arcana.perks.state.Spores;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.registry.ModDamage;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Bleeding;
import dev.arcana.materials.world.StainEffects;
import dev.arcana.perks.engine.MatterRules;
import dev.arcana.perks.state.MatterPerks;
import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.perks.state.FarGrasp;
import dev.arcana.perks.state.RunData;
import dev.arcana.perks.state.SearingRay;
import dev.arcana.perks.state.StingingWake;
import dev.arcana.perks.state.WhenHurt;
import dev.arcana.perks.spirit.CopycatSpirit;
import dev.arcana.perks.spirit.FamishedSpirit;
import dev.arcana.perks.state.FoePerks;
import dev.arcana.perks.state.Wards;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CastManager;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.component.StaffData;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.ShotRules;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.engine.StaffStats;
import dev.arcana.staves.engine.StaffTier;
import dev.arcana.staves.registry.ModComponents;
import dev.arcana.staves.registry.ModItems;
import dev.arcana.staves.rules.Kick;
import dev.arcana.staves.rules.Levitation;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Altars, rerolls and what perks do to a player, checked in a real headless world:
 * {@code ./gradlew :perks:runLoadCheck}. Every test starts a run of its own and does all its work in one tick, so
 * they don't get in each other's way. What only a client shows (icons, texts, the sightline) is not covered here.
 */
public class PerkGameTest {

    private static final BlockPos ALTAR = new BlockPos(3, 1, 3);

    private interface Body {
        void run(MinecraftServer server, List<ServerPlayer> players);
    }

    /** Runs a test in a fresh run with this many players in it, and sends them away again. */
    private static void with(GameTestHelper t, int count, Body body) {
        MinecraftServer server = t.getLevel().getServer();
        List<ServerPlayer> players = new ArrayList<>();
        try {
            for (int i = 0; i < count; i++) {
                ServerPlayer p = t.makeMockServerPlayerInLevel();
                p.getAbilities().invulnerable = false;
                // Nothing hurts a player whose client is still loading: say that it's done.
                p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
                players.add(p);
            }
            PerkManager.newRun(server, 42);
            body.run(server, players);
        } finally {
            players.forEach(server.getPlayerList()::remove);
            PerkManager.newRun(server, 42); // or the next test's players would have these perks
        }
        t.succeed();
    }

    /**
     * For a test that goes on over several ticks, in an environment of its own: a player in a fresh run. Perks belong to the
     * run, which is saved in the test world, so without this they would come from another test or even from the last check.
     */
    private static ServerPlayer alone(GameTestHelper t) {
        PerkManager.newRun(t.getLevel().getServer(), 42);
        return t.makeMockServerPlayerInLevel();
    }

    /** The end of such a test: the players go, and so do the perks. */
    private static void leave(GameTestHelper t, ServerPlayer... players) {
        MinecraftServer server = t.getLevel().getServer();
        List.of(players).forEach(server.getPlayerList()::remove);
        PerkManager.newRun(server, 42);
    }

    private static void rightClick(PerkPickup pickup, ServerPlayer player) {
        pickup.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    private static List<PerkPickup> altar(GameTestHelper t) {
        return PerkAltars.fill(t.getLevel(), t.absolutePos(ALTAR), Direction.NORTH);
    }

    private static List<PerkPickup> left(GameTestHelper t) {
        return PerkAltars.perksAt(t.getLevel(), t.absolutePos(ALTAR));
    }

    @GameTest
    public void takingOnePerkMakesTheOthersVanish(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            List<PerkPickup> row = altar(t);
            t.assertValueEqual(row.size(), 3, "perks at an altar");
            Set<Perk> kinds = new HashSet<>(row.stream().map(PerkPickup::perk).toList());
            t.assertValueEqual(kinds.size(), 3, "different perks");
            // A Lucky Altars or a Blind Bargain would have more to say here; take another one.
            PerkPickup pick = row.stream().filter(p -> !p.perk().worldwide() && !p.perk().oneOff()).findFirst().orElseThrow();
            Perk perk = pick.perk();
            rightClick(pick, ann);
            t.assertValueEqual(PerkManager.taken(ann), List.of(perk.id()), "the player's perks");
            t.assertTrue(left(t).isEmpty() && row.stream().allMatch(PerkPickup::isRemoved), "the others vanish");
            rightClick(pick, ann);
            t.assertValueEqual(PerkManager.taken(ann).size(), 1, "a taken perk can't be taken again");
        });
    }

    @GameTest
    public void onePickForEveryone(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ServerPlayer ben = players.get(1);
            List<PerkPickup> row = altar(t);
            List<PerkPickup> plain = row.stream().filter(p -> !p.perk().worldwide() && !p.perk().oneOff()).toList();
            PerkPickup pick = plain.getFirst();
            String id = pick.perk().id();
            // Both in the same tick, Ben for another one.
            rightClick(pick, ann);
            row.stream().filter(p -> p != pick).forEach(p -> rightClick(p, ben));
            t.assertValueEqual(PerkManager.taken(ann), List.of(id), "Ann's perks");
            t.assertValueEqual(PerkManager.taken(ben), List.of(id), "Ben's perks");
            t.assertValueEqual(PerkManager.takenBy(ben), List.of(ann.getName().getString()), "who took it");
            t.assertTrue(left(t).isEmpty(), "the altar is finished for both");
            t.assertValueEqual(PerkAltars.reroll(ben, t.absolutePos(ALTAR)), 0, "and can't be rerolled by the other");
        });
    }

    @GameTest
    public void oneOffChangesReachEachPlayerOnce(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ServerPlayer ben = players.get(1);
            ann.snapTo(aloft(t, 180), 0, 0);
            ben.snapTo(aloft(t, 180).add(12, 0, 0), 0, 0);
            ItemStack hers = staff("spark_bolt");
            ItemStack his = staff("spark_bolt");
            players.forEach(p -> p.getInventory().clearContent());
            ann.setItemInHand(InteractionHand.MAIN_HAND, hers);
            int slots = StaffStack.stats(hers).capacity();
            PerkManager.take(ann, Perks.STOUT_HEART);
            near(t, ann.getMaxHealth(), 150, "Ann's maximum");
            near(t, ben.getMaxHealth(), 150, "Ben's maximum");
            PerkManager.take(ann, Perks.ROOMY_STAVES);
            int more = StaffStack.stats(hers).capacity();
            t.assertTrue(more > slots, "Ann's staff has more slots");
            ben.setItemInHand(InteractionHand.MAIN_HAND, his);
            PerkManager.changed(server);
            int late = StaffStack.stats(his).capacity();
            t.assertTrue(late > slots, "Ben's too, once he carries one");
            PerkManager.changed(server);
            PerkManager.changed(server);
            t.assertTrue(StaffStack.stats(hers).capacity() == more && StaffStack.stats(his).capacity() == late, "only once");
            near(t, ben.getMaxHealth(), 150, "and so is the health");

            // Who takes a staff perk with an empty hand wastes it, as in Noita; the other one doesn't.
            ann.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            double mana = StaffStack.stats(his).manaMax();
            PerkManager.take(ann, Perks.DEEP_WELL);
            t.assertTrue(StaffStack.stats(his).manaMax() > mana, "Deep Well in Ben's staff");
            ann.setItemInHand(InteractionHand.MAIN_HAND, hers);
            PerkManager.changed(server);
            t.assertValueEqual(StaffStack.stats(hers).capacity(), more, "wasted for Ann");
            t.getLevel().getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(20)).forEach(Entity::discard);
        });
    }

    @GameTest
    public void giftsComeOncePerPick(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ann.snapTo(aloft(t, 190), 0, 0);
            players.get(1).snapTo(aloft(t, 190).add(3, 0, 0), 0, 0);
            for (Perk perk : List.of(Perks.SKYFALL_STONE, Perks.OOZE_GARDEN, Perks.QUEASY_VERMIN, Perks.FULL_BELLY)) {
                PerkManager.take(ann, perk);
                PerkManager.changed(server);
                List<ItemEntity> items = t.getLevel().getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(8));
                t.assertValueEqual(items.size(), 1, "things that " + perk.name() + " gives");
                items.forEach(Entity::discard);
            }
            t.assertTrue(players.stream().allMatch(p -> Drinking.of(p).fullness() >= 0.75), "but both are well fed");
            // The same for what comes out of a kill beside both.
            PerkManager.clear(server);
            PerkManager.take(ann, Perks.RESTLESS_DEAD);
            int ghosts = FoePerks.ghosts();
            Zombie foe = enemy(t, ann.position().add(0, 0, 3));
            foe.hurtServer(t.getLevel(), t.getLevel().damageSources().generic(), 5000);
            t.assertValueEqual(FoePerks.ghosts(), ghosts + 1, "ghosts after a kill near both");
            foe.discard();
        });
    }

    @GameTest
    public void joiningLateAndLeaving(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            PerkManager.take(ann, Perks.STOUT_HEART);
            PerkManager.take(ann, Perks.STOUT_HEART);
            PerkManager.take(ann, Perks.SECOND_WIND);
            PerkManager.take(ann, Perks.BRITTLE_FURY);
            ServerPlayer cat = t.makeMockServerPlayerInLevel();
            players.add(cat);
            t.assertValueEqual(PerkManager.taken(cat), PerkManager.taken(ann), "the perks of who comes late");
            double gained = PerkManager.run(server).healthGained(ann.getUUID());
            near(t, PerkManager.run(server).healthGained(cat.getUUID()), gained, "health gained, as if there from the start");
            near(t, cat.getMaxHealth(), 50, "but Brittle Fury holds for both");
            t.assertTrue(PerkManager.run(server).useSecondWind(cat.getUUID()), "a Second Wind of their own");
            PerkManager.changed(server);
            t.assertTrue(PerkManager.has(ann, Perks.SECOND_WIND) && !PerkManager.has(cat, Perks.SECOND_WIND), "Ann keeps hers");

            // Saved, loaded, and back: nothing lost, nothing doubled.
            Tag saved = RunData.RUN_CODEC.encodeStart(NbtOps.INSTANCE, PerkManager.run(server)).getOrThrow();
            PerkRun back = RunData.RUN_CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            t.assertTrue(back.owed(cat.getUUID()).isEmpty() && back.owed(ann.getUUID()).isEmpty(), "nothing is owed twice");
            t.assertValueEqual(back.perksOf(cat.getUUID()), PerkManager.taken(cat), "her perks after loading");
            t.assertFalse(PerkManager.run(server).join(cat.getUUID()), "she is part of the run when she comes back");

            // The dead wait for theirs.
            cat.setHealth(0);
            PerkManager.take(ann, Perks.STOUT_HEART);
            t.assertTrue(PerkManager.has(cat, Perks.STOUT_HEART) && PerkManager.run(server).owed(cat.getUUID()).size() == 1,
                    "a perk taken while she is dead");
            cat.setHealth(10);
            PerkManager.changed(server);
            t.assertTrue(PerkManager.run(server).owed(cat.getUUID()).isEmpty(), "comes when she is back");
        });
    }

    @GameTest
    public void aWorldWithSeparatePerksBecomesShared(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            String ann = players.get(0).getUUID().toString();
            String ben = players.get(1).getUUID().toString();
            String old = "{'seed':5,'altar_next':6,'rerolls':1,'taken':{'" + ann + "':['keen_strikes','keen_strikes'],'" + ben
                    + "':['keen_strikes','stout_heart']},'health_gained':{'" + ben + "':0.5}}";
            PerkRun run = RunData.RUN_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(old.replace('\'', '"'))).getOrThrow();
            t.assertValueEqual(run.count(Perks.KEEN_STRIKES) + " " + run.count(Perks.STOUT_HEART), "2 1", "copies");
            t.assertTrue(run.owed(players.get(0).getUUID()).equals(List.of(Perks.STOUT_HEART))
                    && run.owed(players.get(1).getUUID()).isEmpty(), "Ann is owed what only Ben had");
            Tag saved = RunData.RUN_CODEC.encodeStart(NbtOps.INSTANCE, run).getOrThrow();
            PerkRun again = RunData.RUN_CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            t.assertTrue(again.picks().equals(run.picks()) && again.members().equals(run.members()), "and saved in the new way");
        });
    }

    @GameTest
    public void luckyAltarsCanLeaveTheOthers(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            for (int i = 0; i < 6; i++) {
                PerkManager.take(ann, Perks.LUCKY_ALTARS);
            }
            int stayed = 0;
            for (int i = 0; i < 40; i++) {
                PerkPickup pick = altar(t).getFirst();
                rightClick(pick, ann);
                stayed += left(t).isEmpty() ? 0 : 1;
            }
            t.assertTrue(stayed >= 30, "with six Lucky Altars the others nearly always stay: " + stayed + " of 40");
        });
    }

    @GameTest
    public void rerollSwapsWhatIsLeft(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            BlockPos at = t.absolutePos(ALTAR);
            t.assertValueEqual(PerkAltars.reroll(ann, at), 0, "nothing to reroll without an altar");
            List<PerkPickup> row = altar(t);
            List<Vec3> places = row.stream().map(PerkPickup::position).toList();
            List<Perk> offers = PerkManager.run(server).offers();
            t.assertValueEqual(PerkAltars.reroll(ann, at), 3, "perks swapped");
            t.assertValueEqual(row.stream().map(PerkPickup::perk).toList(), offers.reversed().subList(0, 3),
                    "taken from the back of the list");
            t.assertValueEqual(row.stream().map(PerkPickup::position).toList(), places, "in the same places");
            t.assertValueEqual(PerkManager.run(server).rerollPrice(), 200L, "the price has doubled");
            PerkAltars.clear(t.getLevel(), at);
        });
    }

    @GameTest
    public void breakingTheAltarTakesItsPerksAway(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            t.setBlock(ALTAR, PerkBlocks.PERK_ALTAR);
            List<PerkPickup> row = altar(t);
            t.getLevel().destroyBlock(t.absolutePos(ALTAR), false);
            t.assertTrue(row.stream().allMatch(PerkPickup::isRemoved), "no perks without their altar");
        });
    }

    @GameTest
    public void rerollStoneShowsItCanBeUsed(GameTestHelper t) {
        TagKey<Block> interactable = TagKey.create(Registries.BLOCK, ArcanaStaves.id("interactable"));
        t.assertTrue(PerkBlocks.REROLL_STONE.defaultBlockState().is(interactable), "the reroll stone gets an outline");
        t.assertTrue(Blocks.CHEST.defaultBlockState().is(interactable), "and chests keep theirs");
        t.succeed();
    }

    private static float hurt(ServerPlayer player, DamageSource source, float amount) {
        player.setHealth(player.getMaxHealth());
        player.damageCooldownTime = 0; // no grace period from the hit before
        player.hurtServer(player.level(), source, amount);
        return player.getMaxHealth() - player.getHealth();
    }

    @GameTest
    public void protections(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            DamageSources by = t.getLevel().damageSources();
            // The game's own numbers count five times, and players take 40% of an explosion (bestiary, HitRules).
            t.assertValueEqual(hurt(ann, by.onFire(), 4), 20.0F, "burning hurts");
            t.assertValueEqual(hurt(ann, by.explosion(null, null), 5), 10.0F, "explosions hurt");
            PerkManager.take(ann, Perks.FIREPROOF);
            PerkManager.take(ann, Perks.BLASTPROOF);
            t.assertValueEqual(hurt(ann, by.onFire(), 4), 0.0F, "burning with Fireproof");
            t.assertValueEqual(hurt(ann, by.inFire(), 4), 0.0F, "standing in fire with Fireproof");
            t.assertValueEqual(hurt(ann, by.lava(), 4), 20.0F, "lava with Fireproof");
            t.assertValueEqual(hurt(ann, by.explosion(null, null), 4), 0.0F, "explosions with Blastproof");
            t.assertValueEqual(hurt(ann, by.generic(), 4), 20.0F, "anything else");
            t.assertTrue(t.getLevel().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                    .getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaStaves.id("spell_blast")))
                    .is(DamageTypeTags.IS_EXPLOSION), "a spell's blast counts as an explosion");
        });
    }

    @GameTest
    public void insulatedAgainstLightningOnly(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            t.assertTrue(hurt(ann, EnemyDamage.hit(level, null, EnemyShot.STORM_ORB), 10) > 0, "a storm orb hurts");
            PerkManager.take(ann, Perks.INSULATED);
            t.assertValueEqual(hurt(ann, EnemyDamage.hit(level, null, EnemyShot.STORM_ORB), 10), 0.0F, "but not now");
            t.assertTrue(hurt(ann, EnemyDamage.blast(level, null, EnemyShot.STORM_ORB), 10) > 0, "its blast does");
            t.assertTrue(hurt(ann, EnemyDamage.hit(level, null, EnemyShot.BOULDER), 10) > 0, "and so does a rock");
        });
    }

    @GameTest(environment = "arcana_perks_gametest:alone_1")
    public void bombsAreThrownByHand(GameTestHelper t) {
        ServerPlayer ann = alone(t);
        ann.snapTo(aloft(t, 30), 0, 0);
        ItemStack bomb = SpellStack.of(Spells.BOMB.id());
        int full = SpellStack.uses(bomb);
        t.assertTrue(!BombThrows.toss(ann, bomb), "not without the perk");
        PerkManager.take(ann, Perks.POCKET_BOMBS);
        t.assertTrue(!BombThrows.toss(ann, SpellStack.of(Spells.SPARK_BOLT.id())), "a spark is no bomb");
        t.assertTrue(BombThrows.toss(ann, bomb) && CastManager.countOf(ann) == 1, "a bomb flies");
        t.assertValueEqual(SpellStack.uses(bomb), full - 1, "uses left");
        t.assertTrue(!BombThrows.toss(ann, bomb), "the next one takes a moment");
        ItemStack none = SpellStack.of(Spells.BOMB.id());
        none.set(ModComponents.SPELL_USES, 0);
        ann.getCooldowns().removeCooldown(ann.getCooldowns().getCooldownGroup(none));
        t.assertTrue(!BombThrows.toss(ann, none) && !none.isEmpty(), "an empty one stays, but does nothing");
        leave(t, ann);
        t.succeed();
    }

    @GameTest
    public void echoingSpellsMakeProjectilesHurtMore(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            DamageSources by = t.getLevel().damageSources();
            t.assertValueEqual(hurt(ann, by.mobProjectile(ann, null), 4), 20.0F, "an arrow");
            PerkManager.take(ann, Perks.ECHOING_SPELLS);
            t.assertValueEqual(hurt(ann, by.mobProjectile(ann, null), 4), 25.0F, "an arrow with Echoing Spells");
            t.assertValueEqual(hurt(ann, by.generic(), 4), 20.0F, "other damage stays the same");
        });
    }

    @GameTest
    public void attributesComeAndGo(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            double walk = ann.getAttributeValue(Attributes.MOVEMENT_SPEED);
            PerkManager.take(ann, Perks.FLEET_FEET);
            PerkManager.take(ann, Perks.FLEET_FEET);
            PerkManager.take(ann, Perks.UNSHAKEN);
            t.assertTrue(Math.abs(ann.getAttributeValue(Attributes.MOVEMENT_SPEED) - 2 * walk) < 1e-6, "twice as fast");
            t.assertValueEqual(ann.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 1.0, "knockback resistance");
            ann.setDeltaMovement(Vec3.ZERO);
            ann.knockback(1.0, 1.0, 0.0, t.getLevel().damageSources().generic(), 1.0F);
            t.assertValueEqual(ann.getDeltaMovement(), Vec3.ZERO, "movement after a push");
            PerkManager.clear(ann.level().getServer());
            t.assertTrue(Math.abs(ann.getAttributeValue(Attributes.MOVEMENT_SPEED) - walk) < 1e-6, "normal speed again");
            t.assertValueEqual(ann.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, "and no resistance");
        });
    }

    @GameTest
    public void perksReachTheStaff(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            t.assertTrue(CasterRules.of(ann, false) == ShotRules.NONE, "no perks, no change");
            PerkManager.take(ann, Perks.KEEN_STRIKES);
            PerkManager.take(ann, Perks.RICOCHET);
            PerkManager.take(ann, Perks.ECHOING_SPELLS);
            ShotRules rules = CasterRules.of(ann, false);
            t.assertTrue(rules.start().critChance() > 0, "critical chance");
            t.assertValueEqual(rules.perProjectile().apply(Mods.NONE).bounces(), 3, "bounces");
            int echoes = 0;
            for (int i = 0; i < 200; i++) {
                echoes += CasterRules.of(ann, false).repeats();
                t.assertValueEqual(CasterRules.of(ann, true).repeats(), 0, "echoes in the aim preview");
            }
            t.assertTrue(echoes > 60 && echoes < 140, "about half of the shots echo: " + echoes + " of 200");
        });
    }

    // ---- Health ----

    private static void near(GameTestHelper t, double value, double expected, String what) {
        t.assertTrue(Math.abs(value - expected) < 0.01, what + ": " + value + ", expected " + expected);
    }

    /** A hit in our points that nothing of the game's own changes. */
    private static void hit(ServerPlayer player, float amount) {
        player.damageCooldownTime = 0;
        player.hurtServer(player.level(), player.damageSources().generic(), amount / 5);
    }

    private static Zombie enemy(GameTestHelper t, Vec3 at) {
        Zombie enemy = TestEnemy.TYPE.create(t.getLevel(), EntitySpawnReason.NATURAL);
        enemy.setNoAi(true);
        enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
        enemy.setHealth(200);
        enemy.snapTo(at);
        t.getLevel().addFreshEntity(enemy);
        return enemy;
    }

    /** High above the other tests, where blasts and spells don't reach them. */
    private static Vec3 aloft(GameTestHelper t, double up) {
        return t.absoluteVec(new Vec3(3.5, up, 3.5));
    }

    private static ItemStack staff(String... spells) {
        ItemStack staff = new ItemStack(ModItems.staff(StaffTier.APPRENTICE));
        staff.set(ModComponents.STAFF_DATA, StaffData.EMPTY.withSpells(List.of(spells)));
        return staff;
    }

    @GameTest
    public void stoutHeartsAddHalfOfWhatYouHave(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            hit(ann, 40);
            PerkManager.take(ann, Perks.STOUT_HEART);
            near(t, ann.getMaxHealth(), 150, "maximum with one");
            near(t, ann.getHealth(), 110, "health grows by as much");
            PerkManager.take(ann, Perks.STOUT_HEART);
            near(t, ann.getMaxHealth(), 225, "maximum with two");
            t.assertTrue(ann.getAttribute(Attributes.MAX_HEALTH).getPermanentModifiers().size() == 1,
                    "saved with the player, or logging in would cut their health to 100");
            PerkManager.take(ann, Perks.BRITTLE_FURY);
            near(t, ann.getMaxHealth(), 50, "maximum with Brittle Fury");
            near(t, ann.getHealth(), 50, "health with Brittle Fury");
            PerkManager.take(ann, Perks.STOUT_HEART);
            near(t, ann.getMaxHealth(), 50, "nothing raises it past that");
            PerkManager.clear(ann.level().getServer());
            near(t, ann.getMaxHealth(), 100, "maximum without perks");
        });
    }

    @GameTest
    public void lastThreadThenSecondWindThenDeath(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            PerkManager.take(ann, Perks.LAST_THREAD);
            PerkManager.take(ann, Perks.SECOND_WIND);
            hit(ann, 500);
            near(t, ann.getHealth(), 1, "Last Thread leaves 1");
            t.assertTrue(PerkManager.has(ann, Perks.SECOND_WIND), "Second Wind isn't used up yet");
            hit(ann, 500);
            near(t, ann.getHealth(), 100, "Second Wind gives 100");
            t.assertFalse(PerkManager.has(ann, Perks.SECOND_WIND), "and is spent");
            t.assertTrue(PerkManager.taken(ann).contains(PerkRun.SPENT_WIND), "but still shown");
            hit(ann, 500);
            near(t, ann.getHealth(), 1, "Last Thread again: it never wears out");
            hit(ann, 500);
            t.assertTrue(ann.isDeadOrDying(), "no more lives");
        });
    }

    @GameTest
    public void killCommandsAreNotCheated(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            PerkManager.take(ann, Perks.LAST_THREAD);
            PerkManager.take(ann, Perks.SECOND_WIND);
            ann.kill(ann.level());
            t.assertTrue(ann.isDeadOrDying(), "/kill kills");
        });
    }

    @GameTest
    public void desperatePowerNeedsLowHealth(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            PerkManager.take(ann, Perks.DESPERATE_POWER);
            near(t, CasterRules.of(ann, false).start().damageMult(), 1, "healthy");
            hit(ann, 80);
            near(t, CasterRules.of(ann, false).start().damageMult(), 3, "at 20 health");
        });
    }

    @GameTest
    public void startledBlinkMovesYou(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 60));
            Vec3 from = ann.position();
            PerkManager.take(ann, Perks.STARTLED_BLINK);
            hit(ann, 50);
            near(t, ann.getHealth(), 60, "a fifth less damage");
            WhenHurt.tick(server);
            double moved = ann.position().distanceTo(from);
            t.assertTrue(moved > 7.9 && moved < 24.1, "somewhere else nearby: " + moved);
            Vec3 there = ann.position();
            hit(ann, 5);
            WhenHurt.tick(server);
            t.assertValueEqual(ann.position(), there, "not again within half a second");
        });
    }

    @GameTest
    public void shortFuseHurtsWhatIsAround(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ServerPlayer ben = players.get(1);
            ann.snapTo(aloft(t, 60));
            ben.snapTo(aloft(t, 60).add(0, 0, 2));
            Zombie enemy = enemy(t, aloft(t, 60).add(2, 0, 0));
            PerkManager.take(ann, Perks.SHORT_FUSE);
            ann.damageCooldownTime = 0;
            ann.hurtServer(ann.level(), ann.damageSources().indirectMagic(ann, ann), 10);
            WhenHurt.tick(server);
            near(t, enemy.getHealth(), 200, "hurting yourself sets nothing off");
            hit(ann, 10);
            WhenHurt.tick(server);
            t.assertTrue(enemy.getHealth() < 190, "the blast hurts an enemy: " + enemy.getHealth());
            near(t, ann.getHealth(), 80, "not its owner");
            near(t, ben.getHealth(), 100, "nor the other player");
            near(t, ben.getDeltaMovement().length(), 0, "who isn't pushed either");
            enemy.discard();
        });
    }

    // ---- Around you ----

    @GameTest
    public void heavyBootsKickHarder(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 45), 0, 20); // facing south
            Zombie enemy = enemy(t, aloft(t, 45).add(0, 0, 1.3));
            t.assertTrue(Kick.land(ann), "the kick lands");
            near(t, enemy.getHealth(), 199, "a plain kick is a shove");
            double plain = enemy.getDeltaMovement().z;
            enemy.setDeltaMovement(Vec3.ZERO);
            PerkManager.take(ann, Perks.HEAVY_BOOTS);
            enemy.damageCooldownTime = 0;
            Kick.land(ann);
            near(t, enemy.getHealth(), 183, "15 more damage");
            t.assertTrue(enemy.getDeltaMovement().z > plain * 1.2, "and a harder shove");
            enemy.discard();
        });
    }

    @GameTest
    public void searingRayBurnsAndCuts(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 30), 0, 0);
            BlockPos ahead = BlockPos.containing(ann.getEyePosition().add(0, 0, 4));
            BlockPos.betweenClosed(ahead.offset(-1, -1, 0), ahead.offset(1, 1, 0))
                    .forEach(p -> t.getLevel().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState()));
            Zombie enemy = enemy(t, aloft(t, 30).add(0, 0, 2));
            PerkManager.take(ann, Perks.SEARING_RAY);
            ann.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // new players start with one
            SearingRay.tick(ann, 0);
            near(t, enemy.getHealth(), 200, "nothing without a staff in hand");
            ann.setItemInHand(InteractionHand.MAIN_HAND, staff("spark_bolt"));
            SearingRay.tick(ann, 0);
            near(t, enemy.getHealth(), 194, "it burns");
            t.assertValueEqual(BlockPos.betweenClosedStream(ahead.offset(-1, -1, 0), ahead.offset(1, 1, 0))
                    .filter(p -> !t.getLevel().getBlockState(p).is(Blocks.STONE)).count(), 1L, "and cuts one block at a time");
            enemy.discard();
        });
    }

    @GameTest
    public void copycatSpiritRemembersSpells(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 30), 0, 0);
            PerkManager.take(ann, Perks.COPYCAT_SPIRIT);
            PerkManager.take(ann, Perks.COPYCAT_SPIRIT);
            CopycatSpirit.keepCompany(ann);
            t.assertValueEqual(CopycatSpirit.of(ann).size(), 2, "one spirit per copy");
            CopycatSpirit spirit = CopycatSpirit.of(ann).getFirst();
            t.assertValueEqual(spirit.memory(), Spells.SPARK_BOLT, "it starts with a Spark Bolt");
            t.assertTrue(CastManager.tryFire(ann, staff("magic_arrow")), "the staff fires");
            t.assertValueEqual(spirit.memory(), Spells.MAGIC_ARROW, "then it knows your spell");
            PerkManager.clear(ann.level().getServer());
            CopycatSpirit.keepCompany(ann);
            t.assertTrue(spirit.isRemoved() && CopycatSpirit.of(ann).isEmpty(), "gone without the perk");
        });
    }

    /**
     * The plain spell a spirit fires really flies and hurts. Takes several ticks, so it has an environment of its own:
     * tests in another one don't run at the same time, and their runs don't get this player as a member.
     */
    @GameTest(environment = "arcana_perks_gametest:alone_2")
    public void aSpellFiredFromElsewhereHits(GameTestHelper t) {
        ServerPlayer ann = alone(t);
        ann.snapTo(aloft(t, 30));
        Vec3 from = aloft(t, 32);
        Zombie enemy = enemy(t, aloft(t, 31).add(0, 0, 5));
        enemy.setNoGravity(true);
        CastManager.fireFrom(ann, from, new Vec3(0, 0, 1), Spells.SPARK_BOLT);
        t.runAfterDelay(8, () -> {
            near(t, enemy.getHealth(), 197, "a Spark Bolt's damage");
            enemy.discard();
            leave(t, ann);
            t.succeed();
        });
    }

    @GameTest
    public void eyesAndLungs(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            t.assertFalse(ann.canBreatheUnderwater() || ann.hasEffect(MobEffects.NIGHT_VISION), "nothing to begin with");
            PerkManager.take(ann, Perks.DEEP_BREATH);
            PerkManager.take(ann, Perks.OWL_EYES);
            t.assertTrue(ann.canBreatheUnderwater() && ann.hasEffect(MobEffects.NIGHT_VISION), "both work");
            PerkManager.clear(ann.level().getServer());
            t.assertFalse(ann.canBreatheUnderwater() || ann.hasEffect(MobEffects.NIGHT_VISION), "and end with the perks");
        });
    }

    @GameTest
    public void brittleFuryWidensBlasts(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            PerkManager.take(ann, Perks.BRITTLE_FURY);
            near(t, CasterRules.of(ann, false).start().damageMult(), 5, "five times the damage");
        });
    }

    // ---- Staves ----

    @GameTest
    public void staffPerksChangeTheStaves(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 30), 0, 0);
            ItemStack held = staff("spark_bolt", "bomb", "fire_bolt");
            ItemStack other = staff("spark_bolt");
            ann.getInventory().clearContent();
            ann.getInventory().setItem(20, other);
            ann.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            StaffStats before = StaffStack.stats(other);

            PerkManager.take(ann, Perks.DEEP_WELL);
            t.assertValueEqual(StaffStack.stats(other), before, "Deep Well with an empty hand changes nothing");
            ann.setItemInHand(InteractionHand.MAIN_HAND, held);
            PerkManager.take(ann, Perks.DEEP_WELL);
            t.assertTrue(StaffStack.stats(held).manaMax() >= before.manaMax() + 100, "the staff in hand gets mana");
            t.assertValueEqual(StaffStack.data(held).spells(), List.of("spark_bolt"), "and loses what doesn't fit");
            List<ItemEntity> loose = t.getLevel().getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(3),
                    e -> SpellStack.spell(e.getItem()) != null);
            t.assertTrue(!loose.isEmpty(), "which falls in front of her");
            loose.forEach(ItemEntity::discard);
            t.assertValueEqual(StaffStack.stats(other), before, "the other one stays as it was");

            PerkManager.take(ann, Perks.BRISK_STAVES);
            t.assertTrue(StaffStack.stats(held).rechargeTicks() < before.rechargeTicks()
                    && StaffStack.stats(other).rechargeTicks() < before.rechargeTicks(), "Brisk Staves: all carried ones");
            PerkManager.take(ann, Perks.ROOMY_STAVES);
            t.assertTrue(StaffStack.stats(held).capacity() > 1
                    && StaffStack.stats(other).capacity() > before.capacity(), "Roomy Staves: all carried ones");

            for (int i = 0; i < 6; i++) {
                PerkManager.take(ann, Perks.CONSTANT_SPELL);
            }
            t.assertValueEqual(StaffStack.alwaysCast(held).size(), StaffStack.MAX_ALWAYS_CAST, "constant spells");
            t.assertTrue(StaffStack.alwaysCast(other).isEmpty(), "only on the staff in hand");
        });
    }

    @GameTest
    public void worldWidePerksReachTheOtherPlayer(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ServerPlayer ben = players.get(1);
            ItemStack shuffles = staff("spark_bolt", "bomb");
            StaffStack.setStats(shuffles, StaffStack.stats(shuffles).withShuffle(true));
            ben.setItemInHand(InteractionHand.MAIN_HAND, shuffles);
            t.assertFalse(CasterRules.of(ben, true).unlimitedUses(), "limited at first");
            PerkManager.take(ann, Perks.ORDERLY_STAVES);
            PerkManager.take(ann, Perks.ENDLESS_SPELLS);
            t.assertFalse(StaffStack.stats(shuffles).shuffle(), "the other player's staff stops shuffling");
            t.assertTrue(CasterRules.of(ben, true).unlimitedUses() && CasterRules.of(ann, false).unlimitedUses(),
                    "no limits for either");
            PerkManager.clear(ann.level().getServer());
            t.assertFalse(CasterRules.of(ben, true).unlimitedUses(), "gone with the perk");
        });
    }

    // ---- Flying ----

    @GameTest
    public void flightPerks(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            double time = ann.getAttributeValue(Levitation.TIME);
            double speed = ann.getAttributeValue(Levitation.SPEED);
            double gravity = ann.getAttributeValue(Attributes.GRAVITY);
            PerkManager.take(ann, Perks.LONG_FLIGHT);
            PerkManager.take(ann, Perks.LONG_FLIGHT);
            near(t, ann.getAttributeValue(Levitation.TIME), 4 * time, "two Long Flights");
            PerkManager.take(ann, Perks.HASTY_FLIGHT);
            near(t, ann.getAttributeValue(Levitation.SPEED), 1.6 * speed, "Hasty Flight");
            near(t, ann.getAttributeValue(Attributes.GRAVITY) * 100, 140 * gravity, "and its weight");

            PerkManager.take(ann, Perks.BATTLE_LIFT);
            ann.snapTo(aloft(t, 60), 0, 0);
            Levitation.of(ann).tick(ann.getAttributeValue(Levitation.TIME), false, true, true);
            Levitation.of(ann).setSecondsLeft(2);
            Zombie near = enemy(t, aloft(t, 60).add(0, 0, 10));
            Zombie far = enemy(t, aloft(t, 60).add(0, 0, 40));
            far.kill(t.getLevel());
            near(t, Levitation.of(ann).secondsLeft(), 2, "a death far away gives nothing");
            near.kill(t.getLevel());
            near(t, Levitation.of(ann).secondsLeft(), 3, "one near you gives a second back");
            PerkManager.clear(ann.level().getServer());
            near(t, ann.getAttributeValue(Levitation.TIME), time, "all gone with the perks");
        });
    }

    @GameTest
    public void stingingWakeHurtsOnce(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.setGameMode(GameType.SURVIVAL);
            ann.snapTo(aloft(t, 75), 0, 0);
            ann.setOnGround(false);
            PerkManager.take(ann, Perks.STINGING_WAKE);
            Zombie enemy = enemy(t, aloft(t, 75));
            int now = 3_000_000; // clear of the server's own clock, and a multiple of the gap
            StingingWake.leave(ann, now);
            StingingWake.tick(now + 2);
            near(t, enemy.getHealth(), 200, "no sparks while standing around");
            Levitation.of(ann).tick(10, true, false, true);
            t.assertTrue(Levitation.isRising(ann), "she flies");
            StingingWake.leave(ann, now);
            StingingWake.tick(now + 2);
            near(t, enemy.getHealth(), 196, "it stings");
            enemy.damageCooldownTime = 0;
            StingingWake.tick(now + 4);
            near(t, enemy.getHealth(), 196, "and is used up");
            enemy.discard();
        });
    }

    // ---- The kick ----

    @GameTest
    public void farGraspHoldsAndThrows(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            // All of it within the test's own chunk: a neighbour may not be loaded yet, and then nothing is found there.
            ChunkPos chunk = new ChunkPos(BlockPos.containing(aloft(t, 90)).getX() >> 4, BlockPos.containing(aloft(t, 90)).getZ() >> 4);
            ann.snapTo(new Vec3(chunk.getMinBlockX() + 8, aloft(t, 90).y, chunk.getMinBlockZ() + 4), 0, 0); // looking south
            Zombie enemy = enemy(t, ann.position().add(0, 0, 1.3));
            ItemEntity apple = new ItemEntity(t.getLevel(), ann.getX(), ann.getEyeY(), ann.getZ() + 8,
                    new ItemStack(Items.APPLE), 0, 0, 0);
            t.getLevel().addFreshEntity(apple);
            PerkManager.take(ann, Perks.FAR_GRASP);
            ann.setXRot(80);
            Kick.land(ann);
            near(t, enemy.getHealth(), 200, "it doesn't kick any more");
            t.assertFalse(FarGrasp.holds(ann), "and grabs only what you look at");
            ann.setXRot(0);
            enemy.discard();
            Kick.land(ann);
            t.assertTrue(FarGrasp.holds(ann), "the apple is held");
            FarGrasp.tick(1);
            t.assertTrue(apple.getDeltaMovement().z < -0.5 && apple.hasPickUpDelay(), "it comes closer");
            Kick.land(ann);
            t.assertTrue(!FarGrasp.holds(ann) && apple.getDeltaMovement().z > 1, "the next kick throws it");
            apple.discard();

            ann.setYHeadRot(0); // the staff points where the head does, and placing a player doesn't turn it
            t.assertTrue(CastManager.tryFire(ann, staff("bomb")), "a bomb flies");
            Kick.land(ann);
            t.assertTrue(FarGrasp.holds(ann), "a staff's bomb can be held as well");
            PerkManager.clear(ann.level().getServer());
            FarGrasp.tick(2);
            t.assertFalse(FarGrasp.holds(ann), "it slips away without the perk");
            CastManager.kickBombs(t.getLevel(), ann.position(), 5, new Vec3(0, 3, 0)); // off it goes, away from the tests
        });
    }

    /** Seeking Spells: shots that pass 2.3 blocks beside an enemy 14 blocks away. */
    @GameTest(environment = "arcana_perks_gametest:alone_3", maxTicks = 140)
    public void seekingSpellsFindTheirWay(GameTestHelper t) {
        ServerPlayer ann = alone(t);
        Vec3 from = aloft(t, 120);
        for (int z = 0; z <= 16; z += 16) {
            BlockPos at = BlockPos.containing(from.add(0, 0, z));
            t.getLevel().setChunkForced(at.getX() >> 4, at.getZ() >> 4, true);
        }
        t.runAfterDelay(20, () -> {
            List<Zombie> targets = new ArrayList<>();
            int i = 0;
            for (String spell : List.of("arcane_orb", "spark_bolt", "magic_arrow")) {
                for (List<Perk> perks : List.of(List.<Perk>of(), List.of(Perks.SEEKING_SPELLS))) {
                    ann.snapTo(from.add(0, 15 * i++, 0), 0, 0);
                    ann.setYHeadRot(0);
                    targets.add(enemy(t, ann.position().add(2.3, 0, 14)));
                    PerkManager.clear(ann.level().getServer());
                    perks.forEach(p -> PerkManager.take(ann, p));
                    CastManager.tryFire(ann, staff(spell));
                }
            }
            PerkManager.clear(ann.level().getServer());
            t.runAfterDelay(80, () -> {
                List<Boolean> hit = targets.stream().map(e -> e.getHealth() < 200).toList();
                targets.forEach(Entity::discard);
                leave(t, ann);
                t.assertValueEqual(hit, List.of(false, true, false, true, false, true),
                        "orb, spark and arrow, each without the perk and with it");
                t.succeed();
            });
        });
    }

    /** Fires a pellet at the middle of a player and gives back the shot. */
    private static AirShot pellet(ServerPlayer at, Entity shooter, Vec3 offset) {
        Vec3 middle = at.getBoundingBox().getCenter();
        Shots.fire(shooter, EnemyShot.PELLET, middle.add(offset), middle);
        return Shots.near(at.level(), middle.add(offset), 0.01).getFirst();
    }

    private static boolean flies(ServerPlayer near, AirShot shot) {
        return Shots.near(near.level(), near.position(), 40).contains(shot);
    }

    /** Every perk that changes shots in the air, on shots two blocks away that would hit. The player looks south. */
    @GameTest
    public void wardsChangeShotsInTheAir(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            Zombie enemy = enemy(t, aloft(t, 70));
            ann.snapTo(aloft(t, 78), 0, 0);
            ann.setYHeadRot(0);
            int now = 1000;
            Vec3 front = new Vec3(0, 0, 2.2);
            Vec3 back = new Vec3(0, 0, -2.2);

            AirShot shot = pellet(ann, enemy, front);
            Vec3 plain = shot.velocity();
            Wards.tick(ann, now);
            t.assertTrue(flies(ann, shot) && shot.velocity().equals(plain), "without perks nothing changes");
            shot.stop();

            PerkManager.take(ann, Perks.ARCANE_BUBBLE);
            List<AirShot> four = List.of(pellet(ann, enemy, front), pellet(ann, enemy, back),
                    pellet(ann, enemy, new Vec3(2.2, 0, 0)), pellet(ann, enemy, new Vec3(-2.2, 0, 0)));
            Wards.tick(ann, now);
            t.assertValueEqual(four.stream().filter(f -> flies(ann, f)).count(), 1L, "shots that got past the bubble");
            four.forEach(AirShot::stop);
            PerkManager.clear(ann.level().getServer());

            PerkManager.take(ann, Perks.GUARDED_BACK);
            shot = pellet(ann, enemy, front);
            AirShot behind = pellet(ann, enemy, back);
            Wards.tick(ann, now);
            t.assertTrue(flies(ann, shot) && !flies(ann, behind), "Guarded Back only guards the back");
            shot.stop();
            PerkManager.clear(ann.level().getServer());

            PerkManager.take(ann, Perks.THICK_AIR);
            shot = pellet(ann, enemy, front);
            Wards.tick(ann, now);
            t.assertTrue(shot.velocity().length() < plain.length() * 0.9, "Thick Air slows: " + shot.velocity().length());
            shot.stop();
            PerkManager.clear(ann.level().getServer());

            PerkManager.take(ann, Perks.WARDING_GAZE);
            shot = pellet(ann, enemy, front);
            behind = pellet(ann, enemy, back);
            double before = behind.velocity().z;
            Wards.tick(ann, now);
            t.assertTrue(shot.velocity().z > plain.z + 0.5 && behind.velocity().z == before, "Warding Gaze pushes what is ahead");
            shot.stop();
            behind.stop();
            PerkManager.clear(ann.level().getServer());

            PerkManager.take(ann, Perks.WARDING_AURA);
            // One push goes a random way to the side as well, so it takes the average of some.
            double pushed = 0.0;
            for (int i = 0; i < 20; i++) {
                behind = pellet(ann, enemy, back);
                before = behind.velocity().z;
                Wards.tick(ann, now);
                pushed += before - behind.velocity().z;
                behind.stop();
            }
            t.assertTrue(pushed / 20 > 0.1, "Warding Aura pushes on every side: " + pushed / 20);
            PerkManager.clear(ann.level().getServer());

            for (int i = 0; i < 5; i++) {
                PerkManager.take(ann, Perks.SLIPSTREAM);
            }
            shot = pellet(ann, enemy, front);
            Wards.tick(ann, now);
            t.assertTrue(shot.pos().z < ann.getZ() - 2, "Slipstream: the shot goes on behind the player");
            shot.stop();
            PerkManager.clear(ann.level().getServer());

            PerkManager.take(ann, Perks.FAMISHED_SPIRIT);
            FamishedSpirit.keepCompany(ann);
            Vec3 mouth = FamishedSpirit.of(ann).getFirst().position().subtract(ann.getBoundingBox().getCenter()).add(1, 0, 0);
            shot = pellet(ann, enemy, mouth);
            Wards.tick(ann, now);
            t.assertTrue(!flies(ann, shot), "a Famished Spirit eats a shot");
            shot = pellet(ann, enemy, mouth);
            Wards.tick(ann, now + 1);
            t.assertTrue(flies(ann, shot), "but not two at once");
            shot.stop();
            PerkManager.clear(ann.level().getServer());
            FamishedSpirit.keepCompany(ann);
            t.assertTrue(FamishedSpirit.of(ann).isEmpty(), "gone without the perk");

            PerkManager.take(ann, Perks.SIDESTEP);
            Vec3 stood = ann.position();
            shot = pellet(ann, enemy, front);
            Wards.tick(ann, now);
            t.assertTrue(Math.abs(ann.getX() - stood.x) > 3 && Math.abs(ann.getZ() - stood.z) < 2, "Sidestep: " + ann.position());
            shot.stop();
            stood = ann.position();
            shot = pellet(ann, enemy, front);
            Wards.tick(ann, now + 5);
            t.assertValueEqual(ann.position(), stood, "it needs a while before the next one");
            shot.stop();
            enemy.discard();
        });
    }

    /** What happens to someone who hurts a player. */
    @GameTest
    public void grudgesAreSettled(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            Zombie enemy = enemy(t, aloft(t, 84).add(0, 0, 5));
            ann.snapTo(aloft(t, 84), 0, 0);
            PerkManager.take(ann, Perks.LASHING_GRUDGE);
            PerkManager.take(ann, Perks.RETURN_TO_SENDER);
            ann.hurtServer(level, EnemyDamage.hit(level, enemy, EnemyShot.PELLET), 7);
            WhenHurt.tick(server);
            t.assertTrue(enemy.getHealth() < 200, "Lashing Grudge hurts whoever did it");
            List<AirShot> sent = Shots.near(level, ann.getEyePosition(), 2);
            t.assertTrue(sent.size() == 1 && sent.getFirst().shooter() == ann && sent.getFirst().velocity().z > 1,
                    "Return to Sender sends the pellet back");
            sent.forEach(AirShot::stop);
            enemy.discard();
        });
    }

    @GameTest
    public void foePerks(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 96), 0, 0);
            Zombie near = enemy(t, aloft(t, 96).add(0, 0, 1.5));
            Zombie next = enemy(t, aloft(t, 96).add(0, 0, 2.5));

            float health = ann.getHealth();
            PerkManager.take(ann, Perks.IRON_HIDE);
            ann.hurtServer(level, EnemyDamage.blow(level, near), 10);
            t.assertValueEqual(ann.getHealth(), health, "Iron Hide: health after a blow");

            t.assertTrue(!FoePerks.isFoeClose(ann), "Bold Strikes needs the perk");
            PerkManager.take(ann, Perks.BOLD_STRIKES);
            t.assertTrue(FoePerks.isFoeClose(ann), "and an enemy close by");

            PerkManager.take(ann, Perks.BARBED_AURA);
            FoePerks.sting(ann, 10);
            t.assertTrue(near.getHealth() < 200 && next.getHealth() == 200, "Barbed Aura stings only what is beside you");

            t.assertTrue(ann.canBeSeenAsEnemy(), "enemies see a player");
            PerkManager.take(ann, Perks.UNSEEN);
            FoePerks.giveAway(ann);
            t.assertTrue(ann.canBeSeenAsEnemy(), "Unseen: not while they gave themselves away");

            PerkManager.take(ann, Perks.SOWN_DISCORD);
            t.assertValueEqual(EnemyHooks.mood(level), -1, "mood after Sown Discord");
            PerkManager.take(ann, Perks.COMMON_CAUSE);
            t.assertValueEqual(EnemyHooks.mood(level), 0, "mood with Common Cause as well");

            PerkManager.take(ann, Perks.BURSTING_FOES);
            PerkManager.take(ann, Perks.RESTLESS_DEAD);
            int ghosts = FoePerks.ghosts();
            health = ann.getHealth();
            near.setHealth(1);
            near.hurtServer(level, level.damageSources().playerAttack(ann), 500);
            t.assertTrue(near.isDeadOrDying(), "the first enemy dies");
            t.assertValueEqual(FoePerks.ghosts(), ghosts + 1, "ghosts of Restless Dead");
            PerkBlasts.tick();
            t.assertTrue(next.getHealth() < 200, "Bursting Foes: the blast hurts the next one");
            t.assertValueEqual(ann.getHealth(), health, "not the player");
            near.discard();
            next.discard();
        });
    }

    /** Unseen, once the time since they gave themselves away is over. */
    @GameTest(environment = "arcana_perks_gametest:alone_4", maxTicks = 100)
    public void unseenComesBack(GameTestHelper t) {
        ServerPlayer ann = alone(t);
        ann.snapTo(aloft(t, 60), 0, 0);
        PerkManager.take(ann, Perks.UNSEEN);
        FoePerks.giveAway(ann);
        t.runAfterDelay(70, () -> {
            boolean unseen = FoePerks.isUnseen(ann);
            FoePerks.giveAway(ann);
            boolean seen = !FoePerks.isUnseen(ann);
            leave(t, ann);
            t.assertTrue(unseen, "nobody sees them after three quiet seconds");
            t.assertTrue(seen, "until they act");
            t.succeed();
        });
    }

    @GameTest
    public void wormsHearFromFarther(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 200), 0, 0);
            Vec3 there = ann.position().add(0, 0, 25);
            t.assertTrue(wormAfter(t, there) == null, "25 blocks are too far for a worm");
            PerkManager.take(ann, Perks.WORMSONG);
            t.assertTrue(wormAfter(t, there) == ann, "but not with Wormsong");
            t.assertTrue(wormAfter(t, ann.position().add(0, 0, 40)) == null, "one copy reaches 32");
            PerkManager.take(ann, Perks.WORMSONG);
            t.assertTrue(wormAfter(t, ann.position().add(0, 0, 40)) == ann, "two reach 48");
            PerkManager.take(ann, Perks.WORMSBANE);
            t.assertTrue(wormAfter(t, ann.position().add(0, 0, 5)) == null, "with Wormsbane too, none comes");
        });
    }

    /** Whom a new worm at this place goes for at once. */
    private static LivingEntity wormAfter(GameTestHelper t, Vec3 at) {
        ArcanaEnemy worm = worm(t, at);
        worm.tick();
        LivingEntity prey = worm.getTarget();
        worm.discard();
        return prey;
    }

    private static ArcanaEnemy worm(GameTestHelper t, Vec3 at) {
        ArcanaEnemy worm = BestiaryEntities.of(EnemyType.DELVEWORM).create(t.getLevel(), EntitySpawnReason.COMMAND);
        worm.snapTo(at.x, at.y, at.z, 0, 0);
        t.getLevel().addFreshEntity(worm);
        return worm;
    }

    /** In a box of stone, walled in with obsidian: she sits in a corner of it, the worm in the middle. */
    @GameTest(environment = "arcana_perks_gametest:alone_8", maxTicks = 200)
    public void wormsFleeAndDigNothing(GameTestHelper t) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 7, 7, 7)) {
            boolean shell = p.getX() % 7 == 0 || p.getZ() % 7 == 0 || p.getY() == 1 || p.getY() == 7;
            boolean cave = p.getX() == 6 && p.getZ() == 6 && (p.getY() == 2 || p.getY() == 3);
            t.setBlock(p, shell ? Blocks.OBSIDIAN : cave ? Blocks.AIR : Blocks.STONE);
        }
        ServerPlayer ann = alone(t);
        ann.getAbilities().invulnerable = false;
        ann.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        ann.snapTo(t.absoluteVec(new Vec3(6.5, 2, 6.5)), 0, 0);
        PerkManager.take(ann, Perks.WORMSBANE);
        ArcanaEnemy worm = worm(t, t.absoluteVec(new Vec3(4.0, 4, 4.0)));
        double before = worm.distanceTo(ann);
        t.runAfterDelay(120, () -> {
            t.assertTrue(worm.isAlive() && worm.distanceTo(ann) > before, "it keeps away: " + worm.distanceTo(ann));
            t.assertTrue(worm.getTarget() == null && ann.getHealth() == ann.getMaxHealth(), "and doesn't bite");
            for (BlockPos p : BlockPos.betweenClosed(1, 2, 1, 6, 6, 6)) {
                t.assertTrue(t.getBlockState(p).is(Blocks.STONE) || p.getX() == 6 && p.getZ() == 6, "no hole at " + p);
            }
            worm.discard();
            leave(t, ann);
            t.succeed();
        });
    }

    @GameTest(environment = "arcana_perks_gametest:alone_9", maxTicks = 120)
    public void theStormWithinChargesWater(GameTestHelper t) {
        for (BlockPos p : BlockPos.betweenClosed(0, 1, 0, 7, 2, 7)) {
            boolean edge = p.getX() % 7 == 0 || p.getY() == 1 || p.getZ() % 7 == 0;
            t.setBlock(p, edge ? Blocks.GLASS : ModBlocks.all().get("flowing_water"));
        }
        ServerPlayer ann = alone(t);
        ann.getAbilities().invulnerable = false;
        ann.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        ann.snapTo(t.absoluteVec(new Vec3(2, 2, 2)), 0, 0);
        Zombie foe = enemy(t, t.absoluteVec(new Vec3(5, 2, 5)));
        t.runAfterDelay(30, () -> {
            t.assertTrue(foe.getHealth() == foe.getMaxHealth(), "nothing happens without the perk");
            PerkManager.take(ann, Perks.STORM_WITHIN);
        });
        t.runAfterDelay(80, () -> {
            t.assertTrue(foe.getHealth() < foe.getMaxHealth() && foe.getLastDamageSource().is(ModDamage.SHOCK)
                    && foe.getLastDamageSource().getEntity() == ann, "the water carries her charge to an enemy");
            t.assertTrue(ann.getHealth() == ann.getMaxHealth() && !Shocks.isStunned(ann), "it does nothing to her");
            PerkManager.newRun(t.getLevel().getServer(), 42);
            PerkManager.take(ann, Perks.INSULATED);
            Shocks.shock(t.getLevel(), ann, null);
            t.assertTrue(ann.getHealth() == ann.getMaxHealth() && !Shocks.isStunned(ann), "nor to the Insulated");
            PerkManager.newRun(t.getLevel().getServer(), 42);
            Shocks.shock(t.getLevel(), ann, null);
            t.assertTrue(ann.getHealth() < ann.getMaxHealth() && Shocks.isStunned(ann), "without either it does");
            foe.discard();
            leave(t, ann);
            t.succeed();
        });
    }

    @GameTest
    public void threeGhostsBringAFourth(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            players.forEach(p -> p.snapTo(aloft(t, 210), 0, 0));
            PerkManager.take(ann, Perks.COPYCAT_SPIRIT);
            PerkManager.take(ann, Perks.FAMISHED_SPIRIT);
            players.forEach(SmallSpirit::keepCompany);
            t.assertTrue(SmallSpirit.of(ann).isEmpty(), "two are not enough");
            near(t, ann.getAttributeValue(Levitation.REFILL), 1.0, "flight comes back as usual");
            PerkManager.take(ann, Perks.RESTLESS_DEAD);
            players.forEach(SmallSpirit::keepCompany);
            t.assertTrue(players.stream().allMatch(p -> SmallSpirit.of(p).size() == 1), "a small spirit for each player");
            t.assertTrue(players.stream().allMatch(p -> Math.abs(p.getAttributeValue(Levitation.REFILL) - 1.15) < 1.0e-6),
                    "and flight comes back faster in the air");
            SmallSpirit spirit = SmallSpirit.of(ann).getFirst();
            int before = CastManager.countOf(ann);
            t.assertFalse(spirit.shoot(t.getLevel()), "nobody there");
            Zombie foe = enemy(t, ann.position().add(0, 1, 6));
            t.assertTrue(spirit.shoot(t.getLevel()) && CastManager.countOf(ann) == before + 1, "one shot at an enemy in sight");
            ann.setHealth(ann.getMaxHealth() - 60);
            spirit.shoot(t.getLevel());
            t.assertValueEqual(CastManager.countOf(ann), before + 2, "a better one when she bleeds, but still one");
            BlockPos wall = BlockPos.containing(ann.position().add(0, 0, 3));
            BlockPos.betweenClosed(wall.offset(-5, -4, 0), wall.offset(5, 6, 0)).forEach(p ->
                    t.getLevel().setBlockAndUpdate(p, Blocks.STONE.defaultBlockState()));
            t.assertFalse(spirit.shoot(t.getLevel()), "not through a wall");
            BlockPos.betweenClosed(wall.offset(-5, -4, 0), wall.offset(5, 6, 0)).forEach(p -> t.getLevel().removeBlock(p, false));
            foe.discard();
            PerkManager.clear(server);
            players.forEach(SmallSpirit::keepCompany);
            t.assertTrue(SmallSpirit.of(ann).isEmpty(), "gone with the perks");
        });
    }

    @GameTest
    public void rerollsCostGold(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            BlockPos at = t.absolutePos(ALTAR);
            Gold.clear(server); // one purse for all tests
            Gold.add(ann, 250);
            t.assertValueEqual(PerkAltars.buyReroll(ann, at), 0, "without an altar nothing happens");
            t.assertValueEqual(Gold.get(ann), 250, "and nothing is paid");
            altar(t);
            t.assertValueEqual(PerkAltars.buyReroll(ann, at), 3, "perks swapped");
            t.assertValueEqual(Gold.get(ann), 150, "gold after the first");
            t.assertValueEqual(PerkManager.rerollPrice(ann), 200L, "what the player is told");
            t.assertValueEqual(PerkAltars.buyReroll(ann, at), 0, "the second one is too dear");
            t.assertValueEqual(Gold.get(ann), 150, "so it takes nothing");
            PerkAltars.clear(t.getLevel(), at);
        });
    }

    /** Who picks up what: Golden Touch doubles it, and red gold heals. */
    @GameTest(environment = "arcana_perks_gametest:alone_5", maxTicks = 60)
    public void goldPerksPayAndHeal(GameTestHelper t) {
        ServerPlayer ann = alone(t);
        ann.snapTo(t.absoluteVec(new Vec3(3.5, 2, 3.5)), 0, 0);
        PerkManager.take(ann, Perks.GOLDEN_TOUCH);
        PerkManager.take(ann, Perks.GOLDEN_TOUCH);
        ann.setHealth(50);
        t.assertValueEqual(new GoldPerks().value(ann, 10), 40, "two Golden Touches");
        MinecraftServer server = ann.level().getServer();
        ServerPlayer ben = t.makeMockServerPlayerInLevel();
        ben.snapTo(t.absoluteVec(new Vec3(3.5, 2, 40)), 0, 0);
        t.assertValueEqual(new GoldPerks().value(ben, 10), 40, "whoever takes it: counted by the run's perks, and not once for each player");
        server.getPlayerList().remove(ben);
        PerkManager.clear(ann.level().getServer());
        Gold.clear(server);
        GoldNugget.drop(t.getLevel(), ann.position(), 10, true);
        t.runAfterDelay(30, () -> {
            float health = ann.getHealth();
            int gold = Gold.get(ann);
            leave(t, ann);
            t.assertValueEqual(gold, 10, "red gold is gold");
            t.assertTrue(health > 51.9F && health < 52.1F, "and heals 2: " + health);
            t.succeed();
        });
    }

    @GameTest
    public void trickKillsAndLastingGold(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            GoldPerks rules = new GoldPerks();
            t.assertTrue(!rules.lasts(level) && !rules.bloodMoney(level, true), "nothing without the perks");
            t.assertTrue(rules.killFactor(level, true) == 2 && rules.killFactor(level, false) == 1, "a trick kill pays double");
            PerkManager.take(ann, Perks.SLY_PROFIT);
            PerkManager.take(ann, Perks.LASTING_GOLD);
            PerkManager.take(ann, Perks.BLOOD_PRICE);
            t.assertTrue(rules.killFactor(level, true) == 4 && rules.killFactor(level, false) == 1, "Sly Profit: four times");
            t.assertTrue(rules.lasts(level), "Lasting Gold");
            t.assertTrue(rules.bloodMoney(level, true) && !rules.bloodMoney(level, false), "Blood Price only for trick kills");
            t.assertTrue(GoldHooks.isTrick(level.damageSources().onFire()) && GoldHooks.isTrick(level.damageSources().drown())
                    && !GoldHooks.isTrick(level.damageSources().playerAttack(ann)), "what a trick kill is");
        });
    }

    /** Volatile Gold under an enemy's feet, and Gold Lure from six blocks away. */
    @GameTest(maxTicks = 80)
    public void goldBurstsAndComesCloser(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            Zombie enemy = enemy(t, aloft(t, 60));
            ann.snapTo(aloft(t, 60).add(0, 0, 1), 0, 0);
            PerkManager.take(ann, Perks.VOLATILE_GOLD);
            PerkManager.take(ann, Perks.GOLD_LURE);
            GoldNugget.drop(level, enemy.position(), 10);
            GoldNugget nugget = level.getEntitiesOfClass(GoldNugget.class, enemy.getBoundingBox().inflate(1)).getFirst();
            nugget.setDeltaMovement(Vec3.ZERO);
            GoldPerks.lure(ann, 2);
            t.assertTrue(nugget.getDeltaMovement().z > 0.1, "Gold Lure pulls it to the player");
            float before = ann.getHealth();
            new GoldPerks().lying(level, nugget);
            t.assertTrue(nugget.isRemoved(), "Volatile Gold is used up");
            PerkBlasts.tick();
            t.assertTrue(enemy.getHealth() < 195, "the enemy is hurt: " + enemy.getHealth());
            t.assertValueEqual(ann.getHealth(), before, "the player is not");
            enemy.discard();
        });
    }

    // ---- Materials, stains and the perks of the descent ----

    @GameTest
    public void stainsAndProtections(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 96), 0, 0);
            PerkManager.take(ann, Perks.SPOTLESS_GUARD);
            float health = ann.getHealth();
            ann.hurtServer(level, level.damageSources().generic(), 4);
            t.assertValueEqual(health - ann.getHealth(), 10f, "Spotless Guard: damage while clean");
            StainEffects.splash(ann, Stain.SOAKED, 1.0);
            t.assertTrue(!MatterPerks.isClean(ann), "a wet player isn't clean");
            health = ann.getHealth();
            ann.hurtServer(level, level.damageSources().generic(), 8);
            t.assertTrue(health - ann.getHealth() > 20f, "no protection while stained");

            PerkManager.take(ann, Perks.SHEDDING_CLOAK);
            t.assertValueEqual(ann.getAttributeValue(StainEffects.DRYING),
                    2 * ann.getAttributeBaseValue(StainEffects.DRYING), "Shedding Cloak: drying");

            DamageSource blight = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                    .getOrThrow(ModDamage.BLIGHT));
            ann.setHealth(ann.getMaxHealth());
            PerkManager.take(ann, Perks.BLIGHTPROOF);
            ann.hurtServer(level, blight, 100);
            t.assertValueEqual(ann.getHealth(), ann.getMaxHealth(), "Blightproof: health");
            PerkManager.take(ann, Perks.FROST_STEP);
            ann.hurtServer(level, level.damageSources().onFire(), 100);
            t.assertValueEqual(ann.getHealth(), ann.getMaxHealth(), "Frost Step: health after fire");
        });
    }

    @GameTest
    public void veinsAndDrinking(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerPlayer bob = players.getLast();
            ann.snapTo(aloft(t, 96), 0, 0);
            float max = ann.getMaxHealth();
            t.assertTrue(Bleeding.of(ann) == Material.BLOOD, "blood at first");
            PerkManager.take(ann, Perks.OOZE_VEINS);
            t.assertTrue(Bleeding.of(ann) == Material.SLIME, "Ooze Veins");
            PerkManager.take(ann, Perks.OIL_VEINS);
            t.assertTrue(Bleeding.of(ann) == Material.OIL, "Oil Veins, the last taken");
            t.assertValueEqual(MatterPerks.bleeds(ann), 3.0, "amount with changed veins");
            PerkManager.take(bob, Perks.RED_TIDE);
            t.assertValueEqual(MatterPerks.bleeds(ann), 15.0, "and with Bob's Red Tide");

            PerkManager.take(ann, Perks.BLOOD_DRINKER);
            t.assertValueEqual(ann.getMaxHealth(), max * 0.75f, "Blood Drinker: maximum health");
            BlockPos feet = ann.blockPosition();
            t.getLevel().setBlockAndUpdate(feet, ModBlocks.state(Material.BLOOD.id()));
            ann.setHealth(ann.getMaxHealth() / 2);
            float health = ann.getHealth();
            MatterPerks.tick(ann, MatterRules.GULP_TICKS);
            t.assertValueEqual(ann.getHealth(), health, "nobody drinks standing up");
            ann.setShiftKeyDown(true);
            MatterPerks.tick(ann, MatterRules.GULP_TICKS);
            float full = ann.getHealth() - health;
            t.assertTrue(full > 0, "a gulp heals");
            t.assertTrue(t.getLevel().getBlockState(feet).isAir(), "and takes the blood");
            for (int eighths : new int[] {1, 3}) {
                t.getLevel().setBlockAndUpdate(feet, ModBlocks.state(Cells.of(Material.BLOOD, eighths)));
                ann.setHealth(health);
                MatterPerks.tick(ann, MatterRules.GULP_TICKS);
                t.assertTrue(Math.abs(ann.getHealth() - health - full * eighths / 8) < 0.001f,
                        "a puddle heals by how deep it is: " + eighths + " eighths gave " + (ann.getHealth() - health));
            }
            t.getLevel().setBlockAndUpdate(feet, ModBlocks.state(Cells.of(Material.BLOOD, 5)));
            t.getLevel().setBlockAndUpdate(feet.above(), ModBlocks.state(Cells.of(Material.BLOOD, 5)));
            ann.setHealth(health);
            MatterPerks.tick(ann, MatterRules.GULP_TICKS);
            t.assertTrue(Math.abs(ann.getHealth() - health - full) < 0.001f, "no gulp takes more than a block");
            t.assertValueEqual(ModBlocks.cell(t.getLevel().getBlockState(feet)) == Material.AIR.id()
                    ? Cells.amount(ModBlocks.cell(t.getLevel().getBlockState(feet.above()))) : -1, 2, "eighths left over");
            List.of(feet, feet.above()).forEach(p -> t.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
            ann.setHealth(health);
            Drinking.swallow(t.getLevel(), ann, Material.BLOOD, 4);
            t.assertTrue(Math.abs(ann.getHealth() - health - full / 2) < 0.001f, "blood from a flask heals as well");
        });
    }

    @GameTest(environment = "arcana_perks_gametest:alone_6", maxTicks = 100)
    public void whatYouDrinkCounts(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        ServerPlayer ann = alone(t);
        ServerPlayer bob = t.makeMockServerPlayerInLevel();
        ann.snapTo(aloft(t, 60), 0, 0);
        bob.snapTo(aloft(t, 60).add(4, 0, 0), 0, 0);
        Drinking.swallow(level, ann, Material.VENOM, 5);
        Drinking.swallow(level, bob, Material.VENOM, 5);
        t.assertTrue(Drinking.of(ann).left(Stomach.Effect.POISONED) > 0, "venom without the perk");
        PerkManager.take(ann, Perks.CAST_IRON_GUT);
        PerkManager.take(ann, Perks.FULL_BELLY);
        t.assertTrue(Drinking.of(ann).fullness() >= 0.75, "Full Belly starts well fed");
        double full = Drinking.of(ann).fullness();
        Drinking.swallow(level, ann, Material.WATER, 40);
        t.assertValueEqual(Drinking.of(ann).fullness(), full, "water is no food");
        Drinking.swallow(level, ann, Material.BLOOD, 40);
        t.assertTrue(Drinking.of(ann).fullness() > full, "blood is");
        t.runAfterDelay(30, () -> {
            t.assertValueEqual(Drinking.of(ann).left(Stomach.Effect.POISONED), 0.0, "venom in a Cast-Iron Gut");
            t.assertValueEqual(Drinking.of(bob).left(Stomach.Effect.POISONED), 0.0, "and in Bob's, who has it too");
            level.getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(6)).forEach(Entity::discard);
            leave(t, ann, bob);
            t.succeed();
        });
    }

    @GameTest
    public void aSickPlayerBringsUpRats(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 160), 0, 0);
            PerkManager.take(ann, Perks.QUEASY_VERMIN);
            int before = Allies.rats();
            for (int i = 1; i <= 60; i++) {
                BellyPerks.tick(ann, i * BellyRules.BOUT_TICKS);
            }
            t.assertValueEqual(Allies.rats(), before, "rats while she is well");
            Drinking.swallow(t.getLevel(), ann, Material.SLIME, 20);
            for (int i = 1; i <= 60 && Allies.rats() == before; i++) {
                BellyPerks.tick(ann, i * BellyRules.BOUT_TICKS);
            }
            t.assertTrue(Allies.rats() > before, "rats come up when she is sick");
            t.getLevel().getEntitiesOfClass(Entity.class, ann.getBoundingBox().inflate(24),
                    e -> Allies.isFriend(e) || e instanceof ItemEntity).forEach(Entity::discard);
        });
    }

    @GameTest
    public void fieldsChangeWhatIsNear(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 120), 0, 0);
            BlockPos at = ann.blockPosition();
            BlockPos water = at.offset(1, 0, 0);
            BlockPos oil = at.offset(-1, 0, 0);
            BlockPos lava = at.offset(0, 0, 2);
            BlockPos far = at.offset(0, 0, -5);
            PerkManager.take(ann, Perks.FROST_STEP);
            level.setBlockAndUpdate(water, ModBlocks.state(Material.WATER.id()));
            level.setBlockAndUpdate(oil, ModBlocks.state(Material.OIL.id()));
            level.setBlockAndUpdate(lava, ModBlocks.state(Material.LAVA.id()));
            level.setBlockAndUpdate(far, ModBlocks.state(Material.WATER.id()));
            MatterPerks.tick(ann, 3);
            t.assertTrue(level.getBlockState(water).is(Blocks.PACKED_ICE), "water beside the player freezes");
            t.assertTrue(level.getBlockState(lava) == ModBlocks.state(Material.ROCK.id()), "molten rock sets");
            t.assertTrue(is(level, oil, Material.OIL), "oil doesn't freeze");
            t.assertTrue(is(level, far, Material.WATER), "nothing happens five blocks away");
            level.setBlockAndUpdate(water, ModBlocks.state(Cells.of(Material.WATER, 1)));
            level.setBlockAndUpdate(lava, ModBlocks.state(Cells.of(Material.LAVA, 5)));
            MatterPerks.tick(ann, 3);
            t.assertTrue(level.getBlockState(water).isAir(), "a film of water makes no block of ice");
            t.assertTrue(level.getBlockState(lava) == ModBlocks.state(Material.ROCK.id()), "more than half a block sets");

            PerkManager.newRun(server, 7);
            PerkManager.take(ann, Perks.DUSTBANE);
            PerkManager.take(ann, Perks.KINDLED_AIR);
            level.setBlockAndUpdate(water, ModBlocks.state(Material.SAND.id()));
            level.setBlockAndUpdate(lava, ModBlocks.state(Material.TOXIC_GAS.id()));
            level.setBlockAndUpdate(oil, ModBlocks.state(Material.SMOKE.id()));
            for (int i = 1; i <= 30; i++) {
                MatterPerks.tick(ann, 3 * i);
            }
            t.assertTrue(level.getBlockState(water).isAir(), "Dustbane: sand crumbles");
            t.assertTrue(is(level, lava, Material.FLAME), "Kindled Air: gas burns");
            t.assertTrue(is(level, oil, Material.SMOKE), "but smoke doesn't");
            List.of(water, oil, lava, far).forEach(p -> level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState()));
        });
    }

    private static boolean is(ServerLevel level, BlockPos pos, Material m) {
        return ModBlocks.materialId(level.getBlockState(pos)) == m.id();
    }

    @GameTest
    public void harvestFillsStaves(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 96), 0, 0);
            ItemStack staff = new ItemStack(ModItems.staff(StaffTier.APPRENTICE));
            StaffStack.setData(staff, StaffStack.data(staff).withMana(0, level.getGameTime()));
            ann.getInventory().setItem(3, staff);
            PerkManager.take(ann, Perks.HARVEST);
            MatterPerks.tick(ann, 10);
            t.assertValueEqual(StaffStack.mana(staff, level.getGameTime()), 0.0, "no kill, no mana");
            Zombie foe = enemy(t, aloft(t, 96).add(0, 0, 3));
            foe.hurtServer(level, level.damageSources().generic(), 5000);
            MatterPerks.tick(ann, 10);
            t.assertTrue(StaffStack.mana(staff, level.getGameTime()) > 0, "mana after a kill nearby");
            foe.discard();
        });
    }

    @GameTest
    public void ratsAndSproutsJoinIn(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 144), 0, 0);
            t.assertTrue(!EnemyHooks.isTame(level, Herd.RODENTS), "wild rats bite");
            PerkManager.take(ann, Perks.VENGEFUL_VERMIN);
            t.assertTrue(EnemyHooks.isTame(level, Herd.RODENTS) && !EnemyHooks.isTame(level, Herd.DEAD), "now they don't, others do");
            int before = Allies.rats();
            for (int i = 0; i < 60; i++) {
                ann.setHealth(ann.getMaxHealth());
                hit(ann, 5);
                WhenHurt.tick(server);
            }
            t.assertTrue(Allies.rats() > before && Allies.rats() <= AllyRules.MOST_RATS, "rats come, but not too many: " + Allies.rats());
            List<ArcanaEnemy> rats = level.getEntitiesOfClass(ArcanaEnemy.class, ann.getBoundingBox().inflate(4), Allies::isFriend);
            ArcanaEnemy rat = rats.getFirst();
            t.assertTrue(rat.herd() == Herd.FRIENDS && !FoePerks.isFoe(rat), "a friend, no foe");
            t.assertTrue(Shots.sameSide(ann, rat) && Shots.sameSide(rat, ann), "shots pass between them");

            PerkManager.take(ann, Perks.SPROUTING_DEAD);
            for (int i = 0; i < 12 && Allies.sprouts() == 0; i++) {
                Zombie foe = enemy(t, ann.position().add(0, 0, 3));
                foe.hurtServer(level, level.damageSources().generic(), 5000);
                foe.discard();
            }
            t.assertTrue(Allies.sprouts() > 0, "a sprout grew out of one of twelve");
            int sprouts = Allies.sprouts();
            rat.hurtServer(level, level.damageSources().generic(), 5000);
            t.assertValueEqual(Allies.sprouts(), sprouts, "sprouts after a friend died");
            level.getEntitiesOfClass(ArcanaEnemy.class, ann.getBoundingBox().inflate(24), Allies::isFriend).forEach(Entity::discard);
        });
    }

    @GameTest
    public void helpersComeAlong(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 144), 0, 0);
            Allies.leftRestRoom(List.of(ann));
            t.assertTrue(Allies.helpers().isEmpty(), "none without the perk");
            PerkManager.take(ann, Perks.LITTLE_HELPERS);
            for (int i = 0; i < 6; i++) {
                Allies.leftRestRoom(List.of(ann, ann));
            }
            t.assertValueEqual(Allies.helpers().size(), AllyRules.mostHelpers(1), "helpers after six rest rooms");
            ArcanaEnemy helper = Allies.helpers().getFirst();
            t.assertValueEqual(helper.getHealth(), ann.getMaxHealth() * 2, "health of a helper");
            Allies.helpers().forEach(Entity::discard);
        });
    }

    @GameTest
    public void oozeGrows(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 160), 0, 0);
            PerkManager.take(ann, Perks.OOZE_GARDEN);
            BlockPos ooze = ann.blockPosition().relative(Direction.NORTH);
            t.assertTrue(level.getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(3),
                    e -> e.getItem().is(Flasks.FLASK)).stream().peek(Entity::discard).count() == 1, "a flask to begin with");
            int before = Allies.sprouts();
            for (int i = 1; i <= 400; i++) {
                level.setBlockAndUpdate(ooze, ModBlocks.state(Cells.of(Material.SLIME, 7)));
                Allies.garden(ann, i * MatterRules.FIELD_TICKS);
            }
            t.assertValueEqual(Allies.sprouts(), before, "sprouts out of less than a block of ooze");
            for (int i = 1; i <= 400 && Allies.sprouts() == before; i++) {
                level.setBlockAndUpdate(ooze, ModBlocks.state(Material.SLIME.id()));
                Allies.garden(ann, i * MatterRules.FIELD_TICKS);
            }
            t.assertTrue(Allies.sprouts() > before, "ooze became a sprout");
            for (Direction way : Direction.Plane.HORIZONTAL) {
                level.setBlockAndUpdate(ann.blockPosition().relative(way), Blocks.AIR.defaultBlockState());
            }
            level.getEntitiesOfClass(ArcanaEnemy.class, ann.getBoundingBox().inflate(24), Allies::isFriend).forEach(Entity::discard);
        });
    }

    @GameTest
    public void legsHoldOnAndStrike(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 160), 0, 0);
            ann.setOnGround(false);
            BlockPos wall = ann.blockPosition().east();
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(wall.above(), Blocks.STONE.defaultBlockState());
            ann.snapTo(Vec3.atBottomCenterOf(wall).add(-0.85, 0.0, 0.0), 0, 0);
            t.assertTrue(!ann.onClimbable(), "no climbing without legs");
            double speed = ann.getAttributeValue(Attributes.MOVEMENT_SPEED);
            PerkManager.take(ann, Perks.MANY_LEGS);
            t.assertValueEqual(Legs.of(ann), 1, "leg perks");
            t.assertTrue(Math.abs(ann.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed * 1.25) < 1.0e-6, "a quarter faster");
            t.assertTrue(ann.onClimbable() && ann.isSuppressingSlidingDownLadder(), "holds on to the wall");
            ann.setShiftKeyDown(true);
            t.assertTrue(!ann.onClimbable(), "crouching lets go");
            ann.setShiftKeyDown(false);
            level.setBlockAndUpdate(wall, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(wall.above(), Blocks.AIR.defaultBlockState());
            t.assertTrue(!ann.onClimbable(), "no wall, no hold");
            Zombie foe = enemy(t, ann.position().add(0, 0, 2.5));
            t.assertTrue(Legs.target(ann) == foe, "the legs reach for the enemy");
            float health = foe.getHealth();
            Legs.strike(ann, foe);
            t.assertTrue(foe.getHealth() < health, "and hurt it");
            foe.discard();
        });
    }

    @GameTest
    public void firstShotsHealUntilTheStaffIsChanged(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ann.snapTo(aloft(t, 160), 0, 0);
            ItemStack staff = staff("spark_bolt");
            StaffData data = StaffStack.data(staff);
            ann.setItemInHand(InteractionHand.MAIN_HAND, staff);
            ann.setHealth(10);
            t.assertTrue(CastManager.tryFire(ann, staff), "it fires");
            t.assertValueEqual(ann.getHealth(), 10f, "health without the perk");
            PerkManager.take(ann, Perks.FIRST_IMPRESSIONS);
            Allies.fired(ann);
            float healed = ann.getHealth();
            t.assertTrue(healed > 30f, "the first shot heals: " + healed);
            staff.set(ModComponents.EDITED, true);
            Allies.fired(ann);
            t.assertValueEqual(ann.getHealth(), healed, "health once the staff was changed");
            t.assertTrue(data != StaffStack.data(staff), "the shot was counted");
        });
    }

    @GameTest
    public void sporesFlyWhenEnemiesAreNear(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 176), 0, 0);
            PerkManager.take(ann, Perks.RESTLESS_SPORES);
            int before = Shots.near(level, ann.position(), 3).size();
            for (int i = 1; i <= 30; i++) {
                Spores.tick(ann, i * AllyRules.SPORE_TICKS);
            }
            t.assertValueEqual(Shots.near(level, ann.position(), 3).size(), before, "spines with nobody there");
            Zombie foe = enemy(t, ann.position().add(0, 0, 4));
            for (int i = 1; i <= 30; i++) {
                Spores.tick(ann, i * AllyRules.SPORE_TICKS);
            }
            t.assertTrue(Shots.near(level, ann.position(), 3).size() > before, "spines with an enemy near");
            foe.discard();
        });
    }

    @GameTest(maxTicks = 200, environment = "arcana_perks_gametest:alone_7")
    public void theStoneCallsTheSkyDown(GameTestHelper t) {
        ServerLevel level = t.getLevel();
        ServerPlayer ann = alone(t);
        ann.snapTo(aloft(t, 60), 0, 0);
        PerkManager.take(ann, Perks.SKYFALL_STONE);
        List<ItemEntity> stones = level.getEntitiesOfClass(ItemEntity.class, ann.getBoundingBox().inflate(2),
                e -> e.getItem().is(PerkItems.SKYFALL_STONE));
        t.assertValueEqual(stones.size(), 1, "stones at Ann's feet");
        Vec3 at = stones.getFirst().position();
        BlockPos roof = BlockPos.containing(at).above(12);
        level.setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        t.assertTrue(SkyBeam.kick(level, at, 1.0, Vec3.ZERO), "a kick wakes it");
        t.assertTrue(!stones.getFirst().isAlive() && SkyBeam.beams() == 1, "the stone is used up");
        ann.snapTo(aloft(t, 60).add(12, 0, 0), 0, 0);
        Zombie foe = enemy(t, at);
        foe.setNoGravity(true);
        t.runAfterDelay(30, () -> t.assertTrue(foe.getHealth() == 200 && !level.getBlockState(roof).isAir(), "nothing yet"));
        t.runAfterDelay(130, () -> {
            t.assertTrue(level.getBlockState(roof).isAir(), "it cut through the roof");
            t.assertTrue(foe.getHealth() < 200, "and burned who stood there");
            t.assertTrue(SkyBeam.beams() == 0, "and is over");
            foe.discard();
            leave(t, ann);
            t.succeed();
        });
    }

    @GameTest
    public void aWeaverBites(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            ServerLevel level = t.getLevel();
            ann.snapTo(aloft(t, 176), 0, 0);
            PerkManager.take(ann, Perks.WEAVERS_COMPANY);
            Weaver.keepCompany(ann);
            t.assertValueEqual(Weaver.of(ann).size(), 1, "weavers");
            Weaver weaver = Weaver.of(ann).getFirst();
            Zombie foe = enemy(t, weaver.position());
            weaver.strike(level);
            t.assertTrue(foe.getHealth() < 200, "a bite hurts");
            foe.discard();
            PerkManager.remove(server, Perks.WEAVERS_COMPANY);
            Weaver.keepCompany(ann);
            t.assertValueEqual(Weaver.of(ann).size(), 0, "weavers without the perk");
        });
    }

    @GameTest
    public void theRunIsSavedWithTheWorld(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            PerkManager.take(players.get(0), Perks.BLIND_BARGAIN);
            PerkManager.take(players.get(1), Perks.FLEET_FEET);
            PerkRun run = PerkManager.run(server);
            run.reroll(2);
            Tag saved = RunData.RUN_CODEC.encodeStart(NbtOps.INSTANCE, run).getOrThrow();
            PerkRun back = RunData.RUN_CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            t.assertTrue(back.picks().equals(run.picks()) && back.members().equals(run.members()), "the perks, and what each player had");
            t.assertTrue(back.seed() == run.seed() && back.altarNext() == run.altarNext()
                    && back.rerollNext() == run.rerollNext() && back.rerolls() == run.rerolls(), "and the offer list");
        });
    }
}
