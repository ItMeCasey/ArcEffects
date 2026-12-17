// The test client rewrites this file and runs /reload.
import mods.arceffects.ArcEffects;
ArcEffects.define("test:versioned", {"preset": "burst", "color": "#000055", "life": 400, "sound": ""});
ArcEffects.trigger("test:versioned", {"on": "item_use", "match": {"item": "minecraft:brick"}, "play": "test:versioned", "cooldown": 5});
