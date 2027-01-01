# Test report — 1.0.0-alpha.36

- Corrected production JAR SHA-256 `160db99370a1e0a56724da87a41f70de3d9a3a731c5d6b80b905b39bbcffdfaa`, 319,673 bytes; QA harness SHA-256 `f433563cc2b82b8d366c1d54e660465cdfa1c1bfe7d7cb1a3a87c2c80d003165`. Paper 26.3-278, Java 25; isolated test instances only.
- 175 JUnit/MockBukkit tests (zero failed, errored or skipped) and 37 offline audit Python tests passed. New tests include detached all-or-none planning, bounds, alias/UUID validation, multiword selection, real command dispatch and exact owner UUID even under canonical administrator bypass, canonical deny-only policy, and deferred legacy party GUI denial checks. A pre-release scope defect found and actually reproduced in an isolated old candidate has been corrected; that old artifact is not eligible for release.
- **18 actual three-native-client membership assertions passed**: multiword chest and AutoCraft groups, unknown/self/duplicate/already-included/foreign/missing-target whole-batch refusal, exact catalog unchanged, two independent actual remote viewers, retained trust after direct revocation, actual owner-wide trust grants/revokes, independent craft membership, exact persisted state and native access after clean restart.
- **19 actual two-native-client legacy compatibility assertions passed**: default-off, explicit deny-only and canonical grant precedence, one-time existing-owned-kind scope, future-group independence, remote-only denial closes actual remote view while local still works, old openall not a grant, separate party create/invite/accept commands, actual deferred GUI invitation and acceptance denial with exact unchanged catalog for denied actions and exact allowed state afterward, explicit admin bypass cannot add to a foreign group through implicit all-owned operation or remove its independently granted foreign membership.
- Full native regression passed on the final corrected exact production artifact. Initial isolated candidate reproduced a scope bug under actual canonical admin bypass (four groups updated including a foreign-owned group), then production source was corrected to match exact owner UUID and the candidate rebuilt. Both actual native add/remove scope checks passed after correction. The initial sign QA attempt also reached a console count query before its asynchronous response; the test harness now awaits the actual response. Prior incomplete/defective artifacts are excluded from final counts. No automatic legacy grant migration, no guarantee of whole-world abrupt-crash conservation; Stable release gates remain open.

## Exact distribution regression qualification

The exact production and QA JARs remained byte-identical across full
qualification. Passed: 168 normal/native Paper, 71 two-client WorldGuard,
16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag,
33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart,
34 overflow, 11 browse/search, 12 block protection, 27 feature/display
lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem
lifecycle, 27 original migration, 34 paired migration, 16 native player
migration, 144 native independent-save crash characterization and stopped-copy
audit assertions (known mixed divergent outcomes deliberately reproduced),
80 native player PDC/codec, 15 lockdown, 12 recipe remainders, 4 filter
conveyor, 11 mixed two-client automation, 41 depot/restart/scale, 5 blocked
crafter profile, 26 storage-marker schema/independent audit, 8 actual
two-client controlled-transfer guard, 166 actual V2 controlled executor
crash matrix, 18 actual prior-bound, 30 actual read-only preview/lifecycle,
39 actual explicit resolution command, and 130 actual resolution executor
process-kill/restart assertions, 18 native three-client bulk membership and
19 legacy-denial/scope/GUI checks. **1,439 full-suite + 29 separate
focused native controlled-command/live-witness checks = 1,468 isolated Paper QA assertions**,
including independent read-only audit and deliberate divergent crash
characterization. Separate prior draft tests are not added to this total.
Both exact JARs verified before and after the full run.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival
  clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks
  conserved; access revoke and blocked recipe resume verified. 101 tick
  samples per window, baseline p50/95/99 2.649/4.481/4.814 ms (mean 2.769);
  loaded 3.355/11.518/28.715 ms (mean 4.992); drained 2.499/4.800/10.685 ms (mean 2.906).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved.
  101 recent positive tick samples, baseline p50/95/99 1.135/3.367/5.435 ms (mean 1.694);
  loaded 0.903/8.084/21.714 ms (mean 2.756). Normal 2,000 transfer micro-benchmark
  24.03 ms including harness, run alongside independent suites.
  Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,889 ms; server-main-thread
  allocations 110,392,424 B; explicit-GC whole-server heap 279,255,976 B
  before and 280,916,448 B after. Six exact saturated stocks retained and
  resumed once. The separate five-hour hosted exact Alpha.28 profile remained
  in progress; not an Alpha.36 result.

# Historical qualification — 1.0.0-alpha.35

Run: 2027-01-01. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**, local Linux ext4. Exact distribution SHA-256: `a93bdf44df310f112ffaa763b43af4d942873322b9c5e5475553b62f78e2ded0` (313,067 bytes); separate QA-only JAR SHA-256: `f433563cc2b82b8d366c1d54e660465cdfa1c1bfe7d7cb1a3a87c2c80d003165`.

## Explicit narrow controlled resolution (reference issue #61)

- **169 JUnit and 37 optional Python audit tests passed**, no nonpassing/skipped Java checks. New units exercise the immutable outer execution envelope with exact embedded original catalog/intent/previous witness, bounded checksum/identity and full-frame receipt binding, actual expected phases and fail-closed changed evidence, and exact distinct prior-witness compatibility. Python audit reports version 2 as resolution_receipt, never ordinary completion.
- **130 actual Paper assertions passed** across eleven fresh isolated process-kill/restart cases with the exact production artifact. The input is actual stopped V2 controlled mixed evidence from Alpha.34 (both transfer directions, plus one actual prior-receipt case). The actual local console creates the qualified BEFORE preview. A separate QA-only reflected wrapper of the **production executor's actual maintenance guard** pauses at five observed durable boundaries, so the external fixture terminates the real disposable Java process with SIGKILL. No test hooks ship in production. The actual restart remains quarantined, with every selected durable byte unchanged before any operator action. Local status identifies exact outer phase, and the actual local-console resume command completes only after explicit exact envelope SHA and backup/no-player-activity operator attestations. At the final already-resolved phase status has no pending envelope; there is no replay. Actual native login is refused after explicit recovery; normal stop preserves final selected witnesses. Independent selected material counts conserve the original 16 diamonds, exact selected player/dirty bytes and all source witness hashes are retained, and the distinct resolution receipt's exact selected hashes agree. This is a narrow controlled-storage recovery qualification, not whole-world or power-loss safety.

| Actual stopped resolution barrier | Durable catalog | Durable resolution receipt | Original transfer intent | Outer resolution envelope |
|---|---|---|---|---|
| Staged | Original mixed | Previous or absent | Present | Present |
| Catalog saved | Exact target | Previous or absent | Present | Present |
| Receipt published | Exact target | Distinct V2 | Present | Present |
| Original intent removed | Exact target | Distinct V2 | Absent | Present |
| Outer envelope removed | Exact target | Distinct V2 | Absent | Absent |

- **23 ordinary native controlled-command and 6 live unexpected resolution-witness guard checks passed** with the exact production artifact. Existing normal controlled deposit/withdraw, absence/corrupt witness startup, unique actual player-save path proof and safety refusals remain intact. Adding a synthetic unexpected live resolution witness after an actual narrow deposit causes sticky quarantine before a withdrawal, preserves exact checked player/catalog/receipt/dirty/old witness bytes, and refuses subsequent native access.
- **39 actual native console explicit-resolution checks passed** on the exact artifact's own isolated V2 prior/mixed and both-after source copies: disabled setting gives no challenge; changed dirty evidence after preview refuses stage, preserves other bytes and makes further staging uncertain that boot; missing attestations and wrong challenge/hash refuse; stage writes only private exact immutable evidence, read-only status identifies exact phase; actual explicit resume aligns mixed virtual stock, both-after catalog remains byte-identical; exact player/dirty unchanged and distinct receipt; login/preview remain blocked. In a separate new synthetic QA fixture modeling explicitly operator-reconciled stopped data, the genuine native survival owner later completes a normal controlled deposit preserving exact 16 items and replacing exact prior V2 with new ordinary V1 receipt; prior resolved fixture and its dirty marker were not modified. Even an actual operator player cannot invoke local-console recovery.
- **30 actual native preview/lifecycle checks** passed during the full suite. Same-instance disable/enable loads a fresh catalog rather than the prior duplicate-name failure, remains quarantined, refuses fresh preview without real STARTUP, real login still refuses, exact selected evidence is unchanged. This is containment, not support for hot reload as a recovery route; full stopped reconciliation/restart is required.
- Full exact-distribution regression passed. No automatic replay, player-file write, dirty-marker removal, whole-world reconciliation or automatic unlock. Normal GUI, hopper, entity, world and other vanilla cross-file saves remain outside this narrow experimental operation.

## Exact distribution regression qualification

The exact production and QA JARs remained byte-identical across full
qualification. Passed: 168 normal/native Paper, 71 two-client WorldGuard,
16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag,
33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart,
34 overflow, 11 browse/search, 12 block protection, 27 feature/display
lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem
lifecycle, 27 original migration, 34 paired migration, 16 native player
migration, 144 native independent-save crash characterization and stopped-copy
audit assertions (known mixed divergent outcomes deliberately reproduced),
80 native player PDC/codec, 15 lockdown, 12 recipe remainders, 4 filter
conveyor, 11 mixed two-client automation, 41 depot/restart/scale, 5 blocked
crafter profile, 26 storage-marker schema/independent audit, 8 actual
two-client controlled-transfer guard, 166 actual V2 controlled executor
crash matrix, 18 actual prior-bound, 30 actual read-only preview/lifecycle,
39 actual explicit resolution command, and 130 actual resolution executor
process-kill/restart assertions. **1,402 full-suite + 29 separate
focused native controlled-command/live-witness checks = 1,431 isolated Paper QA assertions**,
including independent read-only audit and deliberate divergent crash
characterization. Separate prior draft tests are not added to this total.
Both exact JARs verified before and after the full run.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival
  clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks
  conserved; access revoke and blocked recipe resume verified. 101 tick
  samples per window, baseline p50/95/99 2.843/5.573/14.064 ms (mean 3.463);
  loaded 3.745/16.534/62.896 ms (mean 6.665); drained 2.599/7.159/16.886 ms (mean 4.447).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved.
  101 recent positive tick samples, baseline p50/95/99 1.216/3.216/4.797 ms (mean 1.641);
  loaded 0.913/5.736/18.136 ms (mean 2.274). Normal 2,000 transfer micro-benchmark
  37.54 ms including harness, run alongside independent suites.
  Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,869 ms; server-main-thread
  allocations 110,613,048 B; explicit-GC whole-server heap 279,114,912 B
  before and 280,663,696 B after. Six exact saturated stocks retained and
  resumed once. The separate five-hour hosted exact Alpha.28 profile remained
  in progress; not an Alpha.35 result.

# Historical qualification — 1.0.0-alpha.34

Run: 2027-01-01 (CET). Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**, local Linux ext4. Exact distribution SHA-256: `42fb56dc1d18019f383694d9934cc6ccf9876553f3cb9e73d0fa981c306a5b85` (289,079 bytes); separate QA-only JAR SHA-256: `f433563cc2b82b8d366c1d54e660465cdfa1c1bfe7d7cb1a3a87c2c80d003165`.

## Read-only exact detached recovery preview (reference issue #61)

- **161 JUnit and 36 optional Python audit tests passed**, no nonpassing/skipped Java checks. New units exercise detached plan codecs, defensive copies, exact hash/identity/path constraints, unknown/torn/oversized frames, orphan/symlink evidence gate, separately typed receipt codec, challenge expiry and initial guard refusal. No production recovery-plan writer or application API is shipped.
- **27 actual native Paper preview checks passed** with the exact production artifact on explicit stopped copies of actual Alpha.33 V2 controlled crashes and a legacy V1 copy. Actual prior-receipt storage-only preview aligns BEFORE and would need a virtual catalog rewrite; both-after aligns AFTER and would require no rewrite. Local startup lockdown refuses real native login; refused pre-login leaves preview eligible. Actual Bukkit RELOAD-event dispatch from a separate QA-only helper refuses, no-lockdown and legacy V1 refuse, an orphan malformed resolution witness forces quarantine even without dirty/original intent, and all selected participant/witness bytes remain unchanged on normal stop. No plan is staged. This independent historical-format cross-version proof will not be double-counted in the later full-suite total.
- **23 ordinary native controlled-command and 6 additional live resolution-witness guard checks passed** with the exact production artifact. The latter uses a healthy actual survival owner deposit, then introduces a synthetic torn resolution witness into the isolated instance. An actual withdrawal refuses before any item move or new intent, exact selected player/catalog/receipt/dirty/resolution bytes are unchanged, subsequent remote access refuses, and normal stop preserves selected plugin witnesses.
- Initial exploratory QA attempted the obsolete `reload confirm` command, which is not supported by this pinned Paper version. An additional separate forced hot plugin disable/enable probe reproduced a preexisting same-instance catalog duplicate-name load failure and plugin self-disable. This is not a supported maintenance route; a full server stop/start is required. Neither incomplete probe is counted. An independent draft fix for the lifecycle issue is not part of this artifact.
- Full exact-distribution regression including 166 actual V2 executor crash matrix assertions, 18 actual prior-bound checks and 27 native preview checks on the new exact production artifact’s own V2 fixtures passed. No recovery mutation, automatic replay, unlock, power-loss or whole-world guarantee.

## Exact distribution regression qualification

The exact production and QA JARs remained byte-identical across full
qualification. Passed: 168 normal/native Paper, 71 two-client WorldGuard,
16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag,
33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart,
34 overflow, 11 browse/search, 12 block protection, 27 feature/display
lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem
lifecycle, 27 original migration, 34 paired migration, 16 native player
migration, 144 native independent-save crash characterization and stopped-copy
audit assertions (known mixed divergent outcomes deliberately reproduced),
80 native player PDC/codec, 15 lockdown, 12 recipe remainders, 4 filter
conveyor, 11 mixed two-client automation, 41 depot/restart/scale, 5 blocked
crafter profile, 26 storage-marker schema/independent audit, 8 actual
two-client controlled-transfer guard, 166 actual V2 executor crash matrix,
18 actual prior-bound and 27 actual read-only preview assertions. **1,230
full-suite + 29 separate focused actual native command/live-resolution
guard checks = 1,259 isolated Paper QA assertions**, including independent
read-only audit and deliberate divergent crash characterization. The separate
historical preview cross-version 27 checks are not added to this total.
Both exact JARs verified before and after the full run.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival
  clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks
  conserved; access revoke and blocked recipe resume verified. 101 tick
  samples per window, baseline p50/95/99 2.873/4.681/7.993 ms (mean 3.298);
  loaded 3.507/11.148/12.358 ms (mean 4.488); drained 2.128/4.534/5.528 ms (mean 2.543).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved.
  101 recent positive tick samples, baseline p50/95/99 1.037/3.031/3.180 ms (mean 1.474);
  loaded 1.029/17.778/51.581 ms (mean 4.704). Normal 2,000 transfer micro-benchmark
  118.28 ms including harness, run alongside independent suites.
  Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,892 ms; server-main-thread
  allocations 110,639,160 B; explicit-GC whole-server heap 279,065,640 B
  before and 280,638,472 B after. Six exact saturated stocks retained and
  resumed once. The separate five-hour hosted exact Alpha.28 profile remained
  in progress; not an Alpha.34 result.

# Historical qualification — 1.0.0-alpha.33

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**, local Linux ext4. Exact distribution SHA-256: `6ddbbcb1b7da92c169afafb2f3a737077c9a1ed362a32d1ebfa56d93c07b0d32` (262,812 bytes); separate QA-only JAR SHA-256: `f433563cc2b82b8d366c1d54e660465cdfa1c1bfe7d7cb1a3a87c2c80d003165`.

## Bound intent and read-only exact classification (reference issue #61)

- **150 JUnit tests and 36 optional Python audit tests passed**, no nonpassing/skipped Java checks. V2 binds the relative actually proved player file, exact durable before-file SHA-256 hashes and prior receipt hash or absence. V1 envelopes retain exact byte compatibility; the actual participant path is not bound in V1 and legacy inspection remains diagnostic only.
- **23 actual native Paper command checks passed** with the exact production JAR, including disabled/permission checks, exact normal deposit/withdrawal, occupied/invalid slots and equipment guards, clean restart, wrong data-file nonce refusal, and missing/corrupt receipt startup containment.
- **18 additional actual native Paper checks passed** for V2 with a real prior receipt: two successful controlled commands, then actual SIGKILL at the storage-only barrier, exact prior player/storage markers, exact bound previous receipt and before player-file hash, read-only local BEFORE/AFTER classification before login, alternative path refusal, player-issued/online-console refusal, and preservation of plugin evidence. A copied prior receipt with a valid recalculated checksum but changed state hash refused, as did a copy of the exact prior player file with an unrelated NBT field changed. Actual legacy V1 envelope from a prior isolated run refused path inference and permitted read-only explicit diagnostic selection only. Both refusal cases preserved the selected bytes through normal stop.
- **166 actual Paper checks passed** across twelve fresh isolated actual production-executor SIGKILL/restart cases (six deterministic barriers in both directions). In addition to the prior exact independent marker, typed contents, material counts, bounded receipt and quarantine checks, every pending V2 case was classified by the real local console command before player login. The recorded player path and before-file hashes were verified, receipt-vs-intent hashes checked, and every selected evidence byte remained unchanged by classification. Pre-login stopped evidence was copied immediately after the actual external kill for subsequent independent recovery research. Expected mixed storage-first divergent counts remain 32/0 for deposit/withdraw, deliberately observed incomplete states, not repaired stock. All dirty restarts remained quarantined, including when both participants were already after and the pending intent removed. An initial receipt-barrier test passed before the full matrix and is not double-counted.
- No automatic replay, item restoration, application of recovery plans or whole-world guarantee.

## Exact distribution regression qualification

The exact production and QA JARs remained byte-identical across the full
qualification. Passed: 168 normal/native Paper, 71 two-client WorldGuard,
16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag,
33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart,
34 overflow, 11 browse/search, 12 block protection, 27 feature/display
lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem
lifecycle, 27 original migration, 34 paired migration, 16 native player
migration, 144 native independent-save crash characterization and stopped-copy
audit assertions (known mixed divergent outcomes deliberately reproduced),
80 native player PDC/codec, 15 lockdown, 12 recipe remainders, 4 filter
conveyor, 11 mixed two-client automation, 41 depot/restart/scale, 5 blocked
crafter profile, 26 storage-marker schema/independent audit, 8 actual
two-client controlled-transfer guard, and 166 actual V2 executor crash matrix
assertions. **1,185 full-suite + 41 separate focused actual native
command/prior-bound checks = 1,226 isolated Paper QA assertions**,
including independent read-only audit and deliberate divergent crash
characterization. Both exact JARs verified before and after the full run.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival
  clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks
  conserved; access revoke and blocked recipe resume verified. 101 tick
  samples per window, baseline p50/95/99 2.352/3.886/4.026 ms (mean 2.493);
  loaded 3.272/9.791/26.522 ms (mean 4.179); drained 1.971/5.171/9.460 ms (mean 2.438).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved.
  101 recent positive tick samples, baseline p50/95/99 1.043/3.847/4.527 ms (mean 1.621);
  loaded 0.836/5.561/8.304 ms (mean 1.885). Normal 2,000 transfer micro-benchmark
  64.89 ms including harness, run alongside independent suites.
  Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,863 ms; server-main-thread
  allocations 110,962,704 B; explicit-GC whole-server heap 284,347,312 B
  before and 285,930,640 B after. Six exact saturated stocks retained and
  resumed once. The separate five-hour hosted exact Alpha.28 profile remained
  in progress; not an Alpha.33 result.

# Historical qualification — 1.0.0-alpha.32

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**, local Linux ext4. Exact distribution SHA-256: `876d94636982c244b83d2dd17b15134e3bf332e811d051f4b9fe6f5b4433c8e9` (244,737 bytes); separate QA-only JAR SHA-256: `f433563cc2b82b8d366c1d54e660465cdfa1c1bfe7d7cb1a3a87c2c80d003165`.

## Narrow controlled transfer and recovery containment (reference issue #61; no automatic recovery)

- **137 JUnit checks and 34 optional Python audit tests passed**, no nonpassing/skipped Java checks. New units cover exact typed binary NBT/Paper codecs, full explicit detached one-stack plans, immutable receipt checks, marker matching, symlinks, corruption and verification failure before/after removal; Python audits compare only explicitly selected stopped-copy hashes and counts.
- **23 actual native Paper checks passed** with the exact production JAR: actual survival owner registration, disabled command refused even with operator; permission independently required; equipment and invalid slot refused; actual deposit and withdrawal conserved exact 16 diamonds, occupied target refused without writing, bounded owner-only latest receipt matched storage marker, clean stop and actual healthy native reopen after restart. A configured wrong but byte-identical copied player file failed the unique save nonce proof before journal or any item movement; sticky quarantine retained the dirty marker and left the selected wrong copy, storage snapshot and prior completion evidence unchanged. Fresh clean startup copies with absent and corrupt completion witnesses and a recorded marker both quarantined native access and retained existing data through normal stop.
- **8 additional actual native two-client guard checks passed**: two simultaneous online survival clients refuse controlled movement without any stock mutation, creative mode and an actual open virtual GUI refuse, the idle owner then commits exactly, a foreign actual operator cannot withdraw from the owner's UUID group, and the returning true owner withdraws exactly and finishes clean. The actual production command (not a synthetic argument-only test) was used.
- **136 actual Paper checks passed** across twelve fresh isolated process-kill/restart cases (six deterministic actual executor durability boundaries in both transfer directions). A test-only reflection callback on the production executor's normal revalidation interface paused it at each boundary; the QA launcher sent SIGKILL to the disposable server. No test hooks are shipped in the production artifact. On-disk exact actual NBT, storage markers, immutable pending evidence, completion witness, and independent selected material counts were checked immediately after termination; actual Paper reload with exact metadata-bearing stacks and typed player-save proof, remote/physical quarantine and evidence preservation through normal stop were checked for each case. Receipt hashes matched the actual durable files and pending journal when present. Mixed totals are **deliberate observed incomplete outcomes**, not successful restoration:

| Durable barrier | Deposit player/storage | Withdraw player/storage | Witnesses after abrupt stop |
|---|---:|---:|---|
| Baseline before intent | 16 / 0 | 0 / 16 | dirty only |
| Intent before mutation | 16 / 0 | 0 / 16 | dirty + pending |
| Storage saved, player before | 16 / 16 | 0 / 0 | dirty + pending |
| Both participants saved | 0 / 16 | 16 / 0 | dirty + pending |
| Completion receipt, intent retained | 0 / 16 | 16 / 0 | dirty + pending + receipt |
| Pending removed after receipt | 0 / 16 | 16 / 0 | dirty + receipt |

Every dirty restart remained quarantined, even when both were already after and the pending file had been removed. No automatic replay, recovery, item repair or whole-world consistency is claimed. An additional successful first receipt-barrier qualification preceded the full matrix and is not double-counted. The command scope is opt-in, one idle survival owner, one entire stack, single unsorted constructed virtual page, empty explicit target, no equipment or other online players, pinned local Linux ext4/Paper only. Ordinary GUI/hopper/entity/automation and independently saved world/chunk data remain outside this protocol. Process termination and forced file/directory readback are not a power-loss qualification.

## Exact distribution regression qualification

The exact production and QA JARs remained unchanged for each suite. Passed: 168 normal/native Paper, 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart, 34 overflow, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 27 original migration, 34 paired migration, 16 native player migration, 144 native independent-save crash characterization and stopped-copy audit checks (known mixed divergent outcomes deliberately reproduced), 80 native player PDC/codec checks, 15 lockdown, 12 recipe remainders, 4 filter conveyor, and 11 mixed two-client automation. The 26 recovery-storage-marker checks include the clearly labeled synthetic prior receipt fixture (schema compatibility, not actual completion), valid/invalid journal and prior Alpha.30 downgrade refusal, plus two independent audit checks. 41 depot/restart/scale checks passed; 5 blocked-crafter profile checks also passed. **1,147 full-suite checks plus 31 separate native command/guard checks = 1,178 isolated Paper QA assertions**, including independent read-only audit checks and intentional divergent crash characterization. Both exact JARs verified byte-identical before and after the full qualification.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks conserved; access revoke and blocked recipe resume verified. 101 tick samples per window, baseline p50/95/99 3.342/5.319/6.081 ms (mean 3.561); loaded 3.674/8.823/19.780 ms (mean 4.243); drained 2.246/5.031/9.382 ms (mean 2.811).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.033/3.670/10.320 ms (mean 1.704); loaded 0.874/7.319/11.926 ms (mean 2.229). Normal 2,000 transfer micro-benchmark 36.32 ms including harness, run alongside independent suites (not directly comparable). Bounded synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,880 ms; server-main-thread allocations 110,327,672 B; explicit-GC whole-server heap 279,541,904 B before and 281,304,840 B after. Six exact saturated stocks retained and resumed once. The separate five-hour hosted exact Alpha.28 run remained in progress; not an Alpha.32 result.

# Historical qualification — 1.0.0-alpha.31

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution SHA-256: `5f3e1e3330e0a16b39a0fce5fbb519773560f660846fa51ef929b0cc8a9c0a82` (212,281 bytes); separate QA-only JAR SHA-256: `635fbdec3154e4e9de25c6f7f11249c794bdd1f3924b808e3b7b9499895414c2`.

## Recovery schema and immutable intent prerequisite (reference issue #61, not a recovery fix)

- **115 JUnit tests, 31 optional Python audit tests**, no failures/errors/skips on the isolated Linux environment. No normal transfer creates a journal or updates the transaction marker.
- **24 actual Paper checks passed** using the exact candidate and QA-only artifact. Real native player deposit of 16 diamonds produced format 1 before the QA-only transaction marker; format 2 stored the marker and exact virtual stock together. On clean restart, actual player withdrawal and re-deposit preserved both exact stock and the storage marker.
- A deliberately torn intent after a confirmed clean stop forced quarantine, refusing actual remote and physical linked access. Console reported undecodable evidence and exact durable stock without changing snapshot/intent/dirty bytes through normal stop. The exact released Alpha.30 JAR refused format 2 and left unsupported bytes unchanged. No general downgrade after a journal exists is authorized.
- Using a separate disposable fixture, the QA harness created an immutable actual Java journal with Paper-encoded before/after player and page slot arrays, owner-only permissions, strict file and directory force and readback. The proposed withdrawal was intentionally never applied. Console showed envelope structure/checksum and exact participant identities and explicitly did not verify participant consistency. Real restart remained quarantined; no replay occurred, stock stayed at 16, and snapshot/dirty/intent evidence was byte-identical across stops.
- Independent Python stopped-copy audit parsed that exact Java envelope, identified the matching selected group/player/page and the 16 selected diamonds, printed opaque before/after SHA-256 fingerprints, and preserved all four selected file digests (player, catalog, intent, dirty marker). Two audit assertions are included in the future focused CI path. It does not interpret the item payload or authorize restoration.
- No stable release, actual production transaction completion, automatic recovery, power-loss, Windows, or general item-fingerprint claim.

## Exact distribution regression qualification

The exact production and QA jars remained unchanged. The former furnace-sign test run was interrupted after a real native client was kicked for flying: the late-event test teleported the player from x20.5 to x36.5 but the disposable stone platform stopped at x32. The actual Paper log confirms the disconnect. Extending only the Python fixture platform through x40 (not disabling flight enforcement or changing the plugin) allowed the entire 35-check native sign/restart case to pass. Other regression results are from the same exact artifacts; the incomplete first run is not counted.

Passed: 168 normal/native Paper, 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart, 34 overflow, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 original migration, 34 paired migration, 16 native player migration, 144 native independent-save crash characterization and stopped-copy audit checks (known mixed divergent outcomes are deliberately reproduced), 80 native player PDC/codec checks, 15 lockdown, 12 recipe remainders, 4 filter conveyor, and 11 mixed two-client automation. 5 blocked-crafter profile checks. **985 regression assertions + 24 dedicated native recovery checks = 1,009 actual Paper assertions**, plus two independent stopped-copy journal audit checks. Both JARs verified byte-identical before and after the full qualification.

- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks conserved; access revoke and blocked recipe resume verified. 101 tick samples per window, baseline p50/95/99 2.949/5.264/9.765 ms (mean 4.105); loaded 3.381/9.582/18.662 ms (mean 4.422); drained 2.540/8.064/17.266 ms (mean 3.903).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.233/4.289/13.331 ms (mean 1.991); loaded 0.911/10.889/36.886 ms (mean 3.548). Normal 2,000 transfer micro-benchmark 57.19 ms including harness, run alongside independent suites (not directly comparable). These are bounded synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400-tick saturated crafter profile: 119,874 ms; server-main-thread allocations 110,835,184 B; explicit-GC whole-server heap 285,028,112 B before and 286,585,408 B after. Six exact saturated stocks retained and resumed once. The separate five-hour hosted profile of exact Alpha.28 was still running during Alpha.31 qualification; not an Alpha.31 result.

# Historical qualification — 1.0.0-alpha.30

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `eefa9e20cf9e9214adfa5b73a9e830d2a9e370d9799783b68d5c67eb297888a8` (201,623 bytes). QA-only SHA-256: `0ae01f0f4e91b37b2f5bced0d7ccc4f1c6226f40ba673671502bbc9f94fa6756`. Both byte-identical across the focused probe, the prior regression assertions and the remaining serial qualification.

## Overflow transfer event and native player qualification (reference issue #88)

- Reproduced missing veto notification using the **exact published Alpha.29** JAR (SHA `648b8e1d84d6107d98ee93de6adaaba012022c52a4103ae913e5847d068055d4`) and new harness: synthetic near-full 3,455-diamond source, actual owner deposited 1. No transfer event reached the external listener. After clean stop the saved source contained 3,392 and destination 64 diamonds, confirming the actual transfer had offered no veto opportunity. This baseline failed as expected; not an item-conservation failure.
- Alpha.30 emits a standard cancellable `InventoryMoveItemEvent` with the exact planned stack between two virtual inventory pages, not physical hoppers. After listeners, verifies sticky persistence status, feature/settings generation, stable same-owner route and group identity, exact loaded physical witness at both ends, complete source fullness, page membership and unchanged detached source/destination inventory snapshots. A denial or stale plan does not commit its own move.
- **34 dedicated actual native Paper assertions passed**, across clean restart with two actual clients and pinned WorldGuard 7.0.22/WorldEdit 7.4.6. Self, reverse cycle, unrelated revoke and a foreign target refused; target-only sharing did not open private source. Full source blocked by external veto, rewritten event item, destination snapshot mutation (dirt retained), target raw contents inserted during callback, owner resize, reload or reentrant owner revocation. After explicit rebind, exactly one stack transferred without raw storage; recipient extracted 64. Target renamed and retained stable binding and 64 player diamonds through restart. Real second 64-diamond deposit and exact transfer/extraction yielded 128 player diamonds plus 3,392 source (3,520 total), no hidden raw stock, explicit revocation persisted through clean stop. Near-full fixture seed was synthetic; completion deposits/withdrawals and owner commands native. This is not a qualification of every third-party listener or independent world/player-file crash.

## Actual tests

- Clean Gradle build: **84 Unit/MockBukkit tests passed**, no failures, errors or skips.
- **792 actual Paper assertions passed** (758 prior regression + 34 dedicated overflow), including 31 deliberate known-risk cross-file crash characterization assertions. Regression suite: 168 normal/native Paper, 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 35 furnace-sign/XP restart, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 original migration, 34 paired migration, 16 native player migration, 31 player crash characterization, 15 lockdown, 12 recipe remainders, 4 filter conveyor, 5 blocked-crafter profile, 11 mixed two-client automation.
- Initial furnace-sign regression stopped on the after-restart assertion because the native visitor stood one block from the owner and collected all three naturally spawned XP orbs. The isolated saved player NBT confirmed visitor XpTotal=3, owner XpTotal=0; the owner took the expected gold ingot. Moved the visitor away before extraction in the Python-only fixture, repeated the entire 35-assertion furnace-sign test successfully, then ran all remaining suites. Production and QA JARs remained identical; no XP logic change or claim of exclusive XP ownership.
- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks conserved; access revoke and blocked recipe resume verified. 101 tick samples per window: baseline p50/95/99 2.746/4.655/8.512 ms (mean 3.086); loaded 3.882/10.945/17.535 ms (mean 4.622); drained 2.235/4.589/4.760 ms (mean 2.396).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.163/5.101/42.481 ms (mean 2.980); loaded 0.965/6.194/12.170 ms (mean 2.286). Normal 2,000 transfer micro-benchmark 59.08 ms including harness, run alongside independent suites (not directly comparable). Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400 tick saturated crafter profile: 119,877 ms, server-main-thread allocations 110,681,080 B; explicit-GC whole-server heap 279,019,936 B before and 280,653,104 B after. Six exact saturated stocks retained and resumed once. The longer completed one-hour profile used Alpha.25; the separate five-hour hosted profile of Alpha.28 is in progress, not an Alpha.30 result.

## Test-only offline recovery audit and full selected-save matrix (same Alpha.30 distribution)

The production and QA JARs remain unchanged. The optional CLI uses pinned,
hash-verified PyYAML 6.0.5 wheels on Python 3.12; no new dependency is bundled in
or required by the server plugin. **27 synthetic parser, refusal and CLI tests
passed** (including no writes, duplicate/ambiguous inputs, unknown versions,
oversized and invalid files, multi-page and multi-player selected counts,
nested-content exclusion, baseline player/owner mismatch and input changes).
The read-only CLI prints selected material counts, exact input SHA-256
fingerprints and slots only; it does not restore data or establish item
identity or whole-world consistency.

**144 actual Paper characterization assertions passed** for all eight
selected-file persistence combinations, using the exact published Alpha.30
JAR and fresh isolated loopback servers. Each case had a known 16-diamond
starting total and an actual native shift-click by a survival player; the
specified independent save(s) were verified by disk hashes, then the
disposable process was killed and Paper restarted. The intentionally long
plugin periodic save interval isolates the ordering and does not measure
frequency in production.

| Saved after transfer | Withdrawal: player / virtual / total | Deposit: player / virtual / total |
|---|---:|---:|
| Neither | 0 / 16 / **16** | 16 / 0 / **16** |
| Vanilla player only | 16 / 16 / **32** | 0 / 0 / **0** |
| Plugin only | 0 / 0 / **0** | 16 / 16 / **32** |
| Both | 16 / 0 / **16** | 0 / 16 / **16** |

Quarantine refused normal remote and physical linked access in **all eight**
dirty restarts, including those with equal selected totals; it retained the
actual durable plugin snapshot and dirty marker through clean stop. The CLI
reported each exact baseline and crash-selected material total, including
the four divergent cases. Independently repeated the final CLI against all
eight captured pairs using the pinned dependency: exact matching fingerprints
and counts in each, with all six selected/marker files per case byte-identical.
The reverse plugin-first failure is now independently reproduced, not
inferred from the original vanilla-first experiment. Neither- and both-saved
cases only establish observed selected diamond conservation, not other item
or world data consistency. **No crash outcome has been automatically
reconciled or fixed.** See the [recovery audit guide](docs/RECOVERY_AUDIT.md).

## Test-only recovery transaction prerequisites (same Alpha.30 distribution)

The production JAR remains byte-identical to the released Alpha.30 SHA
`eefa9e20cf9e9214adfa5b73a9e830d2a9e370d9799783b68d5c67eb297888a8`.
New QA-only JAR SHA
`2acbd32141b8a836c72e83a2c06106e4e7e9eb4e05e72bdd04733bf1561a641a`
was identical before and after the dedicated native marker test. No production
journal, marker schema, recovery replay or version change has been made.

- **102 JUnit tests passed on the isolated Linux environment**, 84 existing
  plus 10 test-only evidence classification and 8 test-only durable-intent
  envelope checks, no failures, errors or skips. The classification requires
  exact participant, marker and snapshot fingerprint; any unknown or wrong
  evidence stays ambiguous, and no mixed evidence is automatically replayed.
  The Linux-only bounded immutable-journal prototype forces its synthetic
  file and directory, rejects an existing intent without overwriting it,
  verifies envelope integrity and refuses corrupted, truncated, oversized,
  unknown-format or invalid participant inputs. There is deliberately no
  replay, acknowledgement or deletion method. This is not a production
  write-ahead log or power-loss/Windows qualification.
- **80 actual native Paper assertions passed** in four separately isolated
  native deposit/withdrawal and saved/unsaved process-kill/restart probes.
  Metadata-bearing fixture diamonds included a custom name, lore and item
  PDC entry. Distinct QA-only player transaction UUIDs and the full relevant
  inventory were verified together in actual Paper 26.3-278 player NBT under
  `BukkitValues/exa-chestflow-qa:transfer-marker` and `Inventory`. The real
  `Player.saveData()` call followed by strict file and parent directory force
  on the tested Linux filesystem returned a readback SHA matching the
  actual selected file. If not explicitly saved, both marker and inventory
  remained the exact prior file bytes. Actual native player reload recovered
  the correct selected paired marker and full item metadata in all cases.
- Candidate Paper `ItemStack.serializeItemsAsBytes` serialization of both
  complete selected slot arrays was round-tripped with exact slot equality
  and SHA-256 fingerprints distinguished the changed arrays. After each
  native restart the expected player and prior durable virtual page
  fingerprints matched. This qualifies the single metadata-bearing fixture
  and empty slots on this pinned runtime only; it is **not proof** of a
  canonical full item codec across all components or versions.
- The independent production plugin snapshot intentionally stayed prior,
  so saved-player withdrawals/deposits still produced selected totals 32/0
  instead of 16. Unsaved-player cases retained selected 16. Quarantine
  refused normal linked access, retained independent state bytes and
  remained during the actual quarantined shutdown. **No production recovery
  repair was attempted.** See the test-only
  [recovery transaction protocol design](docs/RECOVERY_PROTOCOL.md) for
  required future intent durability, same-plugin-snapshot marker,
  participant identity, replay and failure-boundary qualification.

## Remaining release gates

The actual independently persisted vanilla player/world and plugin snapshots remain a cross-file crash consistency hazard. Quarantine/login containment is not recovery. Historical production backups, v2 config cleanup, arbitrary third-party integrations, graphical clients and broad remaining GUI combinations, special/dynamic recipes, longer mixed multiplayer workloads, exhaustive original regressions and full cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.29

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `648b8e1d84d6107d98ee93de6adaaba012022c52a4103ae913e5847d068055d4` (201,203 bytes); QA-only SHA-256 `41c9865b88b739f1bf180453293ed91f2a13cf5a0dbb1d033c7fad5fbdf38301`. Both byte-identical before and after the full qualification, also used in the dedicated sign probe.

## Optional furnace sign configuration (reference issue #42)

- **35 actual native Paper assertions passed**, across two clean server runs, with two native protocol clients and WorldGuard 7.0.22/WorldEdit 7.4.6. Correct wall sign configures one of INPUT/FUEL/OUTPUT for an explicitly owned adjacent group. Invalid role, nonblank fourth line, wrong adjacency, foreign group, disabled feature, protected use-only furnace, late cancellation, rewrite, removal and teleport all denied; another player could not replace owner grants.
- The owner deposited two raw gold and one coal before granting all three roles via actual sign edits; exactly two virtual gold ingots and unpaid recipe counts retained. Removing the instruction sign preserved persistent grants; explicit command revoked output and a third smelt stayed physical. Clean restart retained exact grants, two virtual and one physical gold ingots and all three recipe uses. Actual owner extraction paid exactly three accumulated XP once, conserving all three ingots. This is native gold XP qualification with a normal shutdown, not proof for every recipe, abrupt crash, protection plugin or sign-edit race.
- Initial probe failed a test-fixture deposit assertion because automation raced the fixture after grants; reordered pre-grant deposits and repeated the exact production and QA JARs successfully.

## Actual tests

- Clean Gradle build: **84 Unit/MockBukkit tests passed**, no failures, errors or skips.
- **758 actual Paper assertions passed** (723 regression + 35 dedicated sign/restart), including 31 deliberate known-risk cross-file crash characterization assertions; these reproduce a hazard, not a crash-safe fix. Regression breakdown: 168 normal/native Paper, 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 original migration, 34 paired migration, 16 native player migration, 31 player crash characterization, 15 lockdown, 12 recipe remainders, 4 filter conveyor, 5 blocked-crafter profile, 11 mixed two-client automation.
- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and recipe stocks conserved; access revoke and blocked recipe resume verified. 101 tick samples per window: baseline p50/95/99 2.750/4.574/6.257 ms (mean 3.080); loaded 3.633/13.290/23.951 ms (mean 4.957); drained 2.301/9.229/11.846 ms (mean 3.478).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.085/3.369/9.584 ms (mean 1.723); loaded 1.008/10.448/36.560 ms (mean 3.400). Normal 2,000 transfer micro-benchmark 25.29 ms including harness, run alongside independent suites (not directly comparable). Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400 tick saturated crafter profile: 119,895 ms, server-main-thread allocations 110,480,800 B; explicit-GC whole-server heap 281,604,624 B before and 283,115,960 B after. Six exact saturated stocks retained and resumed once. The longer completed one-hour profile used Alpha.25; the separate five-hour hosted profile of Alpha.28 is in progress, not an Alpha.29 result.

## Remaining release gates

The actual independently persisted vanilla player/world and plugin snapshots remain a cross-file crash consistency hazard. Quarantine/login containment is not recovery. Historical production backups, v2 config cleanup, arbitrary third-party integrations, graphical clients and broad remaining GUI combinations, special/dynamic recipes, longer mixed multiplayer workloads, exhaustive original regressions and full cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.28

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `835ab1c3cbbe5847cc212df234da7960724493c845e59372ffe75719d5669289` (199,279 bytes). QA-only SHA-256: `ea865d1de8a8288780dbc2bc41194baab6ae8279dd29eb0d26222734d7b9e52b`. Both byte-identical before and after the full qualification.

## Known cross-file crash risk reproduced, containment added

- **31 controlled native-player characterization assertions passed** on both exact released Alpha.27 and the Alpha.28 candidate, separately. In a disposable world with deliberately extended plugin periodic save interval, one real survival player and a normal prior acknowledged plugin checkpoint were used. An actual transfer, independent vanilla save and deliberate process termination produced two divergent persisted outcomes: withdrawal retained 16 player diamonds plus the old 16 virtual diamonds (32 rather than 16 total); deposit retained neither (0 rather than 16). Both are an actual remaining consistency hazard under separate persistence orders, not a bug that these tests declare fixed. They do not measure incidence at normal configuration or prove all crash paths. Existing quarantine prevented normal player access to the old virtual stock and preserved snapshot/marker bytes, but does not restore the missing items or remove the independently saved player items.
- **New optional server-wide recovery maintenance:** `recovery.lockdown-player-logins: true` (default false). When a readable catalog enters known quarantine, asynchronously refuse new player logins before play; sync join guard covers the race with a runtime failure, normal disconnects requested for existing players after closing tracked views. All players including operators are affected, while local console diagnostics remain available. No Bukkit world/config access from the async pre-login thread. Normal kicks may save player data; plugins may interfere with login/kick events; world simulation, other plugins and corrupt/unloadable catalog failures are not contained by this option. This is not a transaction, nor a recovery mechanism; do not remove the marker until offline reconciliation.
- **15 actual native lockdown assertions passed:** opt-in does not restrict a healthy regular/OP member; deliberate actual writer failure activates quarantine, both clients are disconnected with recovery notice, regular and OP attempts to rejoin are refused, local console sees the exact 16 durable diamonds, state/marker and unrelated blocker unchanged. After dirty restart both refused before play including OP, console report and durable bytes remain intact through quarantined shutdown. Default-off behavior separately tested in the native crash scenarios and ordinary regression suites.

## Additional migration qualification

- **16 native migration assertions passed**, actual Paper clients on exact Alpha.27 and again Alpha.28, with WorldGuard 7.0.22 and WorldEdit 7.4.6. Unprivileged player refuses, admin migration permission alone cannot bypass a use-only/build-denied half, second separately privileged player cannot confirm first player's preview, same-sender valid trapped pair import succeeds. Both halves open for recorded owner, other privileged player denied; exact 17 independently imported diamonds extracted, returned and preserved through native clean restart, source and archive unchanged. This complements the prior 34 synthetic metadata and double-pair/refusal assertions, not a qualification of arbitrary legacy backups.

## Actual tests

- Clean Gradle build: **84 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **723 real Paper assertions passed**, including the 31 deliberate known-risk characterization assertions (not a claim of crash-safe conservation): 168 normal/native Paper, 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 original migration, 34 paired migration, 16 native player migration, 31 player crash characterization, 15 lockdown, 12 recipe remainders, 4 filter conveyor, 5 blocked-crafter profile, 11 mixed two-client automation.
- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and all recipe stocks conserved; live access revoke and blocked recipe resume verified. 101 tick samples per window: baseline p50/95/99 3.010/5.240/28.892 ms (mean 3.981); loaded 3.417/8.732/24.526 ms (mean 4.331); drained 2.221/5.131/10.001 ms (mean 2.621).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.266/6.241/23.585 ms (mean 2.860); loaded 0.933/13.365/37.830 ms (mean 3.765). Normal 2,000 transfer micro-benchmark 22.09 ms including harness, run alongside independent suites (not directly comparable). Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400 tick saturated crafter profile: 119,869 ms, server-main-thread allocations 111,340,168 B; explicit-GC whole-server heap 279,468,856 B before and 281,486,088 B after. Six exact saturated stocks retained and resumed once. The longer completed one-hour profile below used Alpha.25, not this distribution.

## Test-only extended hosted profile setup (same Alpha.28 distribution)

- The adapted workflow offers 72,000 or 360,000 measured ticks (one or five hours at 20 TPS), with 6,000- or 12,000-tick samples, live progress log and bounded timeout of 330 minutes for the long run, inside the 345-minute job budget. The exact previously released production SHA is checked before and after the profile. No production code, version, or release asset is changed.
- Two actual isolated 600-tick / 200-tick sampling smoke runs passed 7 assertions each, including exact six-crafter stock at both interim samples and once-only resumption. The final clean Gradle run had 84 unit/MockBukkit tests passing and identical production SHA `835ab1c3cbbe5847cc212df234da7960724493c845e59372ffe75719d5669289`; QA-only SHA `ecca8c596d09a8cf38076a220d78574dd9174fd0e771113c1e33453cd474f316` matched before and after the final smoke. Final smoke 29,878 ms, explicitly collected heap 289,108,392 → 289,350,088 B; bounded short test only. The five-hour result is pending an authorized isolated hosted run, not claimed here.

## Remaining release gates

The actual crash outcomes establish that whole-world cross-file recovery has not been solved. Optional login containment is only a risk-limiting measure. Historical production backups, v2 config cleanup, arbitrary third-party integrations, graphical clients and broad remaining GUI combinations, special/dynamic recipes, longer mixed multiplayer workloads, exhaustive original regressions and full cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.27

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `5a54cd08edb8f1e786664b4fabb727c762267500ad93e961d7613af2134e9b5a` (197,993 bytes). QA-only SHA-256: `b4864e7f1bc03b0598358e1fa235b7821e3bd71362c168d8b9967a3cfdf06c2b`. Both unchanged before and after the full qualification.

## Experimental paired legacy migration

- Validates loaded raw snapshot contents, locks, pending loot tables, world blacklist and correct node types. A preformed ordinary or trapped double chest is only eligible with the experimental feature enabled, both actual reciprocal halves explicitly listed in the same legacy group; no inferred half, no chunk load, no raw inventory staging. Player-issued migration also checks WorldGuard build permission at each listed node (general WorldGuard regressions passed; no dedicated native player-issued migration scenario in this run).
- Dry-run confirmation now binds the exact physical block data map as well as the original source checksum and equivalent resolved catalog. A changed valid reciprocal facing is a stale preview, even if the group positions and all YAML values are identical.
- **34 real Paper pair-specific assertions passed across two normal server runs (24 import/refusal + 10 restart).** Default-off, unlisted partner, different group, unloaded distant node without chunk loading, occupied raw five diamonds unchanged, locked half, pending loot unchanged, blacklisted world, nonreciprocal geometry and stale valid geometry all refused. A new valid preview allowed two ordinary/trapped pairs (four physical halves in a single storage group), all seven exact populated item slots including nested metadata, and the original source and byte-identical archive retained. Each half routed to the same virtual inventory without raw staging; exact state and source fingerprint restored after restart, repeated import refused. This is a synthetic documented v2 corpus, not proof for every historical backup.

## Actual tests

- Clean Gradle build: **84 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **661 actual Paper assertions passed**: 168 normal/native Paper (including abrupt-stop/quarantine), 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 original migration, 34 paired migration, 12 recipe remainders, 4 filter conveyor, 5 blocked-crafter profile, 11 mixed two-client automation.
- Mixed workload: 64 networks, 128 hoppers, six crafters, two native survival clients. Exact 14,336 iron ingots, 192 player diamonds and all recipe stocks conserved; live access revoke and blocked recipe resume verified. 101 tick samples per window: baseline p50/95/99 3.011/4.693/6.794 ms (mean 3.257); loaded 3.378/9.278/15.070 ms (mean 4.108); drained 2.517/6.647/17.133 ms (mean 3.564).
- Serial scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples: baseline p50/95/99 1.404/7.753/19.778 ms (mean 3.079); loaded 0.899/5.378/17.388 ms (mean 2.101). Normal 2,000 transfer micro-benchmark 42.20 ms including harness, run alongside independent suites (not directly comparable). Bounded isolated synthetic workloads, not a production player/TPS guarantee.
- Serial 2,400 tick blocked-crafter profile: 119,895 ms, overall server-main-thread allocations 110,887,840 B; explicit-GC whole-server heap 282,307,952 B before and 284,006,672 B after. Six exact saturated stocks retained, each resumed one recipe after capacity became available. The previously documented one-hour profile used **Alpha.25**, not this distribution. No general memory leak freedom claim.

## Remaining release gates

Physical double chests and migration remain opt-in and experimental. Missing/implicit legacy halves are never guessed. Historical production backups, v2 config cleanup, arbitrary third-party integrations, graphical clients and broad remaining GUI combinations, special/dynamic recipes, longer mixed multiplayer workloads, exhaustive original regressions and whole-world cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.26

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `4237ef3305bf065b23f466ff2719a47017b107b3f5d5c5a6acac30b3cc6a7949` (197,096 bytes). QA-only JAR SHA-256: `23977173d7d3fdd75f234c85c8648ea1b01ebc4554914854ab2aa8afd9625a43`. Both unchanged before and after the full suite.

## Recovery inspection

- Added local console-only, read-only `chestflow recovery list [page]` and `chestflow recovery inspect <network UUID> [page]`, available solely in quarantine. Stable group IDs, virtual page/occupied-slot/item counts and per-node loaded physical snapshot diagnostics are paginated 20 entries at a time. Never opens live inventories, generates loot, loads chunks, writes state, clears the dirty marker or automatically reconciles items.
- **14 real recovery assertions**: deliberately killed isolated server after a structural checkpoint and world save, then restarted in dirty quarantine. Two groups, 32 known storage nodes split across two pages; five raw diamonds and thirteen virtual emeralds retained, locked/changed/empty/raw-containing blocks and pending loot table recognized, unloaded chunk, absent world and invalid height reported without guessing or loading; craft node and invalid page handled. Actual regular and operator protocol clients denied private diagnostics. Loot table, raw and virtual stock unchanged; state and dirty marker byte-identical before/during/after quarantined stop.
- **4 additional live writer-fault assertions** in the structural/periodic failure suites: local console report remains accessible, explicitly labels its potentially divergent frozen in-memory source, durable bytes, dirty marker and virtual contents intact. This is diagnostic assistance, **not** an atomic transaction across plugin, world and player saves. Corrupt/unloadable catalog still requires offline analysis.

## Actual tests

- Clean Gradle build: **84 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **616 real Paper assertions passed**, across 19 suites: 168 normal/native Paper (including abrupt-stop/quarantine), 71 two-client WorldGuard, 16 Silk Touch, 39 native permissions, 40 double chest, 22 sign/name-tag, 33 recipe/filter editor, 29 furnace with XP, 11 browse/search, 12 block protection, 27 feature/display lifecycle, 26 persistence fault, 14 recovery inspection, 19 Copper Golem lifecycle, 41 depot/restart/scale, 27 migration, 12 recipe remainders, 4 filter conveyor, and 5 blocked-crafter profile.
- Scale: 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples per window: baseline p50/95/99 1.092/3.492/5.050 ms, average 1.640 ms; loaded 0.898/9.755/32.456 ms, average 3.008 ms. Serial isolated scale test, not a production TPS qualification. Normal 2,000 transfer micro-benchmark 25.34 ms including harness, run alongside independent isolated suites and not directly comparable.
- Serial 2,400-tick blocked-crafter profile: elapsed 119,866 ms, overall server-main-thread allocations 110,674,360 B; explicit-GC retained heap 278,873,976 B before, 280,613,552 B after. Exact stock conserved and all six crafters resumed once when output capacity became available. No claim of long-duration leak freedom. The separate one-hour Alpha.25 hosted test is now complete (see below); it did not test the Alpha.26 distribution.

## Additional qualification after release

- **Mixed real-client load (same Alpha.26 production JAR):** two actual protocol-777 survival players concurrently shift-clicked the same second storage page, then the owner revoked the other player's access while automation ran. The isolated fixture had 32 native-rate and 32 eight-item boosted hopper networks (128 physical hoppers), three active and three saturated AutoCrafters. All 11 checks passed: every one of 14,336 iron ingots reached the intended output (4,096 native, 10,240 boosted), 192 active recipe logs became 768 planks, all three saturated crafters retained their inputs until four spaces were freed and then each crafted once, and 192 player diamonds were conserved through contested slot actions and permission revocation. Raw linked nodes remained empty. Exact production JAR SHA unchanged; QA-only manually compiled harness SHA `dd4711139387539c1b846ae8bbc14690e040302491ac478befbafe70d4a78724`.
- 101 recent positive tick samples per window: idle fixture/client baseline p50/95/99 2.875/4.372/5.809 ms (average 2.961 ms); concurrent active sample 3.628/11.252/13.350 ms (average 4.371 ms); after drainage 2.197/4.343/5.080 ms (average 2.479 ms). This is a bounded two-client synthetic workload with explicit fixture checks, not a production player-capacity claim or a long mixed-player soak.

- Clean Gradle repeat: 84 unit/MockBukkit tests passed (0 failures, errors or skips); all 11 mixed assertions passed again with the identical released production JAR and Gradle QA-only SHA-256 `269ab9bc625ba30f2e5904c51e095a203799d4cf256b3346ee9b0936ddae72c4`. Both JARs remained byte-identical. Repeat baseline p50/95/99 2.561/4.152/15.202 ms (average 3.090 ms), mixed 3.283/7.853/23.931 ms (average 4.089 ms), drained 2.356/6.145/11.810 ms (average 2.872 ms). Tail values vary across isolated runs; not a production benchmark.

## Completed one-hour blocked-crafter profile (Alpha.25)

[GitHub Actions run 53016348195](https://github.com/Exadious/EXA-ChestFlow/actions/runs/53016348195), pinned QA commit `c622f68164696e6786ef969e01bc5f482a7fd597`. Exact previously released Alpha.25 production SHA-256 `746c55033ae80bc7200eb41adfeaff002b6835909366665d75603169c1f16f28` verified before and after the real Paper run; both input JAR checksums passed, all workflow steps succeeded. [Measured data CSV](docs/qa/alpha25-blocked-crafter-profile.csv) transcribes the actual logged start, 11 interim and end samples.

- **72,000 measured ticks in 3,599,775 ms, 16 checks passed.** Six saturated two-page crafters conserved exact source and output stocks at every 6,000-tick sample, then each resumed exactly one recipe when capacity was freed.
- Explicit-GC whole-server heap started at 279,228,056 B, ended at 282,303,976 B (+3,075,920 B, about 1.10%); measured minimum/maximum 279,228,056–283,593,408 B, with a mid-run drop and small later growth. Whole server-main-thread cumulative allocations 3,079,196,856 B, not retained heap or plugin-only allocations. The instrumented six-crafter scenario showed no pronounced sustained heap growth over this hour. It does not rule out the historical six-hour leak, other workloads, or production stability issues.
- GitHub retained the original server log and input checksums as artifact `blocked-crafter-profile` (ID 18354955859; artifact ZIP SHA-256 `a3579c1ff860f387bd6e520d24dbc0805ddebcb70c57497890bab27ed06ec2e4`). Artifact retention is limited; the CSV and run link preserve the results.

## Remaining release gates

Physical double-chests remain experimental and opt-in. The recovery report does not restore state, prove whole-world crash conservation, inspect unloaded vanilla data, or validate arbitrary external plugins. Full graphical clients and broad remaining GUI paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, longer-duration blocked-crafter memory profiling and large mixed-player load, full original-issue reproduction and whole-world cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.25

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `746c55033ae80bc7200eb41adfeaff002b6835909366665d75603169c1f16f28` (190,802 bytes).

## Reproduced defects and verified issue work

- Actual native connected player on the exact published Alpha.24 was unable to pick up items in its own inventory while the recipe and filter ghost editors were open, despite their cursor-sample instructions. The five baseline assertions are not included in the candidate count. Alpha.25 allows only ordinary checked left/right clicks entirely in the player's own inventory for these two editors; all ghost movement remains cancelled. Connected-player checks verify real pickup, right-click place-one, return of all samples, blocked shift/hotbar/collect-to-cursor movements, and intentional filter shift-clear only removing a ghost copy. Only ordinary left-click saves/cycles ghost controls. Current permissions, view, recipe snapshot, loaded target/token and build/range are rechecked.
- Native concurrent filter edits: the first player's exact metadata rule is saved, with a new token committed in the same block-state update. A second player's stale save closes rather than replacing the rule. Actual native hopper routing accepts all three matching named iron ingots and rejects three differently named and two ordinary ingots (reference #71). No raw hopper residue or sample loss. Adding an exact deny rule through the actual editor refuses even the matching allowed metadata (reference #14). Cycling to log-family allow via the real editor admits three spruce and two oak logs; all seven rejected iron ingots remain in source and the player retains both real log samples (reference #40/#90).
- Native AutoCraft editor: unauthorized foreign player cannot open; a deliberately authorized test administrator can open a concurrent recipe editor but stale save cannot replace the owner's newer one-log recipe. Ghost sample count is one with the exact four real player logs retained. Actual port-authorized scheduled crafting of two separate logs yields eight planks from the player-saved recipe and leaves the four player samples intact. Test-only QA commands are not packaged in the distributed plugin.

## Actual tests

- Clean Gradle build: **81 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **33 new actual native recipe/filter editor and conservation assertions**, **22 native sign/name-tag**, **40 native double-chest**, **39 native permission/limit**, **71 native two-client/WorldGuard**, **16 Silk Touch/client protection**, **12 block protection**.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle**, **41 depot/restart/scale** assertions. 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples per window: baseline p50/95/99 1.322/5.287/5.453 ms, average 2.037 ms; loaded 0.963/7.788/11.018 ms, average 2.390 ms. Synthetic isolated workload, not production TPS qualification.
- **168 normal actual Paper assertions**, including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 26.65 ms including harness. **27 migration/restart**, **12 native remainders**, **4 filter conveyor**, **5 blocked-crafter profile** assertions. 2,400 tick candidate profile: elapsed 119,757 ms, overall server-main-thread allocations 110,560,312 B; after explicit GC heap 288,037,720 B before and 290,037,976 B after. Exact stock conserved and all six crafters resumed after output capacity freed; no claim of a long-duration leak fix.
- Total **558 actual candidate Paper assertions and 81 unit/MockBukkit tests**, all successful, exact production and QA JAR SHA-256 digests verified unchanged before and after the full suite. All disposable test worlds; no production data.

## Additional native qualification (same published Alpha.25 JAR)

- Exact released production JAR SHA-256 `746c55033ae80bc7200eb41adfeaff002b6835909366665d75603169c1f16f28` was unchanged before and after the two isolated real Paper 26.3 runs. Both used WorldGuard 7.0.22, WorldEdit 7.4.6 and two native protocol-777 clients. Test-only QA harness compiled against the pinned Paper runtime API, SHA-256 `ac88186dcf04ba421936c196f9746695e580cb4ecac5c01d4596752ff5d90edc`. Both scenarios exited successfully and preserved the clean-shutdown marker semantics.
- **29 additional furnace assertions:** WorldGuard use-only furnace could be opened normally but rejected a real owner configuration click; both linked fuel items remained. An unrelated player could not clear the three actual owner grants. Three gold ores smelted and were extracted to virtual storage automatically, retaining three native recipe-use records and granting no phantom XP or player items. After output revocation, a fourth gold ingot remained in the native slot; actual survival shift-extraction awarded exactly four accumulated XP and one gold ingot, with the usage record cleared and three virtual plus one player gold ingot conserved.
- **11 additional browse assertions:** 47 matching owner networks and a public foreign network populated the actual mixed-case multiword search, with 45 ordered entries on page one and three on page two. Nonmatching, private foreign and wrong-kind groups stayed hidden. Real owner revocation prevented an already-displayed public icon from opening; navigation refreshed access, retained search, and the final-page index opened the intended network. Empty search and separate AutoCraft recipe opening passed.
- These 40 additional independent native assertions qualify the tested furnace and browse paths without changing the existing distribution or minting a new release. They do not prove all furnace recipes, XP restart paths, all protection plugins, or every GUI combination.

## Remaining release gates

Physical double-chests remain experimental and opt-in. Full graphical clients and broad remaining GUI paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, long-duration blocked-crafter memory profiling and large mixed-player load, full original-issue reproduction and whole-world cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.24

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `8fac162bf4422a65a9cb2098c247f1573c22c4708aa5b38b1a085f194a2b94f0` (189,321 bytes).

## Reproduced defect and verified issue work

- Reference protection concern from PR #129: actual native client sign edits on the exact published Alpha.23 JAR showed that a deliberately late test-plugin cancellation still created the captured SignLateVeto group. A late rewrite set the actual sign text to ChangedByPlugin while the plugin linked the original SignLateRewrite group. Six baseline checks verified these circumstances; they are not included in the candidate count. Alpha.24 checks actual edited side text, cancellation, same loaded physical sign material/facing/attachment, reload generation, current player world/distance and current sign/target BUILD permission before deferred registration. The real candidate rejects both late cases, a removed sign and a player teleported out of range between event and task. Normal front wall signs, AutoCraft signs and optional preformed paired links still register. Occupied raw chest preserves its diamond and use-only WorldGuard target refuses registration.
- Actual survival name tag with two items consumes exactly one on successful link, none on occupied or WorldGuard-denied links; creative keeps both, setting consumption off retains both in survival. Default-off double-chest tag attempt retains both; opt-in successful pair attaches two nodes and consumes precisely one. Real opt-in paired wall sign registers both nodes. All native test actions run only on disposable loopback Paper with connected test clients. QA harness late listeners are test-only, not in the distributed JAR.

## Actual tests

- Clean Gradle build: **81 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **22 new actual native sign/name-tag assertions**, **40 native double-chest**, **39 native permission/limit**, **71 native two-client/WorldGuard**, **16 Silk Touch/client protection**, **12 block protection**.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle**, **41 depot/restart/scale** assertions. 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples per window: baseline p50/95/99 3.826/6.825/8.690 ms, average 4.250 ms; loaded 2.334/14.500/43.297 ms, average 4.870 ms. Synthetic isolated workload, not production TPS qualification.
- **168 normal actual Paper assertions**, including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 33.84 ms including harness. **27 migration/restart**, **12 native remainders**, **4 filter conveyor**, **5 blocked-crafter profile** assertions. 2,400 tick candidate profile: elapsed 119,887 ms, overall server-main-thread allocations 111,262,976 B; after explicit GC heap 287,694,776 B before and 289,211,488 B after. Exact stock conserved and all six crafters resumed after output capacity freed; no claim of a long-duration leak fix.
- Total **525 actual candidate Paper assertions and 81 unit/MockBukkit tests**, all successful, exact production and QA JAR SHA-256 digests verified unchanged before and after the full suite. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chests remain experimental and opt-in. Full graphical clients and broad GUI editing paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, long-duration blocked-crafter memory profiling and large mixed-player load, full original-issue reproduction and whole-world cross-file crash reconciliation remain unqualified. Stable release not approved.

---

# Test report — 1.0.0-alpha.23

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `0cc113e48089225b1bfe1d1c2cc952462052444b7ad819c74d48ab5801ece0f3` (188,774 bytes).

## Verified issue work

- Reference #84: opt-in explicitly preformed ordinary/trapped double-chest linking. Two real native protocol clients and WorldGuard 7.0.22/WorldEdit 7.4.6 verified default-off refusal, second-half build denial, refusal and preservation of an occupied raw half, atomic two-node registration, access on either half and unauthorized-player refusal. A direct member extracted the exact ten diamonds deposited by the owner through the other half. Native per-half hopper input and authorized extraction conserved all eight emeralds, unauthorized extraction and raw staging were refused; boosted input conserved another six. A loaded trapped pair spanning x31/x32 persisted across restart. Explicit paired unlink detached both while retaining the group; disabling the feature denied paired physical access and authorized remote access retained contents. After clean restart foreign break was denied, owner break detached exactly one node and the surviving single chest retained the exact six emeralds.
- Added MockBukkit reciprocal geometry checks for four facings and both materials, mismatch refusal and explicit unloaded-neighbor no-force-load regression. Physical pairs remain opt-in in configuration; automatic merging, paired machine station roles, historical pair migration, arbitrary third-party interactions and exhaustive unloaded-neighbor runtime qualification remain unsupported/unqualified.

## Actual tests

- Clean Gradle build: **81 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **40 new native two-client double-chest assertions**, **39 native permission/limit**, **71 native two-client/WorldGuard**, **16 Silk Touch/client protection**, **12 block protection**.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle**, **41 depot/restart/scale** assertions. 128 networks and 256 hoppers; 16,384 items conserved. 101 recent positive tick samples per window: baseline p50/95/99 1.086/3.315/4.102 ms, average 1.567 ms; loaded 0.940/5.556/13.369 ms, average 2.493 ms. Synthetic isolated workload, not production TPS qualification.
- **168 normal actual Paper assertions** across thirteen starts, including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 20.45 ms including harness. **27 migration/restart**, **12 native remainders**, **4 filter conveyor**, **5 blocked-crafter profile** assertions. 2,400 tick candidate profile: elapsed 119,866 ms, overall server-main-thread allocations 110,075,136 B; after explicit GC heap 287,384,704 B before and 288,929,264 B after. Exact stock conserved and all six crafters resumed after output capacity freed; no claim of a long-duration leak fix.
- Total **503 actual candidate Paper assertions and 81 unit/MockBukkit tests**, all successful, exact production and QA JAR SHA-256 digests verified unchanged before and after the full suite. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest feature is experimental and opt-in. Full graphical clients and broad GUI paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, long-duration blocked-crafter memory profiling and large mixed-player load, full original-issue reproduction and whole-world cross-file crash reconciliation remain unqualified. Stable release not approved. Back up state and unlink paired nodes before downgrade.

---

# Test report — 1.0.0-alpha.22

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `c96a9e378acede7d219705443f79e3ce13fbab9b9937dc7f6f4e3f73097a5ba4` (183,932 bytes).

## Verified issue work

- Reference #33: native built-in cake recipe, default input-first empty-bucket return and explicit per-crafter output remainder mode. If cake alone fits but buckets do not, or output filter permits cake but rejects buckets, the entire recipe is refused without ingredient or output change. Complete actual output-mode craft produces exactly one cake and three empty buckets, with empty source. Both policies and exact physical items survived clean restart. Existing state defaults to input-first, malformed persisted option rejected, multiword owner command and unauthorized mutation tested.
- Reference #95: real east-facing three-hopper conveyor with three named-filter hoppers beneath and linked barrel collection. All 16 rejected stones flow to the terminal, accepted iron ore reaches virtual storage, total 16 iron ore conserved across virtual and terminal, raw linked barrels remain empty. No historical claim that original plugin bug reproduced.
- Reference #45: early full-output check avoids detached source/recipe planning while every destination page is saturated. Paired actual Paper test with six powered crafters, two saturated output pages and two source pages each, after warmup, over 2,400 ticks. Exact stock conserved throughout and each crafter resumes precisely one recipe after room for four planks is restored.
  - Exact published Alpha 21 baseline: elapsed 119,885 ms, overall server-main-thread allocations 238,677,616 B; after explicit GC heap 279,508,112 B before and 281,026,352 B after.
  - Exact Alpha 22 candidate: elapsed 119,877 ms, overall server-main-thread allocations 96,031,864 B (**59.8% lower in this isolated blocked-output workload**); after explicit GC heap 281,946,896 B before and 283,834,600 B after. These are total server-thread allocations, not plugin-only or proof of a historical six-hour leak fix. No retained-heap improvement demonstrated in this short run. Longer-duration testing remains necessary.

## Actual tests

- Clean Gradle build: **79 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **12 native cake/remainder/restart, 4 conveyor, 5 candidate craft-profile assertions**, all exit zero. The separate 5 baseline profile assertions are not included in the candidate total. Reproducible using `scripts/supplemental-qa.sh`.
- **39 native permission/limit, 71 native two-client/WorldGuard, 12 block protection, 16 Silk Touch/client protection, 27 feature/display lifecycle, 22 persistence-failure, 19 Copper Golem lifecycle** assertions repeated, all passed.
- **41 depot/restart/scale assertions** (25/4/12), 128 networks and 256 hoppers; 16,384 items conserved without starvation. 101 recent positive tick samples per window: baseline p50/95/99 2.629/5.698/7.902 ms, average 3.798 ms; loaded 1.822/6.086/7.722 ms, average 2.813 ms. Synthetic isolated workload, not production TPS qualification.
- **168 normal actual Paper assertions** across thirteen starts (10/7/13/4/14/7/15/16/10/12/16/19/25), including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 20.13 ms including harness. **27 migration/restart assertions**, all passed.
- Total **463 actual candidate Paper assertions** and **79 unit/MockBukkit tests**; exact production/QA JAR digests unchanged across specialized and full regression. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest linking remains deliberately unsupported. Full graphical clients and broad GUI paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, long-duration blocked-crafter memory profiling and large mixed-player load, full original issue parity, upstream Paper platform dependency advisories and whole-world save/crash atomicity remain open.

**Decision:** alpha/pre-release only. Test in backed-up isolated worlds. Never install the QA JAR on a live server. Hosted build/release must be checked after publication; the opt-in Paper workflow remains a manually triggered test.

---

# Test report — 1.0.0-alpha.21

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `80d28128b5722810313d3d1d476d08cd84cd51f77381d739d26169420db4efef` (183,342 bytes).

## Reproduced defect and verified issue work

- Reference #46: a MockBukkit regression against the exact Alpha 20 source demonstrated that a player denied remote opening could still open a virtual storage Holder by clicking the browse menu. Alpha 21 separates browse and remote permission on every menu-open path, checks current view/catalog/menu/remote permission before deferred navigation, tracks remote views per player and cancels item movement immediately on revocation. A periodic view check closes already-open remote storage, page selectors, recipe and management views. Actual connected clients proved direct/menu denial, local chest and local management-page routes still available, permitted remote open, revoked storage/page/recipe views closed, and revoked menu permission preventing a browse click. The MockBukkit test additionally checks immediate cancelled click on a revoked remote view and queued navigation after view close.
- References #19, #28, #80 and #102: native client browse order for __sort, _fur_input and i_cobblestone; deterministic case-insensitive name/owner/id order and labels distinguish foreign owners. Actual permission attachments: configured chest cap 1, greatest positive numeric grant 3 (denied 5 ignored), independent owner/visitor counts and existing-network node addition at cap. AutoCraft default cap 1 and independent numeric grant 2; further new group denied. Nonnegative link-distance configuration already restricts new links to same world.
- Reference #21: twelve oak signs moved by an actual authorized native hopper into a linked chest network, none left in source or appearing in the raw physical linked chest/unauthorized output. Actual clean restart retained all twelve signs. Other stacking plugins remain unqualified.
- Opt-in GitHub Paper QA workflow now includes all three native client scripts using pinned runtime and WorldGuard/WorldEdit downloads. New console permission attachment command is restricted to the test-only QA JAR, isolated phase and test player names; never install QA JAR on a live server.

## Actual tests

- Clean Gradle build: **78 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **39 new actual native permission/limit assertions**, **71 native two-client/WorldGuard assertions**, **12 block protection** and **16 Silk Touch/client protection** assertions, all exit zero. Native protocol clients are not graphical renderers.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle** assertions repeated, all passed.
- **41 depot/restart/scale assertions** (25/4/12), 128 networks and 256 hoppers; 16,384 items conserved without starvation. 101 recent positive tick samples per window: baseline p50/95/99 1.311/4.487/10.611 ms, average 2.340 ms; loaded 1.041/7.043/8.363 ms, average 2.406 ms. Synthetic isolated workload, not production TPS qualification.
- **168 normal actual Paper assertions** across thirteen starts (10/7/13/4/14/7/15/16/10/12/16/19/25; three new sign assertions), including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 27.34 ms including harness. **27 migration/restart assertions**, all passed.
- Total **442 actual Paper assertions** and **78 unit/MockBukkit tests**; exact production/QA JAR digests unchanged across the full regression run. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest linking remains deliberately unsupported. Full graphical clients and broad GUI paths, exhaustive permission combinations, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, long-duration blocked-crafter memory profiling and large mixed-player load, full original issue parity, upstream Paper platform dependency advisories and whole-world save/crash atomicity remain open.

**Decision:** alpha/pre-release only. Test in backed-up isolated worlds. Never install the QA JAR on a live server. Hosted build/release must be checked after publication; the opt-in Paper workflow remains a manually triggered test.

---

# Test report — 1.0.0-alpha.20

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `21fb0d29ac78f8f2550227c82b2c4628e56fd33c1ad116f895f66b86859257f3` (181,288 bytes).

## Verified issue work

- Reference #24: paginated party list, explicit invited/owner/member views and owner controls for invitations, cancellation, members, all/selected scope and selected own chest/AutoCraft IDs. Actual native two-client test accepts an invitation, rejects shift-click acceptance, preserves accepted membership on a stale cancellation icon, switches to an empty selected scope, grants one chest without granting another, closes unauthorized views on revocation and preserves independent direct membership. A selected crafting network appears in the authorized member's actual browse menu; its recipe editor remains owner-only. Switching to all restores owner-wide access, leaving revokes it, and owner can cancel pending invitations. Non-owner mutations refused.
- Reference #35: independent named party creation by command and actual owner/member management without the historical anvil text-entry dependency; party creation/deletion remain command-based. Deferred actions revalidate current view, role, owner, permissions, scope and rendered state; ordinary left-click only. MockBukkit covers 47 owned parties across two pages, denied acceptance after permission loss, stale invite icon, foreign network exclusion, changed network permission and member leave.
- Reference #20: actual built-in Paper dried-kelp block recipe (9 items) through scheduled linked AutoCraft. Eight ingredients remain intact; a full output hopper retains all nine; clearing output produces exactly one block and consumes exactly nine. No production recipe-specific workaround needed.

## Actual tests

- Clean Gradle build: **77 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **71 actual native two-client/WorldGuard assertions** (20 added), **12 block protection** and **16 Silk Touch/client protection** assertions, all exit zero. The native client is a protocol test, not a graphical renderer.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle** assertions repeated, all passed.
- **41 depot/restart/scale assertions** (25/4/12), 128 networks and 256 hoppers; 16,384 items conserved without starvation. 101 recent positive tick samples per window: baseline p50/95/99 1.080/3.373/4.910 ms, average 1.586 ms; loaded 0.856/4.589/13.357 ms, average 1.919 ms. Synthetic isolated workload, not production TPS qualification.
- **165 normal actual Paper assertions** across thirteen starts (8/6/13/4/14/7/15/16/10/12/16/19/25; four new kelp assertions), including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 29.77 ms including harness. **27 migration/restart assertions**, all passed.
- Total **400 actual Paper assertions** and **77 unit/MockBukkit tests**; exact production/QA JAR digests unchanged across the full regression run. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest linking remains deliberately unsupported. Full graphical clients and broad GUI paths, remote/menu permission parity and exhaustive permission tests, direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, large mixed-player load/memory profiling, full original issue parity, upstream Paper platform dependency advisories and whole-world save/crash atomicity remain open.

**Decision:** alpha/pre-release only. Test in backed-up isolated worlds. Never install the QA JAR on a live server. Hosted CI must be checked after publication.

---

# Test report — 1.0.0-alpha.19

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `aa4898aa8be3ba8d167d7f77ca1d321cd1c1d71015888d2393bc6a64e8469e7e` (175,366 bytes).

## Verified issue work

- Dedicated owner and direct-member management UI for reference issue #38: linked node, empty-hand sneak-right-click or remote manage command. Actual protocol-777 client enters the management inventory; an authorized non-owner sneak-click still reaches the storage-page selector. Chest pages and the AutoCraft recipe editor are accessible from the appropriate management inventory.
- Actual two-client and WorldGuard test: ordinary left-click grants direct membership; a direct member can use storage but not the owner management UI. Revoking closes the newly unauthorized member's current virtual view. Shift-click cannot grant access. A stale grant icon cannot reverse a later command grant. Direct revocation leaves independent public access intact; making private closes now-unrelated viewers. An existing offline grant with unknown name is shown by UUID and revoked without a new grant. Ten actual player diamonds conserved through concurrent extraction and management actions.
- Automated MockBukkit owner-menu test covers 46 preexisting offline grants plus an online candidate across two pages, owner exclusion, shift-click cancellation, offline revocation, stale grant refresh, unrelated denial, no mutation after closing queued control, and permission revocation before deferred execution. The initial test failure was a null closed-inventory assertion in MockBukkit; corrected assertion, production JAR unchanged. All automated tests passed on rerun.
- No new third-party dependencies. Named parties and all remaining legacy UI paths are not claimed complete.

## Actual tests

- Gradle build: **76 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **51 actual native two-client/WorldGuard assertions** (17 added), **12 block protection** and **16 Silk Touch/client protection** assertions, all exit zero. Reproducible with `scripts/client-protection-qa.py`, `scripts/block-qa.sh` and `scripts/silk-client-qa.py`.
- **27 feature/display lifecycle**, **22 persistence-failure**, **19 Copper Golem lifecycle** assertions repeated, all passed. Previously reproduced deferred fallback race remained blocked; native non-player Golem death preserved exactly 16 carried emeralds.
- **41 depot/restart/scale assertions** (25/4/12), 128 networks and 256 hoppers; 16,384 items conserved without starvation. 101 recent positive tick samples per window: baseline p50/95/99 2.289/4.597/8.652 ms, average 2.848 ms; loaded 1.532/6.048/7.953 ms, average 2.566 ms. Synthetic isolated workload, not production TPS qualification.
- **161 normal actual Paper assertions** across thirteen starts (8/6/13/4/14/7/15/16/10/12/12/19/25), including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 21.76 ms including harness. **27 migration/restart assertions**, all passed.
- Total **376 actual Paper assertions** and **76 unit/MockBukkit tests**; exact production/QA JAR digests unchanged across complete regression run. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest linking remains deliberately unsupported. Full graphical clients and broad management GUI paths (including full party-management UI), direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, large mixed-player load/memory profiling, full original issue parity, upstream Paper platform dependency advisories and whole-world save/crash atomicity remain open.

**Decision:** alpha/pre-release only. Test in backed-up isolated worlds. Never install the QA JAR on a live server. Hosted CI must be checked after publication.

---

# Test report — 1.0.0-alpha.18

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `6430734e57a75ca47cca3ebbc56ad1040b0d0c08a7580b0a33ac81333cc9ecf2` (172,647 bytes).

## Verified issue work

- Reproduced an actual false placement refusal on Alpha 17: a real client could not place an ordinary chest beside an unrelated linked barrel. Alpha 18 checks actual adjacent linked chest states and possible same-material/double-chest connections only, rather than all linked node types. A known adjacent linked chunk not loaded is refused conservatively; no forced chunk load. The actual corrected test places the ordinary chest next to a barrel without attaching it and still vetoes potential double chest placement next to a linked single chest.
- Actual Paper entity/block explosions and normal/sticky-piston movement in a disposable world: linked barrels protected from both explosion lists, linked crafting tables protected from push/pull, unlinked glass really destroyed and an unlinked table moved. All 10 virtual emeralds and link state retained.
- Real connected protocol-777 clients and pinned WorldGuard/WorldEdit: Paper `Player.breakBlock` triggered normal break/drop and protection events with a real Silk Touch tool. Unrelated player break and owner break in protected region refused. An actual tagged barrel drop was picked up; foreign placement could not attach the private group, protected placement retained the actual owner's item, permitted owner placement reattached the exact network, and a test-only tagged copy placed beyond configured distance remained ordinary. No change to 10 virtual emeralds. Deliberate cloned tokens were only QA fixtures to exercise authorization/distance, not a game-generated copy. Real placement used client right-click packets, not a manually fired event.

## Actual tests

- Clean Gradle build: **75 JUnit/MockBukkit tests passed**, no failures, errors or skips.
- **12 actual native block protection assertions** and **16 actual Silk Touch/client protection assertions**, both exit zero and clean shutdown. Reproducible with `scripts/block-qa.sh` and `scripts/silk-client-qa.py`.
- **27 feature/display lifecycle**, **22 persistence-failure**, **34 general native two-client/WorldGuard** and **19 Copper Golem lifecycle** assertions repeated, all passed. Previously reproduced deferred fallback race remained blocked; actual non-player Golem death preserved exactly 16 carried emeralds.
- **41 depot/restart/scale assertions** (25/4/12), 128 networks and 256 hoppers; 16,384 items conserved without starvation. 101 recent positive tick samples per window: baseline p50/95/99 1.223/5.853/15.202 ms, average 2.628 ms; loaded 0.890/5.348/9.351 ms, average 2.016 ms. Synthetic isolated workload, not production TPS qualification.
- **161 normal actual Paper assertions** across thirteen starts (8/6/13/4/14/7/15/16/10/12/12/19/25), including exact abrupt-stop/quarantine checksum comparison; 2,000 transfer micro-benchmark 24.17 ms including harness. **27 migration/restart assertions**, all passed.
- Total **359 actual Paper assertions** and 75 unit/MockBukkit tests; exact final production/QA JAR digests unchanged across complete regression run. All disposable test worlds; no production data.

## Remaining release gates

Physical double-chest linking remains deliberately unsupported. Full graphical clients and broad management GUI paths (including dedicated owner member-management UI), direct CraftBook and arbitrary third-party integrations, every historical migration backup, special/dynamic recipes, large mixed-player load/memory profiling, full original issue parity, upstream Paper platform dependency advisories and whole-world save/crash atomicity remain open.

**Decision:** alpha/pre-release only. Test in backed-up isolated worlds. Never install the QA JAR on a live server. Hosted CI must be checked after publication.

---

# Test report — 1.0.0-alpha.17

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `3d072678b6b60cabb9672d2e6bc3e827b68b44f7c93cab85c52c54f7b9a8aeed` (172,339 bytes).

## Reproduced defects and fixes

- On the exact published Alpha 16 distribution with native hopper search disabled, a real canceled hopper event queued a physical-event fallback. An actual write fault in the event window entered quarantine before the next tick, yet the queued callback still moved one emerald: physical hopper 4 / virtual storage 11 instead of 5 / 10. Alpha 17 invalidates queued work on reload and quarantine and rechecks readiness, configuration generation and exact safe loaded node before deferred transfer. The corrected actual test retains 5 / 10, empty raw container, exact last-durable bytes and dirty marker. Healthy fallback still transfers exactly once. Native routing refuses an unexpected raw item or locked raw barrel and resumes only when safe.
- A real chunk-unload/reload probe reproduced duplicate ItemDisplays (two entities for one node). Alpha 17 waits for entity loading and reconciles exact namespaced ownership tags. Actual repeated tests now show exactly one ephemeral owned display after reload, updated in place, and the unrelated persistent decorative display remains untouched. Displays are removed on relevant feature disable or live quarantine; unmarked foreign decorations are never deleted.
- Supported configuration reload preserves saved stock, independently toggles native chestlinks, AutoCraft and displays, closes stale ghost editors and invalid virtual views, and invalidates pending command-click configuration and delayed menu openings. Two real native protocol clients demonstrate stale link rejection and recipe editor closure even while the independent chestlink system remains available.

## Actual tests

- Clean Gradle build: **75 JUnit/MockBukkit tests passed**, no failures, errors or skips; 73 previous tests and two new configuration-generation and deferred-view tests.
- **27 actual feature/display lifecycle assertions**, including independent toggles, byte-identical saved state on reload, healthy deferred fallback, locked/contaminated physical container refusal and recovery, chunk unload/reload, exact one owned display and unchanged foreign display. Script `scripts/feature-qa.sh` exited zero; clean marker removed.
- **22 actual persistence-failure assertions** (8 structural, 7 periodic, 7 deferred fallback race), exact prior state plus retained dirty marker verified after every shutdown. Reproducible with `scripts/persistence-qa.sh`.
- **34 actual native client/WorldGuard assertions**, WorldGuard 7.0.22 and WorldEdit 7.4.6 verified against pinned hashes, including eight new real configuration reload/pending-link/recipe editor checks and prior concurrent extraction.
- **19 actual native Golem lifecycle assertions** (7 + 12), exact previous death fix retested; all carried 16 emeralds dropped without duplication after actual non-player death. **41 depot/restart/scale assertions** (25/4/12); 128 networks and 256 hoppers, exact 16,384 items conserved. 101 recent positive tick samples per window: baseline p50/95/99 1.263/3.738/16.848 ms, average 2.252 ms; loaded 0.947/5.389/13.789 ms, average 2.180 ms. Synthetic workload, not production TPS qualification.
- **161 normal actual Paper assertions** across thirteen starts (8/6/13/4/14/7/15/16/10/12/12/19/25), including abrupt-stop/quarantine exact checksums; 2,000 transfer micro-benchmark 22.65 ms including harness. **27 migration/restart assertions** (16/11), all passed.
- Total **331 actual Paper assertions**, all suite exit codes zero; the exact tested JAR hashes unchanged after full QA. No production data. Opt-in workflow includes new scripts; hosted push CI will be checked.

## Remaining release gates

Configuration and display lifecycle are qualified for the tested cases, not exhaustive feature combinations or arbitrary third-party interactions. Clean restart recommended when updating older alphas; unmarked old visual entities cannot safely be distinguished from someone else's decorations. Whole-world save/crash atomicity, full real Silk Touch break/relink and graphical GUI paths, actual historical migration backups, direct CraftBook and arbitrary third-party integration, dynamic recipes, larger mixed-player workloads, full original issue parity and upstream Paper dependency advisories remain unqualified.

**Decision:** alpha/pre-release only. Use backed-up isolated test worlds, never the QA JAR in production.

---

# Test report — 1.0.0-alpha.16

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `2a113bd579309fdde2944447b8e75b52ab4ffa90c47a8653cfe2412c0018fc27` (170,661 bytes).

## Reproduced bug and fix

An actual lifecycle probe on the exact published Alpha 15 JAR conserved items across genuine chunk unload, clean restart and native Golem delivery but reproduced a serious non-player death loss: a Golem carrying 16 emeralds drawn from virtual storage died and dropped zero emeralds. Native transport preserves carried equipment using the native drop chance flag. Virtual pickups now set that flag through Paper's equipment API before changing inventory, restoring the prior value if a pickup fails. Older marked Golem carriers are repaired on entity load, startup and validation. No additional manual death item drop is spawned.

On the exact Alpha 16 distribution, actual death immediately after a native chest-open event did not consume virtual items. A real Golem carried 16 emeralds, its chunk was actually unloaded, and the original entity UUID, exact hand and source group identity were restored after clean restart; all 17 items were conserved. A test-only legacy chance-zero fixture was repaired when loaded. The source group could not receive its own items, and the restored Golem completed an actual native transfer to a separate group. A subsequent actual non-player death released exactly 16 carried emeralds; all 33 accounted-for items were conserved. Raw linked chest inventories stayed empty.

## Actual tests

- Clean Gradle build: **73 JUnit/MockBukkit tests passed**, no failures, errors or skips; 70 previous tests and three new preserved-equipment/rollback/legacy-repair tests.
- **19 actual native Golem lifecycle assertions** (7 before unload/clean shutdown, 12 after restart). Script `scripts/golem-life-qa.sh` exited zero; clean marker removed on both clean shutdowns.
- **41 depot/restart/scale assertions** (25/4/12). 128 parallel virtual networks, 256 hoppers, 16,384 items conserved; identical scenario and no starvation. 101 recent positive tick samples per window: baseline p50/95/99 1.270/4.284/10.409 ms, average 2.061 ms; loaded 1.121/9.927/13.973 ms, average 2.882 ms. This is not a production TPS guarantee.
- **26 actual native protocol-777 client/WorldGuard assertions**, WorldGuard 7.0.22 and WorldEdit 7.4.6 verified against pinned hashes. All passed, including depot rail protection and concurrent extraction.
- **161 normal actual Paper assertions** across thirteen starts (8/6/13/4/14/7/15/16/10/12/12/19/25), including prior loaded-chunk and competing Golem paths, abrupt-stop/quarantine checksums and 2,000 transfer micro-benchmark (54.04 ms including harness overhead).
- **15 persistence-failure assertions** (8 structural, 7 periodic), prior state and dirty marker byte checks after shutdown; **27 migration/restart assertions** (16/11). Both scripts exited zero.
- **289 actual Paper assertions** in all suites. Exact production and separate QA JARs had unchanged hashes after the complete suite; no production data. The opt-in Paper QA workflow includes the new separate scripts; hosted push CI will be checked.

## Remaining release gates

The corrected native equipment drop does not promise survival of dropped items in lava, fire, despawn or protection-plugin changes, and whole-world save atomicity/crash reconciliation is still unqualified. Full graphical clients and broad UI paths, arbitrary third-party integrations including direct CraftBook, all historical migration backups, dynamic/special recipes, very large mixed-player load/memory profiling, full original issue parity and Paper dependency advisories remain open. No stable release claim.

**Decision:** alpha/pre-release only; use a backed-up isolated test world. Upgrade from Alpha 15 or earlier before Golem automation. Never install the QA JAR in production.

---

# Test report — 1.0.0-alpha.15

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `939f3842e3ea58fb04fba976fe450dda9dd3548c7c039f1a57f5c82662581c76` (170,062 bytes).

## Verified issue work

- Native whole-minecart depots under explicit owner authorization: fixed level rail coordinates, ordinary empty rideable cart entity converted to exactly one plain virtual item, or one plain item converted to a real cart on the next observed rising redstone edge. No physical staging. Real advancing cart collected; named, tagged, full, passenger, ambiguous, disabled and CraftBook-sign cases refused. Custom item preserved. Custom depot event and native cancellable vehicle creation tested, including revocation during callback. Held-high, occupied and already-powered restart are safe refusals. Direct CraftBook interoperability is not claimed.
- Real owner and unrelated client tested the command/right-click grant and revoke, including required WorldGuard BUILD permission on the exact adjacent rail independently of the allowed linked node.
- 128 independent virtual networks and 256 hoppers with work budget 64 and eight-item transfer rate transferred exactly 16,384 items across eight rounds with no starvation or raw physical fallback. 101 recent positive tick samples per window: baseline p50/95/99 1.193/3.240/3.833 ms, average 1.671 ms; loaded 1.012/6.073/7.677 ms, average 2.310 ms. See [scale methodology](docs/SCALE_QA.md); isolated workload, not production TPS qualification.

## Actual tests

- Clean Gradle build: **70 JUnit/MockBukkit tests passed**, no failures, errors or skips; all 67 previous tests plus three depot binding/edge and slot-plan tests.
- **41 additional actual Paper assertions** over three isolated starts: 25 whole-cart depot, 4 binding/stock and high-power restart, 12 scale. All completed and clean shutdown markers verified. Reproducible with `scripts/depot-scale-qa.sh`.
- **26 actual client/WorldGuard assertions**, four more than Alpha 14, using native protocol-777 clients, WorldGuard 7.0.22 and WorldEdit 7.4.6. Both pinned binaries verified; independent rail protection, owner grant, unauthorized revocation refusal and authorized revoke all passed.
- **161 normal actual Paper assertions** across thirteen starts, 8/6/13/4/14/7/15/16/10/12/12/19/25; complete suite exit zero. Isolated abrupt-stop state/marker checksums identical after quarantine. 2,000 transfer micro-benchmark 19.95 ms including harness overhead.
- **15 actual persistence failure assertions** (8 structural, 7 periodic) plus byte-identical last-durable snapshot and dirty-session marker verification after both shutdowns. **27 actual migration/restore assertions** (16 migration, 11 restart). Both suites exited zero.
- Total **270 actual Paper assertions** in all suites, with exact production JAR SHA verified unchanged after run. No production data. QA JAR is separate; never install on a live server.

## Remaining release gates

Full cross-file world/player/plugin atomicity is not established, including entity-to-item save ordering after a crash. Direct CraftBook/other plugin compatibility, full copper golem chunk-unload/death/restart and complex competition, graphical client UI, large mixed-player load/memory profiling, all historical migration backups, arbitrary dynamic recipes, full issue parity and Paper platform dependency advisories still require qualification. This native depot supports only plain empty rideable carts and explicit grants; it is not an interception of CraftBook physical inventory operations.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.14

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `063e8a7e3d57e41fdbcb803783fa576494c2f851c6165895483f637a0fce7492` (154,925 bytes).

## Verified issue work

- Ordered structural snapshots are committed before acknowledgement, using the same serialized writer as coalesced periodic snapshots. Earlier pending snapshots cannot overwrite a newer completed structural snapshot. A persistence fault is sticky; the plugin enters live quarantine when observed, blocks linked inventories, automation and ghost editors, preserves the dirty marker and does not retry uncertain writes. Clean shutdown flushes through that ordered writer and clears the marker only after termination; a still-running writer retains the state lock.
- Actual Paper structural and periodic write-failure tests used a regular file as a blocking parent path in disposable worlds. Structural failure was not acknowledged; both faults froze linked inventories and a real authorized hopper. The last durable snapshot and blocker file remained intact, and the dirty marker stayed after shutdown; byte-for-byte comparison of previous snapshot also passed externally.
- Actual abrupt-stop regression created and linked a fresh group with nine emeralds, verified its entire new node and contents from the disk snapshot immediately on returning from the structural checkpoint, and confirmed the same saved group/items during quarantine after isolated SIGKILL. This narrows the unsaved structural-node problem, not an atomic transaction with world/player saves.

## Actual tests

- Clean Gradle build: **67 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 64 prior tests repeated plus ordered synchronous flush, sticky structural failure and asynchronous failure tests.
- **15 actual persistence-failure assertions across two isolated starts** (8 structural, 7 periodic). Both server/script exit codes zero; last-durable bytes and dirty marker separately verified after each shutdown.
- **161 normal actual Paper assertions across thirteen isolated starts**: 8, 6, 13, 4, 14, 7, 15, 16, 10, 12, 12 variants, 19 abrupt-stop preparation, 25 quarantine. Exact script exit zero, isolated SIGKILL 137, snapshot/marker checksums identical after quarantine.
- **27 actual migration/restore assertions** across two isolated starts and **22 actual client/WorldGuard assertions** repeated with native protocol-777 test clients, WorldGuard 7.0.22, WorldEdit 7.4.6. Both suites exited zero. Total **225 actual Paper assertions** across all suites. No production data. 2,000 transfer operations in 31.25 ms including harness overhead. Not a TPS/multi-client benchmark.
- Only the exact production JAR above is qualified. Persistence tests are reproducible with `scripts/persistence-qa.sh`.

## Remaining release gates

Full cross-file world/player/plugin atomicity and crash after vanilla save remain incomplete; do not remove quarantine marker without backup and reconciliation. Structural checkpoint waits can affect server tick latency, especially on slow storage; load qualification remains pending. Full graphical clients and editor paths, other protection plugins, CraftBook whole-cart collector, arbitrary dynamic/predicate recipes, real historical migration backups, multi-golem unload/death cases, XP and third-party compatibility remain unqualified. Paper platform dependency advisories still require review; none are bundled in ChestFlow. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.13

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `85e229c9cbe1e9f1fa1018dda643d1753624623c95ed5e0181e9f41031cfe7c1` (153,116 bytes).

## Verified issue work

- Migration safety: a successful dry-run is required from the same authorized sender within ten minutes and is bound to the exact source SHA-256 and equivalent resolved snapshot. Changed source or plan, unrecognized/conflicting schema, invalid item quantity or missing/locked/nonempty physical node aborts without applying anything. Source and checksum-named backup must match byte-for-byte; import remains one-time into an empty, never-imported catalog. Before import a second catalog is loaded from the serialized state and every stored field and actual item stack is compared semantically, independently of YAML key ordering.
- Known v2 format aliases and fields are validated independently; original code is not incorporated. Named legacy parties retain owner-wide scope and actual member list, instead of flattening to a trust grant. Exact owner, names, sort mode, direct access/privacy, registered ghost recipe identity and item slots are preserved. Legacy unknown fields are refused rather than silently discarded.
- Actual Paper migration corpus is **synthetic**, not a user production backup or full historical corpus: representative old Bukkit v2230 diamond item map, current Paper-serialized named enchanted damaged PDC sword, potion/color, enchanted book, nested shulker contents, written book and last-slot emeralds. Real command checks refused confirmation without preview, a locked barrel and a changed source, then imported exact two groups, three nodes, seven occupied slots, named owner-wide party, registered recipe and source fingerprint. Exact item metadata and quantities and all group/party data restored after restart; original and archived copy remained byte-for-byte identical. Reimport refused. Other config/display conversions and undisclosed historical formats remain unsupported until verified.

## Actual tests

- Clean Gradle build: **64 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 59 prior tests repeated plus five additional validation, named-party, invalid quantity/schema, same-source preview/confirm tests.
- **27 actual migration Paper assertions across two isolated starts** (16 migration, 11 restart); exact script exited zero. One preliminary run rejected the import because a bytewise comparison of YAML text was too strict; the final build used complete semantic state equality, repeated real migration and restart, and succeeded with exact item equality.
- **159 normal actual Paper assertions across thirteen isolated starts** repeated: 8, 6, 13, 4, 14, 7, 15, 16, 10, 12, 12 variants, 18 abrupt-stop preparation, 24 quarantine. Entire exact normal script exited zero. Isolated SIGKILL exit 137, snapshot/marker checksums unchanged after subsequent quarantine; persistent recipe key/result verified.
- **22 actual client/WorldGuard assertions** repeated with native protocol-777 test clients, WorldGuard 7.0.22 and WorldEdit 7.4.6; both processes exited zero. Total **208 actual Paper assertions** across all suites. No production data. 2,000 transfer operations in 25.32 ms including harness overhead. Not a TPS/multi-client benchmark.
- Only the exact production JAR above is qualified. The migration test can be reproduced with `scripts/migration-qa.sh`.

## Remaining release gates

Full graphical client/editor paths, other protection plugins, automation effects after region changes, CraftBook collector compatibility, arbitrary dynamic/predicate recipe choices, real historic migration backups and other config conversion, multi-golem unload/death cases, full world/plugin crash reconciliation, XP bookkeeping, third-party compatibility and load tests remain incomplete. Paper platform dependency advisories still require review; none are bundled in ChestFlow. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.12

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `4eebe2657a7d929575bb5098712375bea9b27f857a1e5831c66dda413af3a2c4` (147,792 bytes).

## Verified issue work

- Optional alternative ingredients for registered shaped/shapeless recipes: owner command `/ac ingredients choices <name>` binds the registered key and exact result, including item metadata and amount; `exact` restores the legacy default. Shaped offset and mirror, registered material/item-type/exact metadata choices, non-greedy capacity-aware assignment, complete batch planning and no fallback to another recipe key or result.
- Actual Paper custom shaped recipe: default exact mode refused an alternative; enabling variants produced a complete four-item batch from alternative gold and feather through the live linked AutoCraft station. Actual custom shapeless recipe with an overlapping exact named/PDC ingredient: wrong metadata refused, viable amethyst choice consumed exactly once, same-key result change and removed key refused without consuming anything. Paper did not resolve one combination of differently tagged same-type copper stacks despite individual choice predicates; ChestFlow correctly refused it without partial consumption. It does not claim exhaustive search of all possible ingredient combinations or support for arbitrary special/predicate recipes.
- Variant key and exact output restored from the saved state across later startup and quarantine even though the custom recipe was no longer registered; no silent key reset, no alternative craft on missing recipe.
- Prior actual two-client WorldGuard suite repeated, including real simultaneous page and item access, exactly ten diamonds conserved in concurrent extraction, region BUILD-denial and protection gap refusal, live membership revocation.

## Actual tests

- Clean Gradle build: **59 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 54 prior tests repeated; five more address shifted/mirrored mapping, overlapping exact-choice assignment, persistence/invalid binding, unchanged default and owner-only mode switching.
- Targeted exact production JAR probe passed 12/12 real Paper checks. Full exact normal suite: **159 actual Paper assertions across thirteen isolated starts** (8, 6, 13, 4, 14, 7, 15, 16, 10, 12, 12 recipe variants, 18 abrupt-stop preparation, 24 quarantine). Exact complete script exited zero. Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine; persistent key/result verified.
- Exact **22 actual client/WorldGuard assertions** repeated with protocol-777 test clients, WorldGuard 7.0.22 and WorldEdit 7.4.6, both processes exited zero. Total **181 actual Paper assertions** across both suites; no production data.
- 2,000 transfer operations in 19.41 ms including harness overhead. Not a TPS/multi-client benchmark.
- Preliminary probes identified two native recipe-matching constraints (vanilla recipe collisions and combined exact/material-choice rejection); the final suite checks exact custom key and safe refusal for a combination Paper does not recognize. Only the exact production JAR above is qualified.

## Remaining release gates

Full graphical client/editor paths, other protection plugins, automation effects after region changes, CraftBook collector compatibility, arbitrary dynamic/predicate recipe choices, full legacy migration corpus, multi-golem unload/death cases, full world/plugin crash reconciliation, XP bookkeeping, third-party compatibility and load tests remain incomplete. Paper 26.3-278 provides affected Guava, Log4j API and Plexus libraries; none of those are bundled in ChestFlow. Upstream platform dependency review remains a release gate. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.11

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `f04c7866b31a2654266ae6cfc0d11441411029934546a2bcc5b355302005db02` (139,242 bytes).

## Verified issue work

- WorldGuard hardening: the alpha.10 baseline reproduced a real permission gap, where a region permitted opening a chest but denied building, yet a player could register the chest as virtual storage. Alpha.11 requires the WorldGuard BUILD check for physical registration/relinking, unlink, owner configuration of automation ports, filters, golem/cart stations and furnaces. Its own configured bypass is checked separately. Incompatible or disabled installed WorldGuard fails closed; absent WorldGuard leaves the normal function available. No WorldGuard code is bundled. Ordinary ChestFlow virtual group access and previously authorized automation are separate from physical region permission changes.
- Exact alpha.11 on actual WorldGuard 7.0.22 and WorldEdit 7.4.6: explicitly denied region produced WorldGuard’s denial message and no registered group; opening-only region refused a claim and physical configuration of adjacent hopper port and named filter, yet ordinary native chest opening still worked. Allowed nodes registered normally. No bridge lookup/runtime error across the scenario.
- Two separately connected native **protocol-777** test clients exercised actual networking (not MockBukkit or the graphical client). Owner opened page two; unrelated client denied, then explicitly granted member simultaneously viewed the same page. One client received ten real diamonds, moved all ten into page two via shift-click, and the second client received the server's slot update. Simultaneous extraction resulted in exactly ten diamonds in one player's inventory and none in the other, confirmed by server-side counts. Revocation closed only the member’s open view and blocked reopening. Both sessions stayed connected. Reproducible script uses a new loopback-only, two-account whitelist test world and SHA-256-pinned official release JARs.

## Actual tests

- Clean Gradle build: **54 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 52 prior tests repeated; two additional tests for absent and incompatible/disabled WorldGuard.
- **22 actual client/WorldGuard assertions**, exact release JAR and actual WorldGuard/WorldEdit; test process and server exited zero. Two test-only native clients, no graphical client claim. See `scripts/client-protection-qa.py` and `scripts/qa_protocol_777.py`.
- **145 other actual Paper assertions across twelve isolated starts**, without WorldGuard: normal start 8, normal restart 6, single golem 13, multi-golem 4, cart 14, batch 7, filter/overflow/party/aliases 15, furnace 16, paginated storage 10, boosted hopper 12, abrupt-stop preparation 17, quarantine 23. Entire exact script exited zero. In total 167 actual Paper assertions across the two suites.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine; persistent hopper rate and contents verified. No production data. 2,000 transfer operations in 21.36 ms including harness overhead. Not a TPS/multi-client benchmark.
- WorldGuard 7.0.22 SHA-256 `63cd44720f57312dc23bdeddab8996c4a9453f977ed7fece546fedb916e42291`; WorldEdit 7.4.6 SHA-256 `e0ce67d870ad1fef8a40dd9d7926360caf3bb44722438545d6b20b55f82a0c91`. Both release downloads also matched publisher-provided SHA-512.
- Only the exact production JAR above is qualified. A preliminary bridge test failed closed due to an incorrect reflective call; fixed and reran clean build, actual client suite and whole normal regression suite.

## Remaining release gates

Full graphical client/editor paths, other protection plugins, automation effects after region changes, CraftBook collector compatibility, dynamic custom recipe choices, full legacy migration corpus, multi-golem unload/death cases, full world/plugin crash reconciliation, XP bookkeeping, third-party compatibility and load tests remain incomplete. Prior dependency advisories still require review. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.10

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `9fa7386260f92451a6c54767db8ff1242305c67d0ddb792413b507d2f3a46697` (135,550 bytes).

## Verified issue work

- [#89](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/89), throughput portion: owner-configurable 1–64 items per hopper transfer per network, subject to configurable cap and permission. Rate one retains native Paper handling. Boosted transfers stay direct, respect filters, redstone, orientation, grants and actual inventory capacity, and do not stage in the physical linked container. A disabled feature does not fall back to unintended native transfer.
- Actual Paper: an ungranted hopper cannot transfer, an eight-item event veto or grant revocation inside the callback prevents transfer, mutated event payload is refused, two eight-item moves reach a later page, partial output respects four available slots and then stops, disabling boosted transfer blocks it, re-enabling moves the remaining items (4 + 8 + 4 conserved). Dirt rejected and no raw chest fallback. Rate one uses native one-item transfers. The rate and exact virtual contents survived the subsequent restart/quarantine.
- [#90](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/90): live Paper item-tag family listing and lookup via filter commands; uses the same item membership as the matcher. Actual Paper resolves oak logs. No invented custom category membership.

## Actual tests

- Clean Gradle build: **52 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 48 prior tests repeated. Four additional tests cover hopper rate persistence/range, command authorization, exact bounded transfer and live family catalog.
- **145 actual Paper assertions across twelve isolated starts**: first normal start 8, normal restart 6, single golem 13, multi-golem 4, cart 14, batch 7, filter/overflow/party/aliases 15, furnace 16, paginated storage 10, boosted hopper 12, abrupt-stop preparation 17, quarantine 23. Complete exact script exited zero; targeted exact boosted-hopper probe also passed 12/12.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine; persistent hopper rate and contents verified. No production data.
- 2,000 transfer operations in 26.32 ms including harness overhead. Not a TPS/multi-client benchmark.
- No dependency version change. Only the exact production JAR above is qualified.

## Remaining release gates

CraftBook collector compatibility, dynamic custom recipe choices, fuller filter GUI paths, actual concurrent clients and protection-plugin tests, full legacy migration corpus, multi-golem unload/death cases, full world/plugin crash reconciliation, XP bookkeeping, third-party compatibility and load tests remain incomplete. Prior dependency advisories still require review. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.9

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `ead8f7bcc0c1285fd6dfaecebd52b1415e9e1ee5291a107051d9a312a0cd5b9b` (130,752 bytes).

## Verified issue work

- [#89](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/89), storage portion: owned networks can use 1–8 actual 54-slot pages (54–432 slots), configured maximum, permission, page selector and individual page command, page-aware titles. Legacy states without a page count retain one page and contents. Resizing cannot remove a nonempty or currently viewed page. Stable page identity checks prevent removed pages from being opened or used by native transfer events. Whole-network sorting preserves items.
- Actual Paper: native filtered hopper skipped full first page and selected a permitted later-page item; input hopper selected third page while two pages were full. Shrinking a nonempty later page refused, contents preserved. Three pages, 108 full stacks (6,912 dirt), five diamonds and seven emeralds persisted exactly through subsequent starts. Two later-page logs converted to eight planks in one atomic craft distributed over two partially filled output pages, both restored exactly. Full first page alone did not trigger overflow; with all pages full a stack moved to later target page without loss.
- Extended actual native two-golem, storage/hopper minecart and blast furnace/smoker tests to use later pages, confirming matched item and conservation. All prior furnace, hopper and authorization checks repeated. Physical linked containers stayed empty.
- Actual MockBukkit command dispatch tested ownership, page selection, public permission and refusal to delete or shrink a group containing items on a later page. No true multi-client page GUI or third-party protection-plugin qualification yet. Do not downgrade a multi-page state to an older plugin; keep backups. **Hopper throughput scaling is not implemented in this release**.

## Actual tests

- Clean Gradle build: **48 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 44 previous tests repeated. Four additional tests cover page capacity, persistence/legacy compatibility and malformed length, selection/sorting, and actual command access and no-loss removal.
- **131 actual Paper assertions across eleven isolated starts**: first normal start 8, normal restart 6, single golem 13, multi-golem 4, cart 14, batch 7, filter/overflow/party/aliases 15, furnace 16, paginated storage 10, abrupt-stop preparation 16, quarantine 22. Complete exact script exited zero, targeted exact page probe also passed 10/10.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine; persistent large storage and multi-page craft verified. No production data.
- 2,000 transfer operations in 24.35 ms including harness overhead. Not a TPS/multi-client benchmark.
- No dependency version change. Only the exact production JAR above is qualified.

## Remaining release gates

Scaled hopper throughput, CraftBook collector compatibility, dynamic custom recipe choices, fuller filter family documentation and GUI paths, actual client and protection-plugin tests, full legacy migration corpus, multi-golem unload/death cases, full world/plugin crash reconciliation, and load tests remain incomplete. Prior dependency advisories still require review. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.8

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `41e6ed780fe4b9917ed290507554d484079e91854760d51f8292cb411f04156d` (122,913 bytes).

## Verified issue work

- [#42](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/42): direct linked network roles for physical furnace ingredients above, fuel beside and output below. Explicit owner bindings, stable UUIDs, separate output network and right-click configuration. Actual Paper confirmed ungranted/foreign-owner refusal, transfer-event veto, revocation during callback, appropriate real fuel and ingredient slots, full target refusal, enabled/disabled behavior, direct output and empty fuel bucket, no physical chest staging. Real vanilla furnace, blast furnace and smoker performed their registered recipes, while materials for another furnace type remained untouched. Normal restart and quarantine restored the furnace binding and exact smelted item/bucket output.
- Transfer plans check real contents again before commit and use Paper's native cooking, fuel and recipe times; no manual smelt item production or experience payout. Actual client right-click configuration, XP bookkeeping, third-party protection plugins, custom recipe corpus and high-load farms are not completely qualified.

## Actual tests

- Clean Gradle build: **44 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 40 previous tests repeated. Four additional role binding, transfer-plan conservation and revalidation, output capacity and command authorization tests.
- **115 actual Paper assertions across ten isolated starts**: first normal start 8, normal restart 6, single golem 13, two golems 4, cart stations 14, batch 7, filter/overflow/party/aliases 15, furnace 16, abrupt-stop preparation 13, quarantine 19. Entire exact script exited zero; every earlier regression repeated.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine; persistent furnace role and output/bucket verified. No production data.
- 2,000 transfer operations in 20.83 ms including harness overhead. Not a TPS/multi-client benchmark.
- Preliminary exact production JAR probe passed 12 furnace assertions; final full QA added blast furnace, smoker and restart coverage. Only the exact production JAR above is qualified.

## Remaining release gates

Capacity/throughput scaling, CraftBook collector compatibility, dynamic custom recipe choices, fuller filter family documentation and GUI paths, actual client and protection-plugin tests, full legacy migration corpus, multi-golem unload/death cases, full world/plugin crash reconciliation, and load tests remain incomplete. Prior dependency advisories still require review. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.7

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `156ee9f0cc5f9008176c257d7da850e3bea80854bd7af5b8d933cf2d6fd2b2f2` (110,093 bytes).

## Verified issue work

- [#24](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/24): selected-network party sharing by stable network UUID, while old state and default parties preserve owner-wide behavior. Invitations must be accepted. Owner-only grant/revoke, foreign-owner refusal, persistence, network rename and deletion cleanup. Actual MockBukkit command dispatch demonstrated a multiword party and selected Iron Farm access while Gold Farm remains inaccessible, and revocation. Real Paper checked the same membership predicate against two distinct networks before restart and across subsequent starts. Scope/grant changes close revoked views when no other access remains; real simultaneous clients are not yet qualified.
- [#17](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/17): startup-configured disabling of /ac, /cl and /cpp legacy mappings. The command-map operation never removes another plugin's command; canonical commands remain. Real Paper proved /ac and its actual namespaced alias existed by default, both were absent after configuration and restart, and /autocraft remained present across two subsequent startups. Proxy-specific Bungee staff chat and live client tab suggestions remain unqualified; a server restart is necessary.

## Actual tests

- Clean Gradle build: **40 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 36 prior tests repeated. Four additional scope/legacy state, actual command dispatch, persistence and competing command map tests.
- **95 actual Paper assertions across nine isolated starts**: first normal start 8, normal restart 6, single golem 13, two golems 4, cart stations 14, batch 7, filter/overflow/party/default alias 15, abrupt-stop preparation 11, quarantine 17. Full exact script exited zero; every earlier native transfer and batch/conservation regression repeated.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine. The new party scope and disabled alias settings survived the normal and quarantined starts.
- 2,000 transfer operations in 23.41 ms including harness overhead. Not a TPS/multi-client benchmark.
- No dependency version change. Only the exact production JAR above is qualified.

## Remaining release gates

Capacity/throughput scaling, CraftBook collector compatibility, dynamic custom recipe choices, furnace automation, fuller family documentation and GUI paths, full legacy migration corpus, protection plugins, multiple actual clients, multi-golem unload/death cases, full world/plugin crash reconciliation, and load tests remain incomplete. Prior dependency advisories still require review. No claim is made that every upstream issue is fixed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.6

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `3bef96e23f7aace850dd037cf20d502765ee55203eb73ab870a3486ecd80ec10` (105,543 bytes).

## Verified issue work

- [#48](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/48): private reusable material sets, stable per-hopper group binding, allow/deny precedence and fail-closed missing/empty/deleted references. Two actual native hoppers skip rejected earlier slots, accept the same configured material and both respond to a group edit. A missing group blocks native insertion and the named deny set rejects members but accepts another material. The group ID, material set and physical block binding were preserved across restart. Named-filter standalone hoppers also refuse incoming items in crash quarantine.
- [#88](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/88): explicit owner-only one-way overflow, no cycles, loaded valid source/destination nodes, full source required. Actual Paper refused a source missing one item, full target and disabled feature; then transferred exactly 64 diamonds directly, preserving all 3,456 diamonds with zero physical staging. Stable target ID survived restart. Tests cover owner/cycle restrictions and target deletion.
- AutoCraft observes output hopper filters for results and output-bound remainders without partial consumption, and rechecks permitted output before committing. Actual Paper refused a blocked batch with all four logs intact; removing the invalid binding allowed the entire batch.
- Existing owner-specific access, physical hopper grants, 54-slot inventories and earlier features remain. Group/port authorization and commands were tested with MockBukkit; actual player interaction and protection-plugin coexistence still need qualification.

## Actual tests

- Clean Gradle build: **36 JUnit/MockBukkit tests passed**, no failures/errors/skips. All 32 previous tests repeated. Four additional tests cover group binding and deny precedence, owner-specific command dispatch, persistence, cycles, cross-owner refusal, deletion cleanup and overflow conservation.
- **87 actual Paper assertions across nine isolated starts**: first normal start 8, normal restart 6, single golem 13, two golems 4, cart stations 14, batch 7, filter and overflow 13, abrupt-stop preparation 8, quarantine 14. Complete final run exited zero. All earlier regression checks were repeated.
- Isolated SIGKILL exit 137, snapshot and dirty marker checksums unchanged after subsequent quarantine. The standalone named-filter hopper refused input in quarantine.
- 2,000 transfer operations in 22.94 ms including harness overhead. Not a TPS/multi-client benchmark.
- A preliminary manual probe passed 11 checks; a subsequent candidate full QA run stopped at a harness stage-number mistake. This was corrected and the final exact build above, including the additional quarantine protection, passed the entire suite. Only the final exact JAR is qualified.

## Remaining release gates

Scoped party sharing, configurable alias conflicts, capacity/throughput scaling, CraftBook collector compatibility, dynamic custom recipe choices, full legacy migration corpus, protection plugins, multiple actual clients, multi-golem unload/death cases, full world/plugin crash reconciliation, and load tests remain incomplete. No claim is made that every upstream issue is fixed. Prior dependency advisories still require review. The feature changes are independently written, not copied from the upstream project.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.5

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `da000008d00927ea1d6c73fa33a3d462ffe6bc95bfe8acad4eae613dd38f57cc` (94,913 bytes).

## Verified issue work

- [#30](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/30): configurable per-crafter minimum result quantity of 1–64. In actual Paper, a threshold of 16 planks refused to craft from three logs, and refused the whole four-log batch when output only had space for 15 planks. When capacity was restored, exactly four logs became 16 planks in one full batch. A threshold of five refused one four-plank recipe and produced eight after two logs became available. The persisted threshold of five was restored on subsequent starts. Detached snapshots include recipe remainders; inventory contents, threshold, recipe and port/power authorization are checked again before commit. Default 1 preserves previous behavior. Scheduler reserves a bounded maximum number of recipe attempts per tick.
- [#91](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/91): actual MockBukkit command dispatch tested with multiword names for open, public, sort, member add/remove and removal. Ambiguous unquoted rename refused without changing either candidate; arrow-separated rename succeeded, and the same virtual inventory opened under the new name. Quoted and arrow syntax and unambiguous prefix parser have separate unit tests. Owner-only batch change verified against another player. Existing live inventory view title refresh implemented where supported, but not verified with a real Minecraft client.
- MockBukkit management test exposed an absent top inventory during plugin teardown. Guarded null view/top; the same regression now verifies state.yml written and dirty-session marker removed on normal disable.

## Actual tests

- Clean Gradle build using persistent offline dependency cache of the official Maven artifacts, with **32 JUnit/MockBukkit tests passed, zero failures/errors/skipped**. All 26 previous tests repeated. Six additional tests cover quoting and split ambiguity, threshold persistence/legacy defaults/invalid values, and actual command dispatch with access and clean-shutdown checks.
- **66 actual Paper assertions passed across eight isolated starts**: first normal start 8, normal restart 6, single golem 13, two golems 4, cart stations 14, batch 6, abrupt-stop preparation 5, quarantine 10. All earlier native hoppers, golems, cart stations, recipe blacklist and persistence checks repeated.
- Deliberate SIGKILL of the isolated process only (exit 137). State file and dirty marker checksums unchanged after subsequent quarantined startup/shutdown. No production files or worlds were used.
- 2,000 direct inventory moves in 33.04 ms including harness overhead. Not a TPS/multi-client benchmark.
- Both clean final Gradle and complete actual Paper QA script exited zero. An earlier preliminary test ran on a superseded candidate; only the final exact JAR hash above is qualified. The JDK/Gradle/Paper vendor hashes were checked; no dependency version change.

## Remaining release gates

Reusable named filter groups, overflow routing, broader capacity/throughput options, CraftBook collector compatibility, dynamic custom recipe choices, full legacy migration corpus, protection plugins, multiple actual clients, multi-golem unload/death cases, full world/plugin crash reconciliation, and load tests remain incomplete. Batch planning is bounded, but large multiplayer/automated farm load still needs profiling. No claim is made that every upstream issue is fixed. Prior dependency advisories still require review.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.4

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `023ec76a898b8547e9fe4efd75ed7c1360b518cb978663b220d46fab68eb8673` (89,761 bytes).

## Verified issue work and regression tests

- Native one-way stations for **storage minecarts and hopper minecarts** on adjacent flat rails. Real native carts loaded and unloaded four stone through a linked chest and barrel, in both directions. All four stone were conserved. Physical node inventories remained empty. An unauthorized cart, a full cart, conflicting station grants, an explicitly disabled feature/hopper cart, a canceled inventory-move event, and revocation during that event all refused transfer without loss. All transfers use direct virtual inventories and native cart inventory holders, not physical staging. The security model is an explicit owner-authorized per-node station accessible to eligible stationary carts; no automatic machine grants.
- Upstream [#23](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/23) specifically concerns CraftBook collecting/dispensing entire minecart entities. Native payload transport is a useful alternative, not a reproduction or claim that the separate CraftBook integration is fixed.
- Upstream [#103](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/103) and [PR #114](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/114): actual golem walked across a loaded chunk boundary between linked single copper and wooden chests, transported 16 emeralds into a target containing one, and conserved all 17. Authorization and revocation after actual chest opening repeated successfully.
- [PR #133](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/133) regression scenario: two real golems used two linked copper nodes sharing a virtual source; both acquired items only after their own observed chest opening, and all 33 diamonds were conserved in the target network. No physical staging. This verifies the specific concurrent scenario, not every possible chunk unload or entity death sequence.

## Actual tests

- Clean Gradle build, separate QA JAR, **26 JUnit/MockBukkit tests passed, zero failed/errors/skipped**. All 23 previous tests repeated. Three new unit tests verify explicit station-mode parsing, candidate selection beyond a full/rejected item, and no mutation during planning or self-transfer.
- **58 real Paper assertions passed across seven isolated process starts**: first normal start 8, normal restart 6, single golem 13, two golems 4, cart stations 14, abrupt-stop preparation 4, quarantine 9. Native hoppers, crafting including result blacklist, cross-world nodes, restart and prior crash quarantine all repeated.
- Deliberate SIGKILL of the isolated process only (exit 137). Both state.yml and state.running remained byte-for-byte unchanged after the subsequent quarantined startup/shutdown. No production files or worlds were used.
- 2,000 direct inventory moves in 29.66 ms including test harness overhead. Not a TPS/multi-client benchmark.
- Both clean Gradle and complete actual Paper QA script exited zero. Java/Gradle/Paper vendor hashes checked; temporary loopback dependency download cache via official Maven endpoints. No project dependency version changes. Mob activation range changed only in isolated QA. Native cart relocation between station tests used the test harness; movement through a real multi-station rail layout remains unqualified.

## Remaining release gates

CraftBook whole-cart collector/dispenser, normal rail movement and combined native hopper/cart throughput, complex multi-golem unload/death/restart and competition beyond the tested fixture, multiple real clients, protection plugin integrations, complete migration corpus, full dynamic recipe support and broader original issue parity, full cross-file crash reconciliation, and load tests remain incomplete. The station event veto was verified with the QA listener, not every protection plugin. Prior dependency advisories still require review. Existing authorizations are per node and opt-in; disabled station features cannot transfer. This is not a guarantee of universal crash conservation.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Do not install the QA JAR in production.

---

# Test report — 1.0.0-alpha.3

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Exact distribution JAR SHA-256: `4bd6bdd075be2519229134d89ccbbd1449673a4e5f930ecd45a1cdb922f52195` (82,102 bytes).

## Verified issue work

- [#103](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/103): copper chest link accepted, real native copper golem picked up exactly 16 emeralds from a virtual network, then sorted them into a different linked wooden chest already containing one emerald. All 17 emeralds were conserved. The physical chests remained empty throughout; no buffering/staging. Explicit grant, refusal of an unapproved target, immediate revocation, and revocation after actual chest opening but before deferred transfer were verified. The golem subsequently resumed extraction after a new grant. Native Paper target selection, sorter decision, container-open notification and equipment APIs only; no NMS code in plugin.
- [#29](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/29): real AutoCraft with oak planks forbidden consumed zero of three oak logs and produced zero planks. Removing the blacklist let all three logs become twelve planks. Recipe-editor refusal is implemented but live client GUI is unqualified.
- [#32](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/32): optional pairwise limit refused a distant physical node and permitted a nearby node in the actual server. Unit test includes another world, extreme coordinates and unlimited mode. Existing nodes not retroactively removed.
- Additional member-operation refusal implemented; live command test still pending.

## Actual tests

- Clean Gradle build, separate QA JAR, **23 JUnit/MockBukkit tests passed, zero failed, zero skipped**. All 20 previous tests repeated. Three additional focused tests: copper chest material variants, empty/matching/incompatible/full golem destinations, pairwise and cross-world distance semantics.
- **39 actual Paper assertions passed over five isolated process starts**: first normal start 8, normal restart 6, golem phase 12, abrupt-stop preparation 4, quarantine 9. Native hopper in/out and grant checks, crafting, cross-world nodes, restart item conservation, the above golem/blacklist/distance tests, and unclean-session quarantine were verified.
- Abrupt-stop process terminated intentionally with SIGKILL (exit 137). State file and dirty marker checksums remained identical through quarantined startup/shutdown. No production world was used.
- 2,000 direct inventory moves in 40.93 ms including QA overhead; not a TPS or multi-client benchmark.
- Build dependency downloads used a temporary loopback cache of official Maven repositories after the environment's direct Gradle HTTPS connection failed. No project dependency versions were changed. Java and Paper vendor checksums were verified. The final Gradle and complete actual Paper QA script both exited zero.

## Remaining release gates

The tested golem scenario used one real mob and force-loaded chunks with activation range disabled **in the isolated test server only**. More complex multi-golem competition, chunk boundary/unload, unexpected death and protection-plugin interactions need dedicated qualification. Golem access is disabled by default per linked node until the owner grants it; such a grant allows all nearby golems at that particular node. Whole-world crash reconciliation, dynamic custom recipe choices, minecart support, several legacy migration cases, multiple real clients, full original issue reproductions and resource load benchmarks remain outstanding. Prior dependency advisories still require review. No stable release or universal item-conservation guarantee is claimed.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. Never install the QA JAR on production.

---

# Test report — 1.0.0-alpha.2

Run: 2026-12-31. Eclipse Temurin **25.0.5.1+2**, Gradle **9.9.4**, real Paper **26.3-278**. Build and tests passed with the pinned Paper API. Exact release candidate SHA-256: `7d52e898de2beda06b92d95ca3510b9522baab9953ea69cfde3debd0a6815cd4`.

## Actual tests

- Clean Gradle build, separate QA JAR, **20 JUnit/MockBukkit tests passed, zero failed/skipped**. All 16 alpha.1 tests repeated, plus four RunGuard tests: exclusive writer lease, marker retained after dirty lease, clean shutdown then restart, unchanged snapshot during quarantine.
- Real Paper QA: **26 assertions passed** over four isolated loopback-only process starts. The original 13 assertions repeated successfully (normal start, two linked nodes, hopper authorization/routing, crafting, conservation, clean restart, command).
- The third process confirmed a clean predecessor and active marker; the launcher terminated only that isolated Java process using SIGKILL (exit 137). The fourth startup loaded the known catalog in quarantine. The actual authorized native hopper could not move five emeralds into the linked network or underlying physical chest, the virtual inventory remained unchanged, and the version command was available.
- SHA-256 comparison confirmed **both state.yml and state.running were byte-for-byte unchanged** after quarantined startup/shutdown. The marker was removed after normal plugin shutdown and retained after the abrupt stop.
- Transfer microbenchmark: 2,000 direct inventory moves in **21.35 ms**, including test harness overhead. Not a TPS or multi-client performance test.
- The initial QA launcher attempt encountered a Mojang download DNS failure; retry with the cloud network proxy/truststore completed successfully. No production worlds or files were used.

## Remaining release gates

The quarantine refuses to serve an uncertain snapshot; it **does not reconcile** distributed vanilla player, chunk and plugin saves. Nodes not present in the last snapshot are unknown; a crash between normal plugin shutdown and completion of vanilla saves is not detected. Power-loss/filesystem guarantees and whole-world inventory conservation are unqualified. Filesystem directory sync is best effort where supported. The plugin cannot guarantee protection when the catalog cannot be loaded or the plugin is disabled. See the recovery procedures in README and README_DE. Multiple live clients, full migration corpus, protection-plugin interactions, golem/minecart integration, performance under load and complete parity remain open. No new dependency versions were introduced; previous dependency advisories still require review.

**Decision:** alpha/pre-release only. Hosted CI must be checked after publication. The QA artifact must never be installed on a production server.

---

# Test report — 1.0.0-alpha.1

Run: 2026-12-31. Candidate: Java **Eclipse Temurin 25.0.5.1**, Gradle **9.9.4**, Paper API **26.3.build.278-stable**, server Paper **26.3-278**. Original project was not executed: its repository has no identified redistribution license and targets obsolete APIs on the default branch.

## Actual automated tests

`gradle build qaJar` using the pinned Gradle distribution completed successfully. 16 JUnit/MockBukkit tests, **16 passed, 0 failed, 0 skipped**:
- InventoryOpsTest (6): exact capacity, full destination, partially full destination, scanning beyond rejected items, self-transfer, material stack-size limit, deny precedence.
- StateFileTest (4): atomic whole-state replacement, final coalesced snapshot at shutdown, failed destination safety, name validation.
- CatalogTest (3): owner/public/member/trust, round-trip inventory/membership/node/sort/legacy marker, duplicate node and unrecognized serialized alias rejection.
- PartyMigrationTest (3): invitation vs membership and persistence, synthetic v2 import and unchanged source, unknown world rejection.

## Actual Paper integration harness

Separate QA plugin; production artifact was loaded as-is. The Minecraft EULA was accepted for this isolated server with the owner's explicit authorization. Loopback-only test server, no existing worlds touched.

Two separate normal server runs exited with status 0. **13 assertions passed**:
1. Plugin initialized on Paper.
2. Multiple nodes in two worlds shared one virtual inventory.
3. Unauthorized hopper could not drain the private network.
4. Native authorized hopper moved actual items into the virtual network.
5. Authorized output + input kept the exact combined count (15 stone).
6. Three oak logs were crafted into exactly twelve planks using real Paper recipes.
7. 2,000 direct inventory transfer operations preserved all 64 items.
8. Plugin reinitialized on second start.
9. Both networks restored.
10. Virtual inventory item count matched the snapshot exactly.
11. Cross-world nodes restored.
12. Physical hopper plus virtual inventory still accounted for all 15 stone after restart.
13. Console version command returned successfully.

Benchmark: a single server-side measurement of **17.42 ms for 2,000** direct inventory moves (including reflective harness calls), approximately 8.7 μs/move in this fixture. This is not a TPS, memory-leak, or concurrent-player load test.

The server logs contained no EXA-ChestFlow exception during these two successful runs. Mojang's discovery service produced a network warning in the isolated offline-authentication fixture; the server nonetheless initialized and both test phases succeeded. Production servers must use normal authentication.

## Dependency and safety review

The Gradle distribution and wrapper JAR matched the vendor SHA-256 files, and the Paper test server JAR matched the Paper download SHA-256. The release JAR does not shade/bundle Paper or other external libraries. No custom credentials, external telemetry or NMS are used by the plugin.

OSV queried the **66 resolved Maven coordinates** used in compile/test configurations, on 2026-12-31. Four dependency advisories were returned:
- Guava 33.6.0-jre: GHSA-xxph-c9ww-hj94.
- Commons Lang 3.12.0: GHSA-j288-q9x7-2f5v (provided API/test dependency; test server itself used 3.20.0).
- Log4j API 2.26.0: GHSA-qv9r-c865-cp47.
- Plexus Utils 3.5.1: GHSA-6fmv-xxpf-w3cw.

These are dependency-level findings, not proof of exploitability through ChestFlow. The Paper server included Guava, Log4j API and Plexus versions listed above. Do not patch server classpaths ad hoc; update to a qualified patched Paper build when available. This is an additional reason not to call the current artifact a security-qualified stable release. The plugin does not deserialize Java native object streams, use Log4j MapMessage or invoke Plexus archive extraction.

The main safety review covered virtual inventory ownership and revocation, per-machine authorization persisted on block entities, vanilla cancellation and native routing, item stack caps and refusal on full destination, detached crafting transaction planning, non-persistent displays, bounded node processing, safe YAML parsing and strict migration failure. The original exploit and all historical issues were not reproduced individually.

## Not performed / release gates

- Actual Minecraft client interactions with concurrent players, full commands/permissions matrix, all GUI flows, protection-plugin combinations.
- Copper golem / external minecart compatibility.
- Large real-world migration including all item metadata, dimension aliases, double chests, unresolved recipes, filter conversions, original configs and cleanup.
- Forced process kill/power-loss and cross-file vanilla/plugin inventory consistency.
- Chunk unload/reload behavior for all interactions, hopper filter stall combinations and dedicated resource/long duration profiling.
- Full original per-issue regression test matrix and parity checklist.
- Verified hosted GitHub Actions status: pending until publication.
- QA JAR is test-only and must not be installed on live worlds.

**Decision:** publish only as an alpha/pre-release. Not production-ready and not a fully validated drop-in replacement.
