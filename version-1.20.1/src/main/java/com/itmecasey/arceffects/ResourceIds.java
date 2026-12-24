package com.itmecasey.arceffects;

import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;

/** Makes resource ids on Minecraft 1.20.1, where Forge has deprecated the constructors and only newer Forge has other names for them. */
public final class ResourceIds {
    private ResourceIds() {
    }

    /** The id written as {@code namespace:path}, or as a path alone for Minecraft's own. */
    public static ResourceLocation of(String id) {
        ResourceLocation parsed = ResourceLocation.tryParse(id);
        if (parsed == null) {
            throw new ResourceLocationException("Not a valid resource id: " + id);
        }
        return parsed;
    }

    public static ResourceLocation of(String namespace, String path) {
        ResourceLocation built = ResourceLocation.tryBuild(namespace, path);
        if (built == null) {
            throw new ResourceLocationException("Not a valid resource id: " + namespace + ":" + path);
        }
        return built;
    }
}
