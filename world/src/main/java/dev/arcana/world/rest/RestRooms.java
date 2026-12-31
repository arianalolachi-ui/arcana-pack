package dev.arcana.world.rest;

import dev.arcana.perks.altar.PerkAltars;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.registry.PerkBlocks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.component.SpellStack;
import dev.arcana.world.engine.Mat;
import dev.arcana.world.engine.RestRoom;
import dev.arcana.world.engine.Stock;
import dev.arcana.world.registry.WorldBlocks;
import dev.arcana.world.registry.WorldItems;
import dev.arcana.world.run.Runs;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** What stands in a rest room. It is set up when the first player arrives, so perks are offered in the order of play,
 * in whichever world. */
public final class RestRooms {

    private RestRooms() {
    }

    public static void furnish(MinecraftServer server, ServerLevel level, int world, RestRoom room) {
        int healing = room.pedestalY();
        level.addFreshEntity(Pickup.create(level, Pickup.Kind.HEART, new ItemStack(WorldItems.LIFE_HEART),
                Runs.at(server, world, RestRoom.HEART_X, healing, RestRoom.MID_Z)));
        level.addFreshEntity(Pickup.create(level, Pickup.Kind.FONT, new ItemStack(WorldItems.SPELL_FONT),
                Runs.at(server, world, RestRoom.REFRESH_X, healing, RestRoom.MID_Z)));
        stockShop(server, level, world, room);
        BlockPos altar = altar(server, world, room);
        // It faces whoever comes from the shop, so its perks lie across their way.
        level.setBlockAndUpdate(altar, PerkBlocks.PERK_ALTAR.defaultBlockState()
                .setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        PerkAltars.fill(level, altar, Direction.WEST);
        level.setBlockAndUpdate(Runs.block(server, world, RestRoom.REROLL_X, room.rerollY(), RestRoom.MID_Z),
                PerkBlocks.REROLL_STONE.defaultBlockState());
    }

    private static void stockShop(MinecraftServer server, ServerLevel level, int world, RestRoom room) {
        Stock stock = Stock.of(Runs.plan(server, world).seed(), room.layer(),
                PerkManager.run(server).countAll(Perks.FULLER_SHELVES));
        int columns = 1 + stock.offers().stream().mapToInt(Stock.Offer::column).max().orElse(0);
        for (Stock.Offer offer : stock.offers()) {
            int x = RestRoom.shopX(offer.column(), columns);
            int y = room.shopY(offer.row());
            int z = RestRoom.shopZ(offer.row());
            level.setBlockAndUpdate(Runs.block(server, world, x, y - 1, z), WorldBlocks.state(Mat.PEDESTAL));
            ItemStack goods = offer.spell() != null ? SpellStack.of(offer.spell())
                    : Goods.staff(offer.seed(), room.layer() + 1, offer.ordered());
            level.addFreshEntity(Pickup.forSale(level, goods, offer.price(), offer.sale(),
                    Runs.at(server, world, x, y, z)));
        }
    }

    /** Takes away what nobody can reach any more. */
    public static void clear(MinecraftServer server, ServerLevel level, int world, RestRoom room) {
        PerkAltars.clear(level, altar(server, world, room));
        pickups(server, level, world, room).forEach(Pickup::discard);
    }

    public static BlockPos altar(MinecraftServer server, int world, RestRoom room) {
        return Runs.block(server, world, RestRoom.ALTAR_X, room.altarY(), RestRoom.MID_Z);
    }

    public static List<Pickup> pickups(MinecraftServer server, ServerLevel level, int world, RestRoom room) {
        Vec3 low = Runs.at(server, world, RestRoom.X0, room.lowest(), RestRoom.Z0);
        Vec3 high = Runs.at(server, world, RestRoom.SHAFT_X0, room.highest(), RestRoom.Z1);
        return level.getEntitiesOfClass(Pickup.class, new AABB(low, high), Pickup::isAlive);
    }
}
