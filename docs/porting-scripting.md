# Porting authored effects to another build

Authored effects (docs/effects.md) and the ModJS global were built on 26.3 and are on all 17 builds now. This is what a build needs
to get them, kept for the next Minecraft version or loader. There are 17 builds: three
loaders each on 26.4, 26.3, 26.2, 26.1.2, plus NeoForge, Forge and Fabric 1.21.1, and Forge and Fabric 1.20.1.

## What is already shared, and needs nothing

Compiled into every build from `common/` as it is. No Minecraft imports, nothing newer than Java 17:

- `common/src/main/java/com/itmecasey/arceffects/script/`: JSON, validation, timeline, per-owner definitions, builders
- `common/src/main/java/com/itmecasey/arceffects/core/Parts.java` and its registration in `Catalog`
- `common/src/test/java/com/itmecasey/arceffects/script/ScriptTest.java` (reads `../examples/datapack`, relative to the loader folder)

The loader modules need **no code changes**: everything is started from `ArcEffectsMod.init()` through Barely Core, and the game
hooks are mixins in the shared `arceffects.mixins.json`.

## What is copied into each `version-<mc>/`

From `version-26.3/src/main/`:

1. `java/.../api/ArcScripts.java`
2. `java/.../server/script/` (6 files)
3. `java/.../net/CloudsPayload.java`
4. `java/.../mixin/script/` (5 files), and the `"mixins"` line in `resources/arceffects.mixins.json`
5. In `ArcEffectsMod.init()`: `ScriptRuntime.install()` and the `CloudsPayload` registration
6. In `server/Lasting.java`: `has(UUID)`
7. In `client/ArcClouds.java`: `fromServer(String)` and `tick(Minecraft)`, and the tick registration in `ArcEffectsClient.init()`

From `version-26.3/src/dev/` for the in-game check: `ScriptTestClient`, `ScriptTestServer`, and the `ARCEFFECTS_SCRIPTTEST` branch in
`ArcEffectsMod.dev`. Then run `python scripts/scripting_test.py <loader>-<mc>`.

Before writing anything against a loader, check `BarelyCore/docs/api/<loader>-<mc>-v2.txt` for `BarelyCoreEvents`,
`BarelyCoreConfigs` and `BarelyCorePayloads.optionalPlayToClient`. `python scripts/check_core_usage.py` must pass.

## Per version

### 26.4 (NeoForge, Forge, Fabric; `version-26.4/`)

Closest to 26.3; expect a straight copy.

- `javap` the five mixin targets on all three loaders before building: `ServerPlayerGameMode` (`useItem`, `useItemOn`,
  `handleBlockBreakAction`, `destroyBlock`), `BlockItem.place`, `LivingEntity` (`hurtServer`, `die`, field `dead`),
  `ServerPlayer.die`, `Projectile.onHit`.
- 26.4 refuses to send word arguments of commands to clients (see the comment in `NetTestServer`). `/arcfx` uses
  `IdentifierArgument` and `Vec3Argument` only; confirm a client can still join and tab-complete it.
- `examples/datapack/pack.mcmeta` declares 15 to 999, so the example pack loads as is.

### 26.2 and 26.1.2 (NeoForge, Forge, Fabric; `version-26.2/`, `version-26.1.2/`)

Same Java and mostly the same names.

- Same `javap` check of the mixin targets.
- Check in `Steps`: `Entity.needsSync` (older name `hasImpulse` or `hurtMarked`), `igniteForTicks`, `hurtServer`,
  `SoundEvent.createVariableRangeEvent`, `level.playSound` overloads.
- Check in `Triggers`: `Level.getRandom`, `LevelChunkSection.maybeHas`, `ResourceKey.identifier()`.
- Check in `ArcFxCommand`: `Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)`.
- The example pack's `pack.mcmeta` declares 15 to 999 and loads as is.

### 1.21.1 (NeoForge, Forge, Fabric; `version-1.21.1/` sources)

- `Identifier` is `ResourceLocation`, `IdentifierArgument` is `ResourceLocationArgument`, `ResourceKey.identifier()` is `location()`.
- Permission check is `source -> source.hasPermission(2)`.
- `LivingEntity.hurtServer(ServerLevel, DamageSource, float)` does not exist: inject into `hurt(DamageSource, float)` (skip the
  client side) and call `entity.hurt(source, amount)` in `Steps`.
- Knockback sync is `entity.hurtMarked = true` plus `ClientboundSetEntityMotionPacket`.
- `ServerPlayerGameMode.handleBlockBreakAction` and `useItem` have the same shape; verify with `javap`. `isWithinBlockInteractionRange`
  is `canInteractWithBlock`.
- `BuiltInRegistries.MOB_EFFECT.get(id)` returns the value: use `getHolder(id)`. `registryAccess().lookupOrThrow(..)` returns a
  `RegistryLookup` whose `get(key)` still gives a holder.
- `InteractionResult` is the old enum; `consumesAction()` exists.
- Entity ignite is `igniteForTicks`; `Screenshot` and GUI accessors in the dev test client differ.
- The example pack's `pack.mcmeta` loads as is (`pack_format` 15 with `supported_formats` 15 to 999).
- Effect folders stay `data/<ns>/arceffects/effects` and `.../triggers`.

### 1.20.1 (Forge, Fabric; `version-1.20.1/`, Java 17)

Everything listed for 1.21.1, and:

- Java 17: the 26.3 sources use `switch` over enums and strings and records only, but check for `List.getFirst` and similar when
  merging later work.
- `igniteForTicks` is `setRemainingFireTicks`.
- `MobEffectInstance` takes the `MobEffect` itself, not a holder: `BuiltInRegistries.MOB_EFFECT.get(id)`.
- Custom item names come from NBT rather than components; `ItemStack.getHoverName()` still works, so `item_name` needs no change.
  The `/give` syntax in the docs is different: `/give @s minecraft:blaze_rod{display:{Name:'"Void Staff"'}}`.
- Payloads are not `CustomPacketPayload`: write `CloudsPayload` the way `version-1.20.1/.../net/StopPayload.java` is written.
- Forge 1.20.1 needs the mixin refmap set up as it already is for the client mixins; confirm the server mixins appear in it.
- The example pack's `pack.mcmeta` loads as is (`pack_format` 15).

## Per loader

- **NeoForge:** nothing beyond the version work.
- **Forge:** nothing beyond the version work; mixins load from the same manifest entry as today. Forge patches vanilla methods more
  than the others, so run the in-game check and not just the build.
- **Fabric:** nothing beyond the version work; `fabric.mod.json` already lists `arceffects.mixins.json`.

## Definition of done for each build

1. `./gradlew build` (through the Gradle slot wrapper) passes, including `ScriptTest`.
2. `python scripts/check_core_usage.py` passes.
3. `python scripts/scripting_test.py <loader>-<mc>` prints `SCRIPTTEST DONE failures=0`.
4. `python scripts/server_test.py <loader>-<mc>` still passes, so the existing API is unchanged.

## The ModJS global

`ArcEffects` in ModJS scripts (docs/scripting.md) comes after authored effects work on a build. Wire it in this order.

Already shared, needs nothing: `common/src/main/java/com/itmecasey/arceffects/script/modjs/` (the global, the play builder and the
reflection bridge; plain Java 17, no Minecraft, ModJS or Rhino imports) and `Layer.beamLike` in common.

Per `version-<mc>/`:

1. Copy `server/script/ScriptBackend.java` from `version-26.3`. It is the only new class with Minecraft imports; the renames are
   the same as for the rest of `server/script/` (on 1.21.1 and 1.20.1 `ResourceKey.identifier()` is `location()`; check
   `MinecraftServer.isSameThread`, `Vec3.atCenterOf` and `Entity.level()`).
2. Apply the `ScriptRuntime` diff: `server()`, the `start` point on `Running`, and the `play` overload that takes it.
3. Apply the `Steps.point` diff: with no source entity, `self` and `hand` are at `running.start` when it is set.
4. In `ArcEffectsMod.init()`, after `ScriptRuntime.install()`:
   `ModJsBridge.install(ScriptBackend::new)` (fully qualified as in 26.3).
5. For the in-game check: copy `dev/ModJsTestClient.java` and the `ARCEFFECTS_MODJSTEST` branch in `ArcEffectsMod.dev`.

Per loader module:

6. NeoForge and Forge: add the optional `modjs` dependency with `ordering` `BEFORE` to the mods.toml, as in the 26.3 templates.
   ModJS runs startup scripts while it is constructed, so without this startup scripts do not see the global.
   Fabric: `"suggests": {"modjs": "*"}` in `fabric.mod.json`.
7. In `build.gradle`, add `java.srcDir '../common/src/testModjs/java'` to the `test` source set and
   `testImplementation "org.mozilla:rhino:1.7.15"` (use the `rhino_version` of that build's ModJS module). Without both, the bridge
   tests are simply not compiled. `ModJsBridgeTest.onlyTheBridgePackageKnowsAboutModJs` reads `../version-26.3`; that is fine as is.

Done when, on top of the list above: `python scripts/modjs_test.py <loader>-<mc> <path to that build's ModJS jar>` prints
`SCRIPTTEST DONE failures=0` and every `SCRIPTTEST PASS` line after it. The test server uses port 8809; `ARCEFFECTS_PORT` overrides it.

KubeJS and CraftTweaker bridges should reuse `ScriptApi` and `ScriptBackend` with their own owner name, so the method names, the
messages and the behavior stay the same in all three.
