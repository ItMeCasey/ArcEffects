package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.ResourceIds;
import com.itmecasey.arceffects.core.Canvas;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

/**
 * Draws a frame's soft quads with Arc Effects' own shader: packs them into one vertex buffer per kind and draws each in one
 * call. With a shader pack on, the drawing waits until the pack has finished with the level.
 */
public final class SoftRenderer {
    /** The entity vertex format: position, color, two floats of shape position, two packed ints, and a normal nothing reads. */
    private static final int STRIDE = 36, KINDS = 4;
    private static final int SKY = 0, SHADE = 1, GLOW = 2, OCCLUDER = 3;

    private static boolean tried;
    private static ShaderInstance soft, soften;
    // this version's vertex buffers only take what a BufferBuilder made, so the packed bytes get buffers of their own
    private static final int[] ARRAYS = new int[KINDS], BUFFERS = new int[KINDS];
    private static final ByteBuffer[] STAGING = new ByteBuffer[KINDS];
    private static final int[] COUNTS = new int[KINDS];
    private static RenderType[] types;

    private static boolean pending;
    private static final Matrix4f modelView = new Matrix4f(), projection = new Matrix4f();
    private static float fogStart, fogEnd;
    private static com.mojang.blaze3d.shaders.FogShape fogShape;
    private static int colorOnly = -1;

    private SoftRenderer() {
    }

    /** Loads one of Arc Effects' core shaders. The game looks for those under its own namespace, so the lookup is redirected. */
    @SuppressWarnings("deprecation") // Forge has its own constructor; Fabric does not, and this class is shared
    static ShaderInstance load(String name, VertexFormat format) throws IOException {
        ResourceManager resources = Minecraft.getInstance().getResourceManager();
        ResourceProvider ours = location -> resources.getResource(location.getPath().startsWith("shaders/core/arceffects_")
                ? ResourceIds.of("arceffects", location.getPath()) : location);
        return new ShaderInstance(ours, name, format);
    }

    /** Whether the shader is there to draw with. If it will not load, effects stay on the older renderer. */
    static boolean ready() {
        if (!tried) {
            tried = true;
            try {
                soft = load("arceffects_soft", DefaultVertexFormat.NEW_ENTITY);
                soften = load("arceffects_soft_pack", DefaultVertexFormat.NEW_ENTITY);
            } catch (IOException | RuntimeException e) {
                soft = null;
                org.slf4j.LoggerFactory.getLogger("Arc Effects").error("Could not load the effect shader, drawing effects without it", e);
            }
        }
        return soft != null && soften != null;
    }

    private static Canvas.Buffer of(Canvas canvas, int kind) {
        return kind == SKY ? canvas.sky : kind == SHADE ? canvas.shade : kind == GLOW ? canvas.glow : canvas.occluder;
    }

    private static void encode(Canvas.Buffer buffer, int from, int to, ByteBuffer out, int at) {
        float[] d = buffer.data(), uv = buffer.uv();
        int[] colors = buffer.colors(), extra = buffer.extra();
        for (int n = from; n < to; n++, at += STRIDE) {
            out.putFloat(at, d[n * 3]).putFloat(at + 4, d[n * 3 + 1]).putFloat(at + 8, d[n * 3 + 2]);
            int c = colors[n];
            out.putInt(at + 12, c & 0xFF00FF00 | (c >> 16 & 0xFF) | (c & 0xFF) << 16);
            out.putFloat(at + 16, uv[n * 2]).putFloat(at + 20, uv[n * 2 + 1]);
            out.putInt(at + 24, extra[n * 2]).putInt(at + 28, extra[n * 2 + 1]);
            out.putInt(at + 32, 0x00007F00);
        }
    }

    /** Stable radix sort of shape numbers by their 31-bit keys. */
    private static int[] sortByKey(int[] keys, int n) {
        int[] order = new int[n], next = new int[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        int[] count = new int[2049];
        for (int shift = 0; shift < 33; shift += 11) {
            java.util.Arrays.fill(count, 0);
            for (int i = 0; i < n; i++) {
                count[(keys[i] >>> shift & 2047) + 1]++;
            }
            for (int b = 0; b < 2048; b++) {
                count[b + 1] += count[b];
            }
            for (int i = 0; i < n; i++) {
                int shape = order[i];
                next[count[keys[shape] >>> shift & 2047]++] = shape;
            }
            int[] swap = order;
            order = next;
            next = swap;
        }
        return order;
    }

    private static void encodeKind(List<Canvas> frame, int kind, ByteBuffer out) {
        int frames = frame.size();
        if (kind == GLOW || kind == OCCLUDER) {
            int[] offset = new int[frames];
            int at = 0;
            for (int f = 0; f < frames; f++) {
                offset[f] = at;
                at += of(frame.get(f), kind).vertices() * STRIDE;
            }
            EffectManager.inParallel(frames, f -> encode(of(frame.get(f), kind), 0, of(frame.get(f), kind).vertices(), out, offset[f]));
            return;
        }
        int n = 0;
        for (Canvas c : frame) {
            n += of(c, kind).shapes();
        }
        int[] keys = new int[n], part = new int[n], from = new int[n], to = new int[n], dest = new int[n];
        int s = 0;
        for (int f = 0; f < frames; f++) {
            Canvas.Buffer b = of(frame.get(f), kind);
            for (int i = 0, m = b.shapes(); i < m; i++, s++) {
                keys[s] = b.shapeKey(i);
                part[s] = f;
                from[s] = b.shapeStart(i);
                to[s] = i + 1 < m ? b.shapeStart(i + 1) : b.vertices();
            }
        }
        int[] order = sortByKey(keys, n);
        int at = 0;
        for (int i = 0; i < n; i++) {
            int shape = order[i];
            dest[shape] = at;
            at += (to[shape] - from[shape]) * STRIDE;
        }
        int total = n, chunks = n < 2000 ? 1 : EffectManager.THREADS;
        EffectManager.inParallel(chunks, c -> {
            for (int i = c * total / chunks, end = (c + 1) * total / chunks; i < end; i++) {
                encode(of(frame.get(part[i]), kind), from[i], to[i], out, dest[i]);
            }
        });
    }

    private static void upload(int kind, List<Canvas> frame, int vertices) {
        int bytes = vertices * STRIDE;
        if (STAGING[kind] == null || STAGING[kind].capacity() < bytes) {
            if (STAGING[kind] != null) {
                MemoryUtil.memFree(STAGING[kind]);
            }
            STAGING[kind] = MemoryUtil.memAlloc(Integer.highestOneBit(Math.max(bytes, 1 << 16) - 1) << 1);
        }
        ByteBuffer out = STAGING[kind];
        out.clear();
        out.order(ByteOrder.nativeOrder());
        encodeKind(frame, kind, out);
        out.limit(bytes);
        BufferUploader.invalidate();
        boolean fresh = ARRAYS[kind] == 0;
        if (fresh) {
            ARRAYS[kind] = GlStateManager._glGenVertexArrays();
            BUFFERS[kind] = GlStateManager._glGenBuffers();
        }
        GlStateManager._glBindVertexArray(ARRAYS[kind]);
        GlStateManager._glBindBuffer(34962, BUFFERS[kind]);
        if (fresh) {
            DefaultVertexFormat.NEW_ENTITY.setupBufferState();
        }
        RenderSystem.glBufferData(34962, out, 35048);
        GlStateManager._glBindVertexArray(0);
    }

    /** Puts this frame's quads on the GPU and draws them, or leaves them for {@link #drawAfterPack} when a shader pack is on. */
    static void draw(List<Canvas> frame, Matrix4f view) {
        boolean pack = ShaderPacks.active();
        int most = 0;
        for (int k = 0; k < KINDS; k++) {
            int vertices = 0;
            if (!(k == OCCLUDER && pack)) {
                for (Canvas c : frame) {
                    vertices += of(c, k).vertices();
                }
            }
            COUNTS[k] = vertices / 4;
            if (vertices == 0) {
                continue;
            }
            most = Math.max(most, vertices);
            upload(k, frame, vertices);
        }
        pending = false;
        if (most == 0) {
            return;
        }
        modelView.set(view);
        projection.set(RenderSystem.getProjectionMatrix());
        if (pack) {
            fogStart = RenderSystem.getShaderFogStart();
            fogEnd = RenderSystem.getShaderFogEnd();
            fogShape = RenderSystem.getShaderFogShape();
            pending = true;
            return;
        }
        if (types == null) {
            types = RenderTypes.soft(() -> soft);
        }
        for (int k = 0; k < KINDS; k++) {
            if (COUNTS[k] > 0) {
                types[k].setupRenderState();
                call(soft, k);
                types[k].clearRenderState();
            }
        }
    }

    private static void blend(int kind) {
        RenderSystem.enableBlend();
        if (kind == GLOW) {
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        } else {
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        }
    }

    private static void set(ShaderInstance shader, int kind) {
        shader.safeGetUniform("ModelViewMat").set(modelView);
        shader.safeGetUniform("ProjMat").set(projection);
        float[] tint = RenderSystem.getShaderColor();
        shader.safeGetUniform("ColorModulator").set(tint[0], tint[1], tint[2], tint[3]);
        shader.safeGetUniform("FogStart").set(RenderSystem.getShaderFogStart());
        shader.safeGetUniform("FogEnd").set(RenderSystem.getShaderFogEnd());
        shader.safeGetUniform("FogShape").set(RenderSystem.getShaderFogShape().getIndex());
        shader.safeGetUniform("FogAmount").set(kind == SKY || kind == OCCLUDER ? 0F : 1F);
    }

    private static void call(ShaderInstance shader, int kind) {
        set(shader, kind);
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(ARRAYS[kind]);
        var indices = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        indices.bind(COUNTS[kind] * 6);
        shader.apply();
        // applying a shader sets its own blending on this version, so ours goes on after it
        blend(kind);
        RenderSystem.drawElements(4, COUNTS[kind] * 6, indices.type().asGLType);
        shader.clear();
        GlStateManager._glBindVertexArray(0);
    }

    /** Called once the level, and any shader pack's work on it, is finished. Does nothing unless effects were left for now. */
    public static void drawAfterPack() {
        if (ShaderPacks.active() && ForcefieldShader.hasVisible()) {
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
            ForcefieldShader.drawPending();
        }
        if (!pending) {
            return;
        }
        pending = false;
        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        int solid = ShaderPacks.solidDepth();
        if (solid > 0) {
            // the shader reads the depth buffers itself, so the target must not have one attached
            if (colorOnly < 0) {
                colorOnly = GlStateManager.glGenFramebuffers();
            }
            GlStateManager._glBindFramebuffer(36160, colorOnly);
            GlStateManager._glFramebufferTexture2D(36160, 36064, 3553, target.getColorTextureId(), 0);
            GlStateManager._viewport(0, 0, target.width, target.height);
        } else {
            target.bindWrite(true);
        }
        float start = RenderSystem.getShaderFogStart(), end = RenderSystem.getShaderFogEnd();
        var shape = RenderSystem.getShaderFogShape();
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
        if (solid > 0) {
            RenderSystem.disableDepthTest();
            soften.setSampler("Sampler0", target.getDepthTextureId());
            soften.setSampler("Sampler1", solid);
        } else {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
        }
        RenderSystem.depthMask(false);
        RenderSystem.enableCull();
        for (int k = SKY; k <= GLOW; k++) {
            if (COUNTS[k] > 0) {
                call(solid > 0 ? soften : soft, k);
            }
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderFogStart(start);
        RenderSystem.setShaderFogEnd(end);
        RenderSystem.setShaderFogShape(shape);
        target.bindWrite(true);
    }
}
