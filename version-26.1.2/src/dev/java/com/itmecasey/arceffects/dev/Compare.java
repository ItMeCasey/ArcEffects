package com.itmecasey.arceffects.dev;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.client.ArcEffectsClient;
import com.itmecasey.arceffects.client.EffectManager;
import com.itmecasey.arceffects.client.ItemFlights;
import com.itmecasey.arceffects.net.CarryPayload;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Development only: draws Arc Driller's and Arc Rifle's own effects, then Arc Effects' reproduction of them, with the game's
 * tick frozen so both get the same time and seeds. Each scene is saved three times: {@code _a} the real mod, {@code _b}
 * Arc Effects, {@code _0} neither. Run with both mods' jars loaded ({@code -PcompareDir}); they are reached by reflection.
 */
final class Compare {
    private static final Vec3 DRILL_FIRST = new Vec3(0.56, -0.395, 0.995), DRILL_THIRD = new Vec3(0.14, -0.3, 1.05);
    private static final Vec3 RIFLE_FIRST = new Vec3(0.43, -0.135, 0.995), RIFLE_THIRD = new Vec3(0.01, -0.04, 1.05);

    private Compare() {
    }

    static void plan(int g) {
        Gallery.then(5, () -> {
            Gallery.server("time set midnight", "weather clear", "kill @e[type=!player]", "clear @p", "gamemode survival @p",
                    "fill -8 " + g + " 6 8 " + (g + 8) + " 6 bedrock", "tp @p 0.5 " + g + " 0.5 0 -4",
                    "item replace entity @p weapon.mainhand with arcdriller:arc_drill[arcdriller:energy=40000]",
                    "item replace entity @p weapon.offhand with arcrifle:arc_rifle");
            Minecraft.getInstance().player.getInventory().setSelectedSlot(0);
            Gallery.hide(true);
        });
        // let the recipe and advancement toasts for these items come and go
        Gallery.then(260, () -> Gallery.server("clear @p"));
        drill(g, "drill_bare", "", CameraType.FIRST_PERSON);
        drill(g, "drill_upgraded", "width:3,height:3,speed:5,range:3,fortune:3,efficiency:5", CameraType.FIRST_PERSON);
        drill(g, "drill_third_person", "", CameraType.THIRD_PERSON_BACK);
        rifle(g);
        items(g);
    }

    private static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    private static void hold(String item) {
        Gallery.server("clear @p", "item replace entity @p weapon.mainhand with " + item);
    }

    private static void drill(int g, String name, String augments, CameraType camera) {
        String components = "arcdriller:energy=40000" + (augments.isEmpty() ? "" : ",arcdriller:augments={" + augments + "}");
        Gallery.then(5, () -> {
            Minecraft.getInstance().options.setCameraType(camera);
            hold("arcdriller:arc_drill[" + components + "]");
            if (camera != CameraType.FIRST_PERSON) {
                Gallery.server("summon armor_stand -4.2 " + (g + 0.3) + " 2.9 {NoGravity:1b,Invisible:1b,Marker:1b,Rotation:[-90f,8f]}");
            }
        });
        if (camera != CameraType.FIRST_PERSON) {
            Gallery.then(30, () -> {
                for (var entity : Minecraft.getInstance().level.entitiesForRendering()) {
                    if (entity instanceof ArmorStand) {
                        Minecraft.getInstance().setCameraEntity(entity);
                    }
                }
            });
        }
        Gallery.then(50, () -> {
            Gallery.holdUse = true;
            Minecraft.getInstance().gameMode.useItem(player(), InteractionHand.MAIN_HAND);
        });
        Gallery.then(50, () -> Gallery.server("tick freeze"));
        Gallery.shot(25, "cmp_" + name + "_a");
        Gallery.then(3, () -> reproduceDrill());
        Gallery.shot(15, "cmp_" + name + "_b");
        Gallery.then(3, EffectManager::clear);
        Gallery.shot(12, "cmp_" + name + "_0");
        Gallery.then(3, () -> {
            Gallery.holdUse = false;
            Minecraft.getInstance().options.keyUse.setDown(false);
            Gallery.server("tick unfreeze", "clear @p");
            Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
            Minecraft.getInstance().setCameraEntity(player());
            Gallery.server("kill @e[type=armor_stand]");
        });
    }

    private static void reproduceDrill() {
        try {
            LocalPlayer player = player();
            ItemStack stack = player.getUseItem();
            Class<?> item = Class.forName("com.itmecasey.arcdriller.item.ArcDrillItem");
            Object upgrades = item.getMethod("upgrades", ItemStack.class).invoke(null, stack);
            double power = ((Number) call(upgrades, "power")).doubleValue();
            int range = ((Number) call(upgrades, "range")).intValue();
            int width = ((Number) call(upgrades, "width")).intValue(), height = ((Number) call(upgrades, "height")).intValue();
            float spread = (float) (1.0 + 0.14 * (Math.max(width, height) - 1));
            Anchor muzzle = Anchor.hand(player, InteractionHand.MAIN_HAND, DRILL_FIRST, DRILL_THIRD);
            ArcEffectsClient.show(UUID.randomUUID(), ArcEffects.preset("drill").from(muzzle).to(Anchor.look(player, range))
                    .spread(spread).power((float) power));

            BlockHitResult hit = (BlockHitResult) player.pick(range, 1.0F, false);
            ArcEffects.Builder fan = ArcEffects.preset("drill_fan").from(muzzle).power((float) power);
            Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
            int targets = 0;
            Class<?> mining = Class.forName("com.itmecasey.arcdriller.item.DrillMining");
            for (Object offset : (List<?>) call(upgrades, "cut")) {
                int forward = ((Number) call(offset, "forward")).intValue();
                if (forward != 0 || ((Number) call(offset, "right")).intValue() == 0 && ((Number) call(offset, "up")).intValue() == 0) {
                    continue;
                }
                BlockPos at = (BlockPos) mining.getMethod("place", BlockPos.class, Direction.class, Direction.class, offset.getClass())
                        .invoke(null, hit.getBlockPos(), hit.getDirection(), player.getDirection(), offset);
                if (!player.level().getBlockState(at).isAir()) {
                    fan.at(Vec3.atCenterOf(at).add(normal.scale(0.53)));
                    targets++;
                }
            }
            if (targets > 0) {
                ArcEffectsClient.show(UUID.randomUUID(), fan);
            }
            // with no charge the real drill stops drawing, and nothing else about the frame changes
            @SuppressWarnings("unchecked")
            DataComponentType<Integer> energy = (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE
                    .getValue(Identifier.fromNamespaceAndPath("arcdriller", "energy"));
            stack.set(energy, 0);
            player.getMainHandItem().set(energy, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void rifle(int g) {
        Vec3 first = new Vec3(0.5, g + 1.9, 5.97), second = new Vec3(3, g + 3.2, 5.97), third = new Vec3(-2.6, g + 3.6, 5.97);
        Gallery.then(5, () -> hold("arcrifle:arc_rifle"));
        Gallery.then(70, () -> Gallery.server("tick freeze"));
        Gallery.then(25, () -> {
            try {
                Class<?> segment = Class.forName("com.itmecasey.arcrifle.net.ShotPayload$Segment");
                Class<?> payload = Class.forName("com.itmecasey.arcrifle.net.ShotPayload");
                var make = segment.getConstructor(Vec3.class, Vec3.class, float.class, boolean.class);
                List<Object> segments = new ArrayList<>();
                segments.add(make.newInstance(player().getEyePosition(), first, 1.0F, true));
                segments.add(make.newInstance(first, second, 0.8F, false));
                segments.add(make.newInstance(second, third, 0.64F, false));
                Object shot = payload.getConstructor(int.class, boolean.class, float.class, List.class)
                        .newInstance(player().getId(), true, 1.0F, segments);
                Class.forName("com.itmecasey.arcrifle.client.HelixBeam").getMethod("add", payload).invoke(null, shot);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        Gallery.shot(15, "cmp_rifle_a");
        Gallery.then(3, () -> {
            try {
                var field = Class.forName("com.itmecasey.arcrifle.client.HelixBeam").getDeclaredField("ACTIVE");
                field.setAccessible(true);
                ((List<?>) field.get(null)).clear();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            ArcEffectsClient.show(UUID.randomUUID(), ArcEffects.preset("rifle")
                    .from(Anchor.hand(player(), InteractionHand.MAIN_HAND, RIFLE_FIRST, RIFLE_THIRD)).at(first));
            ArcEffectsClient.show(UUID.randomUUID(), ArcEffects.preset("rifle_jump").count(1).strength(0.8F).at(first).at(second));
            ArcEffectsClient.show(UUID.randomUUID(), ArcEffects.preset("rifle_jump").count(2).strength(0.64F).at(second).at(third));
        });
        Gallery.shot(15, "cmp_rifle_b");
        Gallery.then(3, EffectManager::clear);
        Gallery.shot(12, "cmp_rifle_0");
        Gallery.then(3, () -> Gallery.server("tick unfreeze", "clear @p"));
    }

    private static void items(int g) {
        BlockPos pos = new BlockPos(0, g + 1, 3);
        List<ItemStack> drops = List.of(new ItemStack(Items.DIAMOND));
        Gallery.then(40, () -> Gallery.server("tick freeze"));
        Gallery.then(25, () -> {
            try {
                Class<?> payload = Class.forName("com.itmecasey.arcdriller.net.HarvestPayload");
                Object harvest = payload.getConstructor(int.class, BlockPos.class, List.class, int.class)
                        .newInstance(player().getId(), pos, drops, 1);
                Class.forName("com.itmecasey.arcdriller.client.ReturningItems").getMethod("add", payload).invoke(null, harvest);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        Gallery.shot(15, "cmp_items_a");
        Gallery.then(3, () -> {
            try {
                var field = Class.forName("com.itmecasey.arcdriller.client.ReturningItems").getDeclaredField("FLIGHTS");
                field.setAccessible(true);
                ((List<?>) field.get(null)).clear();
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            ItemFlights.add(new CarryPayload(Anchor.hand(player(), InteractionHand.MAIN_HAND, DRILL_FIRST, DRILL_THIRD),
                    Anchor.at(Vec3.atCenterOf(pos)), drops, 16));
        });
        Gallery.shot(15, "cmp_items_b");
        Gallery.then(3, ItemFlights::clear);
        Gallery.shot(12, "cmp_items_0");
        Gallery.then(3, () -> Gallery.server("tick unfreeze"));
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        Method m = target.getClass().getMethod(method);
        m.setAccessible(true);
        return m.invoke(target);
    }
}
