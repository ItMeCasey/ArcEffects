# Arc Effects

[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/yxwzDjvJUx)

```gradle
// private Maven, same login as Barely Core
implementation 'com.itmecasey:arceffects:26.3-neoforge-2026.12.2'
```

A Minecraft library mod for beams, lightning, fire, water, shockwaves and other effects. NeoForge, Forge and Fabric on 26.4, 26.3,
26.2, 26.1.2 and 1.21.1, and Forge and Fabric on 1.20.1. Requires Barely Core.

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

## Beams on tools

```java
// a beam from a particular barrel to whatever the player is looking at, found again every frame
Anchor muzzle = Anchor.hand(player, hand, firstPersonOffset, thirdPersonOffset);
UUID id = ArcEffects.preset("drill").from(muzzle).to(Anchor.look(player, 6))
        .spread(1.28f)                      // wider at the block end
        .power(0.5f)                        // thicker lightning
        .colors(0x7A1FB8, 0xFF2E5C, 0xFFC9C0).arcColors(0x16B8E8, 0xD8FFFF)
        .play(level);

ArcEffects.update(level, pos, id, newBuilder);                   // change it without restarting it
ArcEffects.carry(level, muzzle, Anchor.center(pos), pos.getCenter(), drops, 16);   // items riding it home
```

An effect with `life(0)` lasts until `ArcEffects.stop`. The server keeps track of it, so players who join or walk up later see
it, and stopping it reaches players who have since walked away.

For a beam the client can work out by itself, `ArcEffectsClient.show(id, builder)` and `hide(id)` do the same with no packets.

The presets `drill`, `drill_fan`, `rifle` and `rifle_jump` draw what Arc Driller and Arc Rifle draw. `python scripts/compare.py`
pixel-diffs them against the real mods.

## Light and sound

```java
ArcEffects.preset("campfire").light(9)      // lights the blocks around it in its own color, 9 blocks out
        .from(Anchor.center(pos)).play(level);
ArcEffects.preset("laser").silent();        // every preset has a sound; .sound("railgun") borrows another one
```

Presets made of light, fire or electricity come with a light already (`.light(0)` turns it off); water, smoke and effects built
with `beam(path, style)` have none unless asked for. Light and is drawn on the client: it does not change the world's light levels. Beams that can be
held loop their sound when the effect lasts 40 ticks or more.

## Effects without Java

Modpack makers write effects and the things that set them off as datapack JSON: layered timelines of presets, beams, sparks,
sounds, screen shake and gameplay actions, with `/reload` to see changes. Start with [docs/effects.md](docs/effects.md) and the
pack in [examples/datapack](examples/datapack), which works as it is on every supported version. With ModJS, KubeJS or CraftTweaker
installed the same things can be done from a script: [docs/scripting.md](docs/scripting.md) says which works where. Mods and script
engines use the same format through `ArcScripts`.

## Clouds

A generated cloud layer that replaces vanilla's: `/arcclouds fluffy` (also `overcast`, `storm`, `sunset`, `swirl`, and `off`),
or `ArcClouds.set(style)` from a mod. They darken when it rains and again in a thunderstorm. They ease in, out and from one style to another over five seconds.

## Particles

Arc Effects has its own version of every vanilla particle. It is off by default: `/arcparticles on` swaps them in on your
client (`/arcparticles off` swaps back), and a mod can do the same with `ArcParticles.setEnabled(true)`. Particles added by
other mods are never touched.

`python scripts/gallery.py` plays every preset on a hidden client and saves frames to `art/frames/`.
See `PLAN.md` for the design and the visual rules.
