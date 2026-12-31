![Arc Effects](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/banner_anim.gif)

[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/yxwzDjvJUx) [![Wiki](https://img.shields.io/badge/Wiki-Read-2ea44f)](https://itmecasey.com/wiki/arceffects/) [![GitHub](https://img.shields.io/badge/GitHub-Source-181717?logo=github&logoColor=white)](https://github.com/ItMeCasey/ArcEffects)

&nbsp;

**Beams, lightning, fire, explosions, weather and particles for Minecraft mods.**

Most effects show up through the mods that use it, such as Arc Driller. On its own it adds two optional looks: generated clouds and replacement particles.

&nbsp;

![Features](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_features_anim.gif)

&nbsp;

- **Beams** that follow a hand, an entity or a block: laser, plasma, lightning, railgun, tether and more.
- **Fire and water** beams, flamethrowers and standing flames in any color.
- **Explosions and hits:** shockwaves, bullets, pulses and hit markers.
- **Weather:** lightning strikes, tornadoes and smoke columns.
- **Screen effects:** camera shake, recoil, FOV kick and edge flashes.
- **Generated clouds** with `/arcclouds` and **replacement particles** with `/arcparticles`. Both are off until you turn them on.

**Make your own effects, no Java needed:**

- **Datapack effects** from a preset or a layered timeline: beams, explosions, sounds, screen shake and optional damage.
- **Triggers** that set them off on item use, hits, kills, blocks, areas, weather and more.
- **The `/arcfx` command** to play, stop, list and check effects.
- **Scripting** with ModJS, KubeJS or CraftTweaker.

&nbsp;

![For mod makers](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_dev_anim.gif)

&nbsp;

Play an effect from the server and every player nearby sees it.

```java
ArcEffects.preset("plasma")
        .from(Anchor.hand(player, InteractionHand.MAIN_HAND))
        .to(Anchor.look(player, 16))
        .color(0x33FF88)
        .life(40)
        .play(level);
```

&nbsp;

![Compatibility](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_compat_anim.gif)

&nbsp;

- Requires [Barely Core](https://www.curseforge.com/minecraft/mc-mods/barely-core)
- Optional scripting with [ModJS](https://github.com/ItMeCasey/ModJS), and with [KubeJS](https://www.curseforge.com/minecraft/mc-mods/kubejs) and [CraftTweaker](https://www.curseforge.com/minecraft/mc-mods/crafttweaker) where those mods are available

&nbsp;

![FAQ](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_faq_anim.gif)

&nbsp;

**Do I need this?** If a mod you play lists it as a dependency, yes.

**Does it need to be on the server?** Yes, on the server and on every client.

**Can I use it in my modpack?** Yes.

&nbsp;

![More Arc mods](https://raw.githubusercontent.com/ItMeCasey/ArcEffects/main/branding/banners/h_more_anim.gif)

&nbsp;

<a href="https://www.curseforge.com/minecraft/mc-mods/arc-driller"><img src="https://raw.githubusercontent.com/ItMeCasey/ArcDriller/main/branding/thumbnail/thumbnail.png" alt="Arc Driller" width="230"></a>&nbsp;&nbsp;&nbsp;<a href="https://www.curseforge.com/minecraft/mc-mods/arc-weapons"><img src="https://raw.githubusercontent.com/ItMeCasey/ArcRifle/main/branding/thumbnail/thumbnail.png" alt="Arc Weapons" width="230"></a>&nbsp;&nbsp;&nbsp;<a href="https://www.curseforge.com/minecraft/mc-mods/arc-translocators"><img src="https://raw.githubusercontent.com/ItMeCasey/ArcTranslocators/main/branding/thumbnail/thumbnail.png" alt="Arc Translocators" width="230"></a>
