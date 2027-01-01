package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Ctx;
import com.itmecasey.arceffects.core.V;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * The light an effect throws on the blocks around it, the way Tech Lights does it: every exposed face in range gets an
 * additive quad in the light's color, brighter the closer it is and the more it faces the light. It changes nothing about
 * the world's real light levels. Which faces and how much is worked out once and kept until the light moves.
 */
public final class Glow {
    private record Lit(V[] corners, double[] alpha) {
    }

    private static final java.util.concurrent.atomic.AtomicInteger WORLD_VERSION = new java.util.concurrent.atomic.AtomicInteger();

    public static void invalidate() {
        WORLD_VERSION.incrementAndGet();
    }

    private final List<Lit> faces = new ArrayList<>();
    private long builtAt = Long.MIN_VALUE;
    private long builtKey;
    private int builtVersion = -1;

    void draw(Canvas g, ClientLevel level, Ctx c, long tick, double share) {
        double power = strength(c) * share;
        if (power < 0.01) {
            return;
        }
        List<V> sources = sources(c);
        long key = 1;
        for (V s : sources) {
            key = key * 31 + BlockPos.containing(s.x() * 2, s.y() * 2, s.z() * 2).asLong();
        }
        int version = WORLD_VERSION.get();
        if (key != builtKey || version != builtVersion || tick - builtAt > 20 || tick < builtAt) {
            builtKey = key;
            builtVersion = version;
            builtAt = tick;
            build(level, sources, Math.min(16, c.spec().light()));
        }
        int color = c.color();
        for (Lit f : faces) {
            V[] k = f.corners;
            // standing in for several lights can take a face past full, so it is drawn in as many layers as that needs
            double most = Math.max(Math.max(f.alpha[0], f.alpha[1]), Math.max(f.alpha[2], f.alpha[3])) * power;
            int layers = Math.max(1, (int) Math.ceil(most));
            if (most < 1.0 / 255) {
                continue;
            }
            double each = power / layers;
            for (int n = 0; n < layers; n++) {
                g.face(k[0], k[1], k[2], k[3], color, f.alpha[0] * each, f.alpha[1] * each, f.alpha[2] * each, f.alpha[3] * each);
            }
        }
    }

    private static double strength(Ctx c) {
        double f = c.fade();
        return switch (c.spec().effect()) {
            case "flame" -> f * (0.88 + 0.12 * Math.sin(c.time() * 0.37) * Math.sin(c.time() * 0.13 + 1));
            case "explosion", "water_explosion" -> f * Math.pow(1 - c.progress(), 1.6);
            case "lightning_strike" -> f * (c.time() < 7 ? 0.15 : Math.exp(-(c.time() - 7) / 7));
            default -> f;
        };
    }

    private static List<V> sources(Ctx c) {
        String effect = c.spec().effect();
        float r = c.spec().radius();
        return switch (effect) {
            case "beam", "bullet", "pulse" -> List.of(c.a(), c.a().lerp(c.b(), 0.5), c.b());
            case "flame" -> List.of(c.a().add(0, r * 0.6 + 0.15, 0));
            case "explosion", "water_explosion" -> List.of(c.a().add(0, r * 0.7, 0));
            case "lightning_strike" -> List.of(c.a().add(0, 2, 0));
            case "crackle", "outline_arcs", "outline_storm", "outline_scan", "outline_pulse", "outline_glitch",
                    "orbit", "dissolve", "materialize" -> List.of(c.a().lerp(c.b(), 0.5).add(0, 0.7, 0));
            default -> List.of(c.a().add(0, 0.8, 0));
        };
    }

    private void build(ClientLevel level, List<V> sources, double radius) {
        faces.clear();
        int range = (int) Math.ceil(radius);
        double minX = 1e9, minY = 1e9, minZ = 1e9, maxX = -1e9, maxY = -1e9, maxZ = -1e9;
        for (V s : sources) {
            minX = Math.min(minX, s.x());
            minY = Math.min(minY, s.y());
            minZ = Math.min(minZ, s.z());
            maxX = Math.max(maxX, s.x());
            maxY = Math.max(maxY, s.y());
            maxZ = Math.max(maxZ, s.z());
        }
        long volume = (long) (maxX - minX + 2 * range + 1) * (long) (maxY - minY + 2 * range + 1) * (long) (maxZ - minZ + 2 * range + 1);
        if (volume > 120_000) {
            return;
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(), next = new BlockPos.MutableBlockPos();
        for (int x = (int) Math.floor(minX) - range; x <= maxX + range; x++) {
            for (int y = (int) Math.floor(minY) - range; y <= maxY + range; y++) {
                for (int z = (int) Math.floor(minZ) - range; z <= maxZ + range; z++) {
                    pos.set(x, y, z);
                    if (DissolveRender.isBlockHidden(pos) || !level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                        continue;
                    }
                    for (Direction face : Direction.values()) {
                        next.setWithOffset(pos, face);
                        if (!DissolveRender.isBlockHidden(next) && level.getBlockState(next).isCollisionShapeFullBlock(level, next)) {
                            continue;
                        }
                        V[] corners = corners(x, y, z, face);
                        double[] alpha = new double[4];
                        double most = 0;
                        for (int i = 0; i < 4; i++) {
                            for (V s : sources) {
                                alpha[i] = Math.max(alpha[i], at(corners[i], face, s, radius));
                            }
                            most = Math.max(most, alpha[i]);
                        }
                        if (most > 0.015) {
                            faces.add(new Lit(corners, alpha));
                        }
                    }
                }
            }
        }
    }

    private static double at(V p, Direction face, V light, double radius) {
        V to = light.sub(p);
        double dist = to.len();
        if (dist >= radius) {
            return 0;
        }
        double near = 1 - dist / radius;
        double facing = dist < 0.001 ? 1 : (to.x() * face.getStepX() + to.y() * face.getStepY() + to.z() * face.getStepZ()) / dist;
        if (facing <= 0) {
            return 0;
        }
        return 0.5 * (0.35 * near + 0.65 * near * near) * (0.35 + 0.65 * facing);
    }

    private static V[] corners(int x, int y, int z, Direction face) {
        double e = 0.004, a = x, b = y, c = z, A = x + 1, B = y + 1, C = z + 1;
        return switch (face) {
            case UP -> new V[] {new V(a, B + e, c), new V(a, B + e, C), new V(A, B + e, C), new V(A, B + e, c)};
            case DOWN -> new V[] {new V(a, b - e, C), new V(a, b - e, c), new V(A, b - e, c), new V(A, b - e, C)};
            case NORTH -> new V[] {new V(A, B, c - e), new V(A, b, c - e), new V(a, b, c - e), new V(a, B, c - e)};
            case SOUTH -> new V[] {new V(a, B, C + e), new V(a, b, C + e), new V(A, b, C + e), new V(A, B, C + e)};
            case WEST -> new V[] {new V(a - e, B, c), new V(a - e, b, c), new V(a - e, b, C), new V(a - e, B, C)};
            case EAST -> new V[] {new V(A + e, B, C), new V(A + e, b, C), new V(A + e, b, c), new V(A + e, B, c)};
        };
    }
}
