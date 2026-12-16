// Prepare only the isolated test world for the Foreign Wound hands-on demo.
const fs = require('node:fs');
const path = require('node:path');
const { Rcon } = require('rcon-client');
const local = process.env.WOUND_TEST_DIR ? path.resolve(process.env.WOUND_TEST_DIR) : path.resolve(__dirname, '../../.local-test');
const language = process.env.WOUND_TEST_LANGUAGE || 'en';
const labels = {
  en: {
    source: 'DECOY — attack with your sword', recipient: 'RECIPIENT — receives the wound',
    first: '1. RIGHT-CLICK WITH THE NEEDLE', second: '2. RIGHT-CLICK WITH THE NEEDLE',
    attack: '3. EQUIP YOUR SWORD AND ATTACK THE COW', title: 'Foreign Wound',
    subtitle: 'Cow → red sheep · then attack the cow with your sword',
    help: 'Slot 1: needle → right-click cow → right-click red sheep. Slot 2: sword → attack the COW. The sheep receives the damage. Link: 15 s; cooldown: 20 s. Sneak + right-click with the needle to cancel.'
  },
  uk: {
    source: 'ПРИМАНКА — бий мечем', recipient: 'ПРИЙМАЧ — отримує рану',
    first: '1. ПКМ ГОЛКОЮ', second: '2. ПКМ ГОЛКОЮ',
    attack: '3. ВІЗЬМИ МЕЧ І БИЙ КОРОВУ', title: 'Чужа рана',
    subtitle: 'Корова → червона вівця · потім бий корову мечем',
    help: '1: голка → ПКМ по корові → ПКМ по червоній вівці. Потім 2: меч → бий КОРОВУ. Вівця отримує шкоду, корова ціла. Зв’язок 15 с, перезарядка 20 с. Shift+ПКМ голкою — скасувати.'
  }
}[language];
if (!labels) throw new Error('WOUND_TEST_LANGUAGE must be en or uk');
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
      `summon cow -1.5 -60 1.5 {Tags:["wound_demo"],CustomName:'${JSON.stringify({text:labels.source,color:'aqua'})}',CustomNameVisible:1b,${stats}}`,
      `summon sheep 2.5 -60 1.5 {Tags:["wound_demo"],Color:14b,CustomName:'${JSON.stringify({text:labels.recipient,color:'red'})}',CustomNameVisible:1b,${stats}}`,
      text(-1.5, -57.4, 1.5, labels.first, 'aqua'),
      text(2.5, -57.4, 1.5, labels.second, 'red'),
      text(0.5, -57.0, -1.5, labels.attack, 'gold'),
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
      `tellraw ${username} ${JSON.stringify({text:labels.help,color:'yellow'})}`,
      `title ${username} title ${JSON.stringify({text:labels.title,color:'light_purple'})}`,
      `title ${username} subtitle ${JSON.stringify({text:labels.subtitle,color:'white'})}`
    ];
    for (const command of commands) console.log(command, '=>', await rcon.send(command));
  } finally { await rcon.end(); }
})().catch(error => { console.error(error); process.exitCode = 1; });
