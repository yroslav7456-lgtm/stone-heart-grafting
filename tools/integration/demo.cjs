// Prepare only the isolated local test world for a hands-on demonstration.
const fs = require('node:fs');
const path = require('node:path');
const { Rcon } = require('rcon-client');
const local = path.resolve(__dirname, '../../.local-test');
const properties = Object.fromEntries(fs.readFileSync(path.join(local, 'server.properties'), 'utf8')
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const i = line.indexOf('=');
    return [line.slice(0, i).trim(), line.slice(i + 1)];
  }));
const username = process.argv[2] || 'korgy';
if (!/^\w{1,16}$/.test(username)) throw new Error('Invalid Minecraft username');

(async () => {
  const rcon = await Rcon.connect({ host: '127.0.0.1', port: Number(properties['rcon.port']),
    password: properties['rcon.password'] });
  try {
    const commands = [
      'gamerule doMobLoot false',
      'kill @e[tag=stoneheart_test]',
      'kill @e[tag=stoneheart_demo]',
      'gamerule doMobSpawning false',
      'gamerule doDaylightCycle false',
      'gamerule doWeatherCycle false',
      'time set noon', 'weather clear',
      'fill -5 -61 -3 5 -61 8 polished_andesite',
      'setworldspawn 0 -60 5',
      'setblock 2 -60 1 stone',
      'setblock 2 -61 1 polished_blackstone',
      'summon cow -1.5 -60 1.5 {Tags:["stoneheart_demo"],NoAI:1b,Silent:1b,PersistenceRequired:1b,CustomName:\'{"text":"Піддослідна корова","color":"light_purple"}\',CustomNameVisible:1b,Health:100f,attributes:[{id:"minecraft:generic.max_health",base:100d}]}',
      'summon text_display -1.5 -57.5 1.5 {Tags:["stoneheart_demo"],billboard:"center",text:\'{"text":"1. ПКМ голкою по мобу","color":"light_purple"}\',background:1073741824}',
      'summon text_display 2.5 -58 1.5 {Tags:["stoneheart_demo"],billboard:"center",text:\'{"text":"2. ПКМ по каменю","color":"gold"}\',background:1073741824}',
      'summon text_display 2.5 -58.35 1.5 {Tags:["stoneheart_demo"],billboard:"center",text:\'{"text":"3. ЛКМ по каменю","color":"gold"}\',background:1073741824}',
      `op ${username}`,
      `gamemode survival ${username}`,
      `tp ${username} 0.5 -60 5.5 180 12`,
      `effect give ${username} minecraft:saturation 10 1 true`,
      // /execute invokes plugin commands through a proxy sender rather than a Player.
      // Place the same marked item directly for this console-controlled demo.
      `item replace entity ${username} hotbar.0 with minecraft:stick[minecraft:custom_name='{"text":"Голка прищеплення","color":"light_purple","italic":false}',minecraft:custom_data={PublicBukkitValues:{"stoneheart:needle":1b}}]`,
      `item replace entity ${username} hotbar.1 with minecraft:cow_spawn_egg 16`,
      `tellraw ${username} {"text":"Голка: ПКМ по корові → ПКМ по каменю → бий камінь ЛКМ. Червона нитка = зв’язок. Shift+ПКМ — скасувати. Зв’язок 15 с; перезарядка 30 с.","color":"yellow"}`,
      `title ${username} title {"text":"Камінь із серцем","color":"light_purple"}`,
      `title ${username} subtitle {"text":"Обери голку в першому слоті","color":"white"}`
    ];
    for (const command of commands) console.log(command, '=>', await rcon.send(command));
  } finally { await rcon.end(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
