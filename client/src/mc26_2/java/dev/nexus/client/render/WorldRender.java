package dev.nexus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * 26.2 version of the world-space line helpers. 26.2 renders the level from collected
 * submits, so {@link #lines} returns a batch that records segments (camera-relative) and
 * submits them as one custom-geometry draw; the call sites are the same as on 1.21.11.
 */
public final class WorldRender {
    private WorldRender() {}

    /** Line segments recorded for one submit. */
    public static final class Batch {
        private final List<float[]> segments = new ArrayList<>();
        private void replay(PoseStack.Pose pose, VertexConsumer buf) {
            for (float[] s : segments) {
                Vector3f n = new Vector3f(s[3] - s[0], s[4] - s[1], s[5] - s[2]).normalize();
                int argb = Float.floatToRawIntBits(s[6]);
                buf.addVertex(pose, s[0], s[1], s[2]).setColor(argb).setNormal(pose, n).setLineWidth(s[7]);
                buf.addVertex(pose, s[3], s[4], s[5]).setColor(argb).setNormal(pose, n).setLineWidth(s[7]);
            }
        }
    }

    public static Vec3 camera() { return Minecraft.getInstance().gameRenderer.mainCamera().position(); }

    public static Batch lines(LevelRenderContext ctx) {
        Batch b = new Batch();
        ctx.submitNodeCollector().submitCustomGeometry(ctx.poseStack(), RenderTypes.lines(), b::replay);
        return b;
    }

    public static void line(LevelRenderContext ctx, Batch buf, double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
        Vec3 c = camera();
        float ax = (float) (x1 - c.x), ay = (float) (y1 - c.y), az = (float) (z1 - c.z);
        float bx = (float) (x2 - c.x), by = (float) (y2 - c.y), bz = (float) (z2 - c.z);
        float dx = bx - ax, dy = by - ay, dz = bz - az;
        if (dx * dx + dy * dy + dz * dz < 1e-8f) return;
        buf.segments.add(new float[] {ax, ay, az, bx, by, bz, Float.intBitsToFloat(argb), width});
    }

    public static void box(LevelRenderContext ctx, Batch buf, AABB b, int argb, float width) {
        double x1 = b.minX, y1 = b.minY, z1 = b.minZ, x2 = b.maxX, y2 = b.maxY, z2 = b.maxZ;
        line(ctx, buf, x1, y1, z1, x2, y1, z1, argb, width);
        line(ctx, buf, x2, y1, z1, x2, y1, z2, argb, width);
        line(ctx, buf, x2, y1, z2, x1, y1, z2, argb, width);
        line(ctx, buf, x1, y1, z2, x1, y1, z1, argb, width);
        line(ctx, buf, x1, y2, z1, x2, y2, z1, argb, width);
        line(ctx, buf, x2, y2, z1, x2, y2, z2, argb, width);
        line(ctx, buf, x2, y2, z2, x1, y2, z2, argb, width);
        line(ctx, buf, x1, y2, z2, x1, y2, z1, argb, width);
        line(ctx, buf, x1, y1, z1, x1, y2, z1, argb, width);
        line(ctx, buf, x2, y1, z1, x2, y2, z1, argb, width);
        line(ctx, buf, x2, y1, z2, x2, y2, z2, argb, width);
        line(ctx, buf, x1, y1, z2, x1, y2, z2, argb, width);
    }

    public static void block(LevelRenderContext ctx, Batch buf, BlockPos p, int argb, float width) {
        box(ctx, buf, new AABB(p).inflate(0.002), argb, width);
    }

    public static Vec3 tracerOrigin() {
        var cam = Minecraft.getInstance().gameRenderer.mainCamera();
        org.joml.Vector3fc f = cam.forwardVector();
        return cam.position().add(f.x() * 0.5, f.y() * 0.5, f.z() * 0.5);
    }

    public static void cross(LevelRenderContext ctx, Batch buf, double x, double y, double z, double r, int argb, float width) {
        line(ctx, buf, x - r, y, z - r, x + r, y, z + r, argb, width);
        line(ctx, buf, x - r, y, z + r, x + r, y, z - r, argb, width);
    }
}
