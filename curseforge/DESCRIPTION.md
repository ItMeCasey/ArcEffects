![Arc Effects](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/banner.png)

[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/yxwzDjvJUx)

**A visual effects library for Minecraft mods: beams, lightning, fire, explosions, weather, clouds and particles, each one a few lines of code to use.**

On its own it adds two optional client-side looks: generated clouds and replacement particles. Everything else shows up through the mods that use it, such as Arc Driller.

![Features](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_features.png)

- **Beams** that follow a hand, an entity, a block or wherever a player is looking: laser, plasma, lightning, helix, railgun, tether and more.
- **Fire and water:** fire and water beams that drop embers and drips, a flamethrower, and standing flames from a candle to a bonfire, in any color and size.
- **Explosions and hits:** fire and water explosions, shockwaves, bullets, pulses, and hit markers for flesh, cloth, metal and force fields.
- **Weather:** lightning strikes, tornadoes and smoke columns.
- **Light and sound:** effects can light up the blocks around them, and each has its own sound.
- **Screen effects:** camera shake, recoil, FOV kick and edge flashes.

![Fire and water](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/shot_elements.png)

![Energy](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/shot_energy.png)

![Big ones](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/shot_weather.png)

- **Generated clouds:** `/arcclouds fluffy`, `overcast`, `storm`, `sunset` or `swirl`, and `/arcclouds off` for the usual ones.
- **Replacement particles:** `/arcparticles on` swaps Minecraft's particles for Arc Effects' own, and `/arcparticles off` swaps back.

![Clouds](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/shot_clouds.png)

![For mod makers](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_dev.png)

Play an effect from the server and every player nearby sees it. Effects that run until stopped are also shown to players who join or walk up later.

```java
ArcEffects.preset("plasma")
        .from(Anchor.hand(player, InteractionHand.MAIN_HAND))
        .to(Anchor.look(player, 16))
        .color(0x33FF88)
        .life(40)
        .play(level);
```

Source and API docs: [github.com/ItMeCasey/ArcEffects](https://github.com/ItMeCasey/ArcEffects)

![Compatibility](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_compat.png)

| Minecraft | NeoForge | Forge | Fabric |
|---|---|---|---|
| 26.4 | yes | yes | yes |
| 26.3 | yes | yes | yes |
| 26.2 | yes | yes | yes |
| 26.1.2 | yes | yes | yes |
| 1.21.1 | yes | yes | yes |
| 1.20.1 | | yes | yes |

Requires [Barely Core](https://www.curseforge.com/minecraft/mc-mods/barely-core). Fabric also needs Fabric API.

![FAQ](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_faq.png)

**Do I need this?** If a mod you play lists it as a dependency, yes.

**Does the server need it?** Yes, along with the players.

**Are the clouds and particles on by default?** No. Each player turns them on for themselves.

**Source and issues:** [github.com/ItMeCasey/ArcEffects](https://github.com/ItMeCasey/ArcEffects)
