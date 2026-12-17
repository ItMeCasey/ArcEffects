ArcEffects.define('test:boom', {
  layers: [
    { type: 'orb', color: '#ff0000', life: 120 },
    { type: 'ring', at: 10, color: '#ffaa00', life: 120 },
    { type: 'damage', at: 14, amount: 6, radius: 3 },
  ],
});
ArcEffects.trigger('test:staff', { on: 'item_use', match: { item: 'minecraft:blaze_rod' }, play: 'test:boom', cooldown: 20 });

ItemEvents.rightClicked('minecraft:stick', event => {
  ArcEffects.play('laser').from(event.player).to(0.5, -55, 20).width(2).color('#00ff01').life(400).start();
});

ArcEffects.define('test:mark', { preset: 'burst', life: 400, sound: '' });
ItemEvents.rightClicked('minecraft:bone', event => {
  ArcEffects.play('test:mark').at(event.player).toLook(32).color('#000022').start();
});

let shield = null;
ItemEvents.rightClicked('minecraft:feather', event => {
  if (shield && shield.running()) {
    shield.stop();
  } else {
    shield = ArcEffects.play('dome').at(event.player).color('#000077').start();
  }
});

ArcEffects.define('test:short', { preset: 'burst', color: '#000044', life: 15, sound: '' });
ArcEffects.trigger('test:short', { on: 'item_use', match: { item: 'minecraft:slime_ball' }, play: 'test:short', cooldown: 5 });
ArcEffects.on('end', 'test:short', event => {
  ArcEffects.play('test:mark').at({ x: event.x, y: event.y, z: event.z }).color('#000033').start();
});

ItemEvents.rightClicked('minecraft:coal', event => {
  ArcEffects.clouds(event.player, 'storm');
  ArcEffects.shake(event.player, 3, 10);
  ArcEffects.flash(event.player.username, '#8a2bff', 10);
});
ItemEvents.rightClicked('minecraft:charcoal', event => {
  ArcEffects.clouds(event.player, 'off');
});

ArcEffects.define('test:show', {
  layers: [
    { type: 'orb', color: '#c080ff', radius: 1.6, life: 120, from: { at: 'origin', offset: [0, 2.5, 0] } },
    { preset: 'explosion', color: '#8a2bff', radius: 3, sound: '' },
    { type: 'ring', color: '#c080ff', radius: 6, life: 120, grow: false },
    { type: 'beam', path: 'helix', style: 'laser', color: '#9b5cff', width: 2, life: 120, to: { at: 'origin', offset: [0, 2.5, 0] } },
  ],
});
ItemEvents.rightClicked('minecraft:amethyst_shard', event => {
  ArcEffects.play('test:show').from(event.player).to(0.5, -60, 7.5).start();
});
