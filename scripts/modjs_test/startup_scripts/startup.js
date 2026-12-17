// defined while the game loads; has to exist in every world and survive /reload
ArcEffects.define('test:startup', { preset: 'burst', color: '#000011', life: 400, sound: '' });
ArcEffects.trigger('test:startup', { on: 'item_use', match: { item: 'minecraft:gunpowder' }, play: 'test:startup', cooldown: 5 });
