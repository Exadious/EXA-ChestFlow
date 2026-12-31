# Changelog

## 1.0.0-alpha.4 (2026-12-31)

- Explicit one-way load/unload station nodes for native storage minecarts and hopper minecarts on adjacent flat rails.
- Inventory transfer veto, post-event revalidation, full/ambiguous/disabled station checks; no physical staging.
- Station grants removed on unlink; configurable transfer interval and feature toggle.
- Expanded native copper-golem QA for loaded chunk boundaries and concurrent golems sharing a virtual source.
- CraftBook collector compatibility remains separate; no claim of a stable release.

## 1.0.0-alpha.3 (2026-12-31)

- Support linked copper chests and explicit per-node Copper Golem permissions (upstream #103).
- Native chest-open driven, direct virtual inventory/hand transfers; no physical buffering, no return to the same virtual group, recheck access before commit.
- Configurable maximum pairwise chest link distance (upstream #32).
- Runtime and recipe editor AutoCraft result blacklist (upstream #29).
- Refuse duplicate member-add and missing member-remove operations.
- Expanded actual Paper harness and focused unit tests. Still an alpha; back up worlds and use isolated tests only.

## 1.0.0-alpha.2 (2026-12-31)

- Exclusive lock prevents simultaneous ChestFlow writers targeting the same data directory.
- Persistent dirty-session marker blocks known linked inventories after an unclean plugin session; no automatic recovery or overwrite.
- Quarantined networks reject native hopper access, player open/mutations and automation until offline reconciliation.
- Added clean/unclean session regression tests and an isolated abrupt-stop integration fixture.
- Documented recovery procedure and remaining cross-file crash-consistency limits.

## 1.0.0-alpha.1 (2026-12-31)

Initial independent implementation and test candidate:
- Shared, persistent storage networks and world-specific link nodes.
- Owner/member/public/trust and party invitation management.
- Paper-native hopper routing with explicit physical-port authorization; frame and PDC-backed ghost filters.
- Ghost recipe editor with transactional shaped/shapeless crafting, overflow and remainder handling.
- Signs and named tags, Silk Touch linking metadata, temporary displays.
- Bounded scheduler; atomic, asynchronous snapshot writes with final shutdown flush.
- Read-only v2 migration preview, verified source backup, explicit import with persisted duplicate guard.
- JUnit/MockBukkit tests and separate real Paper test harness.

Not a stable or full-parity release. See TEST_REPORT.md and docs/PARITY.md.
