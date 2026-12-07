package dev.nexus.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Minimal world-space line drawing on top of 1.21.11's render pipeline, used by Storage ESP,
 * Tracers, Block Search, waypoints, hitboxes, light overlay and Baritone path display.
 * Coordinates are world coordinates; the camera offset is applied here.
 */
public final class WorldRender {
    private WorldRender() {}

    public static Vec3 camera() { return Minecraft.getInstance().gameRenderer.getMainCamera().position(); }

    public static VertexConsumer lines(WorldRenderContext ctx) { return ctx.consumers().getBuffer(RenderTypes.lines()); }

    public static void line(WorldRenderContext ctx, VertexConsumer buf, double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
        Vec3 c = camera();
        PoseStack.Pose pose = ctx.matrices().last();
        float ax = (float) (x1 - c.x), ay = (float) (y1 - c.y), az = (float) (z1 - c.z);
        float bx = (float) (x2 - c.x), by = (float) (y2 - c.y), bz = (float) (z2 - c.z);
        Vector3f n = new Vector3f(bx - ax, by - ay, bz - az);
        if (n.lengthSquared() < 1e-8f) return;
        n.normalize();
        buf.addVertex(pose, ax, ay, az).setColor(argb).setNormal(pose, n).setLineWidth(width);
        buf.addVertex(pose, bx, by, bz).setColor(argb).setNormal(pose, n).setLineWidth(width);
    }

    public static void box(WorldRenderContext ctx, VertexConsumer buf, AABB b, int argb, float width) {
        double x1 = b.minX, y1 = b.minY, z1 = b.minZ, x2 = b.maxX, y2 = b.maxY, z2 = b.maxZ;
        // bottom
        line(ctx, buf, x1, y1, z1, x2, y1, z1, argb, width);
        line(ctx, buf, x2, y1, z1, x2, y1, z2, argb, width);
        line(ctx, buf, x2, y1, z2, x1, y1, z2, argb, width);
        line(ctx, buf, x1, y1, z2, x1, y1, z1, argb, width);
        // top
        line(ctx, buf, x1, y2, z1, x2, y2, z1, argb, width);
        line(ctx, buf, x2, y2, z1, x2, y2, z2, argb, width);
        line(ctx, buf, x2, y2, z2, x1, y2, z2, argb, width);
        line(ctx, buf, x1, y2, z2, x1, y2, z1, argb, width);
        // pillars
        line(ctx, buf, x1, y1, z1, x1, y2, z1, argb, width);
        line(ctx, buf, x2, y1, z1, x2, y2, z1, argb, width);
        line(ctx, buf, x2, y1, z2, x2, y2, z2, argb, width);
        line(ctx, buf, x1, y1, z2, x1, y2, z2, argb, width);
    }

    public static void block(WorldRenderContext ctx, VertexConsumer buf, BlockPos p, int argb, float width) {
        box(ctx, buf, new AABB(p).inflate(0.002), argb, width);
    }

    /** Start point for tracers: slightly in front of the camera along the view direction. */
    public static Vec3 tracerOrigin() {
        var cam = Minecraft.getInstance().gameRenderer.getMainCamera();
        org.joml.Vector3fc f = cam.forwardVector();
        return cam.position().add(f.x() * 0.5, f.y() * 0.5, f.z() * 0.5);
    }

    /** Small flat X marker on top of a block (light overlay, path nodes). */
    public static void cross(WorldRenderContext ctx, VertexConsumer buf, double x, double y, double z, double r, int argb, float width) {
        line(ctx, buf, x - r, y, z - r, x + r, y, z + r, argb, width);
        line(ctx, buf, x - r, y, z + r, x + r, y, z - r, argb, width);
    }
}
