package com.sporeadds.sporeaddsmod.client.renderer.tentacle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the abyssal tentacles the way Spore builds its creatures: a knotted square tube with suckers, fins, mutated
 * lumps, coral tufts and glowing pores. Positions are blocks, relative to the pose it is given.
 */
public final class TentacleMesh {

    public static final ResourceLocation TEXTURE =
            new ResourceLocation("sporeadd", "textures/entity/abyssal_tentacle.png");

    /** A part of the 64x64 atlas, in texels. */
    public record Region(int x, int y, int w, int h) {
    }

    public static final Region SKIN = new Region(0, 0, 32, 32);
    public static final Region BELLY = new Region(32, 0, 32, 16);
    public static final Region BONE = new Region(32, 16, 16, 16);
    public static final Region SAC = new Region(48, 16, 16, 16);
    public static final Region SUCKER = new Region(0, 32, 8, 8);
    public static final Region FIN = new Region(8, 32, 16, 16);
    public static final Region GLOW = new Region(24, 32, 4, 4);
    public static final Region TUFT = new Region(32, 32, 16, 16);

    private static final float ATLAS = 64.0F;

    /** One cross-section of a tube. The belly carries the suckers, the crest the fins and most growths. */
    public static final class Node {
        public final Vector3f pos;
        public final Vector3f tangent = new Vector3f();
        public final Vector3f belly = new Vector3f();
        public final Vector3f side = new Vector3f();
        public final Vector3f crest = new Vector3f();
        public float half = 0.1F;
        /** No growths here (parts right next to the camera). */
        public boolean bare;
        public float arc;

        public Node(Vector3f pos) {
            this.pos = pos;
        }
    }

    private final PoseStack.Pose pose;
    private final VertexConsumer consumer;
    private final int light;
    private final int overlay;

    public TentacleMesh(PoseStack poseStack, VertexConsumer consumer, int light, int overlay) {
        this.pose = poseStack.last();
        this.consumer = consumer;
        this.light = light;
        this.overlay = overlay;
    }

    // ---------------------------------------------------------------- paths

    /** Points every {@code step} blocks along a dense line, from its first point to its last. */
    public static List<Vector3f> resample(List<Vector3f> dense, float step) {
        List<Vector3f> out = new ArrayList<>();
        out.add(new Vector3f(dense.get(0)));
        float carried = 0.0F;
        for (int i = 1; i < dense.size(); i++) {
            Vector3f a = dense.get(i - 1);
            Vector3f b = dense.get(i);
            float length = a.distance(b);
            if (length < 1.0E-5F) {
                continue;
            }
            float along = step - carried;
            while (along <= length) {
                out.add(new Vector3f(a).lerp(b, along / length));
                along += step;
            }
            carried = length - (along - step);
        }
        Vector3f end = dense.get(dense.size() - 1);
        if (out.size() < 2 || out.get(out.size() - 1).distance(end) > step * 0.35F) {
            out.add(new Vector3f(end));
        } else {
            out.get(out.size() - 1).set(end);
        }
        return out;
    }

    public static float length(List<Vector3f> line) {
        float total = 0.0F;
        for (int i = 1; i < line.size(); i++) {
            total += line.get(i).distance(line.get(i - 1));
        }
        return total;
    }

    /** Nodes along the points, their frames parallel-transported from {@code firstBelly} so the tube never twists. */
    public static List<Node> nodes(List<Vector3f> points, Vector3f firstBelly) {
        List<Node> nodes = new ArrayList<>(points.size());
        Vector3f belly = new Vector3f(firstBelly);
        float arc = 0.0F;
        for (int i = 0; i < points.size(); i++) {
            Node node = new Node(points.get(i));
            if (i > 0) {
                arc += points.get(i).distance(points.get(i - 1));
            }
            node.arc = arc;
            node.tangent.set(points.get(Math.min(points.size() - 1, i + 1))).sub(points.get(Math.max(0, i - 1)));
            if (node.tangent.lengthSquared() < 1.0E-8F) {
                node.tangent.set(0.0F, 0.0F, 1.0F);
            }
            node.tangent.normalize();
            orient(node, belly);
            belly.set(node.belly);
            nodes.add(node);
        }
        return nodes;
    }

    /** Squares the frame to the tangent with the belly as close to {@code wanted} as it can, crest opposite. */
    public static void orient(Node node, Vector3f wanted) {
        Vector3f t = node.tangent;
        Vector3f belly = new Vector3f(wanted).fma(-wanted.dot(t), t);
        if (belly.lengthSquared() < 1.0E-6F) {
            belly.set(Math.abs(t.y) < 0.9F ? 0.0F : 1.0F, Math.abs(t.y) < 0.9F ? 1.0F : 0.0F, 0.0F);
            belly.fma(-belly.dot(t), t);
        }
        node.belly.set(belly.normalize());
        node.side.set(t).cross(node.belly).normalize();
        node.crest.set(node.belly).negate();
    }

    // ---------------------------------------------------------------- geometry

    /** The body: one quad per side between each pair of nodes, so neighbours share edges (no gaps, no flicker). */
    public void tube(List<Node> nodes, Region skin, Region belly, float texelsPerBlock, int seed) {
        for (int i = 0; i + 1 < nodes.size(); i++) {
            Node a = nodes.get(i);
            Node b = nodes.get(i + 1);
            Vector3f[] ra = ring(a);
            Vector3f[] rb = ring(b);
            for (int face = 0; face < 4; face++) {
                Region region = face == 0 ? belly : skin;
                int next = (face + 1) % 4;
                float du = Mth.clamp(Math.round(2.0F * Math.max(a.half, b.half) * texelsPerBlock), 1, region.w());
                float dv = Mth.clamp((b.arc - a.arc) * texelsPerBlock, 1.0F, region.h());
                float u0 = wrap(seed + face * 11, du, region.w());
                float v0 = wrap(a.arc * texelsPerBlock, dv, region.h());
                Vector3f normal = faceNormal(a, b, face);
                quad(ra[face], ra[next], rb[next], rb[face], region, u0, v0, u0 + du, v0 + dv, normal, this.light);
            }
        }
    }

    /** Closes one end of a tube. */
    public void cap(Node node, boolean end, Region region, float texelsPerBlock) {
        Vector3f[] r = ring(node);
        float size = Mth.clamp(Math.round(2.0F * node.half * texelsPerBlock), 1, region.w());
        Vector3f normal = new Vector3f(node.tangent).mul(end ? 1.0F : -1.0F);
        quad(r[0], r[1], r[2], r[3], region, 0, 0, size, size, normal, this.light);
    }

    /** A box turned any way (x, y, z are its unit axes), lit like the rest of the tentacle. */
    public void cube(Vector3f centre, Vector3f x, Vector3f y, Vector3f z, float hx, float hy, float hz,
                     Region region, float texelsPerBlock, int seed) {
        cube(centre, x, y, z, hx, hy, hz, region, texelsPerBlock, seed, this.light);
    }

    public void cube(Vector3f centre, Vector3f x, Vector3f y, Vector3f z, float hx, float hy, float hz,
                     Region region, float texelsPerBlock, int seed, int faceLight) {
        Vector3f[] c = new Vector3f[8];
        for (int k = 0; k < 8; k++) {
            c[k] = new Vector3f(centre)
                    .fma((k & 1) == 0 ? -hx : hx, x)
                    .fma((k & 2) == 0 ? -hy : hy, y)
                    .fma((k & 4) == 0 ? -hz : hz, z);
        }
        int[][] faces = {{1, 5, 7, 3}, {4, 0, 2, 6}, {2, 3, 7, 6}, {0, 1, 5, 4}, {5, 4, 6, 7}, {0, 1, 3, 2}};
        Vector3f[] normals = {x, new Vector3f(x).negate(), y, new Vector3f(y).negate(), z, new Vector3f(z).negate()};
        float[][] sizes = {{hz, hy}, {hz, hy}, {hx, hz}, {hx, hz}, {hx, hy}, {hx, hy}};
        for (int f = 0; f < 6; f++) {
            float du = Mth.clamp(Math.round(2.0F * sizes[f][0] * texelsPerBlock), 2, region.w());
            float dv = Mth.clamp(Math.round(2.0F * sizes[f][1] * texelsPerBlock), 2, region.h());
            float u0 = wrap(seed * 3 + f * 5, du, region.w());
            float v0 = wrap(seed * 7 + f * 3, dv, region.h());
            int[] q = faces[f];
            quad(c[q[0]], c[q[1]], c[q[2]], c[q[3]], region, u0, v0, u0 + du, v0 + dv, normals[f], faceLight);
        }
    }

    /** A flat cut-out: halfU/halfV are half its sides, v growing along halfV. One face only, so it never flickers. */
    public void card(Vector3f centre, Vector3f halfU, Vector3f halfV, Vector3f normal, Region region, int faceLight) {
        Vector3f a = new Vector3f(centre).sub(halfU).sub(halfV);
        Vector3f b = new Vector3f(centre).add(halfU).sub(halfV);
        Vector3f c = new Vector3f(centre).add(halfU).add(halfV);
        Vector3f d = new Vector3f(centre).sub(halfU).add(halfV);
        quad(a, b, c, d, region, 0, 0, region.w(), region.h(), normal, faceLight);
    }

    /**
     * Suckers on the belly, fins along the crest, mutated lumps, glowing pores and coral tufts. Keyed on each node's
     * place counted from the root (nodes are evenly spaced), so they stay put while the tentacle moves.
     */
    public void growths(List<Node> nodes, float texelsPerBlock, int seed) {
        for (int i = 1; i < nodes.size() - 1; i++) {
            Node n = nodes.get(i);
            if (n.bare) {
                continue;
            }
            float h = n.half;

            // Suckers, in two staggered rows.
            float row = (i % 2 == 0 ? 0.4F : -0.4F) * h;
            Vector3f sucker = new Vector3f(n.pos).fma(h + 0.006F, n.belly).fma(row, n.side);
            float ring = h * 0.55F;
            card(sucker, scaled(n.side, ring), scaled(n.tangent, ring), n.belly, SUCKER, this.light);

            // A ragged fin along the crest, every other node.
            if (i % 2 == 0 && i < nodes.size() - 3) {
                float height = h * (1.2F + 0.8F * random(seed, i, 1));
                Vector3f fin = new Vector3f(n.pos).fma(h + height * 0.5F - 0.01F, n.crest).fma(-h * 0.3F, n.tangent);
                card(fin, scaled(n.tangent, h * 1.2F), scaled(n.crest, -height * 0.5F), n.side, FIN, this.light);
            }

            // Mutated lumps: some flesh, some purple sacs, each tilted its own way.
            if (random(seed, i, 2) < 0.34F) {
                Vector3f out = turned(n.crest, n.tangent, (random(seed, i, 3) - 0.5F) * Mth.PI * 1.3F);
                float size = h * (0.42F + 0.36F * random(seed, i, 4));
                Vector3f x = turned(n.tangent, out, (random(seed, i, 5) - 0.5F) * Mth.HALF_PI);
                Vector3f y = turned(out, x, (random(seed, i, 6) - 0.5F) * 0.8F);
                Vector3f z = new Vector3f(x).cross(y).normalize();
                Region region = random(seed, i, 7) < 0.4F ? SAC : SKIN;
                cube(new Vector3f(n.pos).fma(h + size * 0.3F, out), x, y, z, size, size * 0.85F, size,
                        region, texelsPerBlock, seed + i);
            }

            // Glowing pores on the flanks, always lit like the armor's.
            if (random(seed, i, 8) < 0.22F) {
                float turn = (random(seed, i, 9) < 0.5F ? 1.0F : -1.0F) * Mth.HALF_PI * (0.75F + 0.35F * random(seed, i, 10));
                Vector3f out = turned(n.crest, n.tangent, turn);
                float size = h * 0.2F;
                Vector3f y = new Vector3f(n.tangent).cross(out).normalize();
                cube(new Vector3f(n.pos).fma(h + size * 0.2F, out), out, y, n.tangent, size * 0.6F, size, size,
                        GLOW, texelsPerBlock, i, LightTexture.FULL_BRIGHT);
            }

            // Coral tufts, two crossed cut-outs.
            if (random(seed, i, 11) < 0.09F) {
                Vector3f out = turned(n.crest, n.tangent, (random(seed, i, 12) - 0.5F) * 1.6F);
                float size = h * 1.7F;
                Vector3f at = new Vector3f(n.pos).fma(h + size * 0.45F, out);
                Vector3f across = new Vector3f(n.tangent).cross(out).normalize();
                card(at, scaled(n.tangent, size * 0.5F), scaled(out, -size * 0.5F), across, TUFT, this.light);
                card(at, scaled(across, size * 0.5F), scaled(out, -size * 0.5F), n.tangent, TUFT, this.light);
            }
        }
    }

    private static Vector3f[] ring(Node n) {
        float h = n.half;
        return new Vector3f[]{
                new Vector3f(n.pos).fma(h, n.belly).fma(h, n.side),
                new Vector3f(n.pos).fma(h, n.belly).fma(-h, n.side),
                new Vector3f(n.pos).fma(-h, n.belly).fma(-h, n.side),
                new Vector3f(n.pos).fma(-h, n.belly).fma(h, n.side)
        };
    }

    /** Face 0 is the belly, then one flank, the back and the other flank. */
    private static Vector3f faceNormal(Node a, Node b, int face) {
        Vector3f axis = face % 2 == 0 ? new Vector3f(a.belly).add(b.belly) : new Vector3f(a.side).add(b.side);
        axis.normalize();
        return face == 0 || face == 3 ? axis : axis.negate();
    }

    private void quad(Vector3f a, Vector3f b, Vector3f c, Vector3f d, Region region, float u0, float v0, float u1, float v1,
                      Vector3f normal, int faceLight) {
        vertex(a, region, u0, v0, normal, faceLight);
        vertex(b, region, u1, v0, normal, faceLight);
        vertex(c, region, u1, v1, normal, faceLight);
        vertex(d, region, u0, v1, normal, faceLight);
    }

    private void vertex(Vector3f p, Region region, float u, float v, Vector3f n, int faceLight) {
        this.consumer.vertex(this.pose.pose(), p.x, p.y, p.z)
                .color(255, 255, 255, 255)
                .uv((region.x() + u) / ATLAS, (region.y() + v) / ATLAS)
                .overlayCoords(this.overlay)
                .uv2(faceLight)
                .normal(this.pose.normal(), n.x, n.y, n.z)
                .endVertex();
    }

    /** Where a window of {@code size} texels starts inside a region {@code room} texels wide. */
    private static float wrap(float at, float size, float room) {
        float free = room - size;
        return free < 1.0F ? 0.0F : (float) Math.floor(((at % free) + free) % free);
    }

    public static Vector3f scaled(Vector3f v, float s) {
        return new Vector3f(v).mul(s);
    }

    public static Vector3f turned(Vector3f v, Vector3f axis, float angle) {
        return new Vector3f(v).rotateAxis(angle, axis.x, axis.y, axis.z);
    }

    /** A stable value in [0, 1) for this tentacle, node and use. */
    public static float random(int seed, int index, int use) {
        int h = seed * 0x1F1F1F1F ^ index * 0x27D4EB2D ^ use * 0x165667B1;
        h ^= h >>> 15;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return (h >>> 8) / (float) (1 << 24);
    }
}
