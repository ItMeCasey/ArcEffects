# Project Status
<!-- status-format: 1 -->
Updated: 2026-12-15
Summary: NeoForge 26.3 build with effects, particles, weather, clouds, light and sounds; not yet used by another mod, no scripting yet, not released.
Spend: ElevenLabs sound effects, about 1,700 credits; PixelLab, about 120 subscription generations (unused takes)

## Foundation
- [x] Plan and visual rules, PLAN.md (w:1)
- [x] NeoForge 26.3 module builds on Barely Core (w:2)
- [x] Unit tests for the effect geometry (w:2)
- [x] In-game gallery tour with contact sheets (w:2)
- [ ] Headless self test (w:2)
- [x] GitHub repository, public (w:1)
- [ ] CI and release workflows (w:2)

## Effects
- [x] Beam paths and styles (w:5)
- [x] Fire beam with falling embers, water beam with drips, flamethrower (w:4)
- [x] Area effects (w:4)
- [x] Colorable fire: candle, torch, campfire, bonfire; fire beam and flamethrower take any color (w:3)
- [x] Explosions: fire, mushroom cloud, water (w:3)
- [x] Large lightning strike, tornado and smoke column (w:3)
- [x] Bullets, pulses, hit markers in the world and on the crosshair (w:3)
- [x] Effects on entities and blocks (w:3)
- [~] Screen effects: edge flash seen in game; shake, recoil and FOV kick written, not seen in game (w:2)
- [ ] Items and fluids traveling along a beam (orbs are done) (w:2)
- [x] Optional light on any effect, the Tech Lights way (w:3)
- [~] Generated clouds: all styles seen in game and timed; `/arcclouds` not tried by hand (w:3)
- [~] Sounds: picked by Casey and wired in, held loops for beams; not heard in game (w:3)

## Particles
- [x] An Arc version of every vanilla particle type, screenshotted in game (w:4)
- [~] Swapping them in: the particle-type hook is seen working; `/arcparticles` and the block break hook are written, not tried in game (w:2)

## API
- [~] Server API with anchors and networking: written; gallery plays effects client-side, server to client not tested (w:3)
- [ ] JSON presets for resource packs (w:2)
- [ ] ModJS global with docs and tests (w:4)
- [ ] KubeJS bridge (w:2)

## Adoption
- [x] Everything Driller and Rifle's effects need: layer colors, look anchor, live updates, taper, fan arcs, items on a beam, muzzle offsets (w:3)
- [x] Drill and rifle presets, pixel-compared against the real mods on NeoForge 26.3 (w:3)
- [ ] Port Arc Effects to Arc Driller's other versions and loaders (w:5)
- [ ] Move Arc Driller onto Arc Effects (w:3)
- [ ] Move Arc Rifle onto Arc Effects (w:3)

## Release
- [ ] Branding and CurseForge listing (w:2)
- [ ] Wiki with Compatibility and Scripting pages (w:2)
- [ ] First CurseForge beta (w:1)
