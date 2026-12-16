# Foreign Wound — English edition 2.1.0

Requires **Paper 1.21.1** and **Java 21**. No other plugins, client mods or resource
packs are required. This is a server plugin, not a Fabric/NeoForge mod.

1. Stop your server.
2. Put **ForeignWound-2.1.0-en.jar** in `plugins/`.
3. Install **one language edition only**. Remove any older StoneHeart/ForeignWound
   JAR first. Both editions use the same plugin identity and data directory.
4. Start the server. Settings are in `plugins/StoneHeart/config.yml`.
5. As an operator, run **`/graft`** to receive the needle.

## Try the spell

1. Hold the needle in your main hand and **right-click a mob**: the decoy.
2. Within 15 seconds, **right-click another mob**: the recipient.
3. Switch to a normal **sword** and **attack the first mob**. The second receives
   its damage; the first remains unharmed while the link is active.
4. Sneak + right-click with the needle, or `/graft cancel`, to break the link.

Cyan ring = decoy. Red ring = recipient. A moving spark shows direction. The boss
bar shows remaining time and transferred damage; the action bar shows both health
values. Swords, axes, arrows and environmental damage can trigger a link.

Default duration **15 seconds**, selection timeout **15 seconds**, cooldown
**20 seconds from successful creation**, maximum distance **24 blocks** between
every pair of caster/decoy/recipient, in the same world. Normal attack damage and
the recipient's defenses apply. Players, armor stands and tamed pets cannot be
selected. A mob cannot belong to multiple links. Death, unload, logout, distance,
world change or expiry breaks the link. Cooldown survives cancellation/reconnect,
but all temporary state resets on server restart. Timers follow server ticks.

## Commands and permissions

- `/graft` — receive the needle; `/wound` and `/stoneheart` are aliases.
- `/graft cancel` — cancel selection or the current link.
- `/graft give <online-player>` — administrator/console gives a needle.
- `stoneheart.use` — use the spell and receive a needle; default: operators.
- `stoneheart.admin` — give needles to other players; default: operators.

To switch language later, stop the server, replace the JAR with the other edition
and restart. Existing config values remain. Receive a new needle with `/graft`
to update its name/lore; previously issued items retain their original text.
The selected edition controls plugin text, regardless of the client's language.

Code: https://github.com/yroslav7456-lgtm/stone-heart-grafting

**AI disclosure:** developed with OpenAI Codex assistance for design,
implementation, documentation and automated testing.
