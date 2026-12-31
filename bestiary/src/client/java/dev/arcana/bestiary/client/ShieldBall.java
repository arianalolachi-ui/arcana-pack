package dev.arcana.bestiary.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** A shield: a ball of light in facets, each of which flickers by itself. */
final class ShieldBall {

    private static final int ROUND = 20;
    private static final int UP = 10;

    private ShieldBall() {
    }

    /** @param height of its middle above the feet; {@code light} how bright it is, 1 for the Deepwright's */
    static void submit(PoseStack pose, SubmitNodeCollector nodes, float height, double radius, float time,
                       float red, float green, float blue, float light) {
        pose.pushPose();
        pose.translate(0.0f, height, 0.0f);
        nodes.submitCustomGeometry(pose, RenderTypes.lightning(), (at, buffer) -> {
            for (int i = 0; i < UP; i++) {
                for (int j = 0; j < ROUND; j++) {
                    float alpha = light * (0.13f + 0.09f * (float) Math.sin(time * 0.25 + i * 2.7 + j * 1.9));
                    for (int c = 0; c < 4; c++) {
                        corner(at, buffer, i + (c == 1 || c == 2 ? 1 : 0), j + (c >= 2 ? 1 : 0), radius, red, green, blue, alpha);
                    }
                }
            }
        });
        pose.popPose();
    }

    private static void corner(PoseStack.Pose at, VertexConsumer buffer, int i, int j, double r, float red, float green, float blue, float alpha) {
        double lat = Math.PI * i / UP;
        double lon = Math.PI * 2 * j / ROUND;
        buffer.addVertex(at.pose(), (float) (Math.sin(lat) * Math.cos(lon) * r), (float) (Math.cos(lat) * r),
                (float) (Math.sin(lat) * Math.sin(lon) * r)).setColor(red, green, blue, alpha);
    }
}
