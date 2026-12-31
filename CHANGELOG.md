# Changelog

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
