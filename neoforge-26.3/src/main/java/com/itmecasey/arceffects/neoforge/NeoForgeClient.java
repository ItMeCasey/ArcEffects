package com.itmecasey.arceffects.neoforge;

import com.itmecasey.arceffects.ArcEffectsMod;
import com.itmecasey.arceffects.client.ArcClouds;
import com.itmecasey.arceffects.client.ArcParticles;
import com.itmecasey.arceffects.client.ForcefieldShader;
import com.itmecasey.arceffects.client.GodRaysShader;
import com.itmecasey.arceffects.client.WorldFxShader;
import com.itmecasey.arceffects.core.Clouds;
import com.itmecasey.arceffects.core.ForcefieldConfig;
import com.itmecasey.arceffects.core.ForcefieldMesh;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.RenderTypes;
import com.itmecasey.arceffects.client.ScreenFx;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
// core-bypass: Core has no hooks for level geometry, render pipelines, camera angles or FOV
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client-only hooks that Barely Core has no counterpart for. */
@EventBusSubscriber(modid = ArcEffectsMod.MODID, value = Dist.CLIENT)
public final class NeoForgeClient {
    private NeoForgeClient() {
    }

    @SubscribeEvent
    public static void pipelines(RegisterRenderPipelinesEvent event) {
        com.itmecasey.arceffects.client.EffectManager.useShaders();
        com.itmecasey.arceffects.client.CloudShader.enable();
        event.registerPipeline(RenderTypes.GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.OCCLUDER_PIPELINE);
        event.registerPipeline(RenderTypes.SKY_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_SKY_PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.BAKE_PIPELINE);
        event.registerPipeline(com.itmecasey.arceffects.client.CloudShader.VIEW_PIPELINE);
        event.registerPipeline(ForcefieldShader.PIPELINE);
        event.registerPipeline(WorldFxShader.PIPELINE);
        event.registerPipeline(WorldFxShader.ADDITIVE_PIPELINE);
        event.registerPipeline(GodRaysShader.PIPELINE);
        event.registerPipeline(RenderTypes.SOFT_OCCLUDER_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_GLOW_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_SHADE_PIPELINE);
        event.registerPipeline(RenderTypes.PACK_SKY_PIPELINE);
    }

    @SubscribeEvent
    public static void geometry(SubmitCustomGeometryEvent event) {
        EffectManager.submit(event.getPoseStack(), event.getSubmitNodeCollector(), event.getLevelRenderState().cameraRenderState.pos, event.getLevelRenderState().cameraRenderState.viewRotationMatrix,
                Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        ForcefieldShader.upload(event.getLevelRenderState().cameraRenderState.viewRotationMatrix, event.getLevelRenderState().cameraRenderState.pos);
        WorldFxShader.upload(event.getLevelRenderState().cameraRenderState.viewRotationMatrix, event.getLevelRenderState().cameraRenderState.pos);
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        float[] extra = ScreenFx.angles();
        event.setYaw(event.getYaw() + extra[0]);
        event.setPitch(event.getPitch() + extra[1]);
        event.setRoll(event.getRoll() + extra[2]);
    }

    @SubscribeEvent
    public static void fov(ViewportEvent.ComputeFov event) {
        event.setFOV(event.getFOV() + ScreenFx.fov());
    }

    @SubscribeEvent
    public static void particles(ClientTickEvent.Post event) {
        ArcParticles.tick(Minecraft.getInstance());
    }

    /** {@code /arcparticles on} and {@code off}: swaps vanilla's particles for Arc Effects' on this client. */
    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("arcparticles")
                .then(Commands.literal("on").executes(context -> particles(true)))
                .then(Commands.literal("off").executes(context -> particles(false))));
    }

    /** {@code /arcclouds fluffy} (or another style) swaps in generated clouds; {@code /arcclouds off} swaps back. */
    @SubscribeEvent
    public static void cloudCommands(RegisterClientCommandsEvent event) {
        var root = Commands.literal("arcclouds").then(Commands.literal("off").executes(context -> {
            ArcClouds.off();
            return 1;
        }));
        Clouds.PRESETS.forEach((name, style) -> root.then(Commands.literal(name).executes(context -> {
            ArcClouds.set(style);
            return 1;
        })));
        event.getDispatcher().register(root);
    }

    private static int particles(boolean on) {
        ArcParticles.setEnabled(on);
        return 1;
    }

    @SubscribeEvent
    public static void afterLevel(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterLevel event) {
        EffectManager.drawAfterPack(event.getModelViewMatrix());
        GodRaysShader.draw(event.getModelViewMatrix(), event.getLevelRenderState().cameraRenderState.projectionMatrix);
    }

    @SubscribeEvent
    public static void afterTranslucents(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterTranslucentFeatures event) {
        EffectManager.drawInLevel(event.getRenderPass());
        ForcefieldShader.draw(event.getRenderPass());
        WorldFxShader.draw(event.getRenderPass());
    }

    /** {@code /arcshowcase bridge|dome|sonar|rays|mist|water|clear} previews the 6 new shader effects. */
    @SubscribeEvent
    public static void showcaseCommands(RegisterClientCommandsEvent event) {
        var domeNode = Commands.literal("dome").executes(context -> showcaseDome(ForcefieldConfig.Style.AURORA_VEIL));
        for (ForcefieldConfig.Style s : ForcefieldConfig.Style.values()) {
            domeNode = domeNode.then(Commands.literal(s.serializedName()).executes(context -> showcaseDome(s)));
        }
        event.getDispatcher().register(Commands.literal("arcshowcase")
                .then(Commands.literal("bridge").executes(context -> showcaseBridge()))
                .then(domeNode)
                .then(Commands.literal("sonar").executes(context -> showcaseSonar()))
                .then(Commands.literal("rays")
                        .then(Commands.literal("on").executes(context -> toggleGodRays(context.getSource(), true)))
                        .then(Commands.literal("off").executes(context -> toggleGodRays(context.getSource(), false)))
                        .executes(context -> toggleGodRays(context.getSource(), !GodRaysShader.isEnabled())))
                .then(Commands.literal("godrays")
                        .then(Commands.literal("on").executes(context -> toggleGodRays(context.getSource(), true)))
                        .then(Commands.literal("off").executes(context -> toggleGodRays(context.getSource(), false)))
                        .executes(context -> toggleGodRays(context.getSource(), !GodRaysShader.isEnabled())))
                .then(Commands.literal("mist").executes(context -> showcaseMist()))
                .then(Commands.literal("water").executes(context -> showcaseWater()))
                .then(Commands.literal("clear").executes(context -> {
                    ForcefieldShader.clear();
                    WorldFxShader.clear();
                    GodRaysShader.setEnabled(false);
                    return 1;
                })));
    }

    private static int showcaseBridge() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        int x = (int) Math.floor(p.getX()), y = (int) Math.floor(p.getY()), z = (int) Math.floor(p.getZ());
        ForcefieldShader.putBox(java.util.UUID.randomUUID(), x - 1, y, z - 12, x + 1, y, z - 1,
                ForcefieldMesh.Orientation.HORIZONTAL, ForcefieldConfig.preset(ForcefieldConfig.Style.HEX_LATTICE));
        ForcefieldShader.putPad(java.util.UUID.randomUUID(), x, y, z - 15, 3,
                ForcefieldConfig.preset(ForcefieldConfig.Style.AURORA_VEIL));
        return 2;
    }

    private static int showcaseDome(ForcefieldConfig.Style style) {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        var cfg = ForcefieldConfig.preset(style).opacity(0.22f);
        ForcefieldShader.putDome(java.util.UUID.randomUUID(), (float) p.getX(), (float) Math.floor(p.getY()), (float) (p.getZ() - 8), 6.0f, cfg);
        return 1;
    }

    private static int showcaseSonar() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        WorldFxShader.putSonar(java.util.UUID.randomUUID(), p.blockPosition(), 14, 0x38B6FF, 0xFFD966, 0.85f, 1.25f, 1.0f, true);
        return 1;
    }

    private static int toggleGodRays(net.minecraft.commands.CommandSourceStack source, boolean on) {
        GodRaysShader.setEnabled(on);
        source.sendSuccess(() -> net.minecraft.network.chat.Component.literal(
                on ? "God rays ON (look toward the sun or moon behind trees/hills!)" : "God rays OFF"), false);
        return 1;
    }

    private static int showcaseMist() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        var pos = new net.minecraft.world.phys.Vec3(p.getX(), Math.floor(p.getY()), p.getZ() - 6.0);
        WorldFxShader.putMist(java.util.UUID.randomUUID(), pos, 8.0f, 1.6f, 0xD8EEFF, 0xFFFFFF, 0.46f, 1.0f, 1.0f, false);
        return 1;
    }

    private static int showcaseWater() {
        var p = Minecraft.getInstance().player;
        if (p == null) return 0;
        var pos = new net.minecraft.world.phys.Vec3(p.getX(), Math.floor(p.getY()), p.getZ() - 6.0);
        WorldFxShader.putWaterFx(java.util.UUID.randomUUID(), pos, 6.0f, 0x4CE8FF, 0xFFFFFF, 0.55f, 1.1f, 1.0f, true);
        return 1;
    }

    private static final java.util.UUID PREVIEW_ID = java.util.UUID.fromString("00000000-0000-4000-8000-0a4ceff1e1d0");

    /** {@code /arcforcefield [aurora_veil|hex_lattice|prismatic_shimmer|particle_matrix|all|colors|clear]} previews forcefield walls in front of you. */
    @SubscribeEvent
    public static void forcefieldCommands(RegisterClientCommandsEvent event) {
        var colorsNode = Commands.literal("colors").executes(context -> previewColors(ForcefieldConfig.Style.AURORA_VEIL));
        for (ForcefieldConfig.Style s : ForcefieldConfig.Style.values()) {
            colorsNode = colorsNode.then(Commands.literal(s.serializedName()).executes(context -> previewColors(s)));
        }
        var root = Commands.literal("arcforcefield")
                .then(Commands.literal("clear").executes(context -> {
                    ForcefieldShader.clear();
                    return 1;
                }))
                .then(Commands.literal("all").executes(context -> previewAll()))
                .then(colorsNode)
                .executes(context -> previewStyle(ForcefieldConfig.Style.AURORA_VEIL));
        for (ForcefieldConfig.Style s : ForcefieldConfig.Style.values()) {
            root = root.then(Commands.literal(s.serializedName()).executes(context -> previewStyle(s)));
        }
        event.getDispatcher().register(root);
    }

    private static int previewColors(ForcefieldConfig.Style style) {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return 0;
        }
        ForcefieldShader.clear();
        int[][] themes = {
                {0x4CE8D8, 0xB492FF, 0x8EF2FF}, // Cyan / Lavender (default)
                {0x30FF9C, 0xC8FFE8, 0x72FFD0}, // Emerald / Bio-Shield
                {0xFF3854, 0xFFA860, 0xFF7088}, // Crimson / Hazard
                {0xFFB830, 0xFFF4B8, 0xFFD966}, // Solar Amber / Gold
                {0xA855FF, 0xFF70D8, 0xD29EFF}, // Void Violet / Amethyst
                {0x88CCFF, 0xFFFFFF, 0xD8F2FF}, // Frost Ice / White-Blue
        };
        int bx = (int) Math.floor(p.getX());
        int by = (int) Math.floor(p.getY());
        int bz = (int) Math.floor(p.getZ()) - 8;
        for (int i = 0; i < themes.length; i++) {
            int col = i % 3;
            int row = i / 3;
            int x0 = bx - 9 + col * 6;
            int y0 = by + (1 - row) * 5;
            ForcefieldConfig cfg = ForcefieldConfig.preset(style)
                    .color(themes[i][0])
                    .secondaryColor(themes[i][1])
                    .edgeColor(themes[i][2]);
            ForcefieldShader.putBox(java.util.UUID.randomUUID(), x0, y0, bz, x0 + 4, y0 + 3, bz,
                    ForcefieldMesh.Orientation.NORTH_SOUTH, cfg);
        }
        return themes.length;
    }

    private static int previewStyle(ForcefieldConfig.Style style) {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return 0;
        }
        var look = p.getLookAngle();
        int bx = (int) Math.floor(p.getX() + look.x * 5);
        int by = (int) Math.floor(p.getY());
        int bz = (int) Math.floor(p.getZ() + look.z * 5);
        ForcefieldMesh.Orientation orient = Math.abs(look.x) > Math.abs(look.z)
                ? ForcefieldMesh.Orientation.EAST_WEST : ForcefieldMesh.Orientation.NORTH_SOUTH;
        if (orient == ForcefieldMesh.Orientation.NORTH_SOUTH) {
            ForcefieldShader.putBox(PREVIEW_ID, bx - 4, by, bz, bx + 3, by + 3, bz, orient, ForcefieldConfig.preset(style));
        } else {
            ForcefieldShader.putBox(PREVIEW_ID, bx, by, bz - 4, bx, by + 3, bz + 3, orient, ForcefieldConfig.preset(style));
        }
        return 1;
    }

    private static int previewAll() {
        var p = Minecraft.getInstance().player;
        if (p == null) {
            return 0;
        }
        ForcefieldShader.clear();
        int bx = (int) Math.floor(p.getX());
        int by = (int) Math.floor(p.getY());
        int bz = (int) Math.floor(p.getZ()) - 8;
        ForcefieldConfig.Style[] styles = ForcefieldConfig.Style.values();
        int[][] showcaseColors = {
                {0x28FF88, 0xD8FFE8, 0x7AFFBA}, // HEX_LATTICE: Emerald
                {0x4CE8D8, 0xB492FF, 0x8EF2FF}, // AURORA_VEIL: Cyan / Lavender
                {0xFFB830, 0xFF70D8, 0xFFF0A8}, // PRISMATIC_SHIMMER: Solar Gold / Magenta
                {0xFF3854, 0xFFA860, 0xFF889A}, // PARTICLE_MATRIX: Crimson / Amber
        };
        for (int i = 0; i < styles.length; i++) {
            int col = i % 2;
            int row = i / 2;
            int x0 = bx - 8 + col * 9;
            int y0 = by + (1 - row) * 5;
            ForcefieldConfig cfg = ForcefieldConfig.preset(styles[i])
                    .color(showcaseColors[i][0])
                    .secondaryColor(showcaseColors[i][1])
                    .edgeColor(showcaseColors[i][2]);
            ForcefieldShader.putBox(java.util.UUID.randomUUID(), x0, y0, bz, x0 + 7, y0 + 3, bz,
                    ForcefieldMesh.Orientation.NORTH_SOUTH, cfg);
        }
        return styles.length;
    }

    @SubscribeEvent
    public static void sky(net.neoforged.neoforge.client.event.RenderLevelStageEvent.AfterSky event) {
        com.itmecasey.arceffects.client.CloudShader.draw(event.getModelViewMatrix(), event.getLevelRenderState().cameraRenderState.pos);
    }

    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        float storm = com.itmecasey.arceffects.client.CloudShader.fogStorm();
        if (storm > 0 && Minecraft.getInstance().level != null && Minecraft.getInstance().level.dimensionType().hasSkyLight()) {
            event.setRed(event.getRed() + (0.215F - event.getRed()) * storm);
            event.setGreen(event.getGreen() + (0.235F - event.getGreen()) * storm);
            event.setBlue(event.getBlue() + (0.245F - event.getBlue()) * storm);
        }
    }

    @SubscribeEvent
    public static void hud(RenderGuiEvent.Post event) {
        ScreenFx.draw(event.getGuiGraphics());
    }
}
