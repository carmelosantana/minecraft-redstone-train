# New or Edited Plugin Checklist

Copy this file for one plugin and replace every `<...>` field. Leave an unchecked box with a short explanation when a gate is not complete; do not silently remove inapplicable checks.

- Plugin name: `Redstone Train`
- Slug: `redstone-train`
- Repository: `carmelosantana/minecraft-redstone-train`
- Owner: `Carmelo Santana`
- Target version: `0.1.1`
- Paper version: `26.1.2 build 74`
- Java version: `25`
- Updater destination: `redstone-train.jar`
- External services: `none`
- Status: `active`
- Autonomy: `autonomous`

Design spec: [docs/superpowers/specs/2026-08-16-redstone-train-design.md](superpowers/specs/2026-08-16-redstone-train-design.md)

### Naming chain (established here; downstream skills must not rename)

| Link | Value |
|---|---|
| Slug | `redstone-train` |
| Repository | `carmelosantana/minecraft-redstone-train` |
| Maven `groupId` | `org.xpfarm` |
| Maven `artifactId` | `redstone-train` |
| Releasable JAR | shaded `redstone-train-0.1.0.jar` (updater-matching) |
| Updater destination | `redstone-train.jar` |
| `plugin.yml` name | `RedstoneTrain` |
| Main command | `/redstonetrain` |

## 1. Scope

- [x] Status is explicitly recorded as active, experimental, or excluded. → **active** (runs every gate; eligible for updater management).
- [x] Purpose, commands, events, permissions, configuration, persistence, and acceptance checks are defined.
- [x] Known limitations and any intentionally withheld gates are recorded. No gates withheld (active, full pipeline).

### Player-facing purpose

A craftable **electric locomotive** — a minecart with a redstone block inside — that is self-propelled
and runs on an internal **charge meter**. It auto-couples to any vanilla minecart placed next to it on
connected rails, letting players build multi-car trains (passengers, cargo, mobs) **without redstone in
the rails**. Powered rails act as **electrified track** that recharges the train as it runs. Build the
engine, charge it, throttle up, and it follows the track.

### Commands

| Command | Arguments | Who | Purpose |
|---|---|---|---|
| `/redstonetrain info` | none | `redstonetrain.use` | Show stats (charge %, speed, car count) of the train the player is looking at |
| `/redstonetrain reload` | none | `redstonetrain.admin` | Reload `config.yml` |
| `/redstonetrain give` | `<player> <locomotive\|wrench> [amount]` | `redstonetrain.admin` | (v0.1.1) Give a player the Locomotive or Train Wrench item; amount clamped 1–64, overflow dropped at feet |

### Events

| Event | Listen/Fire | Why |
|---|---|---|
| `VehicleCreateEvent` + `PlayerInteractEvent` handshake | listen | Detect a minecart just placed (item PDC does not copy to the entity, so a same-tick block-keyed handshake tags locomotives); run auto-couple check against nearby trains |
| `PlayerInteractEntityEvent` | listen | Right-click locomotive → toggle engine (seeds initial facing from player yaw); redstone-in-hand → top up charge; Train Wrench → cycle speed / uncouple |
| `VehicleEntityCollisionEvent` | listen | Suppress bounce between coupled train members (same-train only) |
| `VehicleDestroyEvent` / `EntityRemoveFromWorldEvent` | listen | Uncouple + clean the registry when a member is destroyed/despawned (`isDead()` guard vs chunk-unload) |
| `VehicleEnterEvent` / `VehicleExitEvent` | listen | Show/hide the rider boss bar |
| `EntitiesLoadEvent` | listen | Rebuild registry entries for tagged locos entering memory (correct modern hook; replaces the originally-planned `ChunkLoadEvent`) |
| Repeating scheduler task (per tick) | — | `MovementController` group update via per-tick displacement polling (replaces the originally-planned `VehicleMoveEvent`): speed clamp, lead impulse + cold-start, follower spring spacing, powered-rail boost/recharge read from `Powerable#isPowered()`, boost decay, idle trickle-charge, per-block drain, orphaned-car prune; then per-rider `ChargeDisplay` update |

### Permissions

| Node | Default | Gates |
|---|---|---|
| `redstonetrain.use` | `true` | Craft/place/ride the loco, auto-couple, use Train Wrench, `/redstonetrain info` |
| `redstonetrain.admin` | `op` | `/redstonetrain reload` |

### Configuration (`config.yml`)

| Key | Type | Default | Validation |
|---|---|---|---|
| `speed.cap` | double (b/tick) | `0.40` | `0 < x ≤ 1.0` |
| `speed.base-cruise` | double | `0.36` | `0 < x ≤ speed.cap` |
| `speed.free-cars` | int | `2` | `≥ 0` |
| `speed.penalty-per-car` | double | `0.02` | `≥ 0` |
| `speed.floor` | double | `0.10` | `0 < x ≤ base-cruise` |
| `capacity.soft-cap` | int | `6` | `≥ 1` |
| `boost.powered-rail` | double | `0.06` | `≥ 0` |
| `boost.decay-ticks` | int | `60` | `≥ 1` |
| `charge.max` | double | `100` | `> 0` |
| `charge.drain-per-block` | double | `0.2` | `≥ 0` |
| `charge.craft-start` | double | `50` | `0 ≤ x ≤ charge.max` |
| `charge.redstone-dust` | double | `10` | `≥ 0` |
| `charge.redstone-block` | double | `90` | `≥ 0` |
| `charge.idle-trickle-per-second` | double | `2` | `≥ 0` |
| `charge.powered-rail-gain-per-block` | double | `0.5` | `≥ 0` (tune to net-positive vs drain) |
| `display.bossbar-enabled` | bool | `true` | — |
| `speed-presets` | list | `[slow: 0.5, cruise: 1.0]` | multipliers `> 0` |

### Persistence

No flat file or database in MVP. State lives in **entity PDC** on the locomotive minecart:

- `is-locomotive` (tag/key) · `charge` (double) · `engine-on` (bool) · `speed-preset` (string)
- `coupled-cars` (ordered list of car entity UUIDs) · `last-facing` (direction)

`TrainRegistry` is rebuilt from PDC on plugin enable and on `ChunkLoadEvent`; couplings re-derived from
the stored ordered UUID list and validated against present entities.

### Dependencies

- Hard: none · Soft: none · Load order: none. Paper API only.

### External integrations

`none` — no Ollama, Umami, or other outside-service calls.

### Bedrock / Geyser considerations (full review at gate 4)

- Right-click-entity and right-click-with-item interactions work for Bedrock players via Floodgate.
- Boss bar renders on Bedrock — safe display choice; no custom GUI forms in MVP.
- The Train Wrench is a named vanilla item identified server-side by PDC (client-agnostic). If it uses
  `CustomModelData`, that texture won't render for Bedrock without a resource pack — note as a limitation,
  not a blocker (identity/behavior are unaffected).

### Acceptance checks (basis for gate 6 tests and gate 7a runtime verification)

1. Crafting Minecart + Redstone Block yields a Locomotive item with the correct PDC tag and lore.
2. Placing the Locomotive on a rail spawns a tagged rideable minecart with charge = `charge.craft-start` (50).
3. Right-clicking the loco toggles the engine; when on with charge > 0 it moves and follows track direction/curves.
4. A vanilla minecart placed within 1 block on connected rail behind a train auto-couples (registry shows it a member; it follows at target spacing without bouncing apart).
5. Cruise speed follows the formula: 0–2 cars ≈ 7.2 b/s, 6 cars ≈ 5.6 b/s (±tolerance), never exceeding `speed.cap` (0.40 b/tick).
6. Moving drains charge at 0.2/block; at 0 charge a moving train coasts to a stop and will not restart.
7. Crossing an active powered rail applies a boost and net-positive recharge; parked on a powered rail trickle-charges +2/s to `charge.max`; redstone dust right-click adds +10, redstone block +90.
8. Train Wrench: sneak-right-click a coupling uncouples that car and everything behind it; right-click cycles the speed preset.
9. Boss bar appears while riding (charge % and speed) and hides on dismount.
10. After a server restart, tagged locos rebuild into trains with charge and couplings intact.

### Known limitations (MVP v0.1.0)

- **Single locomotive only.** Multi-loco pairing (split load, faster/longer trains) deferred to v0.2.0.
- **No charging-station blocks / proximity charging yet** (park near a charged/powered block; "drive by
  proximity to charged blocks") — deferred to v0.2.0.
- **No custom car models/skins**; the loco pulls ordinary vanilla minecart entities (v0.3.0+).
- **Long trains may desync on tight curves or at chunk boundaries.** `MovementController` mitigates with
  spring spacing, collision suppression, and a chunk-boundary hold, but does not fully simulate carts off
  vanilla physics.
- **One passenger per cart** (vanilla limit). Multiple riders = multiple coupled cars, not a multi-seat cart.
- **Diagonal travel** can exceed the per-axis cruise target; the `speed.cap` clamp keeps it under 0.40 b/tick
  but may need live tuning.

**Withheld gates:** none. Status is active; the plugin runs the full pipeline.

### Gate-7a coverage gaps → gate-12 client play-test obligation

Runtime verification (7a) proved the plugin loads/enables green, the cross-play stack starts together, and the command/reload surface works over RCON. It could **not** reach the following (no client joined, and there is no RCON event/item test-harness plugin yet) — these become the gate-12 play-test obligation, to be run on `play.xpfarm.org` by the team:

- **Crafting** — Minecart + Redstone Block → Locomotive, and the Train Wrench recipe, actually craft (acceptance 1).
- **Placement → tagged loco** — placing the Locomotive item spawns a tagged rideable minecart with charge 50, via the block-keyed `PlayerInteract`→`VehicleCreate` handshake (acceptance 2; a locomotive must NOT be mis-coupled onto an adjacent train as a car).
- **Cold-start & movement** — toggling the engine on a freshly placed lone loco departs it along the rail; it follows curves/junctions; speed matches the formula and never exceeds cap (acceptance 3, 5).
- **Auto-coupling** — a vanilla minecart placed adjacent on connected rail couples and follows without bouncing; `byCar` resolves it (acceptance 4).
- **Charge economy** — drain 0.2/block, coast-to-stop at 0, powered-rail boost + recharge, idle trickle, redstone right-click +10/+90 (acceptance 6, 7).
- **Train Wrench** — sneak-uncouple tail; non-sneak preset cycle (acceptance 8).
- **Boss bar** — appears while riding, hides on dismount; **Bedrock rendering** of boss bar and item names/lore (acceptance 9).
- **Restart round-trip** — place a real multi-car train, restart, confirm charge + couplings rebuild from PDC (acceptance 10). (7a saw "restored 0 trains" on a fresh world — the rebuild code path ran but had no trains to restore.)
- **Deferred edge cases** — `isDead()` chunk-unload guard doesn't tear trains apart; orphaned-car prune vs hold on unloaded chunk; follower spacing feel on tight curves; a locomotive destroyed while its chunk is unloaded still holds its train (known limitation).

## 2. Repository

- [x] Repository is `carmelosantana/minecraft-redstone-train` with an SSH `origin` and `main` branch. → created 2026-08-16 (public), SSH remote `git@github.com:carmelosantana/minecraft-redstone-train.git`, `main` pushed (commit `e84ba0e`).
- [x] Existing user-owned worktree changes were identified and preserved. → directory was empty at gate 2; nothing to preserve.
- [x] No `herobrinesystems` references remain in source, metadata, workflows, remotes, or documentation. → `rg` scan clean; the only hit is this checklist's own self-describing check text (line in §2), not an obsolete reference.

## 3. Metadata

- [x] AGPL-3.0-or-later `LICENSE` and Maven license metadata are present and consistent. → full AGPL `LICENSE`; POM `<licenses>` names AGPL-3.0-or-later at the canonical URL.
- [x] `https://xpfarm.org` metadata and Carmelo Santana author metadata are present. → POM `<url>`/`<developers>` and `plugin.yml` `website`/`author`.
- [x] `play.xpfarm.org` is recorded as the public Minecraft server hostname where server identity is documented. → `README.md` "Play" section.
- [x] New work uses the `org.xpfarm` Maven group, or an existing-coordinate compatibility decision is documented. → `org.xpfarm:redstone-train:0.1.0`.
- [x] Repository slug, artifact, releasable JAR, updater destination, and `plugin.yml` names are consistent. → slug `redstone-train` = artifactId; JAR `redstone-train-0.1.0.jar`; updater dest `redstone-train.jar`; `plugin.yml` name `RedstoneTrain`.
- [x] No secrets committed in source, defaults, tests, logs, history, or documentation. → no credentials/tokens/endpoints in any committed file.

## 4. Compatibility

- [x] Java 25/Paper 26.1.2 build 74 compile succeeds and `plugin.yml` uses `api-version: '26.1'`, matching the API compiled against. → `mvn clean verify` green on Java 25.0.3; embedded `plugin.yml` shows `api-version: '26.1'`, `version: '0.1.0'`.
- [x] Hard dependencies, soft dependencies, optional APIs, and load ordering were reviewed and declared. → none (Paper API only, `provided` scope); no `depend`/`softdepend`/`loadbefore` needed.
- [x] Geyser/Floodgate/ViaVersion review covers Bedrock-safe input, UI, inventory, identity, and protocol behavior. → identity is PDC-only (no name/CustomModelData reliance); interactions are right-click-entity / right-click-item / boss bar / chat components only, no GUI forms; runtime confirmed Geyser+Floodgate+ViaVersion start green alongside the plugin. Bedrock-*rendered* item/boss-bar appearance is a gate-12 client play-test item.

## 5. External services

- [x] External integrations are disabled by default or require explicit configuration and have bounded timeouts. → N/A: no external integrations (no Ollama/Umami/network calls anywhere in the code).
- [x] Ollama/Umami-style external endpoints are optional and failure-tolerant when applicable. → N/A, none.
- [x] Endpoint failure cannot fail server/plugin startup, and diagnostics redact secrets. → N/A, none; no secrets in code, config, tests, or logs (verified in JAR and runtime logs).

## 6. Tests and build

- [x] Unit tests cover separable logic, configuration, serialization, permissions, and failure paths where applicable. → 201 tests: RtConfig validation, SpeedModel (spec table verbatim @1e-9) + ChargeModel math, Train/registry ordering + both-way lookup + atomic couple/uncouple/prune, TrainCodec encode/decode, rail-connection helper, movement decision helpers, cold-start facing helpers, ChargeDisplay.format + preset resolver, command routing + permission gating.
- [x] `PluginDescriptorTest` parses `plugin.yml` and `config.yml` with SnakeYAML and asserts `name`, `main`, a `String`-typed `api-version`, a fully-substituted `version`, every command the code looks up, every permission the code checks, and the declared soft dependencies. → present and green (5 tests); no soft dependencies declared (none exist).
- [x] `mvn --batch-mode --no-transfer-progress clean verify` succeeds. → BUILD SUCCESS, 201/201 tests, run on Java 25.0.3.
- [x] The shaded releasable JAR and embedded `plugin.yml` were inspected; `original-*` JARs are excluded. → `redstone-train-0.1.0.jar`: embedded `plugin.yml` (version 0.1.0, api-version '26.1', correct main/commands/permissions), `config.yml` shipped, 31 plugin classes, NO `org/bukkit`/`io/papermc` shaded (paper-api provided), no secrets; `original-*` present in target/ but excluded from the release artifact.

## 7. Matrix

- [x] Fresh-volume [Legendary Java Minecraft Geyser Floodgate stack](https://github.com/TheRemote/Legendary-Java-Minecraft-Geyser-Floodgate) test covers every updater-managed plugin. → **7b (2026-08-16): MATRIX PASSED 19/19.** Full roster installed from published releases and enabled together on a fresh volume; 22 plugins green incl. Geyser-Spigot/floodgate/ViaVersion; Ollama & Umami disabled-by-default negative path held (server stayed up); only benign log line was MagicCarpet's optional WorldGuard soft-probe. (Run required the toolkit rig fix to pass a `GITHUB_TOKEN` to the updater overlay — an unauthenticated first attempt hit GitHub's 60/hr anonymous API cap and reported all 19 as false ABSENTs.)
- [x] Each updater-managed plugin's manifest `enabled` value, default state, and expected fresh-volume behavior are recorded separately. → **7b:** Redstone Train manifest `enabled` absent (=true), default-installs, expected present+enabled → observed `RedstoneTrain PRESENT` and `Enabling RedstoneTrain v0.1.0`. Full 19-row table in the ecosystem handbook's matrix-run record.
- [x] Paper, Geyser, Floodgate, and ViaVersion start successfully together. → **7a:** fresh disposable Legendary stack booted with `redstone-train-0.1.0.jar`; RCON `plugins` listed `floodgate`, `Geyser-Spigot`, `RedstoneTrain (0.1.0)`, `ViaVersion` all green; Paper `Done (16.7s)`, Java port served protocol 775.
- [x] Affected commands, permissions, persistence, and configuration reload were exercised over RCON with no server-wide hot reload. → **7a:** `/redstonetrain reload` (plugin's own reload, re-wired services cleanly), `info` (graceful non-player message), no-arg usage, and `rtrain` alias all exercised over RCON; enable log "restored 0 trains" confirms the PDC registry-rebuild path ran; logs clean (no exceptions/`org.xpfarm` stack frames/secrets).
- [x] Ollama and Umami unavailable-endpoint tests keep the server and plugins available when applicable. → N/A, no external integrations.

## 8. CI/CD

- [x] Identical standard plugin Actions workflow is installed with the required triggers, Temurin 25 build, artifact, checksum, and release behavior. → `.github/workflows/build.yml` matches the `GITHUB_ACTIONS.md` contract (push `main`/`v*`, PR→`main`, `workflow_dispatch`; Temurin 25; `mvn clean verify`; bare-filename `SHA256SUMS.txt`; `v*` tag release upload excluding `original-*`).
- [x] Successful main Actions run is recorded before tagging. → main run for merge commit `42eaa5e` "Merge Redstone Train MVP v0.1.0 implementation" completed **success** (run 31962167754) before tagging.
- [x] Workflow permissions contain no broader access than the documented contract. → `permissions: contents: write` only.

## 9. Release

- [x] Semantic version matches the POM, plugin metadata, and `v<version>` tag. → `0.1.0` in POM, embedded `plugin.yml` `version: '0.1.0'`, tag `v0.1.0` on commit `42eaa5e`.
- [x] Successful tag Actions run and GitHub release are recorded. → tag run 31962487825 completed **success**; release `v0.1.0` published (non-draft, non-prerelease) at https://github.com/carmelosantana/minecraft-redstone-train/releases/tag/v0.1.0.
- [x] Release contains exactly one updater-matching JAR plus `SHA256SUMS.txt` and no `original-*` JAR. → assets: `redstone-train-0.1.0.jar` + `SHA256SUMS.txt` (1 releasable JAR, 0 `original-*`).
- [x] Downloaded release assets pass `sha256sum --check SHA256SUMS.txt`. → `redstone-train-0.1.0.jar: OK`.

**v0.1.1 (2026-08-16)** — admin `/redstonetrain give` subcommand. Fable 5 implement / Opus 4.8 review (Approved); `mvn clean verify` green (209 tests), JAR inspected; gate-7a runtime verified (v0.1.1 enabled; give routing/validation exercised over RCON — usage, unknown-item, offline-player, amount-parse; full inventory-give to a live player is a gate-12 play-test item). Main run `31964445166` success; tag run `31964506632` success; release `v0.1.1` non-draft with `redstone-train-0.1.1.jar` + `SHA256SUMS.txt` (`sha256sum --check: OK`). Updater unpinned → dry-run resolves `would install v0.1.1`; no manifest change needed.

## 10. Updater

- [x] Updater manifest/tests cover repository, destination, anchored asset regex, legacy globs, enabled state, and optional pin. → `plugins.json` entry: repo `carmelosantana/minecraft-redstone-train`, destination `redstone-train.jar` (unique), regex `^redstone-train-[0-9].*\.jar$` (anchored, digit-pinned), legacy glob `redstone-train-[0-9]*.jar`, default-enabled, no pin. JSON valid; 11/11 unit tests pass. Updater commit `c840503`.
- [x] Fresh install, upgrade, no-op, legacy archival, endpoint failure, and checksum failure behaviors pass. → fresh install (`would install v0.1.0`), real install (`installed v0.1.0`), no-op (`already current`), replacement (old JAR backed up), legacy archival (`redstone-train-0.0.9.jar` → backups) all exercised in a sandbox; endpoint/download/checksum-failure + fail-open behaviors covered by the updater unit suite (incl. `test_bad_checksum_preserves_installed_jar`).
- [x] Updater dry-run uses a disposable directory and never a production plugin directory. → `/tmp/…` sandboxes only; `--plugins-dir`/`--state-file`/`--backup-dir` all pointed inside the sandbox; sandboxes discarded after.
- [x] Failure retains the installed JAR and default fail-open behavior permits Minecraft startup. → verified by `test_bad_checksum_preserves_installed_jar`; per-plugin failure warns and continues (fail-open) without aborting the batch.

## 11. Deployment

Not a gate. Deployment is updater pickup: a verified release plus a correct manifest entry is all
this lifecycle owes. Leaving this section entirely unticked is the normal resting state and blocks
nothing — not release, not enrolment, not handoff.

- [x] Enrolment confirmed live and correct: release sound, manifest entry on `origin/main`, gate 10 genuinely completed. → 2026-08-16 readiness check: release `v0.1.0` non-draft/non-prerelease with `redstone-train-0.1.0.jar` + `SHA256SUMS.txt`; manifest entry on `origin/main` (updater `c840503`) with matching anchored regex, `redstone-train.jar` destination, default-enabled, no pin; gate 10 all ticked; status `active`.
- [ ] Deployment evidence recorded, if and only if an operator relayed some. → **enrolled, not known to be deployed.** No operator has relayed that the production server recreated and picked it up; pickup happens on the server's next recreation, outside this toolkit. Client play-test pending (see gate 12).

## 12. Handoff

- [ ] Current-state documentation refreshed with release, CI, updater, deployment, and local pending state. → gate 12.
- [ ] Known limitations, skipped checks, configuration or migration notes, rollback guidance, and follow-up owner are recorded. → gate 12.
- [ ] Evidence distinguishes source commit, published tag/release, updater state, and deployed state without exposing secrets. → gate 12.
- [ ] Client play-test obligation recorded with a named owner and a target date: `<owner>` / `<date>`. → gate 12.
- [ ] Client play-test outcome recorded once performed, covering Java join, Bedrock join, and any form, inventory, or rendered item behavior this plugin introduces. Leave unchecked with the owner and date above until the team has run it; an unchecked box here does not block a release, but an unrecorded obligation is a gate 12 failure.
- [ ] Public deployment reachability confirmed during that pass: `play.xpfarm.org` reaches the intended Java and Bedrock entry points. → gate 12.

## Release log — v0.2.0 (2026-12-13, Paper 26.3 security and CPU pass)

- **Scope.** Retarget to Paper 26.3 (paper-api `26.3.build.273-stable`, `api-version: '26.3'`;
  26.1.2 unsupported since 2026-07-26), fixes from the Codex Sol 5.6 / Daybreak Blue security
  review (see this repo's commit log), and workflow actions pinned to commit SHAs.
- **Gate 6.** `mvn clean verify` on Java 25.0.3: Tests run: 219, Failures: 0, Errors: 0, Skipped: 0, BUILD SUCCESS.
- **Gate 7a/7b.** Full-roster `xpfarm-test-stack matrix up --from-local` on Paper 26.3
  (protocol 777): 23/23 PRESENT, no plugin errors in the boot log. Idle and synthetic-load
  JFR profiles via `tools/xpfarm-cpu-profile`; tick time 0.1 ms. No client join was performed.
- **Gate 8b/9.** Main run `49171117503` completed/success; tag run
  `49171570214` completed/success; assets are exactly one JAR plus `SHA256SUMS.txt`, no
  `original-*`; `sha256sum --check`: `redstone-train-0.2.0.jar: OK`.
- **Published as a prerelease on purpose.** Production reported Paper 26.2 on 2026-12-13, and a
  26.3 `api-version` will not load there. The updater follows the latest *stable* release, so
  production keeps the previous version until the operator moves the server to 26.3 and the
  release is flipped with `gh release edit v0.2.0 --prerelease=false --latest`.
