package com.itmecasey.arceffects.script;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Ctx;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.V;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ScriptTest {
    private static Problem effect(String json) {
        return assertThrows(Problem.class, () -> EffectDef.parse(json), json);
    }

    private static Problem trigger(String json) {
        return assertThrows(Problem.class, () -> TriggerDef.parse(json), json);
    }

    private static Layer layer(String json) {
        return EffectDef.parse("{\"layers\": [" + json + "]}").layers().get(0);
    }

    // parsing

    @Test
    void jsonReadsWhatItWrites() {
        Object tree = Json.parse(" {\"a\": [1, -2.5, 1e2, true, null, \"x\\n\\\"y\\u0041\"], \"b\": {}} ");
        assertEquals(tree, Json.parse(Json.write(tree)));
        assertEquals(List.of(1.0, -2.5, 100.0), ((List<?>) ((Map<?, ?>) tree).get("a")).subList(0, 3));
    }

    @Test
    void brokenJsonNamesTheLine() {
        assertTrue(effect("{\n  \"preset\": \"laser\",\n}").problem().contains("line 3"));
        assertTrue(effect("{\"preset\": \"laser\"").problem().contains("invalid JSON"));
        assertTrue(effect("{\"preset\": \"laser\"} extra").problem().contains("more text"));
        assertTrue(effect("{\"preset\": \"laser\", \"preset\": \"plasma\"}").problem().contains("twice"));
        assertTrue(effect("[".repeat(5000)).problem().contains("deeply"));
    }

    @Test
    void aFileCanBeOnePreset() {
        EffectDef def = EffectDef.parse("{\"preset\": \"laser\", \"color\": \"#00ff80\", \"life\": 40, \"width\": 2}");
        assertEquals(1, def.layers().size());
        Spec spec = def.layers().get(0).spec;
        assertEquals(0x00FF80, spec.color());
        assertEquals(40, spec.life());
        assertEquals(2f, spec.width());
        assertFalse(def.hasGameplay());
    }

    @Test
    void anUnchangedPresetIsExactlyThePreset() {
        for (Map.Entry<String, Spec> preset : Catalog.presets().entrySet()) {
            assertEquals(preset.getValue(), EffectDef.parse("{\"preset\": \"" + preset.getKey() + "\"}").layers().get(0).spec);
        }
    }

    @Test
    void beamLikeLayersDefaultToHandToOrigin() {
        Layer beam = layer("{\"preset\": \"laser\"}");
        assertEquals(Pos.HAND, beam.from);
        assertEquals(Pos.ORIGIN, beam.to);
        Layer area = layer("{\"preset\": \"explosion\"}");
        assertEquals(Pos.ORIGIN, area.from);
        assertNull(area.to);
    }

    @Test
    void positionsTakeOffsets() {
        Layer l = layer("{\"type\": \"bolt\", \"from\": {\"at\": \"origin\", \"offset\": [0, 20, 1.5]}, \"to\": \"target\"}");
        assertEquals(new Pos(Pos.Base.ORIGIN, 0, 20, 1.5), l.from);
        assertEquals(Pos.TARGET, l.to);
        assertEquals("lightning", l.spec.style());
    }

    @Test
    void beamPartsCarryColorsAndTaper() {
        Spec spec = layer("{\"type\": \"beam\", \"path\": \"helix\", \"style\": \"laser\", \"taper\": 2.5, \"sparks\": true,"
                + " \"colors\": {\"halo\": \"#111111\", \"body\": \"#222222\", \"core\": \"#333333\"}}").spec;
        assertEquals("helix", spec.path());
        assertEquals(2.5f, spec.tune().spread());
        assertEquals(0x222222, spec.tune().body());
        assertTrue(spec.has(Spec.SPARKS));
    }

    @Test
    void rawPartsDraw() {
        for (String type : List.of("puffs", "sparks", "ring", "orb", "beam", "bolt")) {
            Layer l = layer("{\"type\": \"" + type + "\"}");
            Canvas g = new Canvas(new V(-3, 3, -3));
            Catalog.draw(g, new Ctx(l.spec, List.of(new V(0, 1, 2), new V(2, 2, 5)), 8, l.spec.life() - 8, 42, Ctx.World.EMPTY));
            assertTrue(g.glow.vertices() + g.shade.vertices() > 0, type);
            for (Canvas.Buffer b : List.of(g.glow, g.shade)) {
                for (int i = 0; i < b.vertices() * 3; i++) {
                    assertTrue(Float.isFinite(b.data()[i]), type);
                }
            }
        }
        assertTrue(layer("{\"type\": \"light\"}").spec.light() > 0);
        assertFalse(Catalog.presets().keySet().stream().anyMatch(name -> name.startsWith("part_")));
    }

    @Test
    void theOtherLayerTypes() {
        Layer sound = layer("{\"type\": \"sound\", \"sound\": \"mypack:boom\", \"volume\": 3, \"pitch\": 0.7}");
        assertEquals("mypack:boom", sound.id);
        assertEquals(3f, sound.volume);
        Layer screen = layer("{\"type\": \"screen\", \"shake\": 6, \"flash\": \"#ff0000\", \"radius\": 20}");
        assertEquals(0xFF0000, screen.flash);
        assertEquals(20, screen.radius);
        Layer damage = layer("{\"type\": \"damage\", \"amount\": 8, \"radius\": 4}");
        assertEquals("minecraft:magic", damage.id);
        assertTrue(damage.kind.gameplay());
        assertEquals(60, layer("{\"type\": \"fire\", \"seconds\": 3}").ticks);
        assertEquals("self", layer("{\"type\": \"heal\", \"amount\": 4}").who);
        assertEquals(2, layer("{\"type\": \"potion\", \"effect\": \"minecraft:slowness\", \"seconds\": 5, \"amplifier\": 2}").amplifier);
        assertEquals(0.35f, layer("{\"type\": \"knockback\", \"strength\": 1.5}").up);
        assertTrue(layer("{\"type\": \"break_blocks\"}").drop);
        assertEquals("storm", layer("{\"type\": \"clouds\", \"style\": \"storm\"}").id);
    }

    // validation

    @Test
    void problemsNameThePath() {
        assertEquals("$.layers[1].radius", effect("{\"layers\": [{\"preset\": \"laser\"}, {\"preset\": \"dome\", \"radius\": -1}]}").path());
        assertEquals("$.layers[0].colour", effect("{\"layers\": [{\"preset\": \"laser\", \"colour\": \"#fff000\"}]}").path());
        assertEquals("$.layers[0].color", effect("{\"layers\": [{\"preset\": \"laser\", \"color\": \"red\"}]}").path());
        assertEquals("$.layers[0].preset", effect("{\"layers\": [{\"preset\": \"lazer\"}]}").path());
        assertEquals("$.layers[0].style", effect("{\"layers\": [{\"type\": \"beam\", \"style\": \"cheese\"}]}").path());
        assertEquals("$.layers[0].amount", effect("{\"layers\": [{\"type\": \"damage\"}]}").path());
        assertEquals("$.layers[0].from.offset[1]", effect("{\"layers\": [{\"preset\": \"laser\", \"from\": {\"offset\": [0, \"up\", 0]}}]}").path());
        assertEquals("$.layers[0].sound", effect("{\"layers\": [{\"type\": \"sound\", \"sound\": \"Boom!\"}]}").path());
        assertEquals("$.layers[0]", effect("{\"layers\": [{}]}").path());
        assertEquals("$", effect("{}").path());
        assertEquals("$", effect("[]").path());
    }

    @Test
    void aFieldFromAnotherLayerTypeIsRefused() {
        assertEquals("$.layers[0].amount", effect("{\"layers\": [{\"preset\": \"laser\", \"amount\": 5}]}").path());
        assertEquals("$.layers[0].color", effect("{\"layers\": [{\"type\": \"damage\", \"amount\": 5, \"color\": \"#ffffff\"}]}").path());
    }

    @Test
    void theCapsHold() {
        String layer = "{\"preset\": \"burst\"}";
        String many = Stream.generate(() -> layer).limit(EffectDef.MAX_LAYERS + 1).collect(Collectors.joining(","));
        assertTrue(effect("{\"layers\": [" + many + "]}").problem().contains("at most"));
        assertTrue(effect("{\"layers\": [{\"preset\": \"burst\", \"repeat\": {\"times\": 200, \"every\": 1}},"
                + "{\"preset\": \"burst\", \"repeat\": {\"times\": 200, \"every\": 1}},"
                + "{\"preset\": \"burst\", \"repeat\": {\"times\": 200, \"every\": 1}}]}").problem().contains("limit"));
        assertEquals("$.layers[0].at", effect("{\"layers\": [{\"preset\": \"burst\", \"at\": 999999}]}").path());
        assertEquals("$.layers[0].life", effect("{\"layers\": [{\"preset\": \"burst\", \"life\": 1e9}]}").path());
        assertEquals("$.layers[0].count", effect("{\"layers\": [{\"preset\": \"burst\", \"count\": 100000}]}").path());
        assertEquals("$.layers[0].repeat.times", effect("{\"layers\": [{\"preset\": \"burst\", \"repeat\": {\"times\": 100000}}]}").path());
        assertEquals("$.layers[0].repeat.times", effect("{\"layers\": [{\"preset\": \"burst\", \"repeat\": {\"times\": 100, \"every\": 1000}}]}").path());
        assertEquals("$.layers[0].radius", effect("{\"layers\": [{\"type\": \"break_blocks\", \"radius\": 50}]}").path());
        assertEquals("$.layers[0].radius", effect("{\"layers\": [{\"type\": \"damage\", \"amount\": 1, \"radius\": 5000}]}").path());
    }

    // timeline

    private static List<Integer> ticks(List<Timeline.Step> steps) {
        return steps.stream().map(Timeline.Step::tick).collect(Collectors.toList());
    }

    @Test
    void stepsComeDueInTimeOrder() {
        Timeline timeline = EffectDef.parse("{\"layers\": [{\"preset\": \"explosion\", \"at\": 30},"
                + "{\"preset\": \"charge_up\"}, {\"type\": \"damage\", \"at\": 30, \"amount\": 4}]}").timeline();
        assertEquals(List.of(0, 30, 30), ticks(timeline.steps()));
        assertEquals(Layer.Kind.VISUAL, timeline.steps().get(1).layer().kind);
        assertEquals(Layer.Kind.DAMAGE, timeline.steps().get(2).layer().kind);
        Timeline.Cursor cursor = timeline.cursor();
        assertEquals(List.of(0), ticks(cursor.due(0)));
        assertEquals(List.of(), ticks(cursor.due(29)));
        assertFalse(cursor.finished());
        assertEquals(List.of(30, 30), ticks(cursor.due(30)));
        assertTrue(cursor.finished());
        assertEquals(List.of(), ticks(cursor.due(9999)));
    }

    @Test
    void aLateLookCatchesUp() {
        Timeline.Cursor cursor = EffectDef.parse("{\"layers\": [{\"preset\": \"burst\", \"at\": 5, \"repeat\": {\"times\": 4, \"every\": 10}}]}")
                .timeline().cursor();
        assertEquals(List.of(5, 15, 25), ticks(cursor.due(27)));
        assertEquals(List.of(35), ticks(cursor.due(35)));
    }

    @Test
    void durationIsTheEndOfTheLastVisual() {
        Timeline timeline = EffectDef.parse("{\"layers\": [{\"preset\": \"burst\", \"life\": 18},"
                + "{\"preset\": \"shockwave\", \"at\": 40, \"life\": 25}, {\"type\": \"heal\", \"at\": 50, \"amount\": 1}]}").timeline();
        assertEquals(65, timeline.duration(Overrides.NONE));
        assertEquals(140, timeline.duration(Overrides.of(Map.of("life", 100))));
        assertFalse(timeline.lasting(Overrides.NONE));
        assertTrue(timeline.lasting(Overrides.of(Map.of("life", 0))));
        assertTrue(EffectDef.parse("{\"preset\": \"dome\"}").timeline().lasting(Overrides.NONE));
    }

    // overrides

    @Test
    void overridesChangeOnlyWhatTheyName() {
        Spec base = Catalog.preset("shockwave");
        Spec changed = Overrides.of(Map.of("color", "#ff0000", "scale", 2)).apply(base);
        assertEquals(base.color(0xFF0000).radius(base.radius() * 2).width(base.width() * 2), changed);
        assertEquals(0x123456, Overrides.of(Map.of("color", 0x123456)).apply(base).color());
        assertThrows(Problem.class, () -> Overrides.of(Map.of("sparkle", 1)));
    }

    // triggers

    @Test
    void triggersParse() {
        TriggerDef t = TriggerDef.parse("{\"on\": \"item_use\", \"match\": {\"item\": \"minecraft:blaze_rod\", \"item_name\": \"Staff\"},"
                + " \"play\": \"pack:zap\", \"cooldown\": 20, \"with\": {\"color\": \"#00ff00\"}}");
        assertEquals(TriggerDef.On.ITEM_USE, t.on);
        assertEquals(TriggerDef.At.LOOK, t.at);
        assertEquals("Staff", t.itemName);
        assertEquals(20, t.cooldown);
        assertEquals(TriggerDef.At.TARGET, TriggerDef.parse("{\"on\": \"kill\", \"play\": \"a:b\"}").at);
        assertEquals("right", TriggerDef.parse("{\"on\": \"block_click\", \"play\": \"a:b\"}").button);
        double[] box = TriggerDef.parse("{\"on\": \"enter_area\", \"play\": \"a:b\", \"area\": {\"min\": [10, 60, 10], \"max\": [0, 70, 0]}}").area;
        assertEquals(0, box[0]);
        assertEquals(71, box[4]);
    }

    @Test
    void triggerProblemsNameThePath() {
        assertEquals("$.on", trigger("{\"play\": \"a:b\"}").path());
        assertEquals("$.on", trigger("{\"on\": \"sneeze\", \"play\": \"a:b\"}").path());
        assertEquals("$.play", trigger("{\"on\": \"kill\"}").path());
        assertEquals("$.chance", trigger("{\"on\": \"kill\", \"play\": \"a:b\", \"chance\": 4}").path());
        assertEquals("$.match.block", trigger("{\"on\": \"kill\", \"play\": \"a:b\", \"match\": {\"block\": \"minecraft:stone\"}}").path());
        assertEquals("$.match.item", trigger("{\"on\": \"item_use\", \"play\": \"a:b\", \"match\": {\"item\": \"Blaze Rod\"}}").path());
        assertEquals("$.match.block", trigger("{\"on\": \"block_ambient\", \"play\": \"a:b\"}").path());
        assertEquals("$.area", trigger("{\"on\": \"enter_area\", \"play\": \"a:b\"}").path());
        assertEquals("$.with.width", trigger("{\"on\": \"kill\", \"play\": \"a:b\", \"with\": {\"width\": -3}}").path());
    }

    // definitions from files and from scripts

    @Test
    void runtimeDefinitionsSurviveAReloadPerOwner() {
        Definitions<String> defs = new Definitions<>();
        defs.files(Map.of("p:a", "file a", "p:b", "file b"));
        defs.define("kubejs", "p:a", "kube a");
        defs.define("modjs", "p:c", "mod c");
        defs.disable("kubejs", "p:b");
        assertEquals("kube a", defs.get("p:a"));
        assertNull(defs.get("p:b"));

        defs.files(Map.of("p:a", "file a2", "p:b", "file b2", "p:d", "file d"));
        assertEquals("kube a", defs.get("p:a"));
        assertNull(defs.get("p:b"));
        assertEquals("file d", defs.get("p:d"));

        defs.clear("kubejs");
        assertEquals("file a2", defs.get("p:a"));
        assertEquals("file b2", defs.get("p:b"));
        assertEquals("mod c", defs.get("p:c"));
    }

    @Test
    void theLastOwnerToDefineWins() {
        Definitions<String> defs = new Definitions<>();
        defs.define("one", "p:a", "first");
        defs.define("two", "p:a", "second");
        assertEquals("second", defs.get("p:a"));
        defs.define("one", "p:a", "third");
        assertEquals("third", defs.get("p:a"));
        assertTrue(defs.remove("one", "p:a"));
        assertEquals("second", defs.get("p:a"));
        assertThrows(Problem.class, () -> defs.define("one", "Not An Id", "x"));
    }

    // builders

    @Test
    void buildersWriteTheSameFormat() {
        EffectBuilder builder = new EffectBuilder()
                .layer(EffectBuilder.preset("laser").color(0x00FF00).from("self", 0, 1, 0).to("target"))
                .layer(EffectBuilder.layer("damage").at(10).set("amount", 6).repeat(3, 5));
        EffectDef def = EffectDef.parse(builder.json());
        assertEquals(2, def.layers().size());
        assertEquals(4, def.timeline().steps().size());
        TriggerDef t = TriggerDef.parse(new TriggerBuilder("kill", "a:b").match("entity", "#minecraft:undead").set("chance", 0.5).json());
        assertEquals("#minecraft:undead", t.entity);
    }

    // the example pack

    @Test
    void theExamplePackIsValid() throws IOException {
        Path data = Path.of("..", "examples", "datapack", "data");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(data)) {
            files = walk.filter(path -> path.toString().endsWith(".json")).collect(Collectors.toList());
        }
        int effects = 0, triggers = 0;
        for (Path file : files) {
            String path = file.toString().replace('\\', '/'), text = Files.readString(file, StandardCharsets.UTF_8);
            try {
                if (path.contains("/arceffects/effects/")) {
                    EffectDef.parse(text);
                    effects++;
                } else if (path.contains("/arceffects/triggers/")) {
                    TriggerDef.parse(text);
                    triggers++;
                }
            } catch (Problem problem) {
                throw new AssertionError(path + " " + problem.getMessage(), problem);
            }
        }
        assertTrue(effects >= 4 && triggers >= 4);
    }
}
