package dev.arcana.materials.flask;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import dev.arcana.materials.ArcanaMaterials;
import dev.arcana.materials.registry.ModBlocks;
import dev.arcana.materials.sim.Cells;
import dev.arcana.materials.sim.Flask;
import dev.arcana.materials.sim.Material;
import dev.arcana.materials.sim.Stain;
import dev.arcana.materials.world.Spray;
import dev.arcana.materials.world.StainEffects;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The flask and what it does to the world: filling, spraying, breaking. */
public final class Flasks {
    /** Eighths of a block a flask takes in per tick: full in a bit over two seconds. In Noita it is as quick. */
    static final int SUCKS = 2;
    /** And lets out: a full one lasts four seconds. */
    private static final double SPRAYS = 1.0 / Cells.FULL;
    private static final double REACH = 6.0;
    private static final double SPREAD = 0.06;
    /** Cover a creature in the stream gets from each tick of it. */
    private static final double STREAM_STAINS = 0.08;
    /** A flask that has just been sprayed doesn't suck it all up again for this many ticks. */
    private static final int WAITS = 15;
    private static final double SPLASHES_WITHIN = 1.5;
    private static final double SPLASH_STAINS = 0.6;

    static final Map<Material, Integer> COLOURS = new EnumMap<>(Map.of(Material.WATER, 0x3C82DC, Material.OIL, 0x3A2E26,
            Material.LAVA, 0xFF7A1E, Material.BLOOD, 0xA01018, Material.SLUDGE, 0x5CB03A, Material.ACID, 0xC8F03C,
            Material.SLIME, 0x9A6ABA, Material.SPIRITS, 0xE0A848, Material.VENOM, 0xD04AA0));

    static {
        COLOURS.put(Material.BLINK, 0x4060EC);
        COLOURS.put(Material.RAGE, 0xE03A28);
        COLOURS.put(Material.CHARM, 0xFA8CBE);
        COLOURS.put(Material.VEIL, 0xC4D6E2);
        COLOURS.put(Material.MUDDLE, 0x9654E2);
        COLOURS.put(Material.HASTE, 0xFADE40);
        COLOURS.put(Material.LIFT, 0x80D6FA);
        COLOURS.put(Material.GALE, 0x78F0AA);
        COLOURS.put(Material.WARD, 0xF4B03C);
        COLOURS.put(Material.MANA, 0x38E2DE);
        COLOURS.put(Material.MEND, 0x58E660);
        COLOURS.put(Material.WEAK, 0x7E6E54);
    }

    /** By block name, as in {@code arcana_materials:flask[arcana_materials:contents={oil:80}]}. */
    private static final Codec<Material> LIQUID = Codec.STRING.comapFlatMap(name -> {
        Material m = ModBlocks.material(name);
        return m == null || m.kind() != Material.Kind.LIQUID ? DataResult.error(() -> "not a liquid: " + name)
                : DataResult.success(m);
    }, ModBlocks::name);
    private static final Codec<Flask> CODEC = Codec.unboundedMap(LIQUID, Codec.intRange(1, Flask.CAPACITY))
            .xmap(Flask::new, Flask::contents);

    public static final DataComponentType<Flask> CONTENTS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
            ArcanaMaterials.id("contents"), DataComponentType.<Flask>builder().persistent(CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodecWithRegistries(CODEC)).build());

    private static final ResourceKey<Item> ITEM_KEY = ResourceKey.create(Registries.ITEM, ArcanaMaterials.id("flask"));
    public static final FlaskItem FLASK = Registry.register(BuiltInRegistries.ITEM, ITEM_KEY,
            new FlaskItem(new Item.Properties().stacksTo(1).setId(ITEM_KEY)));

    private static final ResourceKey<EntityType<?>> THROWN_KEY =
            ResourceKey.create(Registries.ENTITY_TYPE, ArcanaMaterials.id("thrown_flask"));
    public static final EntityType<ThrownFlask> THROWN = Registry.register(BuiltInRegistries.ENTITY_TYPE, THROWN_KEY,
            EntityType.Builder.<ThrownFlask>of(ThrownFlask::new, MobCategory.MISC).sized(0.3F, 0.3F)
                    .clientTrackingRange(4).updateInterval(10).build(THROWN_KEY));

    private static final ResourceKey<CreativeModeTab> TAB =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("tools_and_utilities"));

    private static final Map<Player, Long> SPRAYED = new WeakHashMap<>();

    private Flasks() {
    }

    public static void init() {
        SprayPayload.init();
        Drinking.init();
        CreativeModeTabEvents.modifyOutputEvent(TAB).register(output -> {
            output.accept(new ItemStack(FLASK));
            for (Material m : Material.values()) {
                if (m.kind() == Material.Kind.LIQUID) {
                    output.accept(FlaskItem.full(m));
                }
            }
        });
    }

    static boolean justSprayed(Player player) {
        Long at = SPRAYED.get(player);
        return at != null && player.level().getGameTime() - at < WAITS && player.level().getGameTime() >= at;
    }

    /** One tick of the attack button held down with a flask in the hand. */
    static void spray(Player player) {
        ItemStack stack = player.getMainHandItem();
        if (!(player.level() instanceof ServerLevel level) || !stack.is(FLASK) || player.isSpectator()
                || !player.isAlive()) {
            return;
        }
        Long last = SPRAYED.put(player, level.getGameTime());
        Flask flask = FlaskItem.contents(stack);
        Material m = flask.next(level.getRandom()::nextInt);
        if (m == null || last != null && last == level.getGameTime()) {
            return; // nothing in it, or a client that asks more than once a tick
        }
        Vec3 way = player.getLookAngle();
        Vec3 from = player.getEyePosition().add(way.scale(0.6)).add(0, -0.2, 0);
        if (Spray.spray(level, from, way, SPREAD, REACH, m, SPRAYS) <= 0) {
            return;
        }
        FlaskItem.fill(stack, flask.with(m, -1));
        BlockParticleOption drops = new BlockParticleOption(ParticleTypes.BLOCK, ModBlocks.state(m.id()));
        for (int i = 1; i <= 4; i++) {
            Vec3 at = from.add(way.scale(i));
            level.sendParticles(drops, at.x, at.y - i * i * 0.02, at.z, 3, 0.08, 0.08, 0.08, 0);
        }
        if (level.getGameTime() % 4 == 0) {
            level.playSound(null, from.x, from.y, from.z, SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 0.25F, 1.6F);
        }
        Stain stain = Stain.of(m);
        if (stain != null) {
            Vec3 to = from.add(way.scale(REACH * 0.75));
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(0.3),
                    e -> e != player && e.isAlive() && !e.isSpectator())) {
                if (e.getBoundingBox().inflate(0.2).clip(from, to).isPresent()) {
                    StainEffects.splash(e, stain, STREAM_STAINS);
                }
            }
        }
    }

    /** Fills a flask from the liquid in and right around a box, the nearest to its middle first. */
    public static void suck(ServerLevel level, AABB from, ItemStack stack, int eighths) {
        Flask flask = FlaskItem.contents(stack);
        int left = Math.min(eighths, flask.room());
        if (left <= 0) {
            return;
        }
        AABB box = from.inflate(0.15);
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            byte cell = ModBlocks.cell(state);
            Material m = Cells.material(cell);
            if (m.kind() != Material.Kind.LIQUID) {
                continue;
            }
            int some = Math.min(left, Cells.amount(cell));
            Spray.set(level, pos.immutable(), Cells.of(m, Cells.amount(cell) - some));
            flask = flask.with(m, some);
            left -= some;
            if (left == 0) {
                break;
            }
        }
        if (left < Math.min(eighths, FlaskItem.contents(stack).room())) {
            FlaskItem.fill(stack, flask);
            if (level.getGameTime() % 5 == 0) {
                Vec3 at = from.getCenter();
                level.playSound(null, at.x, at.y, at.z, SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 0.4F, 1.2F);
            }
        }
    }

    /** A flask on the ground fills up as well, if it lies in something. */
    public static void lying(ServerLevel level, ItemEntity item, int ticks) {
        if (!item.getItem().is(FLASK) || FlaskItem.contents(item.getItem()).room() == 0) {
            return;
        }
        ItemStack stack = item.getItem().copy();
        suck(level, item.getBoundingBox(), stack, SUCKS * ticks);
        if (!ItemStack.matches(stack, item.getItem())) {
            item.setItem(stack);
        }
    }

    /** Glass everywhere, and all that was in it. */
    public static void shatter(ServerLevel level, Vec3 at, Flask contents) {
        level.playSound(null, at.x, at.y, at.z, SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 1.0F, 0.9F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStackTemplate(FLASK)), at.x, at.y, at.z, 10,
                0.1, 0.1, 0.1, 0.12);
        // What there is most of lands in the middle, where whoever was hit stands in it.
        contents.contents().entrySet().stream().sorted(Map.Entry.<Material, Integer>comparingByValue().reversed()
                .thenComparing(Map.Entry.comparingByKey())).forEach(e -> {
            Material m = e.getKey();
            int some = e.getValue();
            Spray.place(level, at, m, some / (double) Cells.FULL);
            Stain stain = Stain.of(m);
            if (stain != null) {
                double cover = SPLASH_STAINS * some / Flask.CAPACITY;
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class,
                        AABB.ofSize(at, 0, 0, 0).inflate(SPLASHES_WITHIN), c -> c.isAlive() && !c.isSpectator())) {
                    StainEffects.splash(near, stain, cover);
                }
            }
        });
    }
}
