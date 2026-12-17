package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.blamejared.crafttweaker.api.data.IData;
import java.util.function.Consumer;
import net.minecraft.world.entity.player.Player;
import org.openzen.zencode.java.ZenCodeType;

/**
 * {@code import mods.arceffects.ArcEffects;} in a CraftTweaker script. The same calls as the ModJS global; see
 * docs/scripting.md. Effects and triggers are given as ZenScript maps or as JSON text.
 */
@ZenRegister
@ZenCodeType.Name("mods.arceffects.ArcEffects")
public final class ZenArcEffects {
    private ZenArcEffects() {
    }

    // playing

    // one signature each for play, define and trigger: with a second one for text, ZenScript cannot type a map literal.
    // Text arrives here as data too, through ZenScript's own cast.

    @ZenCodeType.Method
    public static ZenPlay play(IData what) {
        Object effect = ZenBridge.plain(what);
        if (effect instanceof String text && text.trim().startsWith("{")) {
            effect = ZenBridge.json("play", text);
        }
        return new ZenPlay(ZenBridge.api().play(effect));
    }

    @ZenCodeType.Method
    public static int stop() {
        return ZenBridge.api().stop();
    }

    @ZenCodeType.Method
    public static int stop(String effect) {
        return ZenBridge.api().stop((Object) effect);
    }

    @ZenCodeType.Method
    public static int stop(ZenHandle play) {
        return ZenBridge.api().stop((Object) play.handle);
    }

    // definitions

    /** The effect as a ZenScript map, or as JSON text. */
    @ZenCodeType.Method
    public static boolean define(String id, IData effect) {
        Object value = value("define('" + id + "')", effect);
        return value != ZenBridge.INVALID && ZenBridge.api().define(id, value);
    }

    /** The trigger as a ZenScript map, or as JSON text. */
    @ZenCodeType.Method
    public static boolean trigger(String id, IData trigger) {
        Object value = value("trigger('" + id + "')", trigger);
        return value != ZenBridge.INVALID && ZenBridge.api().trigger(id, value);
    }

    private static Object value(String call, IData data) {
        Object value = ZenBridge.plain(data);
        return value instanceof String text ? ZenBridge.json(call, text) : value;
    }

    @ZenCodeType.Method
    public static boolean removeEffect(String id) {
        return ZenBridge.api().removeEffect(id);
    }

    @ZenCodeType.Method
    public static boolean removeTrigger(String id) {
        return ZenBridge.api().removeTrigger(id);
    }

    @ZenCodeType.Method
    public static boolean disableEffect(String id) {
        return ZenBridge.api().disableEffect(id);
    }

    @ZenCodeType.Method
    public static boolean disableTrigger(String id) {
        return ZenBridge.api().disableTrigger(id);
    }

    @ZenCodeType.Method
    public static boolean exists(String id) {
        return ZenBridge.api().exists(id);
    }

    @ZenCodeType.Method
    public static String[] effects() {
        return ZenBridge.api().effects();
    }

    @ZenCodeType.Method
    public static String[] triggers() {
        return ZenBridge.api().triggers();
    }

    @ZenCodeType.Method
    public static String[] presets() {
        return ZenBridge.api().presets();
    }

    // listening

    @ZenCodeType.Method
    public static boolean on(String event, Consumer<ZenEvent> function) {
        return ZenBridge.api().on(event, listener(function));
    }

    @ZenCodeType.Method
    public static boolean on(String event, String effect, Consumer<ZenEvent> function) {
        return ZenBridge.api().on(event, effect, listener(function));
    }

    private static Consumer<Object> listener(Consumer<ZenEvent> function) {
        return heard -> function.accept(new ZenEvent((com.itmecasey.arceffects.script.modjs.ScriptEffectEvent) heard));
    }

    // players' views: who is a player, or a player's name, or "all"

    @ZenCodeType.Method
    public static boolean clouds(String style) {
        return ZenBridge.api().clouds(style);
    }

    @ZenCodeType.Method
    public static boolean clouds(Player who, String style) {
        return ZenBridge.api().clouds((Object) who, style);
    }

    @ZenCodeType.Method
    public static boolean clouds(String who, String style) {
        return ZenBridge.api().clouds((Object) who, style);
    }

    @ZenCodeType.Method
    public static boolean shake(Player who, double degrees) {
        return ZenBridge.api().shake(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean shake(Player who, double degrees, int ticks) {
        return ZenBridge.api().shake(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean shake(String who, double degrees) {
        return ZenBridge.api().shake(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean shake(String who, double degrees, int ticks) {
        return ZenBridge.api().shake(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean recoil(Player who, double degrees) {
        return ZenBridge.api().recoil(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean recoil(Player who, double degrees, int ticks) {
        return ZenBridge.api().recoil(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean recoil(String who, double degrees) {
        return ZenBridge.api().recoil(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean recoil(String who, double degrees, int ticks) {
        return ZenBridge.api().recoil(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean fov(Player who, double degrees) {
        return ZenBridge.api().fov(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean fov(Player who, double degrees, int ticks) {
        return ZenBridge.api().fov(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean fov(String who, double degrees) {
        return ZenBridge.api().fov(who, degrees);
    }

    @ZenCodeType.Method
    public static boolean fov(String who, double degrees, int ticks) {
        return ZenBridge.api().fov(who, degrees, ticks);
    }

    @ZenCodeType.Method
    public static boolean flash(Player who, String color) {
        return ZenBridge.api().flash(who, color);
    }

    @ZenCodeType.Method
    public static boolean flash(Player who, String color, int ticks) {
        return ZenBridge.api().flash(who, color, ticks);
    }

    @ZenCodeType.Method
    public static boolean flash(Player who, String color, int ticks, double amount) {
        return ZenBridge.api().flash(who, color, ticks, amount);
    }

    @ZenCodeType.Method
    public static boolean flash(String who, String color) {
        return ZenBridge.api().flash(who, color);
    }

    @ZenCodeType.Method
    public static boolean flash(String who, String color, int ticks) {
        return ZenBridge.api().flash(who, color, ticks);
    }

    @ZenCodeType.Method
    public static boolean flash(String who, String color, int ticks, double amount) {
        return ZenBridge.api().flash(who, color, ticks, amount);
    }
}
