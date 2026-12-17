package com.itmecasey.modjs.script;

import org.mozilla.javascript.Context;
import org.mozilla.javascript.ScriptableObject;

/** Test stand-in for ModJS's interface of the same name. */
@FunctionalInterface
public interface BindingProvider {
    void install(ScriptType type, Context cx, ScriptableObject scope);
}
