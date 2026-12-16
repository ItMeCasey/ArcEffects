# Arc Effects

A Minecraft library mod for beams, lightning, fire, water, shockwaves and other effects. NeoForge 26.3, requires Barely Core.

```java
// on the server; everyone who can see it gets it
ArcEffects.preset("flamethrower")
        .from(Anchor.hand(player, hand))
        .to(Anchor.middle(target))
        .life(60)
        .play(level);

// fire, water and the flamethrower build their whole palette from one color
ArcEffects.preset("flamethrower").color(0x2070FF)
        .from(Anchor.hand(player, hand)).to(Anchor.middle(target)).play(level);

// radius is the size (a flame's height, an explosion's fireball); width makes it fatter or thinner
ArcEffects.preset("campfire").radius(2.0f).width(0.8f).color(0x30E050)
        .from(Anchor.center(pos)).play(level);

ScreenEffects.hitMarker(player, 0xFF3030);   // or with ScreenEffects.Surface.CLOTH, METAL or SHIELD for that sound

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
  charge_up, orbit, dissolve, materialize, explosion, mushroom, water_explosion, bullet, pulse, hit_marker,
  candle, torch, campfire, bonfire, lightning_strike, tornado, smoke_column
- **Screen:** shake, recoil, FOV kick, edge flash, crosshair hit marker

## Light and sound

```java
ArcEffects.preset("campfire").light(9)      // lights the blocks around it in its own color, 9 blocks out
        .from(Anchor.center(pos)).play(level);
ArcEffects.preset("laser").silent();        // every preset has a sound; .sound("railgun") borrows another one
```

Light is off unless asked for, and is drawn on the client: it does not change the world's light levels. Beams that can be
held loop their sound when the effect lasts 40 ticks or more.

## Clouds

A generated cloud layer that replaces vanilla's: `/arcclouds fluffy` (also `overcast`, `storm`, `sunset`, `swirl`, and `off`),
or `ArcClouds.set(style)` from a mod. They darken when it rains and again in a thunderstorm.

## Particles

Arc Effects has its own version of every vanilla particle. It is off by default: `/arcparticles on` swaps them in on your
client (`/arcparticles off` swaps back), and a mod can do the same with `ArcParticles.setEnabled(true)`. Particles added by
other mods are never touched.

`python scripts/gallery.py` plays every preset on a hidden client and saves frames to `art/frames/`.
See `PLAN.md` for the design and the visual rules.
