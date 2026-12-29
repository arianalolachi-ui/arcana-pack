package dev.arcana.perks.client;

import dev.arcana.perks.ArcanaPerks;
import dev.arcana.perks.engine.Perks;
import dev.arcana.perks.state.PerkManager;
import dev.arcana.staves.item.StaffItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Staff, Item and Foe Sense: marks around the crosshair that point to staves, items and enemies nearby, stronger the closer
 * they are. The ring is the player's surroundings: something straight ahead sits in the middle, something to the side
 * or behind sits on the ring, on the side to turn to. It only knows what the server has sent this client.
 */
final class Radar {

    private static final int STAFF = 0x59C8FF;
    private static final int ITEM = 0xFFD95A;
    private static final int FOE = 0xFF5A4C;
    private static final int RIM = 0x101018;
    private static final double STAFF_RANGE = 55.0;
    private static final double ITEM_RANGE = 44.0;
    private static final double FOE_RANGE = 44.0;
    private static final double TOO_CLOSE = 1.2;
    /** The nearest this many of each kind get a mark. */
    private static final int MOST = 16;

    private static final double RING = 36.0;
    /** This far off the line of sight, in radians, a mark reaches the ring. */
    private static final double EDGE = Math.toRadians(60.0);

    private record Mark(Entity target, double distance, double range, int colour) {
    }

    private static List<Mark> marks = List.of();

    private Radar() {
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> marks = look(mc));
        HudElementRegistry.addLast(ArcanaPerks.id("radar"), Radar::draw);
    }

    private static List<Mark> look(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) {
            return List.of();
        }
        boolean staves = PerkManager.has(mc.player, Perks.STAFF_SENSE);
        boolean items = PerkManager.has(mc.player, Perks.ITEM_SENSE);
        boolean foes = PerkManager.has(mc.player, Perks.FOE_SENSE);
        if (!staves && !items && !foes) {
            return List.of();
        }
        List<Mark> staffMarks = new ArrayList<>();
        List<Mark> itemMarks = new ArrayList<>();
        List<Mark> foeMarks = new ArrayList<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            // As in Noita a staff counts as a staff in an enemy's hand too, but not in a player's.
            double away = e.distanceTo(mc.player);
            if (foes && e instanceof Enemy && e.isAlive() && away > TOO_CLOSE && away <= FOE_RANGE) {
                foeMarks.add(new Mark(e, away, FOE_RANGE, FOE));
            }
            boolean staff = e instanceof ItemEntity item && item.getItem().getItem() instanceof StaffItem
                    || e instanceof LivingEntity holder && !(e instanceof Player)
                    && holder.getMainHandItem().getItem() instanceof StaffItem;
            double range = staff ? STAFF_RANGE : ITEM_RANGE;
            if (staff ? !staves : !items || !(e instanceof ItemEntity)) {
                continue;
            }
            if (away > TOO_CLOSE && away <= range) {
                (staff ? staffMarks : itemMarks).add(new Mark(e, away, range, staff ? STAFF : ITEM));
            }
        }
        List<Mark> out = new ArrayList<>();
        for (List<Mark> kind : List.of(itemMarks, foeMarks, staffMarks)) {
            kind.stream().sorted(Comparator.comparingDouble(Mark::distance)).limit(MOST).forEach(out::add);
        }
        return out;
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (marks.isEmpty() || mc.player == null || mc.gui.screen() != null) {
            return;
        }
        var camera = mc.gameRenderer.mainCamera();
        Vec3 eye = camera.position();
        for (Mark m : marks) {
            Vec3 to = m.target().getBoundingBox().getCenter().subtract(eye).normalize();
            double ahead = dot(to, camera.forwardVector());
            double right = -dot(to, camera.leftVector());
            double up = dot(to, camera.upVector());
            double off = Math.hypot(right, up);
            double out = RING * Math.min(1.0, Math.acos(Math.clamp(ahead, -1.0, 1.0)) / EDGE);
            // Exactly behind you there is no side to point to: say "turn round to the right".
            double dx = off < 1.0E-4 ? (ahead < 0 ? 1.0 : 0.0) : right / off;
            double dy = off < 1.0E-4 ? 0.0 : -up / off;
            mark(g, (int) Math.round(g.guiWidth() / 2.0 + dx * out), (int) Math.round(g.guiHeight() / 2.0 + dy * out), m);
        }
    }

    private static double dot(Vec3 a, Vector3fc b) {
        return a.x * b.x() + a.y * b.y() + a.z * b.z();
    }

    /** A diamond with a dark rim: big and solid within a quarter of the range, small and faint beyond half of it. */
    private static void mark(GuiGraphicsExtractor g, int x, int y, Mark m) {
        double near = m.distance() / m.range();
        int size = near <= 0.25 ? 4 : near <= 0.5 ? 3 : 2;
        int alpha = near <= 0.25 ? 0xFF : near <= 0.5 ? 0xD0 : 0x90;
        diamond(g, x, y, size + 1, alpha << 24 | RIM);
        diamond(g, x, y, size, alpha << 24 | m.colour());
    }

    private static void diamond(GuiGraphicsExtractor g, int x, int y, int size, int colour) {
        for (int row = -size; row <= size; row++) {
            int half = size - Math.abs(row);
            g.fill(x - half, y + row, x + half + 1, y + row + 1, colour);
        }
    }
}
