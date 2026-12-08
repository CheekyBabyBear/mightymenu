package dev.nexus.client.render;


import dev.nexus.client.compat.Client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * 1.20.4 and older: vertex/normal take the pose and normal matrices, not the pose.
 * 1.20.6 and older: the builder-style vertex API (vertex/color/normal/endVertex).
 * 1.21.8 and older: Fabric names the context package rendering.v1 and the pose stack matrixStack().
 * 1.21.10 and older: per-vertex line width does not exist yet (lines use the default width),
 * the lines render type lives on RenderType and the camera look vector is getLookVector.
 * Minimal world-space line drawing, used by Storage ESP,
 * Tracers, Block Search, waypoints, hitboxes, light overlay and Baritone path display.
 * Coordinates are world coordinates; the camera offset is applied here.
 */
public final class WorldRender {
    private WorldRender() {}

    public static Vec3 camera() { return Client.camera().getPosition(); }

    public static VertexConsumer lines(WorldRenderContext ctx) { return ctx.consumers().getBuffer(RenderType.lines()); }

    public static void line(WorldRenderContext ctx, VertexConsumer buf, double x1, double y1, double z1, double x2, double y2, double z2, int argb, float width) {
        Vec3 c = camera();
        PoseStack.Pose pose = ctx.matrixStack().last();
        float ax = (float) (x1 - c.x), ay = (float) (y1 - c.y), az = (float) (z1 - c.z);
        float bx = (float) (x2 - c.x), by = (float) (y2 - c.y), bz = (float) (z2 - c.z);
        Vector3f n = new Vector3f(bx - ax, by - ay, bz - az);
        if (n.lengthSquared() < 1e-8f) return;
        n.normalize();
        buf.vertex(pose.pose(), ax, ay, az).color(argb).normal(pose.normal(), n.x(), n.y(), n.z()).endVertex();
        buf.vertex(pose.pose(), bx, by, bz).color(argb).normal(pose.normal(), n.x(), n.y(), n.z()).endVertex();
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
        var cam = Client.camera();
        org.joml.Vector3fc f = cam.getLookVector();
        return cam.getPosition().add(f.x() * 0.5, f.y() * 0.5, f.z() * 0.5);
    }

    /** Small flat X marker on top of a block (light overlay, path nodes). */
    public static void cross(WorldRenderContext ctx, VertexConsumer buf, double x, double y, double z, double r, int argb, float width) {
        line(ctx, buf, x - r, y, z - r, x + r, y, z + r, argb, width);
        line(ctx, buf, x - r, y, z + r, x + r, y, z - r, argb, width);
    }
}
