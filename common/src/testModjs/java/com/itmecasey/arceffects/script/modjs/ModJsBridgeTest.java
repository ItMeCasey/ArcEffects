package com.itmecasey.arceffects.script.modjs;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.script.Definitions;
import com.itmecasey.arceffects.script.EffectDef;
import com.itmecasey.arceffects.script.Overrides;
import com.itmecasey.arceffects.script.TriggerDef;
import com.itmecasey.modjs.script.BindingProvider;
import com.itmecasey.modjs.script.ExtraBindings;
import com.itmecasey.modjs.script.ScriptManager;
import com.itmecasey.modjs.script.ScriptType;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;

/** The script global, run in real Rhino through stand-ins for ModJS's hook. */
class ModJsBridgeTest {
    /** Stands in for a player: the backend gets back the very object the script passed. */
    public static final class FakePlayer {
        public String getName() {
            return "Steve";
        }
    }

    static final class FakeBackend implements Backend {
        final Definitions<EffectDef> effects = new Definitions<>();
        final Definitions<TriggerDef> triggers = new Definitions<>();
        final List<String> log = new ArrayList<>();
        final List<PlayRequest> plays = new ArrayList<>();
        final List<String> views = new ArrayList<>();
        final Set<UUID> running = new TreeSet<>();
        final Map<String, List<Listener>> listeners = new HashMap<>();

        record Listener(boolean start, Consumer<ScriptEffectEvent> call) {
        }

        public void define(String owner, String id, Map<String, Object> effect) {
            effects.define(owner, id, EffectDef.of(effect));
        }

        public void trigger(String owner, String id, Map<String, Object> trigger) {
            triggers.define(owner, id, TriggerDef.of(trigger));
        }

        public boolean removeEffect(String owner, String id) {
            return effects.remove(owner, id);
        }

        public boolean removeTrigger(String owner, String id) {
            return triggers.remove(owner, id);
        }

        public void disableEffect(String owner, String id) {
            effects.disable(owner, id);
        }

        public void disableTrigger(String owner, String id) {
            triggers.disable(owner, id);
        }

        public void clear(String owner) {
            effects.clear(owner);
            triggers.clear(owner);
            listeners.remove(owner);
        }

        public Set<String> effectIds() {
            return effects.ids();
        }

        public Set<String> triggerIds() {
            return triggers.ids();
        }

        public Set<String> presetNames() {
            return Catalog.presets().keySet();
        }

        public ScriptHandle play(PlayRequest request) {
            if (request.effect() instanceof String name && effects.get(name) == null && !Catalog.presets().containsKey(name)) {
                throw new IllegalArgumentException("there is no effect called '" + name + "'");
            }
            if (request.effect() instanceof Map<?, ?> inline) {
                EffectDef.of(inline);
            }
            Overrides.of(request.overrides());
            plays.add(request);
            UUID id = UUID.randomUUID();
            running.add(id);
            return new ScriptHandle(id, String.valueOf(request.effect()), () -> running.contains(id), () -> running.remove(id));
        }

        public int stopAll(String effect) {
            int n = running.size();
            running.clear();
            return n;
        }

        public void listen(String owner, boolean start, Consumer<ScriptEffectEvent> listener) {
            listeners.computeIfAbsent(owner, key -> new ArrayList<>()).add(new Listener(start, listener));
        }

        void emit(boolean start, String effect, Object player, String reason) {
            ScriptEffectEvent event = new ScriptEffectEvent(new ScriptHandle(UUID.randomUUID(), effect, () -> start, () -> false),
                    player, player, null, 1, 2, 3, "minecraft:overworld", reason);
            listeners.values().forEach(list -> List.copyOf(list).forEach(l -> {
                if (l.start == start) {
                    l.call.accept(event);
                }
            }));
        }

        public void clouds(Object who, String style) {
            views.add("clouds " + name(who) + " " + style);
        }

        public void screen(String kind, Object who, float amount, int ticks, int rgb) {
            views.add(kind + " " + name(who) + " " + amount + " " + ticks + " " + Integer.toHexString(rgb));
        }

        private static String name(Object who) {
            return who == null ? "everyone" : who instanceof FakePlayer player ? player.getName() : String.valueOf(who);
        }

        public void log(String message) {
            log.add(message);
        }
    }

    private FakeBackend backend;
    private ScriptableObject scope;

    @BeforeEach
    void setUp() {
        ExtraBindings.PROVIDERS.clear();
        backend = new FakeBackend();
        assertTrue(ModJsBridge.install(() -> backend));
        assertEquals(1, ExtraBindings.PROVIDERS.size());
        scope = scope(ScriptType.SERVER);
    }

    /** What ModJS does on every (re)load of a script type: a fresh scope, with every provider asked for its globals. */
    private ScriptableObject scope(ScriptType type) {
        ScriptManager.of(type).errors().clear();
        Context cx = enter();
        try {
            ScriptableObject fresh = cx.initSafeStandardObjects();
            for (BindingProvider provider : ExtraBindings.PROVIDERS) {
                provider.install(type, cx, fresh);
            }
            ScriptableObject.putProperty(fresh, "player", Context.javaToJS(new FakePlayer(), fresh));
            return fresh;
        } finally {
            Context.exit();
        }
    }

    private static Context enter() {
        Context cx = Context.enter();
        cx.setLanguageVersion(Context.VERSION_ES6);
        cx.setOptimizationLevel(-1);
        return cx;
    }

    private Object run(String script) {
        return run(scope, script);
    }

    private Object run(ScriptableObject in, String script) {
        Context cx = enter();
        try {
            Object result = cx.evaluateString(in, script, "boom.js", 1, null);
            return Context.jsToJava(result, Object.class);
        } finally {
            Context.exit();
        }
    }

    @Test
    void definesAnEffectFromAJsObject() {
        assertEquals(true, run("ArcEffects.define('mypack:boom', {layers: [{preset: 'explosion', color: '#40ff60'},"
                + " {type: 'damage', at: 5, amount: 8, radius: 4, repeat: {times: 3, every: 4}}]})"));
        EffectDef def = backend.effects.get("mypack:boom");
        assertNotNull(def);
        assertEquals(2, def.layers().size());
        assertEquals(3, def.layers().get(1).times);
        assertTrue(backend.log.isEmpty(), backend.log.toString());
    }

    @Test
    void jsExpressionsAndUndefinedAreFine() {
        assertEquals(true, run("let pre = 'explo'; let c; ArcEffects.define('mypack:boom', {preset: pre + 'sion', color: c, radius: 6 / 2})"));
    }

    @Test
    void aMistakeInADefinitionIsNamedWithFileAndLine() {
        assertEquals(false, run("\n\nArcEffects.define('mypack:boom', {layers: [{preset: 'laser'}, {preset: 'dome', radius: -4}]})"));
        assertEquals(1, backend.log.size());
        assertEquals("ArcEffects.define('mypack:boom'): layers[1].radius: must be between 0 and 128, got -4 (boom.js line 3)", backend.log.get(0));
        assertEquals(backend.log, ScriptManager.of(ScriptType.SERVER).errors(), "it shows in /modjs errors too");
    }

    @Test
    void aMistakeDoesNotStopTheRestOfTheScript() {
        run("ArcEffects.define('mypack:bad', {preset: 'nope'}); ArcEffects.define('mypack:good', {preset: 'laser'})");
        assertEquals(Set.of("mypack:good"), backend.effects.ids());
    }

    @Test
    void wrongKindsOfArgumentAreExplained() {
        assertEquals(false, run("ArcEffects.define('mypack:boom')"));
        assertEquals(false, run("ArcEffects.define('mypack:boom', {preset: function () {}})"));
        assertEquals(false, run("ArcEffects.define('BAD ID', {preset: 'laser'})"));
        assertEquals(false, run("var a = {}; a.self = a; ArcEffects.define('mypack:loop', a)"));
        assertTrue(backend.log.get(0).contains("the second thing is the effect"), backend.log.get(0));
        assertTrue(backend.log.get(1).contains("preset is a function"), backend.log.get(1));
        assertTrue(backend.log.get(2).contains("is not an id"), backend.log.get(2));
        assertTrue(backend.log.get(3).contains("nested too deeply"), backend.log.get(3));
    }

    @Test
    void theSameMistakeIsLoggedOnce() {
        run("for (var i = 0; i < 50; i++) ArcEffects.define('mypack:bad', {preset: 'nope'})");
        assertEquals(1, backend.log.size());
    }

    @Test
    void triggers() {
        assertEquals(true, run("ArcEffects.trigger('mypack:staff', {on: 'item_use', match: {item: 'minecraft:blaze_rod', sneaking: true}, play: 'mypack:boom', cooldown: 20, with: {scale: 2}})"));
        TriggerDef def = backend.triggers.get("mypack:staff");
        assertEquals("minecraft:blaze_rod", def.item);
        assertEquals(20, def.cooldown);
        assertEquals(true, run("ArcEffects.trigger('mypack:room', {on: 'enter_area', area: {min: [0, 60, 0], max: [10, 70, 10]}, play: 'mypack:boom'})"));
        assertEquals(false, run("ArcEffects.trigger('mypack:typo', {on: 'item_usee', play: 'mypack:boom'})"));
        assertTrue(backend.log.get(0).contains("\"item_usee\" is not one of"), backend.log.get(0));
    }

    @Test
    void playWithPlayerAndLook() {
        assertEquals(true, run("ArcEffects.define('mypack:void_strike', {preset: 'explosion'});"
                + "ArcEffects.play('mypack:void_strike').at(player).toLook(32).color('#8a2bff').start().running()"));
        PlayRequest play = backend.plays.get(0);
        assertEquals("mypack:void_strike", play.effect());
        assertTrue(play.at() instanceof FakePlayer, String.valueOf(play.at()));
        assertEquals(32.0, play.look());
        assertEquals(0x8a2bff, play.overrides().get("color"));
    }

    @Test
    void placesComeInManyShapes() {
        run("ArcEffects.play('laser').from(player).to(1, 2.5, 3).width(2).start()");
        run("ArcEffects.play('laser').from([4, 5, 6]).to({x: 7, y: 8, z: 9}).start()");
        run("ArcEffects.play('explosion').at('Steve').dimension('minecraft:the_nether').start()");
        assertArrayEquals(new double[] {1, 2.5, 3}, (double[]) backend.plays.get(0).to());
        assertEquals(2.0, backend.plays.get(0).overrides().get("width"));
        assertArrayEquals(new double[] {4, 5, 6}, (double[]) backend.plays.get(1).from());
        assertArrayEquals(new double[] {7, 8, 9}, (double[]) backend.plays.get(1).to());
        assertEquals("Steve", backend.plays.get(2).at());
        assertEquals("minecraft:the_nether", backend.plays.get(2).dimension());
        assertTrue(backend.log.isEmpty(), backend.log.toString());
    }

    @Test
    void anInlineEffect() {
        run("ArcEffects.play({layers: [{type: 'orb', life: 20}]}).at(0, 64, 0).start()");
        assertTrue(backend.plays.get(0).effect() instanceof Map);
    }

    @Test
    void everyOverride() {
        run("ArcEffects.play('laser').from(player).to(0,0,0).color(0xff0000).width(2).radius(3).intensity(1.5).speed(2).count(4.6).life(39.7).light(8).scale(2).start()");
        assertEquals(Map.of("color", 0xff0000, "width", 2.0, "radius", 3.0, "intensity", 1.5, "speed", 2.0, "count", 5.0, "life", 40.0, "light", 8.0, "scale", 2.0),
                backend.plays.get(0).overrides());
    }

    @Test
    void aBadValueInAChainPlaysNothingAndTheHandleIsSafe() {
        assertEquals(false, run("var h = ArcEffects.play('laser').from(player).to(0, 0, 0).color('purple').width('wide').start(); h.stop() || h.running()"));
        assertTrue(backend.plays.isEmpty());
        assertEquals("ArcEffects.color: a color is written '#9b5cff' (or 0x9b5cff); got the text 'purple' (boom.js line 1)", backend.log.get(0));
        assertEquals("ArcEffects.width: expected a number, got the text 'wide' (boom.js line 1)", backend.log.get(1));
    }

    @Test
    void badPlacesAreExplained() {
        run("ArcEffects.play('laser').to(1, 'two', 3).start()");
        run("ArcEffects.play('laser').to([1, 2]).start()");
        run("ArcEffects.play('laser').to({x: 1}).start()");
        run("ArcEffects.play('laser').at(null).start()");
        assertTrue(backend.plays.isEmpty());
        assertTrue(backend.log.get(0).contains("y has to be a number, and got the text 'two'"), backend.log.get(0));
        assertTrue(backend.log.get(1).contains("needs three numbers"), backend.log.get(1));
        assertTrue(backend.log.get(2).contains("needs x, y and z"), backend.log.get(2));
        assertTrue(backend.log.get(3).contains("got nothing"), backend.log.get(3));
    }

    @Test
    void whatTheGameRefusesIsReportedAndNotThrown() {
        assertEquals(false, run("ArcEffects.play('mypack:missing').at(0, 0, 0).start().running()"));
        assertTrue(backend.log.get(0).startsWith("ArcEffects.play('mypack:missing'): there is no effect called 'mypack:missing'"), backend.log.get(0));
    }

    @Test
    void handlesStop() {
        assertEquals(true, run("var h = ArcEffects.play('dome').at(0, 64, 0).start(); h.running() && h.stop() && !h.running()"));
        assertEquals(1, ((Number) run("ArcEffects.play('dome').at(0, 64, 0).start(); ArcEffects.stop()")).intValue());
        assertEquals(1, ((Number) run("ArcEffects.stop(ArcEffects.play('dome').at(0, 64, 0).start())")).intValue());
    }

    @Test
    void listenersGetTheEvent() {
        run("var heard = []; ArcEffects.on('start', e => heard.push('start ' + e.effect + ' ' + e.player.name + ' ' + e.x));"
                + "ArcEffects.on('end', 'mypack:boom', function (e) { heard.push('end ' + e.effect + ' ' + e.reason + ' ' + e.dimension); });");
        backend.emit(true, "mypack:boom", new FakePlayer(), "");
        backend.emit(false, "mypack:other", null, "finished");
        backend.emit(false, "mypack:boom", null, "stopped");
        assertEquals("start mypack:boom Steve 1|end mypack:boom stopped minecraft:overworld", run("heard.join('|')"));
    }

    @Test
    void aListenerThatThrowsIsReportedAndDoesNotEscape() {
        run("ArcEffects.on('start', e => { e.nope.nope = 1; });");
        backend.emit(true, "mypack:boom", null, "");
        backend.emit(true, "mypack:boom", null, "");
        assertEquals(1, backend.log.size());
        assertTrue(backend.log.get(0).startsWith("ArcEffects.on('start'): the function failed:"), backend.log.get(0));
    }

    @Test
    void anUnknownEventOrAMissingFunctionIsExplained() {
        assertEquals(false, run("ArcEffects.on('explode', e => 1)"));
        assertEquals(false, run("ArcEffects.on('start', 5)"));
        assertTrue(backend.log.get(0).contains("the events are 'start' and 'end'"), backend.log.get(0));
        assertTrue(backend.log.get(1).contains("the last thing is the function to call"), backend.log.get(1));
    }

    @Test
    void cloudsAndScreenEffects() {
        run("ArcEffects.clouds('storm'); ArcEffects.clouds(player, 'sunset'); ArcEffects.clouds('all', 'off');"
                + "ArcEffects.shake(player, 6); ArcEffects.shake('all', 3, 40); ArcEffects.recoil(player, 5, 8); ArcEffects.fov(player, -10, 20);"
                + "ArcEffects.flash(player, '#ff0000'); ArcEffects.flash(player, '#00ff00', 30, 0.5);");
        assertEquals(List.of("clouds everyone storm", "clouds Steve sunset", "clouds everyone off", "shake Steve 6.0 12 0", "shake all 3.0 40 0",
                "recoil Steve 5.0 8 0", "fov Steve -10.0 20 0", "flash Steve 1.0 12 ff0000", "flash Steve 0.5 30 ff00"), backend.views);
        assertEquals(false, run("ArcEffects.shake(player, 900)"));
        assertEquals(false, run("ArcEffects.flash(player, '#ff0000', 0)"));
    }

    @Test
    void reloadingServerScriptsDropsTheirDefinitionsAndListenersAndKeepsStartupOnes() {
        ScriptableObject startup = scope(ScriptType.STARTUP);
        run(startup, "ArcEffects.define('mypack:from_startup', {preset: 'laser'})");
        run("ArcEffects.define('mypack:boom', {preset: 'explosion'}); ArcEffects.trigger('mypack:staff', {on: 'item_use', play: 'mypack:boom'}); ArcEffects.on('start', e => 1);");
        assertEquals(Set.of("mypack:boom", "mypack:from_startup"), backend.effects.ids());
        assertEquals(1, backend.listeners.get("modjs:server").size());

        scope = scope(ScriptType.SERVER);
        assertEquals(Set.of("mypack:from_startup"), backend.effects.ids());
        assertTrue(backend.triggers.ids().isEmpty());
        assertFalse(backend.listeners.containsKey("modjs:server"));
    }

    @Test
    void disableAndRemove() {
        backend.effects.files(Map.of("pack:a", EffectDef.parse("{\"preset\": \"laser\"}")));
        assertEquals(true, run("ArcEffects.disableEffect('pack:a') && !ArcEffects.exists('pack:a')"));
        assertEquals(true, run("ArcEffects.removeEffect('pack:a') && ArcEffects.exists('pack:a')"));
        assertEquals(true, run("ArcEffects.trigger('pack:t', {on: 'kill', play: 'pack:a'}) && ArcEffects.removeTrigger('pack:t') && ArcEffects.triggers().length == 0"));
        assertEquals(true, run("ArcEffects.disableTrigger('pack:t') && ArcEffects.presets().length > 20 && ArcEffects.effects()[0] == 'pack:a'"));
    }

    @Test
    void clientScriptsGetNoGlobal() {
        assertEquals("undefined", run(scope(ScriptType.CLIENT), "typeof ArcEffects"));
    }

    /** Every script in docs/scripting.md parses, so a pack maker can paste it. */
    @Test
    void theExamplesInTheDocsAreValidScripts() throws IOException {
        Matcher blocks = Pattern.compile("```js\\r?\\n(.*?)```", Pattern.DOTALL).matcher(Files.readString(Path.of("../docs/scripting.md")));
        int n = 0;
        while (blocks.find()) {
            Context cx = enter();
            try {
                cx.compileString(blocks.group(1), "docs block " + ++n, 1, null);
            } finally {
                Context.exit();
            }
        }
        assertTrue(n > 5);
    }

    // ---- without ModJS

    /** Loads the bridge's own classes itself, and has never heard of ModJS or Rhino. */
    static final class NoModJs extends ClassLoader {
        NoModJs() {
            super(ModJsBridgeTest.class.getClassLoader());
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            if (name.startsWith("com.itmecasey.modjs.") || name.startsWith("org.mozilla.")) {
                throw new ClassNotFoundException(name);
            }
            if (!name.startsWith("com.itmecasey.arceffects.script.modjs.")) {
                return super.loadClass(name, resolve);
            }
            Class<?> loaded = findLoadedClass(name);
            if (loaded != null) {
                return loaded;
            }
            try (InputStream in = getParent().getResourceAsStream(name.replace('.', '/') + ".class")) {
                if (in == null) {
                    throw new ClassNotFoundException(name);
                }
                byte[] bytes = in.readAllBytes();
                return defineClass(name, bytes, 0, bytes.length);
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }

    @Test
    void theModRunsWithoutModJs() throws Exception {
        NoModJs loader = new NoModJs();
        Class<?> bridge = loader.loadClass(ModJsBridge.class.getName());
        assertTrue(bridge.getClassLoader() == loader);
        Method install = bridge.getMethod("install", java.util.function.Supplier.class);
        boolean[] asked = {false};
        java.util.function.Supplier<Object> backendSupplier = () -> {
            asked[0] = true;
            throw new AssertionError("nothing should be built without ModJS");
        };
        int before = ExtraBindings.PROVIDERS.size();
        assertEquals(false, install.invoke(null, backendSupplier));
        assertFalse(asked[0]);
        assertEquals(before, ExtraBindings.PROVIDERS.size());
    }

    @Test
    void onlyTheBridgePackageKnowsAboutModJs() throws IOException {
        List<Path> offenders = new ArrayList<>();
        for (String root : new String[] {"../common/src/main/java", "../version-26.3/src/main/java"}) {
            try (var walk = Files.walk(Path.of(root))) {
                for (Path file : walk.filter(p -> p.toString().endsWith(".java")).toList()) {
                    String source = Files.readString(file, StandardCharsets.UTF_8);
                    if (source.contains("import org.mozilla.") || source.contains("import com.itmecasey.modjs.")) {
                        offenders.add(file);
                    }
                }
            }
        }
        assertEquals(List.of(), offenders, "ModJS and Rhino are reached by reflection only");
    }
}
