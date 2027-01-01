# Read-only offline recovery audit

[Deutsche Anleitung](RECOVERY_AUDIT_DE.md)

ChestFlow and vanilla Paper save different files. A clean plugin snapshot can
belong to a different moment from a player or world snapshot. As of Alpha.32,
quarantine prevents access to known linked storage after an unsafe stop; it
does **not** reconcile lost or duplicated items. This tool is a forensic aid,
not a recovery transaction.

## Before running it

1. Stop the affected server. Preserve the entire plugin data directory and all
   relevant world and player data in an untouched backup. Do not remove
   `state.running`, `transfer-intent.pending` or `transfer-completion.last`, edit the original YAML/NBT files or start the affected
   server to "try a fix".
2. Use **copies** of the exact snapshots to inspect. This tool cannot check
   whether a server is stopped or that several files were captured at the same
   instant. It checks all selected input bytes for changes during the read.
3. Identify the exact storage group UUID(s) and affected player UUID(s) from
   existing records or the local-console recovery list. Do not guess missing
   player files, assume an unknown stack moved, or search for private player
   data unnecessarily.

The optional script supports the current Paper 26.3-278 player NBT
(`DataVersion: 5023`) and ChestFlow state formats 1 and 2 (format 2 requires a canonical storage-side transaction UUID) with matching current
Bukkit stack serialization. It refuses unknown versions/types, duplicate or
ambiguous selections, inconsistent list sizes, aliases and malformed files.
There is no dependency added to the server plugin.

## Optional local setup

Use Python 3.12 and the pinned, hash-verified
[PyYAML 6.0.5 wheels](https://pypi.org/project/PyYAML/6.0.5/) in an isolated
virtual environment. No source distribution is installed.

Linux/macOS:

```bash
python3 -m venv .recovery-venv
.recovery-venv/bin/python -m pip install --require-hashes --only-binary=:all: -r scripts/requirements-recovery-audit.txt
```

Windows PowerShell:

```powershell
python -m venv .recovery-venv
.\.recovery-venv\Scripts\python.exe -m pip install --require-hashes --only-binary=:all: -r scripts/requirements-recovery-audit.txt
```

Run the following examples with that environment's Python executable.
Replace the placeholder UUIDs/paths with the selected copies. Specify
`--stopped-copy` only if you have followed the backup procedure above.

## Compare a known baseline with the crash copies

```bash
python scripts/recovery-audit.py --stopped-copy \
  --state /copies/crash/state.yml \
  --group 00000000-0000-0000-0000-000000000001 \
  --player /copies/crash/00000000-0000-0000-0000-000000000002.dat \
  --material minecraft:diamond \
  --baseline-state /copies/baseline/state.yml \
  --baseline-player /copies/baseline/00000000-0000-0000-0000-000000000002.dat
```

The same selected storage group UUIDs and player UUIDs must be present in both
copies. A group rename does not prevent comparison, but a group owner change
does. Repeat `--group` and `--player` (and `--baseline-player`) only for
participants relevant to this particular comparison. Player files must use
their canonical UUID filenames; Paper 26.3 places them under
`world/players/data/` in the tested world.

If there is no baseline copy but you know the exact selected material total
from independent records, substitute `--expected-total 16` (or your known
number) for both baseline options. Without either, the tool reports counts
without declaring a difference.

If a `transfer-intent.pending` file exists, preserve it and optionally add
`--intent /copies/crash/transfer-intent.pending`. This Alpha.31 option validates
the versioned envelope checksum and structure, checks that the specified
player, storage group and page are covered by the selected copies, and
reports the transaction ID, direction, prior marker IDs and SHA-256 digests
of the embedded opaque snapshot bytes. It neither interprets the Paper
item payload nor classifies participants as before/after. A valid envelope
does not authorize replay. Corrupt or mismatched evidence is refused. Alpha.33 V2 additionally exposes the explicitly bound relative
player file, before-file hashes and prior-receipt hash/absence under
`bound_before_files`; V1 reports null. These are inspection evidence, not
item restoration or proof of a later save.

If the bounded latest Alpha.32 completion witness exists, additionally supply
`--receipt /copies/crash/transfer-completion.last`. The tool verifies its
strict checksum/structure and compares the recorded journal, state and
player-file hashes against the explicitly selected copies. It reports which
selected hashes and storage transaction marker match, and separately whether
a supplied pending envelope matches the receipt. A receipt describes the
completion moment, not a later ordinary save. Mismatches do not locate items;
matching hashes do not justify replay or prove whole-world consistency.

## Interpret the JSON

- `virtual_count` and `player_main_inventory_count` refer only to the
  explicitly selected top-level virtual storage pages and player `Inventory`
  slots 0–35. The entries identify matched page/slot positions and counts.
- `comparison.delta` is current selected count minus independently known or
  baseline selected count. Negative means `shortfall`, positive means
  `excess`. `equal_selected_total` means only that the counted material total
  matches; it does not establish a consistent backup.
- SHA-256 fingerprints identify each selected exact input file. A recorded storage transaction ID is evidence from the storage snapshot alone, not evidence that a player save committed. Metadata
  components are flagged, but material variants are combined, not compared for
  full item identity. The offline tool does not verify material IDs against a
  running server registry.
- Nested container/bundle items, cursor, equipment/offhand, ender chests,
  other groups/players and world blocks/entities are **outside this count**.
  These may contain relevant items. No mismatch identifies a location or
  proves whether an item was duplicated, deleted, moved elsewhere, altered or
  legitimately consumed.
- Successful inspection exits 0 even if a discrepancy is found; malformed,
  unsupported or changing inputs exit 2 without a partial JSON report.

Do not automatically adjust counts, remove duplicate-looking items, restore
one file over another or clear quarantine based on this report. Reconcile
against a consistent complete backup and other evidence, or keep the affected
world offline. Never delete the lock file while another instance may be
running. The script writes no files and does not start Paper; any JSON
redirection you choose is a separate local output.

## Verification

Run the read-only parser/selection tests with the pinned Python environment:

```bash
python scripts/test_recovery_audit.py -v
```

The optional actual Paper crash fixture can capture copied baseline and crash
files for all four independent-save combinations (neither, vanilla only, plugin only, both), in both transfer directions:

```bash
RUN_PAPER_QA_EULA=true python scripts/player-crash-qa.py \
  --paper-runtime /path/to/verified-runtime \
  --plugin /path/to/verified-release.jar \
  --worldguard /path/to/verified-worldguard.jar \
  --worldedit /path/to/verified-worldedit.jar \
  --persistence-order matrix --audit-material-counts
```

This last command explicitly and deliberately kills **fresh isolated test
servers**, with the Minecraft EULA acknowledgement; never point it at a live
server. These are controlled risk-characterization checks, not a declaration
that any of the crash outcomes are repaired.

Alpha.35: a version-2 resolution receipt is reported under distinct `resolution_receipt` with before/after alignment, resolution ID and full execution-envelope digest; it is not an ordinary version-1 completion. Matching selected hashes never authorize replay or unlock.
