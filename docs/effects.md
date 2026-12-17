# Making effects without Java

Arc Effects reads effects and triggers from datapacks. An **effect** says what happens: beams, explosions, lightning, sounds,
screen shake, damage. A **trigger** says when it happens: an item is used, a mob dies, a player walks into a room. Both are
JSON files, and `/reload` applies your changes while the game is running.

Available on every Minecraft version and loader Arc Effects has: 1.20.1 to 26.4, on NeoForge, Forge and Fabric.

Using ModJS, KubeJS or CraftTweaker? Everything here can also be done from a script, without a datapack: see [scripting.md](scripting.md).

## Your first effect

1. Make a datapack folder in your world: `saves/<world>/datapacks/mypack/` (on a server, `world/datapacks/mypack/`).
2. Give it a `pack.mcmeta`. This one works as it is on every version from 1.20.1 to 26.4:

   ```json
   {
     "pack": {"description": "My effects", "pack_format": 15, "supported_formats": [15, 999], "min_format": 15, "max_format": 999}
   }
   ```

   Each version reads the fields it knows: 1.20.1 reads `pack_format`, 1.21.1 reads `supported_formats`, and 26.x reads `min_format`
   and `max_format` (and wants the other two present, because the range starts before them). If your pack is for one version only,
   you can give just that version's number instead:

   | Minecraft | `pack` fields |
   |---|---|
   | 1.20.1 | `"pack_format": 15` |
   | 1.21.1 | `"pack_format": 48` |
   | 26.1.2 | `"min_format": 101, "max_format": 101` |
   | 26.2 | `"min_format": 107, "max_format": 107` |
   | 26.3 and 26.4 | `"min_format": 121, "max_format": 999` |

3. Create `data/mypack/arceffects/effects/green_boom.json` inside it:

   ```json
   {
     "preset": "explosion",
     "color": "#40ff60",
     "radius": 3
   }
   ```

4. In the game, run `/reload`, look at the ground and run `/arcfx play mypack:green_boom`.

That is a whole effect. Change the color, save, `/reload`, play it again.

5. Now make something set it off. Create `data/mypack/arceffects/triggers/green_boom.json`:

   ```json
   {
     "on": "item_use",
     "match": {"item": "minecraft:stick"},
     "play": "mypack:green_boom",
     "cooldown": 20
   }
   ```

6. `/reload`, hold a stick and right-click. It explodes where you are looking.

7. Want it to hurt? Turn the file into a list of layers and add a `damage` layer:

   ```json
   {
     "layers": [
       {"preset": "explosion", "color": "#40ff60", "radius": 3},
       {"type": "damage", "amount": 8, "radius": 4}
     ]
   }
   ```

If a file has a mistake, the rest of the pack still works. Run `/arcfx validate`, or look in the log: you get the file, the
place in it and the problem, for example

```
data/mypack/arceffects/effects/green_boom.json at $.layers[1].radius: must be between 0 and 32, got 400
```

There is a complete pack to copy from in [`examples/datapack`](../examples/datapack): a magic staff, a boss entrance, a ritual
altar and a storm.

## Where files go

| What | File | Id |
|---|---|---|
| Effect | `data/<namespace>/arceffects/effects/<name>.json` | `<namespace>:<name>` |
| Trigger | `data/<namespace>/arceffects/triggers/<name>.json` | `<namespace>:<name>` |

Subfolders are part of the name: `effects/boss/roar.json` is `mypack:boss/roar`.

## Effects

An effect file is one of two shapes:

- **One preset**, with any changes to it written next to it: `{"preset": "laser", "color": "#00ff80", "width": 2}`
- **Layers**: `{"layers": [ ... ]}`, a list of things that happen on a timeline.

Time is in ticks. 20 ticks are one second.

### Fields every layer can have

| Field | Meaning | Default |
|---|---|---|
| `type` | What the layer is; see below. Can be left out when there is a `preset`. | |
| `at` | Ticks after the effect starts that this layer happens. 0 to 12000. | `0` |
| `from` | Where the layer is. See "Places". | `origin` (`hand` for beams) |
| `repeat` | `{"times": 5, "every": 10}` does the layer 5 times, 10 ticks apart. | once |
| `scatter` | Moves the layer to a random spot up to this many blocks away, sideways. A new spot for every repeat. | `0` |

### Places

`from` and `to` take one of four names:

| Name | Where |
|---|---|
| `origin` | Where the effect was played: what the player looked at, the block that was clicked, the position given to `/arcfx play`. |
| `self` | The entity that caused the effect, usually the player. Visuals follow it as it moves. |
| `hand` | That entity's main hand. |
| `target` | The entity the effect was aimed at: what was hit, killed or looked at. |

With an offset in blocks, write it as an object: `{"at": "origin", "offset": [0, 3, 0]}` is three blocks above the origin. The
offset is east, up, south; for `hand` it is right, up, forward.

If there is no such entity (an effect played by a command block has no `self`, say), the place is the origin.

### Visual layers

These fields work on every visual layer. Leave out anything you do not want to change.

| Field | Meaning | Range |
|---|---|---|
| `color` | Main color, `"#rrggbb"` | |
| `width` | How fat strokes and parts are; 1 is normal | 0 to 64 |
| `radius` | Size in blocks | 0 to 128 |
| `intensity` | Brightness; 1 is normal | 0 to 8 |
| `speed` | Animation speed; 1 is normal | 0 to 32 |
| `count` | Strands, bolts, sparks or puffs; 0 is the default amount | 0 to 256 |
| `life` | Ticks it lasts. **0 lasts until the effect is stopped.** | 0 to 72000 |
| `light` | How many blocks around it it lights up in its color; 0 is off | 0 to 16 |
| `sound` | The name of a preset whose sound to play with it, or `""` for silence | |
| `to` | The second point: a beam's end. For `shockwave`, `scorch` and `ring`, the direction the surface faces. | a place |
| `colors` | Separate colors for the layers of a beam: any of `halo`, `body`, `core`, `second`, `arc`, `arc_core` | `"#rrggbb"` each |
| `taper` | How much wider a beam is at its far end; 1 is even | 0 to 32 |
| `power` | Thickens lightning arcs | 0 to 1 |
| `strength` | A weaker copy of the effect | 0 to 1 |
| `sparks`, `draw_on`, `flicker`, `pulse`, `orbs`, `end_glow`, `source_glow` | Switches: sparks at a beam's end, the beam growing out from its start, flickering, pulsing, orbs running along it, glows at either end | `true` / `false` |

#### `preset`

One of the ready-made effects. A beam preset goes from `hand` to `origin` unless you say otherwise; the others happen at `origin`.

```json
{"preset": "tornado", "life": 200, "from": {"at": "origin", "offset": [10, 0, 0]}}
```

The presets:

- Beams and shots: `plasma` `lightning` `laser` `helix` `railgun` `tether` `drain` `tractor` `glitch` `chain` `bezier` `ricochet`
  `fire` `water` `flamethrower` `orbs` `bullet` `pulse` `drill` `drill_fan` `rifle` `rifle_jump`
- At a place: `shockwave` `burst` `scorch` `pillar` `dome` `vortex` `portal` `web` `ground_crawl` `charge_up` `explosion`
  `mushroom` `water_explosion` `hit_marker`
- On or following something: `trail` `crackle` `outline_arcs` `orbit` `dissolve` `materialize` (put them on `self` or `target`)
- Fire and weather: `candle` `torch` `campfire` `bonfire` `lightning_strike` `tornado` `smoke_column`

Some presets last until stopped unless you give them a `life`, such as `dome`, `vortex`, `portal` and `tornado`.

#### Parts, for building your own look

| `type` | What it is | Extra fields |
|---|---|---|
| `beam` | A beam from `from` to `to` | `path`: `straight` `wave` `helix` `bezier` `sag` `ricochet` `chain`. `style`: `plasma` `lightning` `laser` `glitch` `railgun` `tether` `motes` `rings` `fire` `water` `flamethrower` |
| `bolt` | A short lightning beam; the same fields as `beam` | |
| `puffs` | A burst of smoke or dust. `radius` is how far it spreads, `width` how big each puff is | `outer`: `"#rrggbb"` edge color. `rise`: 0 to 1, how much it drifts up |
| `sparks` | A spray of glowing sparks. `radius` is how far they fly | `gravity`: 0 to 1, how much they fall |
| `ring` | A glowing ring on the ground that spreads out to `radius` | `grow`: `false` keeps it at full size |
| `orb` | A glowing ball of light, `radius` blocks big | |
| `light` | Nothing but light on the blocks around it | |

```json
{"type": "beam", "path": "helix", "style": "laser", "from": "hand", "to": "target",
 "color": "#9b5cff", "taper": 2, "sparks": true, "life": 30}
```

### `sound`

Plays any sound event: vanilla, another mod's, or one your resource pack adds to its `sounds.json`.

| Field | Meaning | Default |
|---|---|---|
| `sound` | The sound event id, such as `minecraft:entity.wither.spawn` or `mypack:roar` | required |
| `volume` | 0 to 64. Above 1 it is heard from further away | `1` |
| `pitch` | 0.5 to 2 | `1` |

### `screen`

Does something to players' views. At least one of the first four.

| Field | Meaning | Default |
|---|---|---|
| `shake` | Camera shake, in degrees, 0 to 45 | off |
| `recoil` | A kick upward, in degrees | off |
| `fov` | A field-of-view kick, in degrees | off |
| `flash` | A flash around the edges of the screen, `"#rrggbb"` | off |
| `flash_amount` | How strong the flash is, 0 to 1 | `1` |
| `life` | Ticks it lasts | `12` |
| `who` | `nearby`, `self` or `target` | `nearby` |
| `radius` | For `nearby`: how far from `from` a player can be, in blocks | `16` |

### `clouds`

Switches players to Arc Effects' generated clouds.

| Field | Meaning | Default |
|---|---|---|
| `style` | `fluffy` `overcast` `storm` `sunset` `swirl`, or `off` for the normal ones | required |
| `who` | `nearby`, `self` or `target` | `nearby` |
| `radius` | For `nearby`, in blocks | `256` |

### Gameplay layers

These change the game. They only happen if you write them, they run on the server, and the server owner can switch them off.

All of them except `break_blocks` choose who they reach with the same fields:

| Field | Meaning | Default |
|---|---|---|
| `who` | `nearby` (living things within `radius` of `from`), `self`, or `target` | `nearby`, or `self` for `heal` |
| `radius` | For `nearby`, 0 to 32 blocks | `3` |
| `include_self` | Whether `nearby` also reaches whoever caused the effect | `false` |

| `type` | Fields |
|---|---|
| `damage` | `amount` (required; 2 is one heart). `damage_type`: any damage type id, default `minecraft:magic` |
| `fire` | `seconds` (required) |
| `knockback` | `strength` (required; pushes away from `from`, negative pulls). `up`: upward push, default `0.35` |
| `heal` | `amount` (required) |
| `potion` | `effect` (required; a status effect id such as `minecraft:slowness`), `seconds` (required), `amplifier`: 0 is level I |
| `break_blocks` | `radius`: 0 to 8, default `1.5`. `max_hardness`: harder blocks are left alone, default `5`. `drop`: default `true`. Never breaks unbreakable blocks or blocks with contents, such as chests |

`break_blocks` does nothing until the server owner sets `allowBlockBreaking = true` in `arceffects-scripting.toml`.
`allowGameplayActions = false` in the same file turns off all gameplay layers.

Damage and deaths caused by an effect do not set off `hit_entity` or `kill` triggers, so effects cannot chain themselves forever.

## Triggers

```json
{
  "on": "item_use",
  "match": {"item": "minecraft:blaze_rod", "item_name": "Void Staff"},
  "play": "example:void_strike",
  "at": "look",
  "range": 48,
  "cooldown": 30,
  "chance": 1.0
}
```

| Field | Meaning | Default |
|---|---|---|
| `on` | What sets it off; see the table below | required |
| `play` | Id of the effect to play | required |
| `match` | Conditions. All of them have to hold. Leave it out to match everything | anything |
| `at` | Where the effect's `origin` is: `self` (the entity that did it), `look` (what it is looking at), `target` (the entity it was done to), `block` (the block it was done to, or where a projectile hit) | depends on `on` |
| `offset` | Added to that place: `[east, up, south]` | none |
| `range` | For `at: look`, how far to look, in blocks | `48` |
| `cooldown` | Ticks before this trigger can fire again for the same player | `0` |
| `chance` | 0 to 1 | `1` |
| `with` | Changes to the effect's visual layers for this trigger: `color`, `width`, `radius`, `intensity`, `speed`, `count`, `life`, `light`, and `scale` (width and radius together) | none |

### Events

| `on` | Fires when | `self` | `target` | Default `at` | Can match on |
|---|---|---|---|---|---|
| `item_use` | A player right-clicks with an item | the player | what they look at, with `at: look` | `look` | `item` `item_name` `sneaking` `dimension` |
| `hit_entity` | Something alive is hurt by another creature or player, directly or with a projectile | the attacker | the one hurt | `target` | `entity` (the one hurt) `item` `item_name` (in the attacker's hand) `sneaking` `dimension` |
| `kill` | Something alive is killed by a creature or player | the killer | the one killed | `target` | the same |
| `block_place` | A block is placed | the player | | `block` | `block` `item` `item_name` `sneaking` `dimension` |
| `block_break` | A player breaks a block | the player | | `block` | the same |
| `block_click` | A player right-clicks a block, or left-clicks it with `"button": "left"` | the player | | `block` | `block` `item` `item_name` `button` `sneaking` `dimension` |
| `projectile_impact` | A projectile hits something | whoever fired it | the entity it hit, if any | `block` (the point of impact) | `entity` (the projectile, such as `minecraft:arrow`) `block` (the block it hit) `dimension` |
| `enter_area` | A player walks into the area | the player | | `self` | `item` `item_name` `sneaking` `dimension` |
| `weather_change` | The weather changes; fires once for each player in that dimension | the player | | `self` | `weather`: `clear` `rain` `thunder`. `dimension` |
| `block_ambient` | Always, at every matching block near a player. The effect replays for as long as the block is there, and stops when it is broken or everyone leaves | | | the block | `block` (required) `dimension` |

### Matching

- `item`, `block` and `entity` take an id (`minecraft:blaze_rod`) or a tag with a `#` in front (`#minecraft:swords`).
- `item_name` is the item's name exactly as it appears in game, so an item renamed in an anvil or given with
  `/give @s minecraft:blaze_rod[custom_name="Void Staff"]` can be your magic item (on 1.20.1 the command is
  `/give @s minecraft:blaze_rod{display:{Name:'"Void Staff"'}}`).
- `sneaking` is `true` or `false`.
- `dimension` is an id such as `minecraft:the_nether`.

### `enter_area`

Give the area as two corners (both blocks included) or as a center and a radius:

```json
{"on": "enter_area", "area": {"min": [100, 60, 100], "max": [120, 80, 120]}, "play": "mypack:boss", "cooldown": 2400}
{"on": "enter_area", "area": {"center": [110, 70, 110], "radius": 10}, "play": "mypack:boss"}
```

### `block_ambient`

Takes `match`, `play`, `offset` and `with` like the others, and instead of `at`, `cooldown` and `chance`:

| Field | Meaning | Default |
|---|---|---|
| `range` | How close a player has to be, 1 to 32 blocks | `16` |
| `max` | How many blocks can play it at once; the nearest ones win | `16` |
| `every` | Least ticks between the start of one play and the next. 0 replays as soon as the effect ends | `0` |

New and removed blocks are noticed within a second.

## Commands

For operators (permission level 2).

| Command | Does |
|---|---|
| `/arcfx play <id>` | Plays the effect at what you are looking at. You are its `self` |
| `/arcfx play <id> <x> <y> <z>` | Plays it at a position |
| `/arcfx stop` | Stops every effect from datapacks and scripts |
| `/arcfx stop <id>` | Stops every play of one effect |
| `/arcfx list` | Lists the effects and triggers that are loaded |
| `/arcfx validate` | Checks every effect and trigger file as it is on disk now, and names what is wrong |

## Limits

- 64 layers in an effect, and 512 steps once repeats are counted
- A layer starts within 12000 ticks (10 minutes) and lives at most 72000 ticks
- Files up to 256 KB
- 512 authored effects playing at once; more are not started until some end

## Sharing

Effects and triggers live on the server. Players need Arc Effects installed and nothing else: your datapack is not sent to them.
Custom sounds are the exception, since sound files come from a resource pack.

## For mods and script engines

The same JSON can be defined at runtime through `com.itmecasey.arceffects.api.ArcScripts`:

```java
ArcScripts.defineEffect("mymod", "mymod:zap", "{\"preset\": \"lightning\", \"color\": \"#ff40ff\"}");
ArcScripts.defineTrigger("mymod", "mymod:zap", new TriggerBuilder("hit_entity", "mymod:zap").match("item", "#minecraft:swords"));

ArcScripts.Handle handle = ArcScripts.play(level, "mymod:zap", pos, player, target, Map.of("scale", 2));
handle.stop();

ArcScripts.onEnd("mymod", event -> System.out.println(event.handle().effect() + " " + event.reason()));
ArcScripts.setClouds(server, "storm");
ArcScripts.clear("mymod");   // everything this owner defined, disabled or listens to
```

Runtime definitions belong to the owner named in the first argument. `/reload` does not touch them, they win over a datapack
file with the same id, and `removeEffect`, `removeTrigger` or `clear` bring the datapack's version back. A script engine that
reruns its scripts on reload should call `clear` with its owner before it does. Call everything on the server thread.
