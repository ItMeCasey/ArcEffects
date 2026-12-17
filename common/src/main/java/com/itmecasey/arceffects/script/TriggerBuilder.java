package com.itmecasey.arceffects.script;

import java.util.LinkedHashMap;
import java.util.Map;

/** Writes a trigger definition in code, field for field the same as the JSON format. */
public final class TriggerBuilder {
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final Map<String, Object> match = new LinkedHashMap<>();

    public TriggerBuilder(String on, String play) {
        values.put("on", on);
        values.put("play", play);
    }

    public TriggerBuilder set(String key, Object value) {
        values.put(key, value);
        return this;
    }

    public TriggerBuilder match(String key, Object value) {
        match.put(key, value);
        return this;
    }

    public Map<String, Object> tree() {
        Map<String, Object> out = new LinkedHashMap<>(values);
        if (!match.isEmpty()) {
            out.put("match", new LinkedHashMap<>(match));
        }
        return out;
    }

    public String json() {
        return Json.write(tree());
    }

    /** Checks it. Throws {@link Problem} if something is wrong. */
    public TriggerDef build() {
        return TriggerDef.of(tree());
    }
}
