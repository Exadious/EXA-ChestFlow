# Recovery transaction protocol: narrow experimental opt-in (default off)

The independent-save matrix in the [test report](../TEST_REPORT.md) proves
that item counts can diverge in either direction when exactly one participant
is saved. Quarantine and the [offline audit](RECOVERY_AUDIT.md) help contain and
inspect this problem, but do not repair it. This document and the separately
packaged QA prototypes specify a candidate **narrow player-storage
transaction**. Alpha.31 added the storage marker schema and a bounded immutable journal prerequisite. Alpha.32 wires the explicit controlled command described in the README; normal player GUI and automation transfers remain outside this protocol. There is no automatic recovery feature.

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
5. The player's transaction UUID is stored alongside the relevant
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
format without interpreting the item payload. In Alpha.31 the writer was exercised only by the separate disposable QA harness; no completion/replay/delete path existed. In Alpha.32 only the controlled opt-in command writes an intent. Filesystem qualification must be repeated before supporting other hosts or storage.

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

## Alpha.32 controlled executor and completion witness

The production command is opt-in and deliberately narrow. It constructs a
detached exact before/after plan, acquires the pre-existing exclusive run
lock's global mutation freeze, verifies the explicit relative path using a
unique player PDC nonce and actual save, removes the nonce and forces exact
before evidence for player and catalog. It then writes the immutable
pending intent, verifies both durable before hashes again and saves the
storage after state and transaction UUID in one catalog snapshot. The
player's after slots and production `exa-chestflow:transfer-marker` are saved
and checked against exact typed NBT. The parser is bounded, pinned to
DataVersion 5023 and refuses unsupported equipment, duplicate slots, unknown
representations and stale/ambiguous markers.

The single bounded latest witness `transfer-completion.last` is written to
an owner-only temporary file, forced and atomically moved to its final
name, with exact readback and directory force. It records SHA-256 hashes
of the immutable journal and exact acknowledged state/player files.
Both actual after snapshots and current markers are verified again before
deleting the pending intent, and again after removal and directory force,
before acknowledging success. A pending intent, dirty run marker, or
receipt/storage marker mismatch or unreadable receipt gates startup.
An uncertain failure before journal creation also leaves sticky quarantine.
A valid receipt does not prove that the player's later save or ordinary
automation is consistent; the receipt is not a replay command.

The actual command and separate QA-only callback-based process-kill tests
exercise the same production executor without bundling any crash hook.
The initial controlled boundaries include before journal persistence, after
intent, after the storage save only, after both saves, after receipt
publication but before journal removal, and after journal removal. Mixed
states are still possible until separate recovery logic exists, so all
dirty restarts stay quarantined even when both participants are already
After. There is no automatic acknowledgement on restart and no replay.

Next proof: exact read-only before/after classification and a separately
qualified, explicit reconciliation operation with new crash/idempotence
tests, before considering ordinary GUI or world/automation paths. Even the
controlled command must not be presented as a general crash-safe server or
as qualified for Windows, other filesystems/versions or actual power loss.


## Alpha.33 bound exact diagnostic evidence (no recovery mutation)

The normal V2 journal adds the canonical relative UUID.dat path actually
proved by the save nonce, exact durable before state/player SHA-256 values,
and the exact previous completion witness hash or verified absence. It is
created only after those before writes/checks have succeeded. The normal
receipt completion step also refuses a changed previously bound receipt
even if its transaction UUID still matches. V1 envelopes stay byte-for-byte
readable for diagnosis, but lack path and raw before-file binding.

The local-console `chestflow recovery classify [relative player UUID.dat]`
path is read-only and requires quarantine after startup and no online
players. V2 uses its bound path, with an explicit disagreeing path refused;
V1 needs the explicit selected relative file and is labeled legacy. The
parser checks that the journal represents exactly one conserved whole stack
(two changed slots, originally empty destination, exact identical typed
component/amount digest) rather than accepting a mere valid checksum.
Independent catalog load, exact player typed NBT, complete virtual page
slots, UUIDs and markers establish selected BEFORE/AFTER/UNKNOWN. V2
additionally gates bound raw BEFORE hashes and exact prior/current receipt
evidence; unchanged selected bytes are re-read. Missing, changed or
unsupported evidence is UNKNOWN_RETAIN, never repair. For an AFTER page,
the broader exact before-catalog reconstruction and resolution-specific
idempotence remain separate release gates.

A valid V1 or V2 diagnostic result does not authorize restoration. The
future resolution operation must require an explicit operator-confirmed
stopped-server backup, proven actual player path and no subsequent player
activity, exact entire-catalog preservation, and an independent durable
resolution intent before any state mutation. Ordinary GUI/hopper/world
transfers, Windows, other Paper versions/filesystems and actual power
loss remain unqualified.


## Alpha.34 detached resolution preview (read-only)

The local console command `chestflow recovery preview` is separate from
classification. A genuine interrupted startup and Paper's STARTUP event
must be observed with the exclusive lock still held, configured login
lockdown active, no successful join and no online players. Reload is not
a fresh startup. The runtime remains pinned Linux ext4/Paper 26.3-278.
Canonical no-symlink paths and every bounded selected raw file are checked
and re-read. V1 is never eligible for a plan. Exact V2 evidence must match
the recorded whole prior catalog when reconstructed independently with the
prior typed page and marker; unrelated catalog changes refuse. The exact
bound previous receipt and raw BEFORE player hash are rechecked. Only
expected storage-first ordering and a fully qualified both-after state
are eligible. The detached desired page aligns to the durable player,
without writing that file. Both-after is byte-identical to current catalog.
The local console reports a possible alignment/rewrite need, not a
confirmation command or permission to apply. Internal bounded plan and
receipt codecs represent distinct evidence, not an ordinary completion
witness; there is no plan-file writer or recovery execution path.

Any existing or unreadable `transfer-resolution.pending` is now handled
as a fail-closed startup quarantine witness, even if ordinary intent and
dirty marker were absent. Normal controlled transfer refuses the unexpected
resolution witness before starting and during its guard. The original
normal completion receipt gate remains unchanged. Do not remove any
witness or use the preview to justify continued access. Before any future
mutation, explicit stopped backup/maintenance confirmation, full
independent durable execution and repeated crash/restart qualification
remain mandatory. Whole-world/ordinary GUI/automation/power-loss safety
is not established.


## Alpha.35 explicit narrow resolution (experimental, default off)

Only a fresh quarantined startup with held exclusive lock, configured
server-wide login lockdown, actual STARTUP event, no successful join or
online player, pinned local Linux ext4/Paper 26.3-278, and explicit local
console commands is eligible. The operator must stop and back up the
complete affected plugin/world/player dataset and attest that the bound
player has not logged in/saved/been externally edited since the crash.
These are operator attestations, not a proof of broader consistency.

With `recovery.experimental-explicit-resolution: true`, the existing
preview displays a short-lived exact confirmation challenge. The operator
manually runs `chestflow recovery stage <challenge> backup-confirmed
no-player-activity-confirmed`. The current preview is re-captured with
all exact hashes and semantic reconstruction of the entire original
catalog, then matched to the confirmed plan. The immutable private
`transfer-resolution.pending` outer envelope contains the original exact
V2 transfer bytes, selected source catalog bytes, prior selected receipt
bytes or absence, exact dirty and player hashes, alignment and target
catalog. It is created exclusively, forced, directory forced, read back
exact; staging does not change participants/receipt.

`chestflow recovery status` re-reads and qualifies the exact outer envelope
and current phase. `chestflow recovery resume <envelope SHA-256>
backup-confirmed no-player-activity-confirmed` explicitly executes or
resumes. Before each transition, actual maintenance guard and exact selected
files and immutable frame must match a supported phase. The embedded
original V2 intent, source catalog and selected prior receipt permit fresh
semantic reconstruction even after the initial receipt or original intent
has been removed. The sequence is original catalog -> exact target catalog
(or already target without rewrite) -> distinct V2 resolution receipt ->
remove original pending transfer -> remove staged resolution. Catalog and
receipt writes use owner-only sibling temp, data force, atomic replacement,
strict directory force and exact reread. No code ever opens the player
file for writing; dirty marker is retained. The final receipt hashes the
full executable envelope, original transfer, exact final catalog and exact
unchanged player file. The exact original intent is removed only after the
distinct witness is durable and verified; the outer envelope is removed
only after both final participants, receipt and absent original intent are
verified. A failure is sticky for this boot: preserve every witness and
restart only into qualified maintenance, never blindly retry. Unknown or
torn plan evidence cannot be replayed. The startup gate never automatically
runs stage/resume or removes dirty marker.

The versioned receipt reader distinguishes ordinary version 1 from resolved
version 2. A resolved receipt can bind the persisted latest storage marker
as a prior witness for a future normal opt-in controlled transfer, after
explicit full offline reconciliation and restart. It cannot establish the
ordinary completion of a different transfer. A later successful ordinary
transfer still writes version 1 after exact prior-receipt hash and actual
new participant verification. Optional stopped-copy Python audit labels
the resolution form separately. Whole-world/normal vanilla, GUI, hopper,
entity, power-loss, Windows/filesystem/version qualification remain open.

Same-instance plugin re-enable explicitly loads a fresh detached catalog
but forces quarantine; it cannot regain genuine server STARTUP eligibility.
Do not use hot reload as a maintenance route. A full stop and verified
offline reconciliation are still required.
