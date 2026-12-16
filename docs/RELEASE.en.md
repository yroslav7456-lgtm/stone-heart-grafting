# Foreign Wound 2.1.0 — English and Ukrainian

A small standalone Grafting / Reassembly spell for **Paper 1.21.1 / Java 21**.
Select two mobs with the needle, equip a sword, and attack the first: its wound
is transferred to the second through Minecraft's normal damage pipeline.

## Downloads

- **ForeignWound-2.1.0-en.jar** — English plugin messages, item text and UI.
- **ForeignWound-2.1.0-uk.jar** — Ukrainian plugin messages, item text and UI.
- **ForeignWound-2.1.0-submission.zip** — both editions in separate folders,
  installation guides, ready-to-paste application texts and JAR checksums.
- **SHA256SUMS.txt** — checksums for the two standalone JAR downloads.

**Install only one edition:** stop the server, remove the old JAR, put the chosen
JAR in `plugins/`, and restart. Run `/graft` as an operator. Both editions use
`plugins/StoneHeart/config.yml` and have identical Java gameplay classes.
No other plugins, client mods or resource packs are required.

**Verification:** 17 passing unit tests and 39 real Paper network-client checks
per language. The tests include real sword/bow attacks, armor applied once,
localized item/boss bar text, cooldown, cancellation and link lifecycle.
See `docs/VALIDATION.md` in the source for evidence and limits.

**Submission:** use the public repository URL in the application form:
https://github.com/yroslav7456-lgtm/stone-heart-grafting

**AI disclosure:** developed with **OpenAI Codex** assistance for design,
implementation, documentation and automated testing. This disclosure is also
included in the application texts. No application has been submitted automatically.
