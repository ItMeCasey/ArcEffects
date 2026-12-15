# Arc Effects

A Minecraft library mod for beams, lightning, fire, water, shockwaves and other effects. NeoForge 26.3, requires Barely Core.

```java
// on the server; everyone who can see it gets it
ArcEffects.preset("flamethrower")
        .from(Anchor.hand(player, hand))
        .to(Anchor.middle(target))
        .life(60)
        .play(level);

// or mix a path and a style
ArcEffects.beam("helix", "lightning").color(0x9B5CFF)
        .from(Anchor.middle(a)).to(Anchor.middle(b))
        .with(Spec.SPARKS).life(20).play(level);

ScreenEffects.flash(player, 0xFF3020, 1.0f, 40);
```

- **Paths:** straight, wave, helix, bezier, sag, ricochet, chain
- **Styles:** plasma, lightning, laser, glitch, railgun, tether, motes, rings, fire, water, flamethrower
- **Presets:** plasma, lightning, laser, helix, railgun, tether, drain, tractor, glitch, chain, bezier, ricochet, fire, water,
  flamethrower, orbs, shockwave, burst, scorch, pillar, dome, vortex, portal, web, ground_crawl, trail, crackle, outline_arcs,
  charge_up, orbit, dissolve, materialize
- **Screen:** shake, recoil, FOV kick, edge flash

`python scripts/gallery.py` plays every preset on a hidden client and saves frames to `art/frames/`.
See `PLAN.md` for the design and the visual rules.
