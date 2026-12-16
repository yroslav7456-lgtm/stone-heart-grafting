// Real packets against Paper 1.21.1; development-only, no mocked Bukkit events.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { once } = require('node:events');
const mineflayer = require('mineflayer');
const { Rcon } = require('rcon-client');

const local = process.env.WOUND_TEST_DIR ? path.resolve(process.env.WOUND_TEST_DIR) : path.resolve(__dirname, '../../.local-test');
const language = process.env.WOUND_TEST_LANGUAGE || 'en';
if (!['en', 'uk'].includes(language)) throw new Error('WOUND_TEST_LANGUAGE must be en or uk');
const translations = Object.fromEntries(fs.readFileSync(path.resolve(__dirname, '../../src/main/lang', language, 'messages.properties'), 'utf8')
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const i = line.indexOf('='); return [line.slice(0, i), line.slice(i + 1)];
  }));
const isMessage = (text, key) => text.includes(translations[key].split(/%[ds]/)[0]);
const properties = Object.fromEntries(fs.readFileSync(path.join(local, 'server.properties'), 'utf8')
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const i = line.indexOf('='); return [line.slice(0, i).trim(), line.slice(i + 1)];
  }));
const runId = Date.now().toString(36);
const sourceSelector = '@e[tag=wound_source,limit=1]';
const recipientSelector = '@e[tag=wound_recipient,limit=1]';
const pause = ms => new Promise(resolve => setTimeout(resolve, ms));
let bot, observer, rcon, scenario = 0;
let username = `W${runId}0`;
const messages = [], particles = [], bosses = [], checks = [];
const startedAt = new Date().toISOString();
async function command(text) { return rcon.send(text); }
async function waitFor(predicate, description, timeout = 5000) {
  const until = Date.now() + timeout;
  while (Date.now() < until) { if (await predicate()) return; await pause(50); }
  throw new Error(`Timed out: ${description}`);
}
function check(name, condition) {
  assert.ok(condition, name); checks.push(name); console.log(`PASS ${name}`);
}
async function login(name) {
  const client = mineflayer.createBot({ host: '127.0.0.1', port: Number(properties['server-port']),
    username: name, version: '1.21.1', auth: 'offline', hideErrors: true });
  client.on('error', error => console.error('CLIENT', error.message));
  client.on('kicked', reason => console.error('KICKED', JSON.stringify(reason)));
  client.on('messagestr', text => {
    messages.push(text); if (text.includes(translations.prefix)) console.log('CHAT', text);
  });
  client.on('particle', particle => particles.push(particle.name));
  client.on('bossBarCreated', bar => bosses.push(bar));
  let timer;
  try {
    await Promise.race([once(client, 'spawn'), new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error('Login timeout')), 20000);
    })]);
  } finally { clearTimeout(timer); }
  await command(`op ${name}`);
  await command(`tp ${name} 0.5 -60 0.5`);
  await pause(400);
  return client;
}
function entity(type) {
  return Object.values(bot.entities).filter(e => e.name === type)
    .sort((a, b) => a.position.distanceTo(bot.entity.position) - b.position.distanceTo(bot.entity.position))[0];
}
async function equip(name, actor = bot) {
  await waitFor(() => actor.inventory.items().some(item => item.name === name), `inventory ${name}`);
  await actor.equip(actor.inventory.items().find(item => item.name === name), 'hand');
  await pause(100);
}
async function fixture() {
  await command('gamerule doMobLoot false');
  await command('gamerule doMobSpawning false');
  await command('kill @e[tag=wound_test]');
  await command('kill @e[tag=stoneheart_test]');
  await command('kill @e[tag=stoneheart_demo]');
  await pause(1200); // Death animations leave stale entities visible to clients.
  await command(`gamemode survival ${username}`);
  await command(`tp ${username} 0.5 -60 0.5`);
  const stats = 'NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:100f,attributes:[{id:"minecraft:generic.max_health",base:100d},{id:"minecraft:generic.knockback_resistance",base:1d}]';
  await command(`summon cow 0.5 -60 2.5 {Tags:["wound_test","wound_source"],${stats}}`);
  await command(`summon sheep 6.5 -60 2.5 {Tags:["wound_test","wound_recipient"],Color:14b,${stats}}`);
  await command(`clear ${username}`);
  bot.chat('/graft');
  await equip('stick');
  await command(`give ${username} diamond_sword`);
  await command(`give ${username} bow`);
  await command(`give ${username} arrow 32`);
  await waitFor(() => entity('cow') && entity('sheep'), 'both mobs visible');
}
async function fresh() {
  if (bot) { bot.quit(); await pause(300); }
  username = `W${runId}${++scenario}`;
  bot = await login(username); await fixture();
}
async function cast() {
  await equip('stick');
  await bot.activateEntity(entity('cow'));
  await pause(100);
  await command(`tp ${username} 6.5 -60 0.5`);
  await pause(150);
  await bot.activateEntity(entity('sheep'));
  await pause(200);
  await command(`tp ${username} 0.5 -60 0.5`);
  await pause(200);
}
async function health(selector) {
  const response = await command(`data get entity ${selector} Health`);
  const match = response.match(/:\s*([\d.]+)f/);
  assert.ok(match, response); return Number(match[1]);
}
async function hp() { return [await health(sourceSelector), await health(recipientSelector)]; }
async function attack(type = 'cow', actor = bot) {
  const target = Object.values(actor.entities).find(e => e.name === type);
  await actor.lookAt(target.position.offset(0, 0.8, 0), true);
  await pause(700); // Fully charged vanilla sword attack and normal hurt cooldown.
  actor.attack(target); await pause(200);
}
async function damage(selector, amount = 4, type = 'generic') {
  await pause(650);
  await command(`damage ${selector} ${amount} minecraft:${type}`);
  await pause(150);
}
async function assertEnded(name, trigger) {
  await fresh(); await cast();
  const index = messages.length;
  await trigger();
  await waitFor(() => messages.slice(index).some(t => ['end.expired', 'end.range', 'end.unavailable', 'end.death', 'end.invulnerable']
    .some(key => isMessage(t, key))), name, 18000);
  const before = await hp();
  const particleIndex = particles.length;
  await damage(sourceSelector);
  const after = await hp();
  check(`${name}: source takes normal damage again`, Math.abs(before[0] - after[0] - 4) < 0.01);
  check(`${name}: recipient is untouched`, before[1] === after[1]);
  check(`${name}: thread is removed`, !particles.slice(particleIndex).includes('dust'));
}

async function main() {
  rcon = await Rcon.connect({ host: '127.0.0.1', port: Number(properties['rcon.port']), password: properties['rcon.password'] });
  console.log(await command('version StoneHeart'));
  await fresh();
  check('/graft grants a marked needle', bot.heldItem.name === 'stick');
  check(`needle name is localized (${language})`, (await command(`data get entity ${username} SelectedItem.components."minecraft:custom_name"`)).includes(translations['needle.name']));
  check(`needle lore is localized (${language})`, (await command(`data get entity ${username} SelectedItem.components."minecraft:lore"`)).includes(translations['needle.lore1']));
  await equip('diamond_sword');
  let before = await hp();
  await attack();
  const baseline = before[0] - (await hp())[0];
  check('real unlinked sword attack damages source', baseline > 0);
  await command(`data merge entity ${sourceSelector} {Health:100f}`);
  await cast();
  check('two different mobs create directed graft', messages.some(t => isMessage(t, 'cast.success')));
  check('directional thread reaches client', particles.includes('dust'));
  check('timer boss bar reaches client', bosses.length > 0);
  check(`bossbar is localized (${language})`, String(bosses[0].title).includes(translations['spell.name']));
  await equip('diamond_sword');
  before = await hp(); await attack(); let after = await hp();
  check('sword no longer hurts source', before[0] === after[0]);
  check('recipient receives real sword damage, not fixed spell damage', Math.abs(before[1] - after[1] - baseline) < 0.01);
  check('transfer impact particles reach client', particles.includes('damage_indicator') && particles.includes('electric_spark'));
  before = await hp(); await damage(sourceSelector, 6, 'fall'); after = await hp();
  check('environmental damage also transfers', before[0] === after[0] && before[1] - after[1] === 6);
  before = await hp(); await damage(recipientSelector, 4); after = await hp();
  check('direct recipient damage never transfers backwards', before[0] === after[0] && before[1] - after[1] === 4);

  // Standard bow packets create and fire a real server-side arrow.
  await equip('bow');
  await bot.lookAt(entity('cow').position.offset(0, 0.8, 0), true);
  before = await hp();
  bot.activateItem(); await pause(1200); bot.deactivateItem();
  await pause(700); after = await hp();
  check('real bow shot transfers to recipient', before[0] === after[0] && before[1] > after[1]);

  await equip('stick');
  bot.setControlState('sneak', true); await pause(100); bot.activateItem();
  await pause(200); bot.deactivateItem(); bot.setControlState('sneak', false);
  check('sneak-right-click air ends link', messages.some(t => isMessage(t, 'end.cancel')));
  before = await hp(); await damage(sourceSelector); after = await hp();
  check('cancel restores ordinary damage', before[0] - after[0] === 4 && before[1] === after[1]);
  let index = messages.length;
  await bot.activateEntity(entity('cow')); await pause(150);
  check('cancel retains cooldown', messages.slice(index).some(t => isMessage(t, 'cooldown.chat')));
  bot.quit(); await pause(300); bot = await login(username); await equip('stick');
  index = messages.length; await bot.activateEntity(entity('cow')); await pause(150);
  check('reconnect retains cooldown', messages.slice(index).some(t => isMessage(t, 'cooldown.chat')));

  await fresh();
  index = messages.length; await bot.activateEntity(entity('cow')); await pause(100);
  await bot.activateEntity(entity('cow')); await pause(150);
  check('self link is rejected without spending selection', messages.slice(index).some(t => isMessage(t, 'error.same')));
  bot.chat('/graft cancel'); await pause(150);
  index = messages.length;
  bot._client.write('use_entity', { target: entity('cow').id, mouse: 0, hand: 1, sneaking: false }); await pause(150);
  check('offhand interaction is ignored', !messages.slice(index).some(t => t.includes('1/2:')));
  await command(`clear ${username} stick`);
  await command(`give ${username} stick[minecraft:custom_name='"Голка чужої рани"']`);
  await equip('stick'); index = messages.length;
  await bot.activateEntity(entity('cow')); await pause(150);
  check('renamed ordinary stick cannot select', !messages.slice(index).some(t => t.includes('1/2:')));

  await fresh();
  await command(`attribute ${recipientSelector} minecraft:generic.armor base set 20`);
  before = await hp(); await damage(recipientSelector, 7, 'mob_attack'); after = await hp();
  const armoredBaseline = before[1] - after[1];
  await command(`attribute ${sourceSelector} minecraft:generic.armor base set 20`);
  await cast(); before = await hp(); await damage(sourceSelector, 7, 'mob_attack'); after = await hp();
  check('source armor does not reduce the transferred raw wound', before[0] === after[0]);
  check(`recipient armor applies exactly once (baseline ${armoredBaseline.toFixed(3)}, transfer ${(before[1] - after[1]).toFixed(3)})`,
    Math.abs(before[1] - after[1] - armoredBaseline) < 0.001 && armoredBaseline < 7);

  await fresh(); await cast();
  observer = await login(`O${runId}`);
  await command(`graft give ${observer.username}`); await equip('stick', observer);
  index = messages.length;
  await observer.activateEntity(Object.values(observer.entities).find(e => e.name === 'cow')); await pause(200);
  check('another caster cannot reuse a linked mob', messages.slice(index).some(t => isMessage(t, 'error.busy')));
  await command(`give ${observer.username} diamond_sword`); await equip('diamond_sword', observer);
  before = await hp(); await attack('cow', observer); after = await hp();
  check('another player normal attack also transfers', before[0] === after[0] && before[1] > after[1]);
  observer.quit(); observer = null;

  await assertEnded('distance break', async () => {
    await command(`tp ${username} 40.5 -60 0.5`); await pause(350);
    await command(`tp ${username} 0.5 -60 0.5`); await pause(150);
  });
  await assertEnded('dimension break', async () => {
    await command(`execute in minecraft:the_end run tp ${username} 0 80 0`); await pause(350);
    await command(`execute in minecraft:overworld run tp ${username} 0.5 -60 0.5`); await pause(200);
  });
  await assertEnded('15-second expiry', () => pause(15300));

  await fresh(); await bot.activateEntity(entity('cow')); await pause(15300);
  index = messages.length;
  await command(`tp ${username} 6.5 -60 0.5`); await pause(150);
  await bot.activateEntity(entity('sheep')); await pause(200);
  check('expired selection starts a new first target', messages.slice(index).some(t => t.includes('1/2:'))
    && !messages.slice(index).some(t => isMessage(t, 'cast.success')));

  await fresh(); await cast();
  await command(`data merge entity ${recipientSelector} {Health:2f}`);
  before = await hp(); await damage(sourceSelector, 7);
  check('lethal transfer leaves source unharmed', await health(sourceSelector) === before[0]);
  check('recipient death removes the link', messages.some(t => isMessage(t, 'end.recipient-death')));
  before = await health(sourceSelector); await damage(sourceSelector);
  check('damage is normal immediately after recipient death', before - await health(sourceSelector) === 4);

  await fresh(); await command(`data merge entity ${recipientSelector} {Invulnerable:1b}`);
  index = messages.length; await cast();
  check('invulnerable recipient cannot be linked', messages.slice(index).some(t => isMessage(t, 'error.vulnerable'))
    && !messages.slice(index).some(t => isMessage(t, 'cast.success')));
  console.log(`COMPLETE: ${checks.length} Foreign Wound live checks passed`);
}

(async () => {
  let error;
  try { await main(); } catch (caught) { error = caught; console.error(caught.stack); }
  finally {
    fs.writeFileSync(path.join(local, `playtest-result-${language}.json`), JSON.stringify({ version: '2.1.0', language, startedAt,
      finishedAt: new Date().toISOString(), passed: checks, failure: error?.message || null,
      particleTypes: [...new Set(particles)] }, null, 2));
    if (observer) observer.quit();
    if (bot) { bot.quit(); await pause(200); }
    if (rcon) await rcon.end();
  }
  process.exitCode = error ? 1 : 0;
})();
