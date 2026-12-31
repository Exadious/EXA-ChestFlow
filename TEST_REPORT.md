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
