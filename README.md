# StoneHeart — Камінь із серцем

A tiny standalone Minecraft plugin inspired by **Reassembly / Grafting** from
*Lord of the Mysteries*: graft a mob's life onto a block, then strike that block
to wound the mob. A crimson particle thread makes the impossible connection visible.

## Requirements and installation

- Paper **1.21.1**, Java **21**. No other plugins, client mods or resource packs required.
- Build with Java 21 or newer installed (Gradle uses a Java 21 toolchain):
  - Windows: `gradlew.bat clean build`
  - Linux/macOS: `bash gradlew clean build`
- Copy `build/libs/StoneHeart-1.0.0.jar` into your Paper server's `plugins/` directory.
- Restart the server. Edit `plugins/StoneHeart/config.yml` and restart to change settings.

This is a Bukkit/Paper server plugin, not a Fabric/NeoForge mod. Other server
versions and Folia are not tested or claimed to be supported.

## Play

1. Run `/stoneheart` to receive the **Голка прищеплення** (Grafting Needle).
2. Hold it in your main hand and **right-click a living mob**.
3. Within 15 seconds, **right-click a solid, breakable block** to create the graft.
4. **Left-click that block with the needle**. Each accepted hit deals 4 damage
   points (2 hearts before armor/modifiers) to the mob. The block remains intact.
5. **Sneak + right-click** or `/stoneheart cancel` breaks your connection.

The graft lasts **15 seconds**, with at least **10 ticks** between hits. A **30-second
cooldown starts when the graft is created**. Cancelling, the mob dying, or reconnecting
does not reset that cooldown. Failed selection does not spend it.

Only the caster can use their graft; each caster has one selection and one graft.
Players and armor stands cannot be targets. Player, mob and block must stay within
24 blocks of one another in the same world. Death, logout, mob/anchor unloading,
block removal or replacement with a different material breaks the connection.
Replacing a block with the same material between validation ticks is not detected.
Links and cooldowns are temporary and reset on server/plugin restart.

`stoneheart.use` grants both the command and spell; it defaults to operators.
All player messages are in Ukrainian. Ordinary renamed sticks do not work: needles
carry a persistent plugin marker. The needle is reusable and has no crafting recipe.

## Implementation

Two Java classes, one synchronous scheduler, no runtime dependencies beyond Paper.
The connection is checked and drawn every 5 ticks, with at most 49 thread particles
per caster per pulse. No chunks are force-loaded or block materials modified.
Damage goes through `Mob.damage(amount, caster)`, preserving attribution, armor,
invulnerability frames and normal damage cancellation by other plugins.
Block interactions respect earlier interaction denials. This is not a region
protection integration: servers with claims should verify their protection plugin's
handling of indirect entity damage before granting the permission widely.

Config values have bounds: durations 1–3600 seconds, hit interval 10–1200 ticks,
damage 0.1–100 and range 2–64 blocks. Durations follow server ticks, so lag slows them.

## Verification

`gradlew.bat clean build` compiles the plugin and runs JUnit/Mockito tests for
expiry, click throttling, exact block matching, range/world boundaries, death,
logout, changed blocks and avoiding chunk loads. Test libraries are not bundled.

Manual in-game checklist (requires a running Paper server and Minecraft client):

- In Survival, select a zombie and a stone block; verify the thread appears.
- Hit the block with the needle: zombie takes damage, block survives.
- Spam clicks: damage is throttled; normal invulnerability frames still apply.
- Try a renamed stick, off-hand use, another player's graft and a player target.
- Cancel, then retry: remaining cooldown is shown; reconnect and retry again.
- Let 15 seconds elapse, kill the mob, move away or change dimensions: thread ends.
- Break the block with another tool/player; the graft ends on the next pulse.
- Repeat with Creative, and verify the needle does not destroy its linked block.
- With a protection plugin installed, confirm protected mobs cannot be damaged.

**Live-server verification (2026-12-16):** 31 network-client checks passed on
Paper 1.21.1 build 133 / Temurin Java 21.0.11. These exercised actual client
interaction packets, entity health, block preservation, particle packets,
cooldowns (including reconnect), cancellation, selection expiry, distance,
dimension changes, mob death and block removal. No StoneHeart exceptions were
observed. The default production config was used throughout. The separate
vanilla Minecraft 1.21.1 graphical client was also launched and connected for
hands-on testing. See [integration test instructions](tools/integration/README.md).

The network checks validate particle delivery, not their graphical appearance.
Third-party protection-plugin compatibility still requires separate testing.

## AI disclosure

Developed with assistance from **OpenAI Codex** for design, Java implementation,
documentation and automated tests. Include this disclosure in the application.

Paper API setup reference: https://docs.papermc.io/paper/dev/project-setup/
