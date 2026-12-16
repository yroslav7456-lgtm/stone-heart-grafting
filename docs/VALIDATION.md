# Release 2.1.0 verification

Date: **2026-12-16**. Platform: official **Paper 1.21.1 build 133**, Temurin
**Java 21.0.11**, Windows 11. Default production timings and range were used.

## Results

- **17 unit tests:** damage-source/raw-damage preservation, recipient protection
  cancellation, recursion guard cleanup, expiry and range/lifecycle boundaries,
  matching translation keys/format placeholders, UTF-8 loading, English text
  completeness and identical gameplay settings in both editions.
- **English edition:** **39 real network-client checks** — [result](validation/en.json).
- **Ukrainian edition:** **39 real network-client checks** — [result](validation/uk.json).
- **Binary comparison:** all six Java class files (five classes plus the selection
  record) are byte-for-byte identical between editions. Differences are limited
  to localized resource files. No third-party runtime classes are bundled.

Network tests use real player interaction, charged sword attacks and an actual
server-side arrow. They inspect health, real armor mitigation, particle packets,
localized needle name/lore and boss bar text, selection, direction, cancellation,
cooldown across reconnect, second-caster exclusion, expiry, range, dimension
changes, death and invalid targets. The armor comparison produced **2.38** damage
for both direct and transferred seven-point attacks against 20 armor.

The two language editions were checked on an additional disposable loopback
server, separate from the hands-on demo server. Temporary server data, credentials
and personal client data are excluded from the repository and submission ZIP.

## Artifact hashes

SHA-256:

```text
845e8ac26504618ea13a0454fd4ed778677c43e579944b1d100a5f9051d1ee66  ForeignWound-2.1.0-en.jar
91268c71930f3d5ba29031d30d99de9afb936eeb09036cf34412ab573be82f0e  ForeignWound-2.1.0-uk.jar
```

The release's `SHA256SUMS.txt` checks standalone downloaded JARs. The ZIP contains
its own checksum file with the correct `English/` and `Ukrainian/` paths.
`gradlew.bat clean build` / `bash gradlew clean build` builds both editions,
runs unit tests, and creates the submission ZIP. See the
[integration guide](../tools/integration/README.md) to reproduce the server checks.

## Scope and limits

This is one spell, not a progression framework. No database, packet manipulation,
spirituality system or external runtime dependency is required. Paper supplies
the API and Adventure components. JUnit, Mockito and Mineflayer are development
tools only. AI assistance from **OpenAI Codex** is disclosed in the repository,
both installation guides and both application texts.

Packet checks establish delivery of particles/UI messages; they do not replace
subjective visual review. The previous mechanic version also received a graphical
Minecraft 1.21.1 hands-on demo and user testing. Folia, other Minecraft versions
and dedicated third-party claims-plugin integrations have not been verified.
