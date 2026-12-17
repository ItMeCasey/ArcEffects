// Run by scripts/crafttweaker_test.py. The test client uses the items these triggers listen for and checks what arrives.
import mods.arceffects.ArcEffects;
import mods.arceffects.ArcEffectHandle;

ArcEffects.define("test:boom", {
    "layers": [
        {"type": "orb", "color": "#ff0000", "life": 120},
        {"type": "ring", "at": 10, "color": "#ffaa00", "life": 120},
        {"type": "damage", "at": 14, "amount": 6, "radius": 3}
    ]
});
ArcEffects.trigger("test:staff", {"on": "item_use", "match": {"item": "minecraft:blaze_rod"}, "play": "test:boom", "cooldown": 20});

// each of these items plays a short marker, and the listener on that marker does the work
ArcEffects.define("test:probe", {"preset": "burst", "color": "#000001", "life": 5, "sound": ""});
ArcEffects.trigger("test:probe", {"on": "item_use", "match": {"item": "minecraft:stick"}, "play": "test:probe", "cooldown": 5});
ArcEffects.on("start", "test:probe", (event) => {
    ArcEffects.play("laser").from(event.player).to(0.5, -55.0, 20.0).width(2).color("#00ff01").life(400).start();
});

ArcEffects.define("test:mark", {"preset": "burst", "life": 400, "sound": ""});
ArcEffects.define("test:aim", {"preset": "burst", "color": "#000002", "life": 5, "sound": ""});
ArcEffects.trigger("test:aim", {"on": "item_use", "match": {"item": "minecraft:bone"}, "play": "test:aim", "cooldown": 5});
ArcEffects.on("start", "test:aim", (event) => {
    ArcEffects.play("test:mark").at(event.player).toLook(32).color("#000022").start();
});

val shields = new ArcEffectHandle[string]();
ArcEffects.define("test:toggle", {"preset": "burst", "color": "#000003", "life": 5, "sound": ""});
ArcEffects.trigger("test:toggle", {"on": "item_use", "match": {"item": "minecraft:feather"}, "play": "test:toggle", "cooldown": 5});
ArcEffects.on("start", "test:toggle", (event) => {
    if ("dome" in shields && shields["dome"].running()) {
        shields["dome"].stop();
    } else {
        shields["dome"] = ArcEffects.play("dome").at(event.player).color("#000077").start();
    }
});

ArcEffects.define("test:short", {"preset": "burst", "color": "#000044", "life": 15, "sound": ""});
ArcEffects.trigger("test:short", {"on": "item_use", "match": {"item": "minecraft:slime_ball"}, "play": "test:short", "cooldown": 5});
ArcEffects.on("end", "test:short", (event) => {
    if (event.reason == "finished" && event.hasPlayer) {
        ArcEffects.play("test:mark").at(event.x, event.y, event.z).color("#000033").start();
    }
});

ArcEffects.define("test:weather", {"preset": "burst", "color": "#000004", "life": 5, "sound": ""});
ArcEffects.trigger("test:weather", {"on": "item_use", "match": {"item": "minecraft:coal"}, "play": "test:weather", "cooldown": 5});
ArcEffects.on("start", "test:weather", (event) => {
    ArcEffects.clouds(event.player, "storm");
    ArcEffects.shake(event.player, 3, 10);
    ArcEffects.recoil(event.player, 2);
    ArcEffects.fov(event.player, 5.5, 10);
    ArcEffects.flash("Dev", "#8a2bff", 10, 0.6);
});
ArcEffects.define("test:clear_sky", {"preset": "burst", "color": "#000005", "life": 5, "sound": ""});
ArcEffects.trigger("test:clear_sky", {"on": "item_use", "match": {"item": "minecraft:charcoal"}, "play": "test:clear_sky", "cooldown": 5});
ArcEffects.on("start", "test:clear_sky", (event) => {
    ArcEffects.clouds(event.player, "off");
});

// an effect written out in place, without defining it
ArcEffects.define("test:inline", {"preset": "burst", "color": "#000006", "life": 5, "sound": ""});
ArcEffects.trigger("test:inline", {"on": "item_use", "match": {"item": "minecraft:leather"}, "play": "test:inline", "cooldown": 5});
ArcEffects.on("start", "test:inline", (event) => {
    ArcEffects.play({"preset": "burst", "color": "#000099", "life": 400, "sound": ""}).at(event.player).start();
});

// removed again before the game ever sees it
ArcEffects.trigger("test:gone", {"on": "item_use", "match": {"item": "minecraft:clay_ball"}, "play": "test:mark", "cooldown": 5});
println("removeTrigger worked: " + ArcEffects.removeTrigger("test:gone"));
ArcEffects.define("test:off", {"preset": "laser"});
println("disableEffect worked: " + ArcEffects.disableEffect("test:off") + ", exists after: " + ArcEffects.exists("test:off"));

// a list with decimals in it: ZenScript wants every number in it written as a decimal
ArcEffects.define("test:show", {
    "layers": [
        {"type": "orb", "color": "#c080ff", "radius": 1.6, "life": 120, "from": {"at": "origin", "offset": [0.0, 2.5, 0.0]}},
        {"preset": "explosion", "color": "#8a2bff", "radius": 3, "sound": ""},
        {"type": "ring", "color": "#c080ff", "radius": 6, "life": 120, "grow": false},
        {"type": "beam", "path": "helix", "style": "laser", "color": "#9b5cff", "width": 2, "life": 120, "to": {"at": "origin", "offset": [0.0, 2.5, 0.0]}}
    ]
});
ArcEffects.define("test:call_show", {"preset": "burst", "color": "#000007", "life": 5, "sound": ""});
ArcEffects.trigger("test:call_show", {"on": "item_use", "match": {"item": "minecraft:amethyst_shard"}, "play": "test:call_show", "cooldown": 5});
ArcEffects.on("start", "test:call_show", (event) => {
    ArcEffects.play("test:show").from(event.player).to(0.5, -60.0, 7.5).start();
});
