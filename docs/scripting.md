# Scripting Arc Effects

Scripts can play effects, build new ones, decide what sets them off and react when they start and end. No Java and no datapack
needed. Three script engines get the same global, `ArcEffects`, with the same calls: [ModJS](#modjs), [KubeJS](#kubejs) and
[CraftTweaker](#crafttweaker). All three are optional: Arc Effects works the same without them. Effects and triggers as plain
datapack files need none of them: see [effects.md](effects.md).

## What works where

| Minecraft | Loader | Datapacks | ModJS | KubeJS | CraftTweaker |
|---|---|---|---|---|---|
| 26.4 | NeoForge | yes | yes (1) | | |
| 26.4 | Forge | yes | yes (1) | | |
| 26.4 | Fabric | yes | yes (1) | | |
| 26.3 | NeoForge | yes | yes | | |
| 26.3 | Forge | yes | yes | | |
| 26.3 | Fabric | yes | yes (1) | | |
| 26.2 | NeoForge | yes | yes | | |
| 26.2 | Forge | yes | yes | | |
| 26.2 | Fabric | yes | yes (1) | | |
| 26.1.2 | NeoForge | yes | yes | KubeJS 8 (beta) | |
| 26.1.2 | Forge | yes | yes | | |
| 26.1.2 | Fabric | yes | yes (1) | | |
| 1.21.1 | NeoForge | yes | yes | KubeJS 7 (2101.7.2) | yes |
| 1.21.1 | Forge | yes | yes | | |
| 1.21.1 | Fabric | yes | yes (1) | | yes |
| 1.20.1 | Forge | yes | yes | KubeJS 6 (2001.6.5) | yes |
| 1.20.1 | Fabric | yes | yes (1) | KubeJS 6 (2001.6.5) | yes |

An empty cell means Arc Effects has no support for that engine on that build, in most cases because the engine does not exist there.

(1) ModJS for Fabric and for 26.4 is newer than ModJS's other builds. These need a ModJS release that includes your loader and
Minecraft version. On 26.4 NeoForge, ModJS needs NeoForge 26.4.0.34-beta or newer, and on 1.20.1 Fabric it needs Fabric Loader 0.16.9
or newer; Arc Effects by itself runs on older ones.

## ModJS

With [ModJS](https://github.com/ItMeCasey/ModJS) installed, your ModJS scripts get the `ArcEffects` global. Players do not need ModJS,
except on 1.20.1 Forge, where a game without ModJS cannot join a server that has it.

Put the examples in this section in a file in `modjs/server_scripts/`, for example `modjs/server_scripts/effects.js`, then run
`/reload` (or `/modjs reload`). Edit, `/reload`, try again.

### Play an effect

A magic stick: right-click with it and whatever you look at explodes.

```js
ItemEvents.rightClicked('minecraft:stick', event => {
  ArcEffects.play('explosion').at(event.player).toLook(32).start();
});
```

Read it left to right: play the `explosion`, the player is doing it, put it where they are looking (up to 32 blocks away), go.
Nothing happens until `.start()`.

A beam from the player to a fixed spot, twice as wide and green:

```js
ItemEvents.rightClicked('minecraft:blaze_rod', event => {
  ArcEffects.play('laser').from(event.player).to(100, 70, -40).width(2).color('#40ff60').start();
});
```

A beam from wherever the player stands to whatever they are looking at:

```js
ItemEvents.rightClicked('minecraft:amethyst_shard', event => {
  ArcEffects.play('lightning').from(event.player).toLook(48).start();
});
```

No player at all, only positions:

```js
BlockEvents.rightClicked('minecraft:bell', event => {
  ArcEffects.play('helix').from(event.x + 0.5, event.y + 1, event.z + 0.5).to(event.x + 0.5, event.y + 12, event.z + 0.5).start();
});
```

### Say where

| Method | What it means |
|---|---|
| `.at(player)` | It happens at the player, and the player is the one doing it (`self` and `hand` in the effect) |
| `.at(x, y, z)` | It happens at this position |
| `.from(player)` | The player is doing it. Beams start at their hand and follow them |
| `.from(x, y, z)` | Beams start at this position |
| `.to(x, y, z)` | It happens at this position. Beams end here |
| `.to(mob)` | It happens at this mob, and the mob is the effect's `target`. Beam presets follow it |
| `.toLook(32)` | It happens where the player is looking, up to 32 blocks away. If that is a mob, the mob is the `target`. Needs `.at(player)` or `.from(player)` |
| `.dimension('minecraft:the_nether')` | Which world a position is in. Without it: the player's or mob's world, otherwise the overworld |

Anywhere a place goes, you can pass a player, any entity, a player's name (`'Steve'`), a block position (`event.pos`), three
numbers, `[x, y, z]` or `{x: 1, y: 64, z: 1}`.

### Say what

`ArcEffects.play(...)` takes one of three things:

- **A preset**, one of the ready-made effects: `'laser'`, `'explosion'`, `'tornado'`, `'dome'`... The full list is in
  [effects.md](effects.md#preset), or ask `ArcEffects.presets()`.
- **The id of an effect** you defined, or that a datapack did: `'mypack:boom'`.
- **The effect itself**, written out: `{ layers: [ ... ] }`.

### Change the look for one play

Add any of these before `.start()`:

| Method | Meaning | Range |
|---|---|---|
| `.color('#8a2bff')` | Main color. `0x8a2bff` works too | |
| `.width(2)` | How fat it is; 1 is normal | 0 to 64 |
| `.radius(4)` | How big it is, in blocks | 0 to 128 |
| `.scale(2)` | Width and radius together | 0.01 to 64 |
| `.intensity(1.5)` | Brightness; 1 is normal | 0 to 8 |
| `.speed(2)` | Animation speed; 1 is normal | 0 to 32 |
| `.count(12)` | Strands, bolts, sparks or puffs | 0 to 256 |
| `.life(100)` | How long it lasts, in ticks (20 ticks are a second). 0 is until it is stopped | 0 to 72000 |
| `.light(8)` | How far it lights up the blocks around it | 0 to 16 |

### Make your own effect

`ArcEffects.define(id, effect)` takes exactly what an effect JSON file contains, written as a JavaScript object. Everything in
[effects.md](effects.md#effects) works: presets, beams, parts, sounds, screen shake, damage, fire, knockback, potions, timing
and repeats.

```js
ArcEffects.define('mypack:void_strike', {
  layers: [
    { type: 'beam', path: 'helix', style: 'laser', color: '#9b5cff', life: 25 },
    { preset: 'explosion', at: 6, color: '#8a2bff', radius: 3 },
    { type: 'sound', at: 6, sound: 'minecraft:entity.wither.shoot', pitch: 0.7 },
    { type: 'screen', at: 6, shake: 5, radius: 24 },
    { type: 'damage', at: 8, amount: 8, radius: 4 },
    { type: 'potion', at: 8, effect: 'minecraft:slowness', seconds: 4, radius: 4 },
  ],
});

ItemEvents.rightClicked('minecraft:breeze_rod', event => {
  ArcEffects.play('mypack:void_strike').at(event.player).toLook(32).start();
});
```

Because it is JavaScript, you can make many at once:

```js
const gems = { ruby: '#ff3040', emerald: '#30ff70', sapphire: '#3070ff' };
for (var name in gems) {
  ArcEffects.define('mypack:' + name + '_burst', { preset: 'burst', color: gems[name], radius: 3 });
}
```

### Make something set it off

`ArcEffects.trigger(id, trigger)` takes what a trigger JSON file contains. You do not need an event handler for these:

```js
ArcEffects.trigger('mypack:staff', {
  on: 'item_use',
  match: { item: 'minecraft:blaze_rod', item_name: 'Void Staff' },
  play: 'mypack:void_strike',
  cooldown: 30,
});
```

The events are `item_use`, `hit_entity`, `kill`, `block_place`, `block_break`, `block_click`, `projectile_impact`, `enter_area`,
`weather_change` and `block_ambient`. What each one can match on is in [effects.md](effects.md#triggers).

```js
ArcEffects.define('mypack:altar_glow', { preset: 'vortex', color: '#ffb030', radius: 2 });

// every lodestone has a vortex on it, for as long as it is there
ArcEffects.trigger('mypack:altar', {
  on: 'block_ambient',
  match: { block: 'minecraft:lodestone' },
  play: 'mypack:altar_glow',
  offset: [0, 1.5, 0],
});

// walking into the throne room
ArcEffects.trigger('mypack:throne', {
  on: 'enter_area',
  area: { min: [100, 60, 100], max: [120, 80, 120] },
  play: 'mypack:void_strike',
  cooldown: 2400,
});
```

### Stop an effect

`.start()` gives you the play back. Some effects (`dome`, `vortex`, `portal`, `tornado`, anything with `life: 0`) last until
you stop them.

```js
const shields = {};

ItemEvents.rightClicked('minecraft:heart_of_the_sea', event => {
  const name = event.playerName;
  if (shields[name] && shields[name].running()) {
    shields[name].stop();
  } else {
    shields[name] = ArcEffects.play('dome').from(event.player).at(event.player).color('#40c8ff').start();
  }
});
```

### React when an effect starts or ends

```js
ArcEffects.on('end', 'mypack:void_strike', event => {
  if (event.player && event.reason == 'finished') {
    ArcEffects.flash(event.player, '#8a2bff');
  }
});

ArcEffects.on('start', event => {
  console.log(event.effect + ' started at ' + event.x + ' ' + event.y + ' ' + event.z);
});
```

### Screens and clouds

```js
PlayerEvents.loggedIn(event => {
  ArcEffects.flash(event.player, '#ffd27a', 40, 0.6);
  ArcEffects.shake(event.player, 4, 20);
  ArcEffects.clouds(event.player, 'sunset');
});
```

### Everything on the global

| Call | Does | Gives back |
|---|---|---|
| `ArcEffects.play(what)` | Starts describing a play; finish with `.start()` | `.start()` gives the play: `.stop()`, `.running()`, `.effect`, `.id` |
| `ArcEffects.define(id, effect)` | Adds or replaces an effect | `true` if it was accepted |
| `ArcEffects.trigger(id, trigger)` | Adds or replaces a trigger | `true` if it was accepted |
| `ArcEffects.removeEffect(id)`, `removeTrigger(id)` | Takes back what these scripts defined or disabled under that id | `true` if there was anything |
| `ArcEffects.disableEffect(id)`, `disableTrigger(id)` | Switches one off, including one from a datapack | `true` |
| `ArcEffects.exists(id)` | Whether there is an effect with this id | `true` or `false` |
| `ArcEffects.effects()`, `triggers()`, `presets()` | The ids, and the preset names | a list |
| `ArcEffects.stop()` | Stops every effect from scripts and datapacks | how many |
| `ArcEffects.stop(id)` | Stops every play of one effect | how many |
| `ArcEffects.on('start', fn)`, `on('end', fn)` | Calls `fn` for every effect that starts or ends | `true` |
| `ArcEffects.on('end', id, fn)` | The same, for one effect id | `true` |
| `ArcEffects.shake(who, degrees, ticks)` | Camera shake, 0 to 45 degrees. `ticks` can be left out | `true` if it was done |
| `ArcEffects.recoil(who, degrees, ticks)` | A kick upward | `true` if it was done |
| `ArcEffects.fov(who, degrees, ticks)` | A field-of-view kick; negative zooms in | `true` if it was done |
| `ArcEffects.flash(who, color, ticks, amount)` | A flash around the screen edges. `ticks` and `amount` (0 to 1) can be left out | `true` if it was done |
| `ArcEffects.clouds(who, style)` | Generated clouds: `fluffy` `overcast` `storm` `sunset` `swirl`, or `off` | `true` if it was done |
| `ArcEffects.clouds(style)` | The same for everyone, including players who join later | `true` if it was done |

`who` is a player, a player's name, a list of either, or `'all'`.

The event a function gets from `ArcEffects.on` has `effect`, `handle`, `player` (or `null`), `entity`, `target`, `x`, `y`, `z`,
`dimension` and, for `end`, `reason`: `'finished'` or `'stopped'`.

### Which folder

| Folder | `ArcEffects` | Use it for |
|---|---|---|
| `server_scripts` | yes | Almost everything. `/reload` drops what these scripts defined and listened to, and runs them again |
| `startup_scripts` | yes | `define`, `trigger` and `on` that should exist from the moment the game starts. Changing them needs a restart. There is no world yet, so `play` belongs inside an event |
| `client_scripts` | no | Effects are played by the server, so that every player sees them |

A server script's definition wins over a startup script's and over a datapack file with the same id.

### When something is wrong

A mistake never stops the game, and never stops the rest of your script. It is written to the log and to `/modjs errors`, with
the file and line:

```text
ArcEffects.define('mypack:boom'): layers[1].radius: must be between 0 and 128, got -4 (effects.js line 3)
ArcEffects.color: a color is written '#9b5cff' (or 0x9b5cff); got the text 'purple' (effects.js line 12)
ArcEffects.play('lazer'): there is no preset called 'lazer'. The presets are ... (effects.js line 20)
```

The same message is only logged once per reload, so a mistake inside a tick event does not flood the log.

### Good to know

- Effects live on the server. Players need Arc Effects; they do not need your scripts.
- Damage, fire, knockback, healing and potions can be switched off by the server owner with `allowGameplayActions = false` in
  `arceffects-scripting.toml`, and `break_blocks` is off until they set `allowBlockBreaking = true`.
- Operators can try any effect with `/arcfx play <id>` and see what is loaded with `/arcfx list`.

## KubeJS

With [KubeJS](https://kubejs.com) installed, your KubeJS scripts get the same `ArcEffects` global: the same methods, the same
effects and triggers, the same messages when something is wrong. Everything in the ModJS section applies; this section is what is
different, and examples you can paste as they are. KubeJS is supported on 1.20.1 (Forge and Fabric), 1.21.1 (NeoForge) and 26.1.2
(NeoForge).

### What is different

| | ModJS | KubeJS |
|---|---|---|
| Folder | `modjs/server_scripts/` | `kubejs/server_scripts/` |
| Run them again | `/reload` or `/modjs reload` | `/reload` or `/kubejs reload server_scripts` |
| Mistakes are listed in | the log and `/modjs errors` | the log, `logs/kubejs/server.log` and `/kubejs errors server` |
| The player's name in an event | `event.playerName` | `event.player.username` |
| The position of a clicked block | `event.x`, `event.y`, `event.z` | `event.block.x`, `event.block.y`, `event.block.z` |

`startup_scripts` get the global too, and `client_scripts` do not, as with ModJS. A reload drops what those scripts defined and
listened to before it runs them again, so nothing is there twice.

Use `let` for your variables. The KubeJS for 1.20.1 has trouble with `const` inside braces.

### Examples

Put any of these in `kubejs/server_scripts/effects.js` and run `/reload`.

Right-click with a nether star and whatever you look at explodes:

```js
ItemEvents.rightClicked('minecraft:nether_star', event => {
  ArcEffects.play('explosion').at(event.player).toLook(32).start()
})
```

Your own effect with damage in it, set off by an echo shard, with no event handler at all:

```js
ArcEffects.define('mypack:void_strike', {
  layers: [
    { type: 'beam', path: 'helix', style: 'laser', color: '#9b5cff', life: 25 },
    { preset: 'explosion', at: 6, color: '#8a2bff', radius: 3 },
    { type: 'sound', at: 6, sound: 'minecraft:entity.wither.shoot', pitch: 0.7 },
    { type: 'screen', at: 6, shake: 5, radius: 24 },
    { type: 'damage', at: 8, amount: 8, radius: 4 },
  ],
})

ArcEffects.trigger('mypack:staff', {
  on: 'item_use',
  match: { item: 'minecraft:echo_shard' },
  play: 'mypack:void_strike',
  cooldown: 30,
})
```

A column of light over a bell when it is rung by hand:

```js
BlockEvents.rightClicked('minecraft:bell', event => {
  let b = event.block
  ArcEffects.play('helix').from(b.x + 0.5, b.y + 1, b.z + 0.5).to(b.x + 0.5, b.y + 12, b.z + 0.5).start()
})
```

A shield that the same item puts up and takes down, one per player:

```js
let shields = {}

ItemEvents.rightClicked('minecraft:heart_of_the_sea', event => {
  let name = event.player.username
  if (shields[name] && shields[name].running()) {
    shields[name].stop()
  } else {
    shields[name] = ArcEffects.play('dome').from(event.player).at(event.player).color('#40c8ff').start()
  }
})
```

Do something when an effect is over:

```js
ArcEffects.define('mypack:ping', { preset: 'burst', color: '#ffb030', radius: 2 })

ArcEffects.on('end', 'mypack:ping', event => {
  if (event.player && event.reason == 'finished') {
    ArcEffects.flash(event.player, '#ffb030', 20, 0.6)
  }
})

ItemEvents.rightClicked('minecraft:prismarine_shard', event => {
  ArcEffects.play('mypack:ping').at(event.player).start()
})
```

A flash and a shake when somebody joins:

```js
PlayerEvents.loggedIn(event => {
  ArcEffects.flash(event.player, '#ffd27a', 40, 0.6)
  ArcEffects.shake(event.player, 4, 20)
})
```

### Good to know

- Effects live on the server. Scripts in `server_scripts` only have to be there; players need Arc Effects (and KubeJS, because KubeJS
  itself is needed on both sides).
- On NeoForge 26.1.2, KubeJS 8 also needs [Better Advanced Tooltips](https://www.curseforge.com/minecraft/mc-mods/better-advanced-tooltips)
  installed to start, even though it lists that mod as optional.

## CraftTweaker

With [CraftTweaker](https://www.curseforge.com/minecraft/mc-mods/crafttweaker) installed, ZenScript gets the same calls as the
ModJS global, under the same names. CraftTweaker is optional: Arc Effects works the same without it.

Available where CraftTweaker is: 1.21.1 on NeoForge and Fabric, and 1.20.1 on Forge and Fabric. There is no CraftTweaker for
Forge 1.21.1 or for the 26.x versions.

Put the examples in a `.zs` file in the `scripts/` folder, for example `scripts/effects.zs`, then run `/reload`. Every file starts
with the import:

```zenscript
import mods.arceffects.ArcEffects;
```

### An effect and what sets it off

Effects and triggers are what a datapack file contains ([effects.md](effects.md)), written as a ZenScript map. Keep the keys in
quotes: some of them, such as `match`, are words ZenScript reserves.

```zenscript
import mods.arceffects.ArcEffects;

ArcEffects.define("mypack:void_strike", {
    "layers": [
        {"type": "beam", "path": "helix", "style": "laser", "color": "#9b5cff", "life": 25},
        {"preset": "explosion", "at": 6, "color": "#8a2bff", "radius": 3},
        {"type": "sound", "at": 6, "sound": "minecraft:entity.wither.shoot", "pitch": 0.7},
        {"type": "screen", "at": 6, "shake": 5, "radius": 24},
        {"type": "damage", "at": 8, "amount": 8, "radius": 4},
        {"type": "potion", "at": 8, "effect": "minecraft:slowness", "seconds": 4, "radius": 4}
    ]
});

ArcEffects.trigger("mypack:staff", {
    "on": "item_use",
    "match": {"item": "minecraft:blaze_rod"},
    "play": "mypack:void_strike",
    "cooldown": 30
});
```

JSON text works too, if you would rather paste a datapack file in:

```zenscript
import mods.arceffects.ArcEffects;

ArcEffects.define("mypack:spark", "{\"preset\": \"burst\", \"color\": \"#40ff90\"}");
ArcEffects.trigger("mypack:spark", "{\"on\": \"block_break\", \"match\": {\"block\": \"minecraft:glowstone\"}, \"play\": \"mypack:spark\"}");
```

### Play an effect yourself

`ArcEffects.play(...)` takes a preset, an effect id or a map, the same chain of calls as in ModJS, and `.start()`. A good place for
it is the function of `ArcEffects.on`, which hands you the player and the position:

```zenscript
import mods.arceffects.ArcEffects;

ArcEffects.define("mypack:wand", {"preset": "burst", "color": "#ffb030"});
ArcEffects.trigger("mypack:wand", {"on": "item_use", "match": {"item": "minecraft:stick"}, "play": "mypack:wand", "cooldown": 10});

ArcEffects.on("start", "mypack:wand", (event) => {
    ArcEffects.play("lightning").from(event.player).toLook(48).width(2).color("#40ff60").start();
});
```

Numbers work as places too: `ArcEffects.play("helix").from(0.5, 70.0, 0.5).to(0.5, 90.0, 0.5).start();`

### Stop an effect

```zenscript
import mods.arceffects.ArcEffects;
import mods.arceffects.ArcEffectHandle;

val shields = new ArcEffectHandle[string]();

ArcEffects.define("mypack:shield_key", {"preset": "burst", "color": "#40c8ff"});
ArcEffects.trigger("mypack:shield_key", {"on": "item_use", "match": {"item": "minecraft:heart_of_the_sea"}, "play": "mypack:shield_key", "cooldown": 10});

ArcEffects.on("start", "mypack:shield_key", (event) => {
    if ("dome" in shields && shields["dome"].running()) {
        shields["dome"].stop();
    } else {
        shields["dome"] = ArcEffects.play("dome").at(event.player).color("#40c8ff").start();
    }
});
```

### Screens and clouds

```zenscript
import mods.arceffects.ArcEffects;

ArcEffects.on("end", "mypack:void_strike", (event) => {
    if (event.reason == "finished" && event.hasPlayer) {
        ArcEffects.shake(event.player, 4, 20);
        ArcEffects.flash(event.player, "#8a2bff", 40, 0.6);
        ArcEffects.clouds(event.player, "storm");
    }
});
```

### Everything in ZenScript

| Call | Does | Gives back |
|---|---|---|
| `ArcEffects.play(what)` | A preset, an effect id, a map or JSON text. Chain `at` `from` `to` `toLook` `dimension` `color` `width` `radius` `scale` `intensity` `speed` `count` `life` `light`, then `start()` | `start()` gives an `ArcEffectHandle`: `stop()`, `running()`, `effect`, `id` |
| `ArcEffects.define(id, effect)` | Adds or replaces an effect (map or JSON text) | `true` if it was accepted |
| `ArcEffects.trigger(id, trigger)` | Adds or replaces a trigger (map or JSON text) | `true` if it was accepted |
| `ArcEffects.removeEffect(id)`, `removeTrigger(id)` | Takes back what these scripts defined or disabled under that id | `true` if there was anything |
| `ArcEffects.disableEffect(id)`, `disableTrigger(id)` | Switches one off, including one from a datapack | `true` |
| `ArcEffects.exists(id)` | Whether there is an effect with this id | `true` or `false` |
| `ArcEffects.effects()`, `triggers()`, `presets()` | The ids, and the preset names | `string[]` |
| `ArcEffects.stop()`, `stop(id)`, `stop(handle)` | Stops every effect, every play of one id, or one play | how many |
| `ArcEffects.on("start", fn)`, `on("end", id, fn)` | Calls `fn` when effects start or end. Both events take the id or leave it out | `true` |
| `ArcEffects.shake(who, degrees, ticks)`, `recoil`, `fov` | Camera shake, a kick upward, a field-of-view kick. `ticks` can be left out | `true` if it was done |
| `ArcEffects.flash(who, color, ticks, amount)` | A flash around the screen edges. `ticks` and `amount` (0 to 1) can be left out | `true` if it was done |
| `ArcEffects.clouds(who, style)`, `clouds(style)` | Generated clouds for one player, or for everyone | `true` if it was done |

`who` is a player, a player's name or `"all"`. A place in `at`, `from` and `to` is an entity or player, a player's name, a
`BlockPos`, a `Vec3` or three numbers. The event a function gets has `effect`, `handle`, `player`, `entity`, `target`, `x`, `y`, `z`,
`dimension` and `reason` (`"finished"` or `"stopped"` in an end event). An effect does not have to have a player, an entity or a
target: ask `event.hasPlayer`, `event.hasEntity` or `event.hasTarget` before using one.

### Good to know

- The numbers in one list have to be of one kind. If one has a decimal point, give them all one: `"offset": [0.0, 1.5, 0.0]`,
  not `[0, 1.5, 0]`.
- `/reload` drops what the scripts defined and listened to and runs them again, so nothing doubles up.
- `play`, `stop`, `shake` and the other calls that do something in the world need the world to be running: put them inside
  `ArcEffects.on` or a CraftTweaker event. `define`, `trigger` and `on` belong at the top level of the file.
- A mistake never stops the rest of your script. It is written to `logs/crafttweaker.log` and the game's log, with the file and line.
- CraftTweaker has to be on the server and on the players' games, as CraftTweaker itself asks for.
