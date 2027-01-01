package dev.arcana.world.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.bestiary.api.Gold;
import dev.arcana.bestiary.engine.EnemyType;
import dev.arcana.bestiary.entity.ArcanaEnemy;
import dev.arcana.bestiary.registry.BestiaryEntities;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.staves.component.SpellStock;
import dev.arcana.staves.component.StaffStack;
import dev.arcana.staves.engine.Spells;
import dev.arcana.staves.item.StaffItem;
import dev.arcana.staves.rules.PickUp;
import dev.arcana.world.engine.Area;
import dev.arcana.world.engine.Descent;
import dev.arcana.world.engine.EnemyTable;
import dev.arcana.world.engine.HeartRules;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.RunPlan;
import dev.arcana.world.engine.Spot;
import dev.arcana.world.engine.Stock;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.rest.Pickup;
import dev.arcana.world.rest.RestRooms;
import dev.arcana.world.rest.StaffEditing;
import dev.arcana.world.run.RunPerks;
import dev.arcana.world.run.RunState;
import dev.arcana.world.run.Runs;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The descent in a real headless world: {@code ./gradlew :world:runLoadCheck}. There is one run per server, so
 * everything that plays in it is one test after the other in {@link #aRunFromTopToBottom}.
 */
public class DescentGameTest {

    /** How a player was saved when they left, and where. A real server has files for that, the test server hasn't. */
    private record Left(CompoundTag saved, ServerLevel level) {
    }

    private static final int MAIN = Descent.MAIN_WORLD;
    private static final Map<UUID, Left> LEFT = new HashMap<>();

    /** Leaves the game. With the same profile {@link #player} brings them back as they were. */
    static void leave(ServerPlayer p) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, p.registryAccess());
        p.saveWithoutId(out);
        LEFT.put(p.getUUID(), new Left(out.buildResult(), p.level()));
        p.level().getServer().getPlayerList().remove(p);
    }

    /** Like Minecraft's own test player, except that one always says it is in Creative. */
    static ServerPlayer player(GameTestHelper t, GameProfile profile) {
        MinecraftServer server = t.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        Left left = LEFT.remove(profile.id());
        ServerPlayer p = new ServerPlayer(server, left == null ? t.getLevel() : left.level(), cookie.gameProfile(),
                cookie.clientInformation());
        if (left != null) {
            p.load(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), left.saved()));
        }
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, p, cookie);
        if (!p.isSpectator()) {
            p.setGameMode(GameType.SURVIVAL);
        }
        p.getAbilities().invulnerable = false;
        p.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
        return p;
    }

    @GameTest
    public void theDimensionIsThere(GameTestHelper t) {
        ServerLevel level = Runs.level(t.getLevel().getServer());
        t.assertTrue(level != null, "the descent dimension exists");
        t.assertValueEqual(level.getMinY(), Descent.MIN_Y, "its lowest y");
        t.assertValueEqual(level.getHeight(), Descent.HEIGHT, "its height");
        t.succeed();
    }

    @GameTest(maxTicks = 6000)
    public void aRunFromTopToBottom(GameTestHelper t) {
        if (MeasureTest.ON) {
            t.succeed(); // there is only one run at a time
            return;
        }
        MinecraftServer server = t.getLevel().getServer();
        List<ServerPlayer> players = new ArrayList<>(List.of(
                player(t, new GameProfile(UUID.randomUUID(), "Ann")), player(t, new GameProfile(UUID.randomUUID(), "Ben"))));
        ServerPlayer ann = players.get(0);
        ServerPlayer ben = players.get(1);
        Runs.start(server);
        ServerLevel level = Runs.level(server);
        RunPlan plan = Runs.plan(server);
        RunState state = Runs.state(server);
        RestRoom rest = plan.rest(0);
        Set<Integer> met = new HashSet<>();
        List<ArcanaEnemy> intruders = new ArrayList<>();
        Spot find = plan.layer(0).spots().stream().filter(s -> s.kind() == Spot.Kind.STAFF).findFirst().orElseThrow();
        GameTestSequence sequence = t.startSequence()
                .thenExecute(() -> {
                    t.assertValueEqual(plan.seed(), Descent.runSeed(level.getSeed(), state.slot()), "the run's seed");
                    for (ServerPlayer p : players) {
                        t.assertTrue(p.level() == level, "everyone is in the descent");
                        t.assertTrue(p.position().distanceTo(Runs.at(server, Descent.START_X, Descent.GROUND, Descent.START_Z)) < 7,
                                "at the start");
                        t.assertTrue(players.stream().noneMatch(o -> o != p && o.distanceTo(p) < 1), "not inside each other");
                        t.assertValueEqual(p.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).count(), 2L,
                                "starting staffs");
                    }
                    blocksFollowThePlan(t, server, level, MAIN, 4, plan);
                    t.assertTrue(!StaffEditing.allowed(ann), "no changing a staff's spells up here");
                    keepAwake(level, Runs.block(server, find.x(), find.y(), find.z()));
                    Runs.move(ann, find.x(), find.y(), find.z());
                })
                .thenWaitUntil(() -> t.assertTrue(state.isUsed(MAIN, 0, find.index()), "the staff's spot is filled"))
                .thenExecute(() -> {
                    Pickup staff = finds(server, level, find).getFirst();
                    ItemStack lying = staff.stack().copy();
                    t.assertTrue(lying.getItem() instanceof StaffItem && staff.price() == 0, "a staff, for free");
                    t.assertTrue(staff.isPickable(), "it can be aimed at");
                    use(ann, staff);
                    t.assertTrue(ItemStack.matches(ann.getInventory().getItem(2), lying), "it is Ann's now");
                    use(ben, staff);
                    t.assertTrue(ben.getInventory().getItem(2).isEmpty() && finds(server, level, find).isEmpty(), "and nobody else's");
                })
                .thenWaitUntil(() -> enemiesFollowTheTable(t, server, level, plan, find, met))
                .thenExecute(() -> {
                    dropAndPickUp(t, level, ann, ben);
                    healingOncePerArea(t, ann, ben);
                    level.addFreshEntity(Pickup.heart(level, ann.position()));
                    ann.setHealth(50);
                    ben.setHealth(50);
                })
                .thenWaitUntil(() -> t.assertValueEqual(ann.getMaxHealth(), 100.0F + HeartRules.FOUND, "maximum after a heart in the caves"))
                .thenWaitUntil(() -> t.assertValueEqual(ben.getMaxHealth(), 100.0F + HeartRules.FOUND, "and Ben beside her has his own"))
                .thenExecute(() -> {
                    t.assertTrue(ann.getHealth() <= 50, "which doesn't heal");
                    finds(server, level, find).forEach(Pickup::discard);
                    ItemStack lying = ann.getInventory().getItem(2).copy();
                    // With full hands it changes places with the staff held.
                    for (int i = 0; i < ann.getInventory().getNonEquipmentItems().size(); i++) {
                        ann.getInventory().setItem(i, new ItemStack(Items.STICK));
                    }
                    level.addFreshEntity(Pickup.found(level, lying, Runs.at(server, find.x(), find.y(), find.z())));
                    ann.getInventory().setItem(0, SpellStack.of("bomb"));
                    use(ann, finds(server, level, find).getFirst());
                    t.assertTrue(ItemStack.matches(ann.getMainHandItem(), lying), "swapped");
                    t.assertTrue(ItemStack.matches(finds(server, level, find).getFirst().stack(), SpellStack.of("bomb")), "for what she held");
                    ann.getInventory().clearContent();
                    ann.getInventory().add(ben.getInventory().getItem(0).copy());
                    ann.getInventory().add(ben.getInventory().getItem(1).copy());
                    Spot portal = plan.layer(0).portals().get(1);
                    Runs.move(ann, portal.x(), portal.y(), portal.z());
                })
                .thenWaitUntil(() -> t.assertTrue(at(server, ann, RestRoom.ARRIVE_X, rest.arriveY(), RestRoom.MID_Z),
                        "the portal leads to the rest room"))
                .thenExecute(() -> {
                    t.assertValueEqual(state.deepest(), 0, "the deepest rest room reached");
                    BlockPos altar = RestRooms.altar(server, MAIN, rest);
                    t.assertTrue(level.getBlockState(altar).is(PerkBlocks.PERK_ALTAR), "the perk altar");
                    t.assertValueEqual(PerkAltars.perksAt(level, altar).size(), 3, "perks on it");
                    BlockPos stone = Runs.block(server, RestRoom.REROLL_X, rest.rerollY(), RestRoom.MID_Z);
                    int price = (int) PerkManager.run(server).rerollPrice();
                    Gold.add(ann, price - 1);
                    t.assertValueEqual(PerkAltars.buyReroll(ann, stone), 0, "perks rerolled with one gold too few");
                    Gold.add(ann, 1);
                    t.assertValueEqual(PerkAltars.buyReroll(ann, stone), 3, "perks the stone beside it rerolls");
                    t.assertValueEqual(Gold.get(ann), 0, "gold after the reroll");
                    t.assertTrue(StaffEditing.allowed(ann), "a staff's spells can be changed here");
                    shopFollowsTheStock(t, server, level, plan, ann);
                    ann.setHealth(30);
                    empty(ann);
                    keepAwake(level, Runs.block(server, RestRoom.HEART_X, rest.pedestalY(), RestRoom.MID_Z));
                    Runs.move(ann, RestRoom.HEART_X, rest.pedestalY(), RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(level.isPositionEntityTicking(ann.blockPosition()), "the rest room is awake"))
                .thenWaitUntil(() -> t.assertValueEqual(ann.getHealth(), (float) (100 + HeartRules.FOUND + HeartRules.REST), "health after the heart"))
                .thenExecute(() -> Runs.move(ann, RestRoom.REFRESH_X, rest.pedestalY(), RestRoom.MID_Z))
                .thenWaitUntil(() -> t.assertValueEqual(bombs(ann), Spells.BOMB.maxUses(), "bombs after the font"))
                .thenExecute(() -> {
                    ann.setHealth(30);
                    Runs.move(ann, RestRoom.HEART_X, rest.pedestalY(), RestRoom.MID_Z);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    t.assertValueEqual(ann.getHealth(), 30.0F, "the heart works once for each player");
                    t.assertTrue(RestRooms.pickups(server, level, MAIN, rest).stream().noneMatch(p -> p.isGoneFor(ben)),
                            "Ben's are still there");
                    // Ann goes on alone; Ben is still up in the first layer.
                    Runs.move(ann, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 2, RestRoom.MID_Z);
                    ann.getAbilities().invulnerable = true;
                    // One of each kind in the way down, and one in the shaft below the room.
                    Spot pool = plan.layer(0).portals().get(1);
                    keepAwake(level, Runs.block(server, pool.x(), pool.y(), pool.z()));
                    keepAwake(level, Runs.block(server, RestRoom.SHAFT_X0, rest.floor(), RestRoom.MID_Z));
                    // And one that made it into the corridor.
                    intruders.add(enemy(level, EnemyType.DUSKWING, Runs.at(server, RestRoom.LEDGE_X0 + 1, rest.ledgeY(), RestRoom.MID_Z)));
                    for (EnemyType kind : EnemyType.values()) {
                        if (kind.guards()) {
                            continue; // the gods' own: see GodsChecks
                        }
                        intruders.add(enemy(level, kind, Runs.at(server, pool.x(), pool.y() - 1, pool.z())));
                        intruders.add(enemy(level, kind, Runs.at(server, RestRoom.SHAFT_X0 + 2, rest.leftBelow() - 4, RestRoom.MID_Z)));
                    }
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    t.assertTrue(!state.isClosed(MAIN, 0) && open(server, level, rest), "it stays open for Ben");
                    Runs.toRest(ben, 0);
                })
                .thenWaitUntil(() -> t.assertTrue(intruders.stream().allMatch(e -> e.isRemoved() || e.tickCount > 60
                        // A worm may dig its way out of the chunks that are awake.
                        || !level.isPositionEntityTicking(e.blockPosition())),
                        "the enemies have had time to try"))
                .thenExecute(() -> {
                    t.assertTrue(level.getEntitiesOfClass(ArcanaEnemy.class, new AABB(
                            Runs.at(server, RestRoom.X0, rest.lowest(), RestRoom.Z0),
                            Runs.at(server, RestRoom.SHAFT_X1, rest.highest(), RestRoom.Z1))).isEmpty(),
                            "no enemy gets into a rest room, by the pool or from below");
                    intruders.forEach(ArcanaEnemy::discard);
                    t.assertTrue(!state.isClosed(MAIN, 0), "and while he is in it");
                    Runs.move(ben, RestRoom.SHAFT_X0 + 3, rest.leftBelow() - 2, RestRoom.MID_Z);
                })
                .thenWaitUntil(() -> t.assertTrue(state.isClosed(MAIN, 0), "it closes behind the last one"))
                .thenExecute(() -> {
                    t.assertTrue(!open(server, level, rest), "the way back is walled up");
                    t.assertTrue(RestRooms.pickups(server, level, MAIN, rest).isEmpty()
                            && PerkAltars.perksAt(level, RestRooms.altar(server, MAIN, rest)).isEmpty(), "and what was left is gone");
                    Runs.toRest(ben, 0);
                    t.assertTrue(ben.getY() < rest.leftBelow(), "a latecomer lands behind the closed room");
                    int before = state.slot();
                    Runs.start(server);
                    t.assertTrue(state.slot() == before + 1 && state.deepest() == -1 && !state.isClosed(MAIN, 0), "a new run");
                    t.assertTrue(Runs.plan(server).seed() != plan.seed(), "with another seed");
                    t.assertValueEqual(ann.getMaxHealth(), 100.0F, "without the last run's hearts");
                    t.assertTrue(Descent.slotAt(ann.blockPosition().getZ()) == state.slot()
                            && Descent.worldAt(ann.blockPosition().getX()) == Descent.MAIN_WORLD, "and everyone is in it");
                });
        new EndingChecks(t).play(new GodsChecks(t).play(new DeathChecks(t, ann, ben).play(new ParallelChecks(t, ann, ben).play(sequence)))).thenSucceed();
    }

    private static void empty(ServerPlayer p) {
        ItemStack staff = p.getInventory().getItem(1);
        StaffStack.setData(staff, StaffStack.data(staff).withSpells(List.of("bomb"), List.of(0)));
    }

    private static int bombs(ServerPlayer p) {
        return StaffStack.data(p.getInventory().getItem(1)).usesLeft(0);
    }

    /** A test player keeps no chunks awake, and the finds and spawns only work in chunks that are. */
    /**
     * Wait for this before a player casts: someone who has just been moved isn't listed in the world until the chunk they are in
     * is awake, and a bolt whose caster isn't there is dropped.
     */
    static void there(GameTestHelper t, ServerPlayer player) {
        boolean listed = player.level().getEntity(player.getUUID()) != null;
        if (!listed) {
            System.out.println("[world test] waiting for " + player.getGameProfile().name() + " to be listed at " + player.position());
        }
        t.assertTrue(listed, player.getGameProfile().name() + " is there");
    }

    static void keepAwake(ServerLevel level, BlockPos pos) {
        for (int cx = -1; cx <= 1; cx++) {
            for (int cz = -1; cz <= 1; cz++) {
                level.setChunkForced((pos.getX() >> 4) + cx, (pos.getZ() >> 4) + cz, true);
            }
        }
    }

    static ArcanaEnemy enemy(ServerLevel level, EnemyType kind, Vec3 at) {
        ArcanaEnemy enemy = BestiaryEntities.of(kind).create(level, EntitySpawnReason.STRUCTURE);
        enemy.snapTo(at.x, at.y, at.z, 0, 0);
        level.addFreshEntity(enemy);
        return enemy;
    }

    private static void use(ServerPlayer player, Pickup thing) {
        thing.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO);
    }

    private static void healingOncePerArea(GameTestHelper t, ServerPlayer ann, ServerPlayer ben) {
        Area here = Area.at(ann.getY());
        t.assertValueEqual(here.id(), "diggings", "the area Ann is in");
        ann.setHealth(10);
        ben.setHealth(70);
        t.assertTrue(RunPerks.healOnce(ann, here) && RunPerks.healOnce(ben, here), "the first time");
        t.assertValueEqual(ann.getHealth(), 10.0F + RunPerks.AREA_HEAL, "healed");
        t.assertValueEqual(ben.getHealth(), 100.0F, "up to the maximum");
        t.assertTrue(!RunPerks.healOnce(ann, here) && RunPerks.healOnce(ann, Area.REST_ROOM), "once for each area");
    }

    /** Only a staff's spells are tied to the rest rooms; the staff itself changes hands anywhere. */
    private static void dropAndPickUp(GameTestHelper t, ServerLevel level, ServerPlayer from, ServerPlayer to) {
        t.assertTrue(!StaffEditing.allowed(from), "in the caves");
        to.teleportTo(from.getX(), from.getY(), from.getZ());
        ItemStack staff = from.getMainHandItem().copy();
        t.assertTrue(staff.getItem() instanceof StaffItem, "a staff in hand");
        from.drop(true);
        t.assertTrue(from.getMainHandItem().isEmpty(), "out of her hand");
        for (ServerPlayer taker : List.of(to, from)) {
            ItemEntity lying = level.getEntitiesOfClass(ItemEntity.class, from.getBoundingBox().inflate(4), ItemEntity::isAlive).getFirst();
            t.assertTrue(ItemStack.matches(lying.getItem(), staff), "the same staff lies there");
            t.assertTrue(PickUp.take(taker, lying), "taken with the use key");
            // Both have their two starting staffs: the first free slot is Ben's third, and Ann's hand.
            int slot = taker == to ? 2 : 0;
            t.assertTrue(lying.isRemoved() && ItemStack.matches(taker.getInventory().getItem(slot), staff), "picked up");
            if (taker == to) {
                to.getInventory().setSelectedSlot(slot);
                to.drop(true);
                to.getInventory().setSelectedSlot(0);
            }
        }
    }

    private static List<Pickup> finds(MinecraftServer server, ServerLevel level, Spot spot) {
        return level.getEntitiesOfClass(Pickup.class, AABB.ofSize(Runs.at(server, spot.x(), spot.y(), spot.z()), 2, 2, 2), Pickup::isAlive);
    }

    /**
     * Every spot in reach of Ann gets its enemies, of the right kind. Chunks wake up one by one, so this is asked every
     * tick until all are there; enemies that have been counted are taken away before they wander off or get to Ann.
     */
    private static void enemiesFollowTheTable(GameTestHelper t, MinecraftServer server, ServerLevel level, RunPlan plan, Spot near,
                                              Set<Integer> met) {
        RunState state = Runs.state(server);
        for (Spot spot : plan.layer(0).spots()) {
            EnemyTable.Group group = EnemyTable.at(0, spot);
            Vec3 at = Runs.at(server, spot.x(), spot.y(), spot.z());
            if (group == null || met.contains(spot.index()) || !level.isPositionEntityTicking(BlockPos.containing(at))
                    || at.distanceTo(Runs.at(server, near.x(), near.y(), near.z())) > 38) {
                continue;
            }
            t.assertTrue(state.isUsed(MAIN, 0, spot.index()), "spot " + spot.index() + " used");
            List<ArcanaEnemy> there = level.getEntitiesOfClass(ArcanaEnemy.class, AABB.ofSize(at, 8, 6, 8),
                    e -> e.kind() == group.type());
            t.assertTrue(there.size() >= group.count(), "enemies at spot " + spot.index());
            there.stream().sorted(Comparator.comparingDouble(e -> e.distanceToSqr(at))).limit(group.count())
                    .forEach(ArcanaEnemy::discard);
            met.add(spot.index());
        }
        t.assertTrue(!met.isEmpty(), "an enemy spot near enough to check");
    }

    private static void shopFollowsTheStock(GameTestHelper t, MinecraftServer server, ServerLevel level, RunPlan plan, ServerPlayer buyer) {
        RestRoom rest = plan.rest(0);
        Stock stock = Stock.of(plan.seed(), 0);
        List<Pickup> all = RestRooms.pickups(server, level, MAIN, rest);
        t.assertValueEqual(all.size(), 2 + stock.offers().size(), "heart, font and the shop's goods");
        int columns = 1 + stock.offers().stream().mapToInt(Stock.Offer::column).max().orElse(0);
        for (Stock.Offer offer : stock.offers()) {
            Vec3 place = Runs.at(server, RestRoom.shopX(offer.column(), columns), rest.shopY(offer.row()), RestRoom.shopZ(offer.row()));
            Pickup goods = all.stream().filter(p -> p.position().distanceTo(place) < 1).findFirst().orElseThrow();
            t.assertValueEqual(goods.price(), offer.price(), "its price");
            t.assertTrue(offer.spell() == null ? goods.stack().getItem() instanceof StaffItem
                    : ItemStack.matches(goods.stack(), SpellStack.of(offer.spell())), "what is for sale");
        }
        Pickup bought = all.stream().filter(p -> p.price() > 0).findFirst().orElseThrow();
        ItemStack goods = bought.stack().copy();
        t.assertValueEqual(Gold.get(buyer), 0, "gold at the start of a run");
        Gold.add(buyer, bought.price() - 1);
        use(buyer, bought);
        t.assertTrue(!bought.isRemoved() && buyer.getInventory().getItem(2).isEmpty(), "one gold short");
        t.assertValueEqual(Gold.get(buyer), bought.price() - 1, "gold kept");
        Gold.add(buyer, 26);
        use(buyer, bought);
        t.assertValueEqual(Gold.get(buyer), 25, "gold left");
        // Spells go where the hotbar stays free for staffs, a staff goes to the first free place.
        boolean spell = SpellStack.spell(goods) != null;
        t.assertTrue(bought.isRemoved() && ItemStack.matches(buyer.getInventory().getItem(
                spell ? SpellStock.slots(buyer).getFirst() : 2), goods), "bought");
        t.assertTrue(!SpellStock.free(buyer), "only spells you own go on staffs");
        while (SpellStock.give(buyer, SpellStack.of("bomb"))) {
            continue;
        }
        Pickup oneMore = Pickup.found(level, SpellStack.of("spark_bolt"), buyer.position());
        level.addFreshEntity(oneMore);
        use(buyer, oneMore);
        t.assertTrue(!oneMore.isRemoved() && SpellStock.slots(buyer).size() == SpellStock.ROOM, "no room for a seventeenth spell");
        oneMore.discard();
        SpellStock.slots(buyer).forEach(slot -> buyer.getInventory().setItem(slot, ItemStack.EMPTY));
    }

    private static boolean at(MinecraftServer server, ServerPlayer p, int x, int y, int z) {
        return p.position().distanceTo(Runs.at(server, x, y, z)) < 2;
    }

    private static boolean open(MinecraftServer server, ServerLevel level, RestRoom rest) {
        return level.getBlockState(Runs.block(server, RestRoom.LEDGE_X0 + 1, rest.ledgeY(), RestRoom.MID_Z)).isAir();
    }

    static void blocksFollowThePlan(GameTestHelper t, MinecraftServer server, ServerLevel level, int world, int cx,
                                    RunPlan plan) {
        int cz = 2;
        byte[] column = plan.column(cx, cz);
        int wrong = 0;
        BlockPos corner = Runs.block(server, world, cx * 16, 0, cz * 16);
        for (int y = Descent.MIN_Y; y < Descent.MAX_Y; y++) {
            for (int i = 0; i < 256; i++) {
                Mat mat = RunPlan.read(column, i & 15, y, i >> 4);
                wrong += level.getBlockState(corner.offset(i & 15, y, i >> 4)) == WorldBlocks.state(mat) ? 0 : 1;
            }
        }
        t.assertValueEqual(wrong, 0, "blocks that differ from the plan");
        for (int layer = 0; layer < Descent.LAYERS; layer++) {
            for (Spot p : plan.layer(layer).portals()) {
                t.assertTrue(level.getBlockState(Runs.block(server, world, p.x(), p.y() - 1, p.z())) == WorldBlocks.state(Mat.PORTAL),
                        "portal of layer " + layer);
            }
        }
        Vec3 outside = Runs.at(server, 40, 0, Descent.DEPTH + 40);
        t.assertTrue(level.getBlockState(BlockPos.containing(outside)).isAir(), "nothing between two runs");
    }
}
