// Prepare only the isolated test world for the Foreign Wound hands-on demo.
const fs = require('node:fs');
const path = require('node:path');
const { Rcon } = require('rcon-client');
const local = path.resolve(__dirname, '../../.local-test');
const properties = Object.fromEntries(fs.readFileSync(path.join(local, 'server.properties'), 'utf8')
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const i = line.indexOf('='); return [line.slice(0, i).trim(), line.slice(i + 1)];
  }));
const username = process.argv[2] || 'korgy';
if (!/^\w{1,16}$/.test(username)) throw new Error('Invalid Minecraft username');
const text = (x, y, z, label, color) => `summon text_display ${x} ${y} ${z} {Tags:["wound_demo"],billboard:"center",text:'${JSON.stringify({ text: label, color })}',background:1073741824}`;

(async () => {
  const rcon = await Rcon.connect({ host: '127.0.0.1', port: Number(properties['rcon.port']), password: properties['rcon.password'] });
  try {
    const stats = 'NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:100f,attributes:[{id:"minecraft:generic.max_health",base:100d},{id:"minecraft:generic.knockback_resistance",base:1d}]';
    const commands = [
      'gamerule doMobLoot false', 'gamerule doMobSpawning false',
      'kill @e[tag=wound_test]', 'kill @e[tag=wound_demo]',
      'kill @e[tag=stoneheart_demo]', 'kill @e[tag=stoneheart_test]',
      'gamerule doDaylightCycle false', 'gamerule doWeatherCycle false',
      'time set noon', 'weather clear',
      'fill -6 -61 -3 6 -61 8 polished_andesite',
      'setworldspawn 0 -60 4',
      'setblock 2 -60 1 air', 'setblock 2 -60 0 air',
      'setblock -2 -61 1 cyan_concrete', 'setblock 2 -61 1 red_concrete',
      `summon cow -1.5 -60 1.5 {Tags:["wound_demo"],CustomName:'{"text":"ПРИМАНКА — бий мечем","color":"aqua"}',CustomNameVisible:1b,${stats}}`,
      `summon sheep 2.5 -60 1.5 {Tags:["wound_demo"],Color:14b,CustomName:'{"text":"ПРИЙМАЧ — отримує рану","color":"red"}',CustomNameVisible:1b,${stats}}`,
      text(-1.5, -57.4, 1.5, '1. ПКМ ГОЛКОЮ', 'aqua'),
      text(2.5, -57.4, 1.5, '2. ПКМ ГОЛКОЮ', 'red'),
      text(0.5, -57.0, -1.5, '3. ВІЗЬМИ МЕЧ І БИЙ КОРОВУ', 'gold'),
      `op ${username}`, `gamemode survival ${username}`,
      `tp ${username} 0.5 -60 3.3 180 8`,
      `effect give ${username} minecraft:saturation 10 1 true`,
      `item replace entity ${username} hotbar.0 with air`,
      `graft give ${username}`,
      `item replace entity ${username} hotbar.1 with diamond_sword`,
      `item replace entity ${username} hotbar.2 with bow`,
      `item replace entity ${username} hotbar.3 with arrow 64`,
      `item replace entity ${username} hotbar.4 with cow_spawn_egg 16`,
      `item replace entity ${username} hotbar.5 with sheep_spawn_egg 16`,
      `tellraw ${username} {"text":"1: голка → ПКМ по корові → ПКМ по червоній вівці. Потім 2: меч → бий КОРОВУ. Вівця отримує шкоду, корова ціла. Зв’язок 15 с, перезарядка 20 с. Shift+ПКМ голкою — скасувати.","color":"yellow"}`,
      `title ${username} title {"text":"Чужа рана","color":"light_purple"}`,
      `title ${username} subtitle {"text":"Корова → червона вівця · потім бий корову мечем","color":"white"}`
    ];
    for (const command of commands) console.log(command, '=>', await rcon.send(command));
  } finally { await rcon.end(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
