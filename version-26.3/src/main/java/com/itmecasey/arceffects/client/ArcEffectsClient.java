package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.net.PlayPayload;
import java.util.UUID;

/**
 * For effects a client works out for itself, with no message from the server: a beam that shows while a player holds a
 * tool down, say. Client side only.
 */
public final class ArcEffectsClient {
    private ArcEffectsClient() {
    }

    /** Starts the effect under this id, or changes it in place if it is already showing. Cheap enough to call every tick. */
    public static void show(UUID id, ArcEffects.Builder effect) {
        PlayPayload built = effect.message();
        EffectManager.play(new PlayPayload(id, built.spec(), built.anchors()));
    }

    /** Ends the effect, fading it out. */
    public static void hide(UUID id) {
        EffectManager.stop(id);
    }
}
