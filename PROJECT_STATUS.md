# Project Status
<!-- status-format: 1 -->
Updated: 2027-01-01
Summary: Visual effects library on NeoForge, Forge and Fabric for 26.4, 26.3, 26.2, 26.1.2, 1.21.1 and Forge and Fabric 1.20.1; adds real-time non-destructive mesh-slicing dissolve/materialize for blocks, block entities and entities, 4 new outline_arcs style presets (outline_storm, outline_scan, outline_pulse, outline_glitch), and taller multi-lobed cumulus volumetric clouds across all 17 builds.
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
- [x] Screen effects: flash, shake, recoil, FOV kick, hit markers (w:2)
- [x] Frame cost: camera-facing winding, unsorted glow layer, fewer quads when small; `python scripts/gallery.py bench night` (w:2)
- [x] Presets that give off light glow by default (w:1)
- [x] Effects render the same on all 17 builds, checked in game (Forge 1.20.1 invisible effects, 1.x double draw fixed) (w:2)
- [ ] Items and fluids traveling along a beam (orbs are done) (w:2)
- [x] Optional light on any effect, the Tech Lights way (w:3)
- [x] Generated clouds, with `/arcclouds` (w:3)
- [x] Generated clouds ease in, out and between styles over 5 seconds, with the storm darkening (w:2)
- [x] Sounds: picked by Casey, held loops for beams, triggered in game by the server test (w:3)

## Particles
- [x] An Arc version of every vanilla particle type, screenshotted in game (w:4)
- [x] Swapping them in: `/arcparticles` and the block break hook (w:2)

## API
- [x] Server API, tested on a dedicated server with a connected client: `scripts/server_test.py` (w:3)
- [x] Effects and triggers as datapack JSON, /arcfx and the ArcScripts runtime API (26.3, all three loaders) (w:5)
- [x] Authored effects on all 17 builds, checked in game: `scripts/scripting_test.py` (w:4)
- [x] ModJS global with docs and tests, checked in game with ModJS on NeoForge, Forge and Fabric 26.3: docs/scripting.md, `scripts/modjs_test.py` (w:3)
- [x] ModJS global on the other 14 builds, checked in game with ModJS on all 17 (w:2)
- [x] CraftTweaker (ZenScript) support on the four builds CraftTweaker exists for, checked in game with it: docs/scripting.md, `scripts/crafttweaker_test.py` (w:2)
- [x] KubeJS bridge, checked in game with KubeJS on Forge and Fabric 1.20.1 and NeoForge 1.21.1 and 26.1.2: `scripts/kubejs_test.py` (w:2)

## Adoption
- [x] Everything Driller and Rifle's effects need: layer colors, look anchor, live updates, taper, fan arcs, items on a beam, muzzle offsets (w:3)
- [x] Drill and rifle presets, pixel-compared against the real mods on NeoForge 26.3 (w:3)
- [ ] Port Arc Effects to Arc Driller's other versions and loaders (w:5)
- [ ] Move Arc Driller onto Arc Effects (w:3)

## Release
- [ ] Branding and CurseForge listing (w:2)
- [x] Wiki with Compatibility and Scripting pages (w:2)
- [ ] First CurseForge beta (w:1)

## Release
- [x] All 17 builds, each passing `scripts/server_test.py` (w:5)
- [x] Branding, CurseForge description, CI and release workflow (w:3)
- [x] 2026.12.1 uploaded to CurseForge as Beta, 17 files (w:2)
- [x] 2026.12.2 uploaded to CurseForge as Beta, 17 files (w:2)
- [x] 2026.12.3 on GitHub, CurseForge as Beta (17 files) and our Maven (w:2)
- [x] ModJS, KubeJS and CraftTweaker support, released in 2026.12.3 (w:3)
- [x] Fix the multi-second freeze whenever a screen flash plays, released in 2026.12.3 (w:2)
- [x] Wiki (w:2)

## Shader renderer
- [x] Shader effects and volumetric clouds on all 17 builds, checked in game (w:5)
- [ ] Test with Iris/Oculus shader packs on builds other than NeoForge 26.3 (w:2)
- [x] Support Iris/Oculus shader packs for forcefields on 1.20.1 and 1.21.1 (draw `ForcefieldShader` in `drawAfterPack`) (w:2)
- [x] Fix 26.x forcefield rendering with 3rd-party shader packs (defer on all 26.x builds and use Iris's `solidDepth()` in `drawAfterPack`) (w:2)
- [~] Play test: effects and clouds in motion, above the clouds, in terrain (w:2)
- [x] Merge to main and release (w:2)
- [x] Fix volumetric cloud cost: about 14 fps with any generated clouds on (w:4)
- [x] Fix pillar, dome and portal: clouds show through them (w:2)
- [x] Fix orbit cost: 370 fps drops below 290 with it on (w:2)
- [x] Fix lightning strike sound: only audible within 48 blocks (w:1)

## 2026.12.6 checks (13 builds)
- [x] Mixin configuration error at startup fixed; deprecated calls replaced or noted (w:2)
- [x] Code review by an independent reviewer, findings fixed (w:1)
- [x] Jar check and server start with the log read, on 13 builds (w:1)
- [x] Client start and joining a server with the log read, on 17 builds (the four Forge 26.x builds still log the mixin message of Barely Core) (w:2)
- [x] Released as 2026.12.6 (w:1)

## 2026.12.8 multi-forcefield uniform & level-join fix (17 builds)
- [x] Fix MC 26.x DynamicUniforms.writeTransform reference-aliasing bug in ForcefieldShader, WorldFxShader, and GodRaysShader, plus first-frame level-join clear order across all 17 builds (w:3)
- [x] All 5 modflow gates (lint, review, server, client, join) across all 17 builds (w:3)
- [x] Released as 2026.12.8 on GitHub, CurseForge as Beta (17 files) and our Maven (arceffects + arceffects-api) (w:2)

## Real-time dissolve/materialize, outline style presets & taller cumulus clouds (17 builds)
- [x] Non-destructive real-time mesh slicing for dissolve and materialize on blocks, block entities and entities across all 17 builds (w:5)
- [x] Four new outline style presets: outline_storm, outline_scan, outline_pulse and outline_glitch (w:3)
- [x] Taller 3D multi-lobed cumulus volumetric clouds with early empty-space skip across all cloud shaders and fallback renderer (w:3)
- [x] All 5 modflow gates (lint, review, server, client, join) across all 17 builds (w:3)
- [x] Released as 2027.1.2 on GitHub (17 assets), CurseForge (17 files, 10810317-10810338), and our Maven (arceffects + arceffects-api) (w:2)
