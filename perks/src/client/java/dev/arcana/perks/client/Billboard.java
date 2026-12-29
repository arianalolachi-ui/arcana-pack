package dev.arcana.perks.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Vector3f;

/** A flat picture in the world, turned to the camera and lit in the dark. */
final class Billboard {

    private static final int FULL_BRIGHT = 0xF000F0;
    /** Corners as (x, y), counter-clockwise from the bottom left as the camera sees them. */
    private static final float[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};

    private Billboard() {
    }

    /**
     * @param lift how far its middle is above the entity's feet, in blocks
     * @param half half its width and height
     */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, RenderType type,
                       float lift, float half) {
        poseStack.pushPose();
        poseStack.translate(0.0F, lift, 0.0F);
        poseStack.rotate(camera.orientation);
        collector.submitCustomGeometry(poseStack, type, (pose, vertices) -> quad(pose, vertices, half));
        poseStack.popPose();
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vertices, float half) {
        Vector3f p = new Vector3f();
        for (float[] c : CORNERS) {
            pose.pose().transformPosition(c[0] * half, c[1] * half, 0.0F, p);
            // Normal straight up: the same light from every side, like particles.
            vertices.addVertex(p.x, p.y, p.z, 0xFFFFFFFF, (c[0] + 1) / 2, (1 - c[1]) / 2, OverlayTexture.NO_OVERLAY,
                    FULL_BRIGHT, 0.0F, 1.0F, 0.0F);
        }
    }
}
