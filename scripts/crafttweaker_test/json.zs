// The same things as JSON text.
import mods.arceffects.ArcEffects;

ArcEffects.define("test:json", "{\"preset\": \"burst\", \"color\": \"#000011\", \"life\": 400, \"sound\": \"\"}");
ArcEffects.trigger("test:json", "{\"on\": \"item_use\", \"match\": {\"item\": \"minecraft:gunpowder\"}, \"play\": \"test:json\", \"cooldown\": 5}");
