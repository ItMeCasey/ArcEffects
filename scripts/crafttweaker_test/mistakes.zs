// Every mistake here has to be logged with this file, and none may stop the lines after it.
import mods.arceffects.ArcEffects;
ArcEffects.define("test:bad", {"preset": "nope"});
ArcEffects.play("laser").color("purple");
ArcEffects.define("test:bad_json", "{not json");
ArcEffects.define("test:after_mistakes", {"preset": "laser"});
println("mistakes.zs reached its last line: " + ArcEffects.exists("test:after_mistakes"));
