package com.itmecasey.arceffects.client;

import com.itmecasey.arceffects.api.Anchor;
import com.itmecasey.arceffects.api.ArcEffects;
import com.itmecasey.arceffects.net.CarryPayload;
import com.itmecasey.arceffects.net.PlayPayload;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;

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

    /** Takes the effect away at once, with no fade. */
    public static void remove(UUID id) {
        EffectManager.remove(id);
    }

    /** As {@link ArcEffects#carry}, on this client only: items riding a stream back from {@code to} into {@code from}. */
    public static void carry(Anchor from, Anchor to, List<ItemStack> items, int ticks) {
        ItemFlights.add(new CarryPayload(from, to, List.copyOf(items), ticks));
    }

    /** Ends the effect, fading it out. */
    public static void hide(UUID id) {
        EffectManager.stop(id);
    }
}
