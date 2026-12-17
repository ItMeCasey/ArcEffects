package com.itmecasey.arceffects.script;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Writes an effect definition in code, field for field the same as the JSON format.
 *
 * <pre>{@code
 * new EffectBuilder()
 *         .layer(EffectBuilder.preset("charge_up").set("life", 30).from("self"))
 *         .layer(EffectBuilder.layer("damage").at(30).set("amount", 6).set("radius", 4))
 * }</pre>
 */
public final class EffectBuilder {
    private final List<Object> layers = new ArrayList<>();

    public static LayerBuilder layer(String type) {
        return new LayerBuilder().set("type", type);
    }

    public static LayerBuilder preset(String name) {
        return new LayerBuilder().set("preset", name);
    }

    public EffectBuilder layer(LayerBuilder layer) {
        layers.add(new LinkedHashMap<>(layer.values));
        return this;
    }

    /** The definition as a tree of maps and lists. */
    public Map<String, Object> tree() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("layers", new ArrayList<>(layers));
        return out;
    }

    public String json() {
        return Json.write(tree());
    }

    /** Checks it. Throws {@link Problem} if something is wrong. */
    public EffectDef build() {
        return EffectDef.of(tree());
    }

    public static final class LayerBuilder {
        private final Map<String, Object> values = new LinkedHashMap<>();

        public LayerBuilder set(String key, Object value) {
            values.put(key, value);
            return this;
        }

        public LayerBuilder at(int tick) {
            return set("at", tick);
        }

        public LayerBuilder color(int rgb) {
            return set("color", String.format(Locale.ROOT, "#%06x", rgb & 0xFFFFFF));
        }

        public LayerBuilder from(String anchor) {
            return set("from", anchor);
        }

        public LayerBuilder from(String anchor, double x, double y, double z) {
            return set("from", pos(anchor, x, y, z));
        }

        public LayerBuilder to(String anchor) {
            return set("to", anchor);
        }

        public LayerBuilder to(String anchor, double x, double y, double z) {
            return set("to", pos(anchor, x, y, z));
        }

        public LayerBuilder repeat(int times, int every) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("times", times);
            out.put("every", every);
            return set("repeat", out);
        }

        private static Map<String, Object> pos(String anchor, double x, double y, double z) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("at", anchor);
            out.put("offset", Arrays.asList(x, y, z));
            return out;
        }
    }
}
