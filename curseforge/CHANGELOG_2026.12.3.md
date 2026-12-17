## 2026.12.3

### New
- **Effects without Java.** Modpack makers can write their own effects in a datapack: timelines of beams, presets, sparks, sounds, screen shake and gameplay actions, with `/reload` to see changes.
- **Triggers.** A datapack can set effects off from things that happen in the game, and `/arcfx` plays and stops them by hand.
- **ModJS support.** An `ArcEffects` global for ModJS scripts, on every supported version and loader.
- **KubeJS support** on Forge and Fabric 1.20.1 and NeoForge 1.21.1 and 26.1.2.
- **CraftTweaker support** on Forge and Fabric 1.20.1 and NeoForge and Fabric 1.21.1.
- ModJS, KubeJS and CraftTweaker are all optional.

### Changed
- Generated clouds now ease in, ease out and blend from one style to the next, including the darkening for rain and storms.

### Fixed
- The game no longer freezes when a screen flash plays.
