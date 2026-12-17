package com.itmecasey.arceffects.script.modjs;

import java.util.Map;

/**
 * One {@code ArcEffects.play(...)} as the script described it. Places are whatever the script passed, with {@code {x, y, z}}
 * objects and {@code [x, y, z]} arrays already turned into a {@code double[3]}; the {@link Backend} knows the rest (players,
 * entities, block positions).
 *
 * @param effect an effect id or preset name as a String, or an effect definition as a Map
 * @param look how far to look for the end point, or null if the script did not ask for that
 * @param dimension the dimension id to play in, or null
 */
public record PlayRequest(Object effect, Object at, Object from, Object to, Double look, String dimension, Map<String, Object> overrides) {
}
