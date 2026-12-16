// Real network client tests against the isolated Paper server, not mocked Bukkit events.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { once } = require('node:events');
const mineflayer = require('mineflayer');
const { Rcon } = require('rcon-client');
const { Vec3 } = require('vec3');

const root = path.resolve(__dirname, '../..');
const local = path.join(root, '.local-test');
const properties = Object.fromEntries(fs.readFileSync(path.join(local, 'server.properties'), 'utf8')
  .split(/\r?\n/).filter(line => line.includes('=')).map(line => {
    const i = line.indexOf('=');
    return [line.slice(0, i).trim(), line.slice(i + 1)];
  }));
const runId = Date.now().toString(36);
let username = `Heart${runId}`;
const anchor = new Vec3(2, -60, 0);
const selector = '@e[tag=stoneheart_test,type=cow,limit=1]';
const pause = ms => new Promise(resolve => setTimeout(resolve, ms));
let bot, rcon, sequence = 0;
let scenario = 0;
const messages = [];
const particles = [];
const checks = [];
const startedAt = new Date().toISOString();

async function waitFor(predicate, description, timeout = 5000) {
  const until = Date.now() + timeout;
  while (Date.now() < until) {
    if (await predicate()) return;
    await pause(50);
  }
  throw new Error(`Timed out: ${description}`);
}

function check(name, condition) {
  assert.ok(condition, name);
  checks.push(name);
  console.log(`PASS ${name}`);
}

async function command(text) { return rcon.send(text); }

async function connect() {
  bot = mineflayer.createBot({ host: '127.0.0.1', port: Number(properties['server-port']),
    username, version: '1.21.1', auth: 'offline', hideErrors: true });
  bot.on('error', error => console.error('CLIENT', error.message));
  bot.on('kicked', reason => console.error('KICKED', JSON.stringify(reason)));
  bot.on('messagestr', text => {
    messages.push(text);
    if (text.includes('[Камінь')) console.log('CHAT', text);
  });
  bot.on('particle', particle => particles.push(particle.name));
  let timer;
  try {
    await Promise.race([once(bot, 'spawn'), new Promise((_, reject) => {
      timer = setTimeout(() => reject(new Error('Login timeout')), 20000);
    })]);
  } finally { clearTimeout(timer); }
  await command(`op ${username}`);
  await command(`tp ${username} 0.5 -60 0.5`);
  await pause(700);
}

async function fixture(mode = 'survival') {
  await command('kill @e[tag=stoneheart_test]');
  // Dead mobs remain client-visible during their death animation.
  await pause(1200);
  await command('gamerule doMobSpawning false');
  await command('gamerule doDaylightCycle false');
  await command('time set noon');
  await command(`gamemode ${mode} ${username}`);
  await command(`tp ${username} 0.5 -60 0.5`);
  await command('setblock 2 -60 0 stone');
  await command('summon cow 0.5 -60 2.5 {Tags:["stoneheart_test"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:40f,attributes:[{id:"minecraft:generic.max_health",base:40d}]}');
  await command(`clear ${username}`);
  bot.chat('/stoneheart');
  await waitFor(() => bot.inventory.items().some(item => item.name === 'stick'), 'needle received');
  await bot.equip(bot.inventory.items().find(item => item.name === 'stick'), 'hand');
  await waitFor(() => Object.values(bot.entities).some(entity => entity.name === 'cow'), 'cow visible');
  await pause(200);
}

function cow() {
  return Object.values(bot.entities).filter(entity => entity.name === 'cow')
    .sort((a, b) => a.position.distanceTo(bot.entity.position) - b.position.distanceTo(bot.entity.position))[0];
}

async function select() {
  await bot.activateEntity(cow());
  await pause(150);
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(350);
}

async function fresh(mode = 'survival') {
  bot.quit();
  await pause(350);
  username = `H${runId}${++scenario}`;
  await connect();
  await fixture(mode);
}

async function assertLinkEnded(name, trigger) {
  await fresh();
  const start = messages.length;
  await select();
  check(`${name}: graft created`, messages.slice(start).some(text => text.includes('Камінь отримав серце')));
  const index = messages.length;
  await trigger();
  await waitFor(() => messages.slice(index).some(text => text.includes('Зв’язок згас')), `${name}: link ended`, 18000);
  const before = await health();
  const particleCount = particles.length;
  await pause(400);
  await hit();
  check(`${name}: no damage after break`, before === await health());
  check(`${name}: particle thread stops`, !particles.slice(particleCount).includes('dust'));
}

async function health() {
  const response = await command(`data get entity ${selector} Health`);
  const match = response.match(/:\s*([\d.]+)f/);
  assert.ok(match, `Health query failed: ${response}`);
  return Number(match[1]);
}

async function hit(count = 1) {
  await bot.lookAt(anchor.offset(0.5, 0.5, 0.5), true);
  for (let i = 0; i < count; i++) {
    bot._client.write('block_dig', { status: 0, location: anchor, face: 4, sequence: sequence++ });
    bot.swingArm();
    bot._client.write('block_dig', { status: 1, location: anchor, face: 4, sequence: sequence++ });
  }
  await pause(200);
}

async function finish() {
  if (bot) { bot.quit(); await pause(250); }
  if (rcon) await rcon.end();
}

async function main() {
  rcon = await Rcon.connect({ host: '127.0.0.1', port: Number(properties['rcon.port']),
    password: properties['rcon.password'] });
  console.log(await command('version StoneHeart'));
  await connect();
  await fixture();
  check('needle command grants marked stick', bot.heldItem?.name === 'stick');
  await select();
  check('mob and block selection creates graft', messages.some(text => text.includes('Камінь отримав серце')));
  check('red thread particles reach a real client', particles.includes('dust'));
  const before = await health();
  await hit();
  check('Survival hit transfers exactly 4 damage', before - await health() === 4);
  check('linked block survives Survival hit', await command('execute if block 2 -60 0 stone') === 'Test passed');
  check('hit heart particles reach a real client', particles.includes('heart'));
  await pause(600);
  const beforeSpam = await health();
  await hit(5);
  check('five immediate clicks cause one hit', beforeSpam - await health() === 4);
  await command(`gamemode creative ${username}`);
  await pause(600);
  const beforeCreative = await health();
  await hit();
  check('Creative hit transfers exactly 4 damage', beforeCreative - await health() === 4);
  check('linked block survives Creative hit', await command('execute if block 2 -60 0 stone') === 'Test passed');

  // Exercise actual sneak/use packets, including the vanilla pre-cancelled air event.
  bot.setControlState('sneak', true);
  await pause(100);
  bot.activateItem();
  await pause(200);
  bot.deactivateItem();
  bot.setControlState('sneak', false);
  check('sneak-right-click air cancels graft', messages.some(text => text.includes('Зв’язок розірвано')));
  const afterCancel = await health();
  await pause(600);
  await hit();
  check('cancelled graft no longer deals damage', await health() === afterCancel);
  const messageIndex = messages.length;
  await bot.activateEntity(cow());
  await pause(200);
  check('cancel preserves cooldown', messages.slice(messageIndex).some(text => text.includes('Перезарядка:')));

  bot.quit();
  await pause(500);
  await connect();
  await waitFor(() => bot.inventory.items().some(item => item.name === 'stick'), 'needle after reconnect');
  await bot.equip(bot.inventory.items().find(item => item.name === 'stick'), 'hand');
  const reconnectIndex = messages.length;
  await bot.activateEntity(cow());
  await pause(200);
  check('reconnect preserves cooldown', messages.slice(reconnectIndex).some(text => text.includes('Перезарядка:')));

  // Fresh accounts isolate each case without bypassing or changing production cooldowns.
  await fresh();
  let index = messages.length;
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(200);
  check('block cannot be selected before a mob', messages.slice(index).some(text => text.includes('Спочатку обери моба')));

  index = messages.length;
  bot._client.write('use_entity', { target: cow().id, mouse: 0, hand: 1, sneaking: false });
  await pause(100);
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(200);
  check('off-hand click does not select a mob', messages.slice(index).some(text => text.includes('Спочатку обери моба'))
    && !messages.slice(index).some(text => text.includes('Моба обрано')));

  await command(`clear ${username}`);
  await command(`give ${username} stick[minecraft:custom_name='"Голка прищеплення"']`);
  await pause(200);
  await bot.equip(bot.inventory.items().find(item => item.name === 'stick'), 'hand');
  index = messages.length;
  await select();
  check('renamed ordinary stick cannot cast', messages.length === index);

  await command(`clear ${username}`);
  bot.chat('/stoneheart');
  await waitFor(() => bot.inventory.items().some(item => item.name === 'stick'), 'fresh marked needle');
  await bot.equip(bot.inventory.items().find(item => item.name === 'stick'), 'hand');
  await bot.activateEntity(cow());
  await pause(100);
  await command('setblock 2 -60 0 bedrock');
  await pause(100);
  index = messages.length;
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(200);
  check('unbreakable block rejected', messages.slice(index).some(text => text.includes('Потрібен твердий блок')));
  await command('setblock 2 -60 0 stone');

  // Selection has not been consumed by a failed block choice.
  index = messages.length;
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(250);
  check('invalid block choice does not spend selection or cooldown', messages.slice(index).some(text => text.includes('Камінь отримав серце')));
  await command(`data merge entity ${selector} {Invulnerable:1b}`);
  const immuneHealth = await health();
  await hit();
  check('normal mob invulnerability is respected', await health() === immuneHealth);

  await assertLinkEnded('distance limit', async () => {
    await command(`tp ${username} 40.5 -60 0.5`);
    await pause(350);
    await command(`tp ${username} 0.5 -60 0.5`);
    await pause(200);
  });
  await assertLinkEnded('anchor removed', async () => {
    await command('setblock 2 -60 0 air');
    await pause(350);
    await command('setblock 2 -60 0 stone');
    await pause(200);
  });
  await assertLinkEnded('15-second expiry', () => pause(15300));

  await fresh();
  await bot.activateEntity(cow());
  await pause(15300);
  index = messages.length;
  await bot.activateBlock(bot.blockAt(anchor));
  await pause(200);
  check('15-second selection timeout enforced', messages.slice(index).some(text => text.includes('Спочатку обери моба')));

  await fresh();
  await select();
  index = messages.length;
  await command(`kill ${selector}`);
  await waitFor(() => messages.slice(index).some(text => text.includes('Зв’язок згас')), 'mob death ends graft');
  check('mob death ends graft', true);

  await fresh();
  await select();
  index = messages.length;
  await command(`execute in minecraft:the_end run tp ${username} 0 80 0`);
  await waitFor(() => messages.slice(index).some(text => text.includes('Зв’язок згас')), 'dimension change ends graft');
  check('dimension change ends graft', true);
  await command(`execute in minecraft:overworld run tp ${username} 0.5 -60 0.5`);

  console.log(`COMPLETE: ${checks.length} live-server checks passed`);
}

(async () => {
  let error;
  try { await main(); } catch (caught) { error = caught; console.error(caught.stack); }
  finally {
    fs.writeFileSync(path.join(local, 'playtest-result.json'), JSON.stringify({ startedAt,
      finishedAt: new Date().toISOString(), passed: checks, failure: error?.message || null,
      particleTypes: [...new Set(particles)], messages }, null, 2));
    await finish();
  }
  process.exitCode = error ? 1 : 0;
})();
