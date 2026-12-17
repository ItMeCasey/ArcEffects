package com.itmecasey.arceffects.script;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A checked effect definition: the layers of one {@code arceffects/effects/<name>.json}. */
public final class EffectDef {
    public static final int MAX_LAYERS = 64, MAX_STEPS = 512;

    private final List<Layer> layers;
    private final Timeline timeline;

    private EffectDef(List<Layer> layers) {
        this.layers = Collections.unmodifiableList(layers);
        this.timeline = new Timeline(layers);
    }

    public List<Layer> layers() {
        return layers;
    }

    public Timeline timeline() {
        return timeline;
    }

    /** Whether any layer changes the game and not just how it looks. */
    public boolean hasGameplay() {
        return layers.stream().anyMatch(layer -> layer.kind.gameplay());
    }

    public static EffectDef parse(String json) {
        return of(Json.parse(json));
    }

    /** From a tree of maps and lists, as {@link Json#parse} returns or a script hands over. Throws {@link Problem}. */
    public static EffectDef of(Object tree) {
        Fields root = new Fields("$", tree);
        List<Layer> layers = new ArrayList<>();
        if (root.has("layers")) {
            root.only(Set.of("layers"));
            if (!(root.raw("layers") instanceof List<?> list) || list.isEmpty()) {
                throw root.bad("layers", "expected a list of at least one layer in [ ]");
            }
            if (list.size() > MAX_LAYERS) {
                throw root.bad("layers", "an effect can have at most " + MAX_LAYERS + " layers, this one has " + list.size());
            }
            for (int i = 0; i < list.size(); i++) {
                layers.add(Layer.read("$.layers[" + i + "]", list.get(i)));
            }
        } else if (root.has("preset")) {
            // the short form: the whole file is one preset layer
            Map<String, Object> only = new HashMap<>();
            ((Map<?, ?>) tree).forEach((k, v) -> only.put(String.valueOf(k), v));
            if (only.containsKey("type") && !"preset".equals(only.get("type"))) {
                throw root.bad("type", "a file without \"layers\" is one preset");
            }
            layers.add(Layer.read("$", only));
        } else {
            throw new Problem("$", "an effect needs either \"layers\" or a \"preset\"");
        }
        int steps = layers.stream().mapToInt(layer -> layer.times).sum();
        if (steps > MAX_STEPS) {
            throw new Problem("$.layers", "with their repeats the layers come to " + steps + " steps, and the limit is " + MAX_STEPS);
        }
        return new EffectDef(layers);
    }
}
