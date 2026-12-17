package com.itmecasey.modjs.script;

import java.util.ArrayList;
import java.util.List;

/** Test stand-in for ModJS's class of the same name. */
public final class ExtraBindings {
    public static final List<BindingProvider> PROVIDERS = new ArrayList<>();

    private ExtraBindings() {
    }

    public static void register(BindingProvider provider) {
        PROVIDERS.add(provider);
    }
}
