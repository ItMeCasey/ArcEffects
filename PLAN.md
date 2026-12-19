# Arc Effects

A library mod: other mods ask it to draw beams, lightning, areas and attached effects. It adds no items or blocks, so there
are no recipe-viewer or SMWTI/Jade pages. ModJS (and then KubeJS) support is part of the first release.

First target: NeoForge 26.3, on Barely Core. Side: both (server sends, client draws). License: MIT.

## How it fits together

- `common/.../core`: every effect, as pure Java. An effect reads a `Ctx` and writes soft quads into a `Canvas`. No Minecraft
  classes, so all of it is unit tested.
- `version-26.3/.../api`: what other mods call (`ArcEffects`, `Anchor`).
- `version-26.3/.../client`: resolves anchors each frame and draws the canvas with two render types (additive glow, normal-blend shade).
- `neoforge-26.3`: entry point and the hooks Core has no counterpart for (level geometry, camera, HUD).

A beam is **path x style x modifiers**. Areas and attached effects are single effects by id. `Catalog` lists all of them.

## Visual rules

Each comes from something that looked bad in Arc Driller or Arc Rifle. New effects follow them, and are not done until their
gallery frames (`python scripts/gallery.py`) have been looked at, at night and in daylight.

1. No square ends. Every stroke ends in a round cap or fades to nothing.
2. Soft cross-section with a Gaussian-like falloff over several columns, never a linear two-quad ramp.
3. Every stroke is halo + body + core, and the core is near white. Under them sits a faint normal-blend shade, or the effect
   washes out against a bright sky.
4. Stroke width is capped by distance to the camera, so a beam leaving the player's hand does not fill the screen.
5. Wobble is small compared to length and zero at both ends. A beam seen nearly end-on must not curl into a hook.
6. Lightning has hierarchy: one clearly dominant bolt, thinner branches, spread capped by length. Never a ball of equal scribbles.
7. A beam visibly starts at its source and visibly lands: both ends get a glow unless switched off.
8. Nothing pops in or out: everything has a fade-in and a fade-out.
9. No depth write. Blocks hide effects; effects do not cut notches in each other.
10. Frame budget: 300 fps minimum with 20 of the same effect on screen. Measured with `python scripts/gallery.py bench night`.
    An effect that misses this is not done, however good it looks.
