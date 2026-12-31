# Recovery transaction protocol: experimental design, not enabled

The independent-save matrix in the [test report](../TEST_REPORT.md) proves
that item counts can diverge in either direction when exactly one participant
is saved. Quarantine and the [offline audit](RECOVERY_AUDIT.md) help contain and
inspect this problem, but do not repair it. This document and the separately
packaged QA prototypes specify a candidate **narrow player-storage
transaction**. Alpha.31 adds the storage marker schema and a bounded immutable journal prerequisite, but no normal transfer writes an intent yet. There is no automatic recovery feature.

## Required invariants

A durable transfer intent must identify one transaction UUID, exact player
UUID, exact stable storage group UUID and page, direction and exact affected
inventories before and after the planned move. It must conserve complete
item identity, not merely material counts. A no-op is not a transaction.

Use an explicit controlled entry point initially (one selected stack from
the player's storage or a virtual page). A possible later GUI path must
intercept and validate actual native clicks, including third-party event
cancellations and changes. Cursor, drag, hotbar swapping, item drops,
creative duplication, all other inventories and world entities need
separate treatment; a synchronous save alone cannot qualify them.

For the initial scope:

1. Acquire exclusive process/data lock and freeze participating access before
   planning. No overlapping intents or uncontrolled automation on those
   participants. The ordinary main-thread execution order alone is not
   sufficient to trust reentrant third-party callbacks.
2. Compute detached before/after snapshots with exact item identity and
   capacity, permission, page membership and settings revalidation. Define
   and test a canonical full-inventory fingerprint or a verified reversible
   Paper item codec. Hashing arbitrary YAML/NBT bytes or material totals is
   not interchangeable with that fingerprint. Reject unsupported metadata or
   serialization rather than dropping it.
3. Persist an exact intent *before* mutating either participant, with
   atomic replacement/create semantics, file force and **verified directory
   force** on the supported host. Persist explicit intent version, identities,
   prior marker(s), after marker and complete before/after evidence. Bound
   journal size, protect private player data, and retain an uncertain journal
   rather than guessing or silently overwriting one.
4. Save the virtual inventory and transaction UUID in the **same atomic
   plugin snapshot**, then check the exact durable evidence. The UUID must
   not live in a separate independent marker file.
5. The player's transaction UUID would be stored alongside the relevant
   inventory via the Paper PersistentDataContainer and explicit
   [Player.saveData()](https://jd.papermc.io/paper/26.3/org/bukkit/entity/Player.html#saveData()).
   The API returns no durable-write receipt. Qualify the actual file location,
   save behavior, complete relevant inventory and marker readback, file and
   directory forcing, and failure handling on each supported environment.
   A later write by another plugin or Paper invalidates stale evidence.
6. Only acknowledge the controlled transfer after both exact saved
   participants and durable completion record have been verified. A crash
   after a save but before completion must leave the intent readable.
   Any exception or unknown result leaves access frozen, the intent preserved
   and operator diagnostics available. Never retry a potentially completed
   transfer blindly.

These steps reduce the scope to a solvable two-participant transaction. A
world/hopper/golem/furnace/crafter transfer, independently persisted entities
or chunks, and arbitrary native player clicks are separate release gates.
File forcing on Linux and process termination tests do not establish
power-loss or Windows/network-filesystem guarantees.

## Read-only evidence classification

For each participant, classification requires both the exact marker and the
exact expected fingerprint for that participant UUID. An old marker with a
new fingerprint, new marker with old fingerprint, missing evidence,
different participant, unknown marker or unknown fingerprint is ambiguous.
A before marker may be absent only if the intent recorded that fact.

| Player evidence | Storage evidence | Review result |
|---|---|---|
| Before | Before | Both before; operation not recorded in either participant |
| After | After | Both after; operation recorded in both participants |
| After | Before | Mixed evidence; storage side needs reconciliation review |
| Before | After | Mixed evidence; player side needs reconciliation review |
| Unknown | Any | Ambiguous; retain journal, no automated action |
| Any | Unknown | Ambiguous; retain journal, no automated action |

The executable **test-only** specification in
`RecoveryEvidencePrototypeTest` verifies this classification using synthetic
participant fingerprints. A mixed review result never authorizes replay.
Before implementing a reconciliation operation, prove exact identity and
idempotence on actual native snapshots, bound the journal to the current
complete catalog and player, guard re-entry, and test a second crash at every
reconciliation barrier. If the original or expected state cannot be proved,
keep the world/affected access quarantined and use offline reconciliation.

## Durable intent envelope prototype

`RecoveryIntentJournalPrototypeTest` exercises a Linux-only test fixture for
a single immutable, versioned binary intent with bounded before/after
snapshot bytes, a SHA-256 envelope checksum, exclusive CREATE_NEW, and
strict file/directory forcing. A second intent cannot overwrite an existing
one; corrupted, truncated, unknown-format or ambiguous intents are refused
and preserved. Payloads are synthetic. The test-only model has no replay, acknowledgement or delete operation.

Alpha.31 implements a production envelope reader and writer prerequisite in
`RecoveryIntentJournal`: stable transaction/player/group IDs, prior marker(s),
page and direction, explicit codec ID, bounded before/after bytes for each
participant, a checksum, exclusive CREATE_NEW with owner-only POSIX access,
strict file and directory force and exact readback. A pending file, including
truncated, unreadable or unsupported evidence, blocks normal startup even
after a previously clean shutdown. Local console inspection reports envelope
structure and identity only. The optional stopped-copy audit accepts the same
format without interpreting the item payload. The writer is exercised by the
separate disposable QA harness, not normal player transfers. No completion,
replay or delete path is implemented. Filesystem qualification must be
repeated before enabling a transaction on other hosts or storage.

## Native player marker prerequisite

The QA-only `player-marker-qa.py` prepares a disposable Paper 26.3 world and
one player with metadata-bearing diamonds. It sets distinct prior and
after markers in the QA plugin's player PDC, executes actual native
deposit/withdrawal, and explicitly saves/forces the player's file or leaves
it unsaved before process termination. The fixture checks actual on-disk
NBT, exact file digest, exact item metadata and native reload. It leaves the
ordinary virtual plugin snapshot independently saved; **it does not repair
the divergent inventory**. The Alpha.30 production plugin contained no transaction marker or journal from this experiment. Alpha.31 now carries the storage-side marker with inventory in one atomic catalog snapshot (format 2). Format 1 remains valid until a marker is recorded; older versions refuse format 2.

The exact Alpha.30 production JAR and dedicated QA JAR passed 80 actual
assertions across four fresh saved/unsaved native deposit/withdrawal cases.
The observed player marker path was
`BukkitValues/exa-chestflow-qa:transfer-marker`. The tested Paper codec
round-tripped all selected player/virtual slots and its hashes matched
the expected arrays after restart for this fixture. Do not generalize
this to other metadata, runtime versions, crashes during the file write
or power failure.

Next proof: wire a controlled transfer to the durable intent and paired
markers, qualify exact player-save and storage readback for each supported
host, and test all failure boundaries and separate recovery replay. Do not
treat these prerequisites as a qualified transaction or enable automatic
restoration.
