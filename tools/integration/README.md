# Foreign Wound: real Paper verification

Development-only tools; they are **not** plugin dependencies and are not bundled
in the JAR. Mineflayer sends real Minecraft 1.21.1 interactions, melee attacks
and bow use. RCON queries the server's actual entity health and sets up fixtures.

Use a disposable Paper 1.21.1 server under `.local-test/`, install
one `ForeignWound-2.1.0-en.jar` or `ForeignWound-2.1.0-uk.jar`, and use the default plugin config. Bind to loopback:

```properties
server-ip=127.0.0.1
server-port=25585
online-mode=false
enforce-secure-profile=false
enable-rcon=true
rcon.port=25586
rcon.password=YOUR_LOCAL_TEST_PASSWORD
spawn-protection=0
level-type=minecraft:flat
generate-structures=false
```

Accept Minecraft's EULA if you agree, then start Paper with Java 21. The flat world
should have grass at Y=-61. Wait for `Done`, then from the repository root:

```text
npm ci --prefix tools/integration
npm test --prefix tools/integration
```

The script reads connection settings from `.local-test/server.properties` and
connects only to loopback. It places test mobs/blocks near (0, -60, 0), removes
tagged fixtures, and creates operator bot accounts. **Do not run while someone
is playing in this disposable world.** Fresh accounts isolate cooldown tests;
production spell timings and damage rules are not shortened or bypassed.

The default expected language is English. Set environment variable
`WOUND_TEST_LANGUAGE=uk` when testing the Ukrainian JAR. Optionally set
`WOUND_TEST_DIR` to the absolute path of another disposable server directory;
both tools otherwise use `.local-test/`.

Results are written to `playtest-result-en.json` or `playtest-result-uk.json` in
the selected test directory. Server/client data,
credentials, installed dependencies and logs are excluded from Git. Particle
checks verify delivery, not subjective visual quality. Test tools also verify
real charged sword attacks and an actual server-side arrow shot, environmental
damage, direction, armor applied once, multiple casters, cancellation, reconnect,
expiry, range, dimension changes, death and invalid selections.

The 2.1.0 suite also checks localized item name/lore and boss bar text. Final
artifact hashes and per-language results are in [VALIDATION.md](../../docs/VALIDATION.md).

For a human already connected to the disposable server:

```text
node tools/integration/demo.cjs YourPlayerName
```

This sets up a cyan-labeled decoy cow and red recipient sheep, grants operator
status, teleports the player to a platform, switches them to Survival, and places
the needle, sword, bow, arrows and spawn eggs in the hotbar. Both demo mobs have
100 health and knockback resistance to make repeated demonstrations easier;
the plugin itself does not grant those properties.

Demo labels follow `WOUND_TEST_LANGUAGE` as well; they are development-world
fixtures, not entities created by the production spell.

The production permission and spell are used, including the administrative
`/graft give <player>` command. No pre-created link or special demo damage code is used.
