package dev.arcana.staves.rules;

import dev.arcana.staves.ArcanaStaves;
import dev.arcana.staves.network.FlightPayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Levitation in the game: hold jump to fly, as in Noita. The rules are in {@link Flight}; the push upward is in
 * mixin/PlayerLevitationMixin, the bar in client/FlightHud.
 *
 * <p>A player's own client moves them, as Minecraft does it, so it keeps the charge as well and nothing lags. The
 * server keeps its own count from the jump key and corrects the client's ({@link FlightPayload}). Only while the
 * server's count says so does it excuse a player from the game's check for people who float in the air.
 *
 * <p>For perks: change {@link #TIME}, {@link #SPEED} and {@link #REFILL} with attribute modifiers, give charge back with
 * {@link #refill}, and ask {@link #isRising}.
 */
public final class Levitation {

    /** Seconds of flight on a full charge. 0 turns levitation off. */
    public static final Holder<Attribute> TIME = attribute("levitation_time", Flight.SECONDS, 600.0);
    /** Rising speed in blocks a second. */
    public static final Holder<Attribute> SPEED = attribute("levitation_speed", Flight.SPEED, 100.0);

    /** How many times as fast as usual the charge comes back in the air. */
    public static final Holder<Attribute> REFILL = attribute("levitation_refill", 1.0, 100.0);

    /** Not saved: who joins or respawns starts full. */
    private static final AttachmentType<Flight> FLIGHT =
            AttachmentRegistry.createDefaulted(ArcanaStaves.id("flight"), Flight::new);

    private static final int SYNC_TICKS = 10;
    private static final int SPARK_TICKS = 2;
    private static final DustParticleOptions SPARK = new DustParticleOptions(0xFFB65C, 0.8f);

    private Levitation() {
    }

    private static Holder<Attribute> attribute(String name, double value, double max) {
        return Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, ArcanaStaves.id(name),
                new RangedAttribute("attribute.name." + ArcanaStaves.MOD_ID + "." + name, value, 0.0, max)
                        .setSyncable(true));
    }

    public static void init() {
        FabricDefaultAttributeRegistry.MODIFY.register(context -> context.modify(EntityTypes.PLAYER,
                (type, attributes) -> attributes.add(TIME).add(SPEED).add(REFILL)));
        FlightPayload.init();
        ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers().forEach(Levitation::tick));
    }

    public static Flight of(Player player) {
        return player.getAttachedOrCreate(FLIGHT);
    }

    public static boolean isRising(Player player) {
        return of(player).rising();
    }

    /** Gives a player seconds of charge back, up to full. Call it on the server. */
    public static void refill(ServerPlayer player, double seconds) {
        Flight flight = of(player);
        flight.setSecondsLeft(flight.secondsLeft() + seconds);
        send(player, flight);
    }

    /** Whether this player levitates at all. Creative and Spectator keep Minecraft's own flight. */
    public static boolean has(Player player) {
        return !player.getAbilities().mayfly && player.getAttributeValue(TIME) > 0.0;
    }

    /** One tick of the charge. The server calls this for everyone, a client for its own player only. */
    public static void step(Player player, boolean jumpHeld) {
        of(player).tick(player.getAttributeValue(TIME), player.getAttributeValue(REFILL), jumpHeld, player.onGround(), canRise(player));
    }

    /** False where the jump key already does something else, or nothing. */
    private static boolean canRise(Player player) {
        return has(player) && player.isAlive() && !player.isPassenger() && !player.isSleeping()
                && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isFallFlying() && !player.isAutoSpinAttack();
    }

    /** The server's side for one player. */
    public static void tick(ServerPlayer player) {
        Flight flight = of(player);
        boolean wasFull = flight.isFull();
        step(player, player.getLastClientInput().jump());
        if (flight.rising()) {
            player.resetFallDistance(); // a fall counts from where the flight ended
            player.connection.resetFlyingTicks();
            if (player.tickCount % SPARK_TICKS == 0) {
                Vec3 feet = player.position();
                player.level().sendParticles(SPARK, feet.x, feet.y - 0.1, feet.z, 2, 0.12, 0.05, 0.12, 0.0);
            }
        }
        if (flight.isFull() ? !wasFull : player.tickCount % SYNC_TICKS == 0) {
            send(player, flight);
        }
    }

    private static void send(ServerPlayer player, Flight flight) {
        ServerPlayNetworking.send(player, new FlightPayload((float) flight.secondsLeft()));
    }
}
