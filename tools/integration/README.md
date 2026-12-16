# Real Paper integration tests

These development tools are **not** plugin dependencies and are never bundled
in the JAR. They use Mineflayer as a real Minecraft 1.21.1 network client and RCON
to inspect the server's actual entity/block state. No Bukkit events are mocked.

Use an isolated, disposable Paper 1.21.1 server, with the normal StoneHeart JAR
and its default config, under `.local-test/` at the repository root.
Download Paper from its official service, accept the Minecraft EULA if you agree,
and configure `server.properties` with:

```properties
server-ip=127.0.0.1
server-port=25585
online-mode=false
enforce-secure-profile=false
enable-rcon=true
rcon.port=25586
rcon.password=REPLACE_WITH_YOUR_LOCAL_TEST_PASSWORD
spawn-protection=0
level-type=minecraft:flat
generate-structures=false
```

For the flat world use the standard bedrock/dirt/grass layers, with grass at
Y=-61. The script uses the coordinates around (0, -60, 0).
Start Paper with Java 21 and wait for `Done`, then from the repository root:

```text
npm ci --prefix tools/integration
npm test --prefix tools/integration
```

The test is intentionally destructive to its disposable test area: it places
blocks, summons and kills tagged fixture mobs, and creates operator test accounts.
Do not run it while someone is playing in that world. The test reads connection
settings from `.local-test/server.properties`, connects only to loopback, and saves
its results as `.local-test/playtest-result.json`. Server data, credentials, client
data, logs and installed npm modules are excluded from Git.

On 2026-12-16, all **31 checks passed** on official Paper build 133 (SHA-256
`39bd8c00b9e18de91dcabd3cc3dcfa5328685a53b7187a2f63280c22e2d287b9`),
Java 21.0.11, using the default plugin config. The checks include Survival and
Creative damage, preservation of blocks, dust/heart packet delivery, click spam,
sneak cancellation, cooldown across reconnect, ordinary renamed sticks, off-hand
selection, unbreakable blocks, invulnerability, distance, removal of the anchor,
15-second link/selection expiry, mob death and dimension changes.

For an already connected human player, prepare a demonstration with:

```text
node tools/integration/demo.cjs YourPlayerName
```

This places a marked needle in slot 1, spawn eggs in slot 2, and a cow and labeled
stone block on a small platform. It grants operator permissions, switches that
player to Survival and teleports them to the platform. Run only on the disposable
local server. The needle has the same persistent marker as `/stoneheart`.
