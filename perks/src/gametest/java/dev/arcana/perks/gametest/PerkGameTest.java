package dev.arcana.perks.gametest;

import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.altar.PerkPickup;
import dev.arcana.perks.engine.Perk;
import dev.arcana.perks.engine.PerkRun;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.perks.state.RunData;
import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.cast.CasterRules;
import dev.arcana.staves.engine.Mods;
import dev.arcana.staves.engine.ShotRules;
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
import net.minecraft.world.entity.ai.attributes.Attributes;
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
        }
        t.succeed();
    }

    private static void rightClick(PerkPickup pickup, ServerPlayer player) {
        pickup.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    private static List<PerkPickup> altar(GameTestHelper t) {
        return PerkAltars.fill(t.getLevel(), t.absolutePos(ALTAR), Direction.NORTH);
    }

    private static List<PerkPickup> left(GameTestHelper t, ServerPlayer player) {
        return PerkAltars.perksAt(t.getLevel(), t.absolutePos(ALTAR)).stream().filter(p -> !p.isGoneFor(player)).toList();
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
            t.assertTrue(left(t, ann).isEmpty() && row.stream().allMatch(PerkPickup::isRemoved), "the others vanish");
            rightClick(pick, ann);
            t.assertValueEqual(PerkManager.taken(ann).size(), 1, "a taken perk can't be taken again");
        });
    }

    @GameTest
    public void eachPlayerPicksForThemselves(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            ServerPlayer ann = players.get(0);
            ServerPlayer ben = players.get(1);
            List<PerkPickup> row = altar(t);
            PerkPickup pick = row.stream().filter(p -> !p.perk().worldwide() && !p.perk().oneOff()).findFirst().orElseThrow();
            rightClick(pick, ann);
            t.assertTrue(left(t, ann).isEmpty(), "gone for the first player");
            t.assertValueEqual(left(t, ben).size(), 3, "still all there for the second");
            rightClick(pick, ben);
            t.assertValueEqual(PerkManager.taken(ben), PerkManager.taken(ann), "both have it");
            t.assertTrue(row.stream().allMatch(PerkPickup::isRemoved), "then it is gone for good");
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
                stayed += left(t, ann).isEmpty() ? 0 : 1;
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
            t.assertValueEqual(hurt(ann, by.onFire(), 4), 4.0F, "burning hurts");
            t.assertValueEqual(hurt(ann, by.explosion(null, null), 4), 4.0F, "explosions hurt");
            PerkManager.take(ann, Perks.FIREPROOF);
            PerkManager.take(ann, Perks.BLASTPROOF);
            t.assertValueEqual(hurt(ann, by.onFire(), 4), 0.0F, "burning with Fireproof");
            t.assertValueEqual(hurt(ann, by.inFire(), 4), 0.0F, "standing in fire with Fireproof");
            t.assertValueEqual(hurt(ann, by.lava(), 4), 4.0F, "lava with Fireproof");
            t.assertValueEqual(hurt(ann, by.explosion(null, null), 4), 0.0F, "explosions with Blastproof");
            t.assertValueEqual(hurt(ann, by.generic(), 4), 4.0F, "anything else");
            t.assertTrue(t.getLevel().registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                    .getOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ArcanaStaves.id("spell_blast")))
                    .is(DamageTypeTags.IS_EXPLOSION), "a spell's blast counts as an explosion");
        });
    }

    @GameTest
    public void echoingSpellsMakeProjectilesHurtMore(GameTestHelper t) {
        with(t, 1, (server, players) -> {
            ServerPlayer ann = players.getFirst();
            DamageSources by = t.getLevel().damageSources();
            t.assertValueEqual(hurt(ann, by.mobProjectile(ann, null), 4), 4.0F, "an arrow");
            PerkManager.take(ann, Perks.ECHOING_SPELLS);
            t.assertValueEqual(hurt(ann, by.mobProjectile(ann, null), 4), 5.0F, "an arrow with Echoing Spells");
            t.assertValueEqual(hurt(ann, by.generic(), 4), 4.0F, "other damage stays the same");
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
            PerkManager.clear(ann);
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

    @GameTest
    public void theRunIsSavedWithTheWorld(GameTestHelper t) {
        with(t, 2, (server, players) -> {
            PerkManager.take(players.get(0), Perks.BLIND_BARGAIN);
            PerkManager.take(players.get(1), Perks.FLEET_FEET);
            PerkRun run = PerkManager.run(server);
            run.reroll(2);
            Tag saved = RunData.RUN_CODEC.encodeStart(NbtOps.INSTANCE, run).getOrThrow();
            PerkRun back = RunData.RUN_CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
            t.assertValueEqual(back.taken(), run.taken(), "everyone's perks");
            t.assertTrue(back.seed() == run.seed() && back.altarNext() == run.altarNext()
                    && back.rerollNext() == run.rerollNext() && back.rerolls() == run.rerolls(), "and the offer list");
        });
    }
}
