package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.api.ScreenEffects;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Spec;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import com.itmecasey.barelycore.api.event.BarelyCoreEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development only, on a dedicated server: the server half of {@code scripts/server_test.py}. The test client asks for each
 * case with {@code /arcfxtest <case>}, and this plays it through the public API exactly as another mod would.
 */
public final class NetTestServer {
    private static final Logger LOGGER = LoggerFactory.getLogger("ArcEffects");
    private static int ticks;
    private static UUID campfire, loop, beam;

    private NetTestServer() {
    }

    public static void install() {
        BarelyCoreEvents.commands((dispatcher, access) -> {
            var root = Commands.literal("arcfxtest");
            // literals rather than a word argument, which 26.4 refuses to send to clients
            for (String name : new String[] {"laser", "presets", "fields", "entity", "beam", "update", "stop", "stopcampfire", "loop", "stoploop", "carry", "far", "shake", "recoil", "fov", "flash", "hit_flesh", "hit_cloth", "hit_metal", "hit_shield", "quit"}) {
                root.then(Commands.literal(name).executes(context -> {
                    run(context.getSource().getServer(), context.getSource().getPlayer(), name);
                    return 1;
                }));
            }
            dispatcher.register(root);
        });
        BarelyCoreEvents.serverTick(server -> {
            // an endless effect that starts before anybody has joined, the way a lit campfire in the world would
            if (++ticks == 40) {
                ServerLevel level = server.overworld();
                campfire = ArcEffects.preset("campfire").at(new Vec3(3.5, ground(level) + 0.3, 5.5)).play(level);
                LOGGER.info("NETTEST server ready");
            }
        });
    }

    private static int ground(ServerLevel level) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, 0, 0);
    }

    private static void run(MinecraftServer server, ServerPlayer player, String name) {
        ServerLevel level = server.overworld();
        int g = ground(level);
        Vec3 a = new Vec3(-2.5, g + 2, 6.5), b = new Vec3(3.5, g + 2, 6.5);
        switch (name) {
            case "laser" -> ArcEffects.preset("laser").at(a).at(b).life(20).play(level);
            case "presets" -> Catalog.presets().keySet().forEach(preset -> ArcEffects.preset(preset).silent().at(a).at(b).life(400).play(level));
            case "fields" -> ArcEffects.beam("helix", "plasma").color(0x123456).width(1.5f).radius(3.25f).intensity(0.75f).speed(2)
                    .count(5).life(400).light(7).colors(0x111111, 0x222222, 0x333333).secondColor(0x444444).arcColors(0x555555, 0x666666)
                    .spread(1.75f).power(0.5f).strength(0.625f).with(Spec.SPARKS).silent()
                    .from(Anchor.hand(player, InteractionHand.OFF_HAND, new Vec3(0.1, 0.2, 0.3), new Vec3(0.4, 0.5, 0.6)))
                    .to(Anchor.look(player, 9.5)).play(level);
            case "entity" -> {
                for (Entity entity : level.getAllEntities()) {
                    if (entity.entityTags().contains("arcfx")) {
                        ArcEffects.preset("crackle").silent().to(Anchor.middle(entity)).play(level);
                    }
                }
            }
            case "beam" -> beam = ArcEffects.preset("laser").silent().at(a).at(b).life(0).play(level);
            case "update" -> ArcEffects.update(level, a, beam, ArcEffects.preset("laser").silent().at(a).at(b).life(0).width(3).color(0x00FF00));
            case "stop" -> ArcEffects.stop(level, a, beam);
            case "stopcampfire" -> ArcEffects.stop(level, a, campfire);
            case "loop" -> loop = ArcEffects.preset("laser").at(a).at(b).life(0).play(level);
            case "stoploop" -> ArcEffects.stop(level, a, loop);
            case "carry" -> ArcEffects.carry(level, Anchor.at(a), Anchor.at(b), a, List.of(new ItemStack(Items.DIAMOND), new ItemStack(Items.EMERALD)), 400);
            case "far" -> ArcEffects.preset("laser").silent().at(new Vec3(30000, 80, 30000)).at(new Vec3(30004, 80, 30000)).life(400).play(level);
            case "shake" -> ScreenEffects.shake(player, 6, 100);
            case "recoil" -> ScreenEffects.recoil(player, 12, 100);
            case "fov" -> ScreenEffects.fovKick(player, 20, 100);
            case "flash" -> ScreenEffects.flash(player, 0xFF0000, 1, 100);
            case "hit_flesh" -> ScreenEffects.hitMarker(player, 0xFF3030);
            case "hit_cloth" -> ScreenEffects.hitMarker(player, 0xFF3030, ScreenEffects.Surface.CLOTH);
            case "hit_metal" -> ScreenEffects.hitMarker(player, 0xFF3030, ScreenEffects.Surface.METAL);
            case "hit_shield" -> ScreenEffects.hitMarker(player, 0xFF3030, ScreenEffects.Surface.SHIELD);
            case "quit" -> server.halt(false);
            default -> LOGGER.warn("NETTEST unknown case {}", name);
        }
    }
}
