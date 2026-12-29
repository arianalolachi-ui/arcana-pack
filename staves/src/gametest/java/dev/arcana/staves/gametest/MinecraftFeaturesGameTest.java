package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.staves.rules.MinecraftFeatures;
import dev.arcana.staves.rules.NoMinecraftGear;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Minecraft's crafting, beds, experience and advancements are off, and the game rule brings them back. */
public class MinecraftFeaturesGameTest {

    private static final BlockPos POS = new BlockPos(3, 2, 3);

    @GameTest
    public void minecraftsRecipesMatchNothing(GameTestHelper t) {
        offUnlessTheRuleIsOn(t, "crafting planks", () -> crafts(t, Items.OAK_LOG));
        offUnlessTheRuleIsOn(t, "smelting iron", () -> t.getLevel().recipeAccess().getRecipeFor(RecipeType.SMELTING,
                new SingleRecipeInput(new ItemStack(Items.RAW_IRON)), t.getLevel()).isPresent());
        t.assertTrue(crafts(t, Items.AMETHYST_SHARD), "a mod's own recipe works");
        t.succeed();
    }

    @GameTest
    public void workbenchesAndBedsIgnoreARightClick(GameTestHelper t) {
        for (Block block : List.of(Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.ANVIL, Blocks.ENCHANTING_TABLE,
                Blocks.BREWING_STAND)) {
            t.setBlock(POS, block);
            offUnlessTheRuleIsOn(t, "using " + block, () -> reacts(t));
        }
        t.setBlock(POS, Blocks.CHEST);
        t.assertTrue(reacts(t), "a chest still opens");
        t.succeed();
    }

    /** A bed would also set where you come back after dying. */
    @GameTest
    public void aBedSetsNoSpawn(GameTestHelper t) {
        for (Block bed : List.of(Blocks.BED.asList().getFirst(), Blocks.STRAW_BED)) {
            t.setBlock(POS, bed);
            ServerPlayer player = player(t);
            InteractionResult result = use(t, player);
            t.assertTrue(!result.consumesAction() && !player.isSleeping() && player.getRespawnConfig() == null,
                    bed + " does nothing");
        }
        t.succeed();
    }

    @GameTest
    public void noExperienceOrbs(GameTestHelper t) {
        offUnlessTheRuleIsOn(t, "an experience orb", () -> {
            ExperienceOrb.award(t.getLevel(), t.absoluteVec(Vec3.atCenterOf(POS)), 5);
            List<ExperienceOrb> orbs = t.getEntities(EntityTypes.EXPERIENCE_ORB);
            orbs.forEach(ExperienceOrb::discard);
            return !orbs.isEmpty();
        });
        t.succeed();
    }

    @GameTest
    public void minecraftsAdvancementsAreNotEarned(GameTestHelper t) {
        offUnlessTheRuleIsOn(t, "Minecraft's first advancement", () -> earns(t, "minecraft:story/root", "crafting_table"));
        t.assertTrue(earns(t, "arcana_staves_gametest:own", "done"), "a mod's own advancement works");
        t.succeed();
    }

    /** Lily pads take another way through the game than other blocks. */
    @GameTest
    public void nothingIsPlacedByHandInSurvival(GameTestHelper t) {
        t.setBlock(POS.below(), Blocks.DIRT);
        offUnlessTheRuleIsOn(t, "placing stone", () -> places(t, GameType.SURVIVAL, Items.STONE));
        offUnlessTheRuleIsOn(t, "lighting a fire", () -> places(t, GameType.SURVIVAL, Items.FLINT_AND_STEEL));
        t.assertTrue(places(t, GameType.CREATIVE, Items.STONE), "Creative still builds");
        t.setBlock(POS.below(), Blocks.WATER);
        offUnlessTheRuleIsOn(t, "placing a lily pad", () -> places(t, GameType.SURVIVAL, Items.LILY_PAD));
        t.succeed();
    }

    @GameTest
    public void minecraftsLootHasNoGear(GameTestHelper t) {
        for (String chest : List.of("village/village_weaponsmith", "ruined_portal", "end_city_treasure",
                "bastion_treasure", "stronghold_library")) {
            offUnlessTheRuleIsOn(t, "gear in " + chest,
                    () -> loot(t, "minecraft:chests/" + chest, 100).stream().anyMatch(NoMinecraftGear::isGear));
            t.assertTrue(!loot(t, "minecraft:chests/" + chest, 100).isEmpty() || chest.equals("stronghold_library"),
                    chest + " still holds something");
        }
        t.assertTrue(loot(t, "arcana_staves_gametest:own", 1).size() == 1, "a mod's own loot is left alone");
        t.succeed();
    }

    @GameTest
    public void elytraDontGlide(GameTestHelper t) {
        offUnlessTheRuleIsOn(t, "gliding", () -> {
            ServerPlayer player = player(t);
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            player.setOnGround(false);
            return player.tryToStartFallFlying();
        });
        t.succeed();
    }

    /** Off as the pack comes, on with the game rule. The world is shared by all tests, so the rule goes straight back. */
    private static void offUnlessTheRuleIsOn(GameTestHelper t, String what, BooleanSupplier happens) {
        t.assertTrue(!happens.getAsBoolean(), what + " is out");
        withTheRuleOn(t, () -> t.assertTrue(happens.getAsBoolean(), what + " is back with the game rule"));
    }

    static void withTheRuleOn(GameTestHelper t, Runnable what) {
        ServerLevel level = t.getLevel();
        level.getGameRules().set(MinecraftFeatures.RULE, true, level.getServer());
        try {
            what.run();
        } finally {
            level.getGameRules().set(MinecraftFeatures.RULE, false, level.getServer());
        }
    }

    /** Uses the item from above on the block under {@link #POS}, as a player looking down does, and clears up. */
    private static boolean places(GameTestHelper t, GameType mode, Item item) {
        ServerPlayer player = player(t);
        player.setGameMode(mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        BlockPos ground = t.absolutePos(POS.below());
        player.snapTo(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5, 0.0f, 90.0f);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(ground).add(0, 0.5, 0), Direction.UP, ground, false);
        ItemStack held = player.getMainHandItem();
        // Out of the way, so that the player doesn't stand in the new block.
        if (!player.gameMode.useItemOn(at(player, 3.0), t.getLevel(), held, InteractionHand.MAIN_HAND, hit).consumesAction()) {
            player.gameMode.useItem(at(player, -3.0), t.getLevel(), held, InteractionHand.MAIN_HAND);
        }
        boolean placed = !t.getLevel().getBlockState(ground.above()).isAir();
        t.setBlock(POS, Blocks.AIR);
        return placed;
    }

    private static ServerPlayer at(ServerPlayer player, double up) {
        player.snapTo(player.getX(), player.getY() + up, player.getZ(), 0.0f, 90.0f);
        return player;
    }

    private static List<ItemStack> loot(GameTestHelper t, String table, int times) {
        LootTable loot = t.getLevel().getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(table)));
        LootParams params = new LootParams.Builder(t.getLevel())
                .withParameter(LootContextParams.ORIGIN, t.absoluteVec(Vec3.ZERO)).create(LootContextParamSets.CHEST);
        List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < times; i++) {
            all.addAll(loot.getRandomItems(params));
        }
        return all;
    }

    private static boolean crafts(GameTestHelper t, Item item) {
        return t.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING,
                CraftingInput.of(1, 1, List.of(new ItemStack(item))), t.getLevel()).isPresent();
    }

    private static boolean reacts(GameTestHelper t) {
        return use(t, player(t)).consumesAction();
    }

    /** Right-clicks the block at {@link #POS} with a staff-less hand, first with an item, then without. */
    private static InteractionResult use(GameTestHelper t, ServerPlayer player) {
        BlockPos at = t.absolutePos(POS);
        BlockState state = t.getLevel().getBlockState(at);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        InteractionResult result = state.useItemOn(new ItemStack(Items.STICK), t.getLevel(), player,
                InteractionHand.MAIN_HAND, hit);
        return result.consumesAction() ? result : state.useWithoutItem(t.getLevel(), player, hit);
    }

    private static boolean earns(GameTestHelper t, String id, String criterion) {
        AdvancementHolder advancement = t.getLevel().getServer().getAdvancements().get(Identifier.parse(id));
        t.assertTrue(advancement != null, id + " exists");
        // Fabric's fake players never earn any, so this takes a real one, who never joins.
        ServerPlayer player = new ServerPlayer(t.getLevel().getServer(), t.getLevel(),
                new GameProfile(UUID.randomUUID(), "earner"), ClientInformation.createDefault());
        return player.getAdvancements().award(advancement, criterion);
    }

    private static ServerPlayer player(GameTestHelper t) {
        ServerPlayer player = FakePlayer.get(t.getLevel(), new GameProfile(UUID.randomUUID(), "tester"));
        player.snapTo(t.absoluteVec(Vec3.atBottomCenterOf(POS.north(2))));
        return player;
    }
}
