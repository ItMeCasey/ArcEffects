package com.itmecasey.arceffects.script.crafttweaker;

import com.blamejared.crafttweaker.api.annotation.ZenRegister;
import com.itmecasey.arceffects.script.modjs.PlayCall;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.openzen.zencode.java.ZenCodeType;

/** One effect being set up by a script: {@code ArcEffects.play("laser").from(player).to(0, 70, 0).start();} */
@ZenRegister
@ZenCodeType.Name("mods.arceffects.ArcEffectPlay")
public final class ZenPlay {
    private final PlayCall call;

    ZenPlay(PlayCall call) {
        this.call = call;
    }

    @ZenCodeType.Method
    public ZenPlay at(Entity entity) {
        call.at((Object) entity);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay at(String player) {
        call.at((Object) player);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay at(BlockPos pos) {
        call.at((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay at(Vec3 pos) {
        call.at((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay at(double x, double y, double z) {
        call.at((Object) x, (Object) y, (Object) z);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay from(Entity entity) {
        call.from((Object) entity);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay from(String player) {
        call.from((Object) player);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay from(BlockPos pos) {
        call.from((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay from(Vec3 pos) {
        call.from((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay from(double x, double y, double z) {
        call.from((Object) x, (Object) y, (Object) z);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay to(Entity entity) {
        call.to((Object) entity);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay to(String player) {
        call.to((Object) player);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay to(BlockPos pos) {
        call.to((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay to(Vec3 pos) {
        call.to((Object) pos);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay to(double x, double y, double z) {
        call.to((Object) x, (Object) y, (Object) z);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay toLook() {
        call.toLook();
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay toLook(double range) {
        call.toLook(range);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay dimension(String id) {
        call.dimension(id);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay color(String color) {
        call.color(color);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay color(int color) {
        call.color(color);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay width(double value) {
        call.width(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay radius(double value) {
        call.radius(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay scale(double value) {
        call.scale(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay intensity(double value) {
        call.intensity(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay speed(double value) {
        call.speed(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay count(double value) {
        call.count(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay life(double ticks) {
        call.life(ticks);
        return this;
    }

    @ZenCodeType.Method
    public ZenPlay light(double value) {
        call.light(value);
        return this;
    }

    @ZenCodeType.Method
    public ZenHandle start() {
        return new ZenHandle(call.start());
    }
}
