# Foreign Wound — Чужа рана

[Українською](README.uk.md) · [Download both editions](https://github.com/yroslav7456-lgtm/stone-heart-grafting/releases/tag/v2.1.0)

A small standalone Java plugin inspired by **Grafting / Reassembly** from
*Lord of the Mysteries*. Connect two mobs: an attack happens to the first body,
but its wound belongs to the second. Regular swords, axes, arrows and environmental
damage work; the needle is only used to choose the two roles.

## Install

Paper **1.21.1**, Java **21**. No other plugins, client mods, resource packs or
runtime dependencies. Windows: `gradlew.bat clean build`; Linux/macOS:
`bash gradlew clean build` (Java 21 toolchain required).

Build produces **ForeignWound-2.1.0-en.jar** (English),
**ForeignWound-2.1.0-uk.jar** (Ukrainian), and a ready-to-send ZIP in
`build/distributions/`, with installation guides, application text and JAR SHA-256
checksums. Both editions have identical Java classes and gameplay; only their
bundled UTF-8 messages, plugin descriptions and config comments differ.

Install **one edition only** in `plugins/`, remove older StoneHeart/ForeignWound
JARs, and restart. The internal plugin name is `StoneHeart`; settings are in
`plugins/StoneHeart/config.yml`. Language is bundled in the selected JAR and does
not depend on the client's language. Existing config values remain when switching
editions; receive a new needle to update previously issued item's name/lore.
Other server versions and Folia are not claimed to be supported.

[English installation guide](docs/INSTALL.en.md) · [Українська інструкція](docs/INSTALL.uk.md)

## Play

1. Run **`/graft`** to receive the **Foreign Wound Needle**. `/wound` and `/stoneheart`
   are equivalent. Permission `stoneheart.use` defaults to operators.
   Administrators/console can use `/graft give <online-player>` (`stoneheart.admin`).
2. Hold the needle in the main hand. **Right-click the first mob**: the decoy.
   A cyan rotating ring and a `1/2` prompt confirm selection.
3. Within **15 seconds**, **right-click a different mob**: the recipient.
   Clicking the same mob again is rejected without consuming the selection.
4. Put the needle away, equip a **normal sword**, and attack the **first mob**.
   The first stays unharmed; the second takes the redirected attack.
5. **Sneak + right-click with the needle**, or **`/graft cancel`**, to cancel.

The link lasts **15 seconds**. A **20-second cooldown starts on successful
creation**, leaving five seconds of recovery after a full-duration link.
Cancelled selection and invalid targets do not spend cooldown. Cancelling an
active link, death and reconnecting do not refund it. State resets on server restart.

## Readable visuals

- Cyan ring: **the body you hit**. Red ring: **the body receiving the wound**.
- A cyan-to-red thread follows the moving mobs. A bright spark moves toward the
  recipient, showing direction even before the first hit.
- A transferred hit flashes cyan sparks at the decoy and damage particles at the
  recipient, with a short pulse along the thread and an impact chime.
- A boss bar shows remaining time and total actual damage transferred, in hearts.
  The action bar shows both health values and reminds you to attack the first mob.
- Expiry or a broken link removes the bar/thread and explains why. Holding the
  needle during recovery displays the remaining cooldown.

Only normal particles, sounds and an Adventure boss bar are used. Mob names,
glowing state, AI, position, health and ownership are not overwritten by the spell.

## Precise rules

- **One direction only:** incoming damage to A is offered to B. Damage to B never
  travels backwards. Anyone can trigger an existing link by attacking A.
- **Real attack damage:** sword charge, critical damage and attack strength enter
  through the normal server damage event. Pre-mitigation damage is transferred;
  B's armor, resistance, absorption, innate immunities and hurt cooldown then apply
  normally. A's armor is not applied first, avoiding double mitigation.
- **Damage sources survive:** the original damage type, projectile and attacker
  are retained, including normal kill attribution. No `setHealth` bypass is used.
- **Normal hurt cooldown:** rapid clicks cannot force B to accept every hit.
  Ignored hits/immunities do not bounce the wound back to A.
- **Protection:** an already cancelled original damage event is ignored. If a
  plugin cancels the receiving damage event, the link breaks and the original
  hit proceeds normally. This is not a dedicated claims-plugin integration.
- **No chains/cycles:** each mob can belong to only one active link, as either
  endpoint, across all casters. Each caster has at most one active link.
- **Targets:** loaded, living, vulnerable mobs. Players, armor stands and tamed
  pets cannot be selected. Ordinary renamed sticks and off-hand clicks do not cast.
- **Range:** caster/A, caster/B and A/B must each stay within **24 blocks**, in
  the same world. Death, unload, permission loss, invulnerability, dimension
  change, logout, cancellation or expiry ends the link. No chunks are force-loaded.
- **Limits:** only damage is grafted. Position, motion, fire/poison status and
  other physical effects are not copied. Administrative `/kill`, void damage
  and suicide damage are not redirected.

Five small Java classes implement the spell, state, guarded damage relay,
visuals and a plain Properties message bundle. One synchronous scheduler handles expiry and visuals every five ticks.
Durations follow server ticks. Config bounds are 1–3600 seconds and 4–64 blocks.

## Verification and demo

JUnit/Mockito tests cover lifecycle, range, expiry, raw damage/source preservation,
protection cancellation and recursion guard cleanup. Test libraries stay outside
the runtime JAR. [Real Paper test and demo tools](tools/integration/README.md)
exercise actual sword and bow packets, health, armor and particle delivery.

The 2.0.0 mechanic passed 10 unit tests and 36 real-client checks on official
Paper 1.21.1 build 133 / Temurin Java 21.0.11, followed by a graphical client demo.
The armor comparison gave the same **2.38** damage for a direct and a transferred
7-point attack against 20 armor. Version 2.1.0 adds translation coverage tests and
language-specific real-client checks; release results are recorded in
[VALIDATION.md](docs/VALIDATION.md). Compatibility with third-party protection
plugins still needs testing on the intended server.

## Submission

The public repository contains the complete source and build wrapper. Release
artifacts have no external runtime dependencies. Test-only tools stay outside the
plugin JARs. [English application text](docs/SUBMISSION.en.md) and
[український текст заявки](docs/SUBMISSION.uk.md) include the repository/release
links and the required AI disclosure. No application has been submitted automatically.

## AI disclosure

Developed with **OpenAI Codex** assistance for design, implementation,
documentation and automated tests. Include this disclosure in the application.

Paper setup reference: https://docs.papermc.io/paper/dev/project-setup/
