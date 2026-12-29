package dev.arcana.staves.gametest;

import com.mojang.authlib.GameProfile;
import dev.arcana.staves.rules.MinecraftFeatures;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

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

    /** Off as the pack comes, on with the game rule. The world is shared by all tests, so the rule goes straight back. */
    private static void offUnlessTheRuleIsOn(GameTestHelper t, String what, BooleanSupplier happens) {
        ServerLevel level = t.getLevel();
        t.assertTrue(!happens.getAsBoolean(), what + " is out");
        level.getGameRules().set(MinecraftFeatures.RULE, true, level.getServer());
        boolean back;
        try {
            back = happens.getAsBoolean();
        } finally {
            level.getGameRules().set(MinecraftFeatures.RULE, false, level.getServer());
        }
        t.assertTrue(back, what + " is back with the game rule");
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
