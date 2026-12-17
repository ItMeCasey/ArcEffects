package com.itmecasey.modjs.script;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Test stand-in for the part of ModJS's class of the same name that bridges use. */
public final class ScriptManager {
    private static final Map<ScriptType, ScriptManager> MANAGERS = new EnumMap<>(ScriptType.class);
    private final List<String> errors = new ArrayList<>();

    public static synchronized ScriptManager of(ScriptType type) {
        return MANAGERS.computeIfAbsent(type, key -> new ScriptManager());
    }

    public void addError(String message) {
        errors.add(message);
    }

    public List<String> errors() {
        return errors;
    }
}
