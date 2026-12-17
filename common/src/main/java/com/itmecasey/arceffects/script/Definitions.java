package com.itmecasey.arceffects.script;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Everything defined under an id, from two places: datapack files, which are replaced as a whole on every reload, and what
 * scripts and mods define at runtime, kept apart per owner so a reload does not touch it and one owner can take back its own
 * definitions without disturbing another's. A runtime definition wins over a file, and a later one over an earlier one.
 */
public final class Definitions<T> {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    /** {@code value} is null when the owner has switched the id off. */
    private record Entry<T>(T value, long order) {
    }

    private Map<String, T> files = Map.of();
    private final Map<String, Map<String, Entry<T>>> owners = new LinkedHashMap<>();
    private long order;
    private Map<String, T> merged = Map.of();

    public synchronized void files(Map<String, T> loaded) {
        files = new HashMap<>(loaded);
        merge();
    }

    public synchronized void define(String owner, String id, T value) {
        put(owner, id, new Entry<>(Objects.requireNonNull(value), ++order));
    }

    /** Switches the id off, whether it comes from a file or another owner defined it earlier, until this owner lets go of it. */
    public synchronized void disable(String owner, String id) {
        put(owner, id, new Entry<>(null, ++order));
    }

    private void put(String owner, String id, Entry<T> entry) {
        if (owner == null || owner.isEmpty()) {
            throw new IllegalArgumentException("An owner is needed, such as your mod id");
        }
        if (id == null || !ID.matcher(id).matches()) {
            throw new Problem("$", "\"" + id + "\" is not an id; ids look like namespace:name, in lower case");
        }
        owners.computeIfAbsent(owner, key -> new LinkedHashMap<>()).put(id, entry);
        merge();
    }

    /** Takes back what this owner did to this id. True if there was anything. */
    public synchronized boolean remove(String owner, String id) {
        Map<String, Entry<T>> mine = owners.get(owner);
        boolean had = mine != null && mine.remove(id) != null;
        if (had) {
            merge();
        }
        return had;
    }

    /** Takes back everything this owner defined or switched off. */
    public synchronized void clear(String owner) {
        if (owners.remove(owner) != null) {
            merge();
        }
    }

    private void merge() {
        Map<String, T> out = new TreeMap<>(files);
        Map<String, Entry<T>> winners = new HashMap<>();
        for (Map<String, Entry<T>> mine : owners.values()) {
            mine.forEach((id, entry) -> winners.merge(id, entry, (a, b) -> a.order > b.order ? a : b));
        }
        winners.forEach((id, entry) -> {
            if (entry.value == null) {
                out.remove(id);
            } else {
                out.put(id, entry.value);
            }
        });
        merged = Collections.unmodifiableMap(out);
    }

    public synchronized T get(String id) {
        return merged.get(id);
    }

    /** Every id that is currently defined, in alphabetical order. */
    public synchronized Set<String> ids() {
        return merged.keySet();
    }

    /** A snapshot of everything currently defined, by id. */
    public synchronized Map<String, T> all() {
        return merged;
    }
}
