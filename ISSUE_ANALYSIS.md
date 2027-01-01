# Upstream issue analysis — EXA-ChestFlow

Reference repository: https://github.com/ChestsPlusPlus/ChestsPlusPlus. Default branch snapshot 43ad7687a633bcaabd88812763d4aeac84ed1588 and v3 snapshot 286e19e1bcf5e2080e345db301923d0bbb6e3524. Public issue/PR data retrieved 2026-12-31. 88 issues, 92 PRs from the PR endpoint (91 also present in the issues feed), 225 issue/PR conversation comments and 8 inline review comments were retrieved. Issue descriptions and discussion summaries informed the classification below. This is a risk triage, not a claim that every bug was reproduced. The original implementation was not copied or run.

| Ref | Upstream state | Comments | Status in this implementation / plan |
|---|---|---:|---|
| [#1](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/1) | closed | 3 | Implemented in new architecture; live regression pending: Separate virtual inventories and explicit machine ports. |
| [#2](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/2) | closed | 2 | Outside selected scope or third-party dependency: Use GitHub Releases and artifact checksums. |
| [#3](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/3) | closed | 2 | Outside selected scope or third-party dependency: No legacy chest sound animation; CrazyCrate integration not tested. |
| [#4](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/4) | open | 12 | Core listed public chests, member visibility/management, chest list and automatic sorting implemented; actual native public/member/access and alphabetical browse plus existing sorting regressions. Broader linked-container compatibility remains open. |
| [#5](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/5) | closed | 2 | Partially addressed or requiring dedicated test / feature: Explicit authorization of machine ports; WorldGuard BUILD checks separate use permission from configuration, actual use-only hopper refusal tested; other plugins/region-change paths remain. |
| [#6](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/6) | closed | 5 | Implemented; actual private/shared storage page, explicit owner/name lookup, direct membership revocation and owner-only public/private GUI controls tested with two real native-protocol clients. |
| [#7](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/7) | closed | 4 | Implemented in new architecture; live regression pending: World UUID per node; global groups. |
| [#8](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/8) | closed | 17 | Implemented in new architecture; live regression pending: Native push amount observed; pull currently one per interval. |
| [#10](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/10) | closed | 16 | Implemented in new architecture; live regression pending: Bounded per-tick queue and asynchronous file writes. |
| [#11](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/11) | open | 8 | Implemented in new architecture; live regression pending: Ephemeral ItemDisplay instead of armor stands. |
| [#12](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/12) | closed | 2 | Implemented in new architecture; live regression pending: Budgeted display refresh; stress test pending. |
| [#13](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/13) | closed | 3 | Implemented in new architecture; live regression pending: World UUID rather than cross-world distance. |
| [#14](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/14) | closed | 1 | Alpha.25 actual native filter editor saves matching exact allow and deny rules; deny wins in real hopper routing and all denied items remain in source. Native filter conveyor also verified in Alpha.22. |
| [#15](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/15) | closed | 2 | Outside selected scope or third-party dependency: Legacy 1.16 target not supported. |
| [#16](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/16) | closed | 2 | Implemented in new architecture; live regression pending: PrepareHopperTransferEvent skips rejected slots. |
| [#17](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/17) | open | 1 | Partially addressed or requiring dedicated test / feature: Startup-configured disabled legacy aliases, including /ac; canonical commands remain, other plugins’ mappings untouched. |
| [#18](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/18) | open | 1 | Alpha.17 actual independent chestlink, AutoCraft and display toggles; virtual state/recipes retained, no physical fallback. Exhaustive combinations unqualified. |
| [#19](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/19) | open | 1 | Alpha.21 actual native menu verifies __sort, _fur_input and i_cobblestone order; deterministic case-insensitive name ordering, owner/ID tie-breaks and foreign-owner labels. |
| [#20](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/20) | closed | 4 | Alpha.20 verified built-in Paper dried-kelp block recipe through actual scheduled linked AutoCraft: eight ingredients insufficient; full output prevents consuming nine; open output consumes exactly nine and produces one block. |
| [#21](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/21) | closed | 7 | Alpha.21 real native hopper input conserves all twelve oak signs in virtual linked storage, none in raw physical or unauthorized output; exact clean restart retains them. Other stacking plugins and historical reproduction remain unqualified. |
| [#23](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/23) | open | 2 | Native alternative: alpha.4 storage/hopper cart payload stations and alpha.15 whole ordinary empty rideable cart collection/dispensing. Direct CraftBook physical inventory integration remains unqualified; #23 not claimed fully fixed. |
| [#24](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/24) | open | 1 | Implemented with stable selected-network IDs and owner-wide compatibility. Alpha.20 actual two-native-client GUI invitation acceptance, selected chest/craft access, unrelated network denial, scope switching and revocation; independent direct grants survive. No change to upstream repository. |
| [#25](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/25) | closed | 0 | Actual alpha.18 native entity/block explosion and regular/sticky piston protection; ordinary unlinked controls and exact retained virtual stock verified. |
| [#27](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/27) | closed | 2 | Partially addressed or requiring dedicated test / feature: Conservation regressions available; original exploit not reproduced. |
| [#28](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/28) | open | 2 | Alpha.21 actual player numeric AutoCraft limit override and refusal beyond configured/granted limit; no new legacy permission namespace. |
| [#29](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/29) | closed | 1 | Implemented in alpha.3: material result blacklist checked both on recipe save and on actual craft before consuming input. |
| [#30](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/30) | open | 3 | Implemented in alpha.5: per-crafter 1–64 minimum result items with all-or-none batch planning, bounded work and output capacity/port revalidation. |
| [#31](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/31) | closed | 1 | Implemented in new architecture; live regression pending: PrepareHopperTransferEvent and slot-by-slot transfer. |
| [#32](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/32) | open | 1 | Implemented in alpha.3: optional maximum pairwise link distance enforced on new and Silk Touch-relinked nodes in the same world; prior links remain intact. Alpha.18 actual tagged placement outside distance remains ordinary, with virtual stock and link count unchanged. |
| [#33](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/33) | closed | 2 | Alpha.22 actual built-in cake/milk-bucket recipe returns three buckets to input by default, or sends all to output using per-crafter remainders setting. Whole recipe rejected if output lacks bucket capacity or filter forbids remainder; both policies and exact items survived clean restart. |
| [#34](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/34) | closed | 2 | Implemented in new architecture; live regression pending: Registered shaped and shapeless recipes plus optional ingredient variants, registered key and fixed result tested on real Paper. |
| [#35](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/35) | closed | 1 | Independent command-based named party creation avoids the old anvil input dependency. Alpha.20 owner/member detail and paginated invitation/member/scope/network controls verified with actual native clients; no recreated anvil text-entry GUI. |
| [#36](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/36) | closed | 2 | Alpha.18 real connected players: unrelated break veto, WorldGuard owner break and tagged placement denied, actual authorized Silk Touch break/relink succeeds with exact retained stock. Other plugins unqualified. |
| [#37](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/37) | closed | 1 | Implemented in new architecture; live regression pending: Right-click registration in protected environments; integration pending. |
| [#38](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/38) | closed | 2 | Implemented in alpha.19: dedicated empty-hand sneak-right-click or remote owner management, paged direct member grants/revokes, public/private and preserved pages/recipe paths. Actual two-native-client/WorldGuard regression and offline/stale/permission tests passed; not the complete legacy GUI. |
| [#39](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/39) | open | 5 | Implemented in new architecture; live regression pending: Loaded-block checks and bounded exceptions. |
| [#40](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/40) | closed | 4 | Alpha.25 actual native editor mode cycling saves exact and log-family rules; spruce and oak pass the same log-family allow, denied iron remains. Exhaustive material families remain pending. |
| [#41](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/41) | open | 3 | Outside selected scope or third-party dependency: CraftBook/HopperSorter interoperability needs explicit APIs and testing. |
| [#42](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/42) | open | 0 | Direct linked input/fuel/output roles for real furnace, blast furnace and smoker; explicit command/right-click configuration, native cooking, same-owner grants, blocked transfer checks. Native two-client WorldGuard use-only furnace refused automation grants while permitting normal opening, foreign player cannot clear owner grants, automated gold extraction retains recipe-use counts, manual fourth gold result awards accumulated four XP exactly once. Optional wall-sign setup now verified with two native clients: three role grants, exact final text, adjacency, ownership, WorldGuard refusal, cancellation/rewrite/removal/teleport, normal smelting, command revocation and exact accumulated gold XP after clean restart. Other recipes and protection combinations remain unqualified. |
| [#43](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/43) | closed | 2 | Implemented in new architecture; live regression pending: Non-persistent displays with unload/deletion cleanup. |
| [#45](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/45) | closed | 1 | Alpha.22 full-output early refusal before expensive detached recipe/source planning. Paired 2,400-tick real Paper six-crafter saturated two-page output profile: total server-thread allocation 238,677,616 B on exact Alpha.21 vs 96,031,864 B on Alpha.22 (~59.8% less); exact stock retained and all crafters resumed once when capacity returned. Post-GC heap measured; exact Alpha.25 one-hour hosted 72,000-tick six-crafter test completed with all stocks and resumes exact, ~1.1% retained whole-server heap increase. Neither scenario rules out historical six-hour growth. |
| [#46](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/46) | open | 0 | Alpha.21 fixes reproduced menu bypass of remote-open permission, rechecks deferred view/menu/remote rights and closes previously remote views after revocation. Alpha.36 adds opt-in legacy deny-only mapping without granting old permissions or bypass. Nonnegative link-distance config restricts new links to same world; exhaustive permissions remain unqualified. |
| [#47](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/47) | closed | 1 | Implemented in new architecture; live regression pending: Bounded automator and explicit cancellation. |
| [#48](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/48) | open | 1 | Partially addressed or requiring dedicated test / feature: Owner-managed reusable material groups, one named binding per hopper alongside ghost/frame rules; invalid references fail closed. Dedicated live filtering QA added. |
| [#49](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/49) | closed | 3 | Outside selected scope or third-party dependency: Legacy Paper 1.16 not supported. |
| [#50](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/50) | open | 2 | Implemented in new architecture; live regression pending: Registered shaped/shapeless recipe support and optional ingredient choices; CraftBook not tested. |
| [#51](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/51) | open | 2 | Implemented in new architecture; live regression pending: Transactional crafting with full-output refusal; Wolfy not tested. |
| [#52](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/52) | closed | 3 | Outside selected scope or third-party dependency: Old version-specific NMS no longer used. |
| [#53](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/53) | closed | 1 | Outside selected scope or third-party dependency: Paper 1.17 not targeted. |
| [#54](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/54) | closed | 4 | Alpha.17 actual non-persistent owned item displays, update in place and immediate removal on relevant feature disable. |
| [#55](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/55) | open | 4 | Alpha.17 fixes reproduced duplicate displays on actual chunk reload: wait for loaded entities and reconcile exact namespaced ownership tags; foreign display preserved. |
| [#56](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/56) | open | 4 | Alpha.17 actual native fallback after canceled event; fix reproduced queued-transfer mutation after persistence quarantine, recheck settings generation/readiness and exact physical node. |
| [#58](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/58) | closed | 0 | Implemented in new architecture; live regression pending: No dependency on legacy AnvilGUI; current trust command. |
| [#59](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/59) | closed | 1 | Implemented in new architecture; live regression pending: Bounded processing and validation. |
| [#61](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/61) | open | 9 | Partial mitigation: actual dirty restart quarantine, sticky writer failure, local console inspection and optional login containment; exact Alpha.30 extended native crash matrix reproduced both independent save orders in both transfer directions (selected 16 diamonds persist as 32 or 0 on divergent writes; 16 when neither or both saved). New read-only offline material audit checks known selected snapshot copies and fingerprints without modifying them. Alpha.31 adds an atomic storage marker schema, pending-intent quarantine and an immutable bounded Linux journal envelope; actual Paper fixture and independent read-only audit validate envelope and preservation, not participant consistency. Alpha.32 adds an opt-in narrow controlled stack transfer with exact independent file verification and bounded completion evidence; ordinary native GUI/world/automation transfers remain outside the protocol. Alpha.33 binds actual player path, before-file and previous receipt hashes, with console-only exact typed read-only BEFORE/AFTER/UNKNOWN classification. Alpha.34 adds read-only exact entire-before-catalog reconstruction and detached alignment preview. Alpha.35 adds default-off explicit narrow controlled resolution staging/resume, with exact bound durable phase checks, immutable outer envelope, distinct completion witness and no player-file write or automatic unlock. Orphaned resolution evidence forces quarantine. No automatic replay. Full automatic reconciliation and whole-world conservation remain mandatory unmet release gates. |
| [#64](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/64) | closed | 8 | Implemented in new architecture; live regression pending: Stale node cleanup and no virtual item deletion. |
| [#66](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/66) | open | 1 | Implemented in new architecture; live regression pending: Target and group validation. |
| [#68](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/68) | open | 2 | Implemented in new architecture; live regression pending: Explicit routing after vanilla cancellation. |
| [#69](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/69) | open | 0 | Implemented in new architecture; live regression pending: Per-node backoff on automation exceptions. |
| [#70](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/70) | closed | 0 | Implemented in new architecture; live regression pending: Reload without resetting state; configurable tick budget. |
| [#71](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/71) | open | 0 | Alpha.25 actual user ghost editor stores exact custom-metadata sample; real native hopper accepts corresponding named item while rejecting same material with different metadata; stale concurrent editor protection. Independent implementation. |
| [#72](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/72) | open | 0 | Partially addressed or requiring dedicated test / feature: Third-party mob item integration unverified. |
| [#73](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/73) | open | 1 | Implemented in new architecture; live regression pending: Modern API; errors logged and backed off. |
| [#74](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/74) | open | 0 | Implemented in new architecture; live regression pending: Loaded coordinates, no legacy NMS node lookup. |
| [#77](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/77) | closed | 4 | Implemented in new architecture; live regression pending: Paper recipe result API; actual crafting regression planned. |
| [#78](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/78) | closed | 0 | Implemented in new architecture; live regression pending: Hopper filters independently toggleable. |
| [#79](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/79) | closed | 2 | Alpha.17 actual reload preserves byte-identical saved state, closes stale ghost editors and invalidates pending/queued configuration actions. |
| [#80](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/80) | closed | 0 | Alpha.21 actual native client proves configured AutoCraft cap, numeric override and beyond-cap refusal, independent of chest limits. |
| [#81](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/81) | open | 2 | Independent implementation: Trust command and group member access; Alpha.36 has bounded bulk trust/direct member operations and one-time add-to-all/remove-from-all for existing owned groups only. No anvil dependency. |
| [#84](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/84) | open | 0 | Alpha.23 experimental opt-in explicit preformed reciprocal ordinary/trapped double-chest registration; both halves share a group. Alpha.27 adds experimental explicit same-group paired v2 import, loaded, empty reciprocal halves and topology-bound preview; actual native-player build/preview ownership and restart tests. Automatic merging with already linked blocks, paired machine roles, inferred missing halves and unqualified historical formats remain unsupported. |
| [#85](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/85) | open | 0 | Outside selected scope or third-party dependency: Paper 1.19 not targeted. |
| [#87](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/87) | closed | 1 | Outside selected scope or third-party dependency: Obsolete CraftBukkit version binding removed by independent Paper implementation. |
| [#88](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/88) | open | 0 | Same-owner one-way direct virtual overflow only from a completely full source. Released Alpha.29 real native player test reproduced missing transfer veto notification (64 diamonds moved despite veto fixture); Alpha.30 adds cancellable exact virtual-page event and stale-plan validation, with two native clients, owner/share/foreign/cycle rules, callback veto/mutations/reload/resize/revoke, no physical staging, stable rename and exact clean restart stock. Individual third-party integrations and cross-file crash recovery remain unqualified. |
| [#89](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/89) | open | 0 | Partially addressed or requiring dedicated test / feature: Per-network 1–8 paginated 54-slot inventories, safe resize and native/direct machine integration; per-network bounded 1–64 hopper amount, exclusive direct boosted routing, native behavior at 1, transfer event revalidation. |
| [#90](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/90) | open | 1 | Partially addressed: live supported material-tag catalog and exact membership command share matcher tags; Alpha.25 actual log-family GUI and native routing verify spruce/oak. All tag combinations not individually regression-tested. |
| [#91](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/91) | open | 0 | Implemented in alpha.5: multiword open, member, sort, public, remove and unambiguous/quoted or arrow rename; MockBukkit command dispatch tested, actual live client GUI still pending. |
| [#92](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/92) | open | 0 | Outside selected scope or third-party dependency: Single-player mod is out of Paper plugin scope. |
| [#93](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/93) | open | 2 | Implemented in new architecture; live regression pending: Reject empty craft result; invalid recipe safe refusal. |
| [#94](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/94) | open | 0 | Implemented in new architecture; live regression pending: Fail closed on corrupt state and modern API. |
| [#95](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/95) | open | 0 | Alpha.22 actual three-hopper horizontal conveyor with filtered hoppers underneath; accepted iron routed to linked virtual storage with every ore conserved, all sixteen rejected stone reach terminal instead of disappearing, no raw staging. |
| [#96](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/96) | open | 2 | Implemented in new architecture; live regression pending: Paper 26.3 supported; old 1.21.1 not targeted. |
| [#97](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/97) | open | 0 | Outside selected scope or third-party dependency: No promise of 1.21.1 compatibility. |
| [#98](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/98) | open | 0 | Outside selected scope or third-party dependency: No promise of 1.21.3 compatibility. |
| [#99](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/99) | open | 0 | Implemented in new architecture; live regression pending: No NMS dependency. |
| [#100](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/100) | open | 0 | Alpha.19 actual two-client public/private management regression: direct member revocation retains public access while public; making private closes now-unrelated client. Independent direct and public grants verified. |
| [#102](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/102) | open | 0 | Alpha.21 actual two-client numeric chestlink override: maximum granted nonnegative value, denied higher node ignored, independent player counts and additional existing-network node allowed. |
| [#103](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/103) | open | 0 | Implemented in alpha.3: single linked copper chests and explicit owner-authorized native golem pickup and deposit, without using physical staging. Real Paper single-golem transfer and item conservation verified in alpha.3; alpha.4 adds loaded chunk-border/shared-source coverage; alpha.16 fixes reproduced non-player death item loss using native preserved equipment and tests actual unload, clean restart, source identity and native delivery/death conservation. Arbitrary protection-plugin interactions and whole-world crash atomicity remain unqualified. |
| [#151](https://github.com/ChestsPlusPlus/ChestsPlusPlus/issues/151) | open | 0 | Outside selected scope or third-party dependency: Dependency Dashboard is upstream maintenance, not a feature issue. |

## Pull-request inventory
Alpha.24 independently tests the sign protection concern represented by PR #129: a real late veto or changed text was reproduced on Alpha.23, then next-tick registration was hardened against cancellation, stale text/attachment and current rights/range. Named tag use is also tested in real Paper. PR descriptions and titles are reference material; no upstream implementation was imported. Changes affecting persistence, item transfers, access control, lifecycle, migration and build are design risk inputs. Each targeted behavior still needs an independent regression test. The complete PR inventory is listed below.

| Ref | State | Subject | Conversation comments |
|---|---|---|---:|
| [#22](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/22) | closed | Custom tags | 0 |
| [#44](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/44) | closed | Hopper Event | 1 |
| [#57](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/57) | closed | Fix null console spam | 0 |
| [#60](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/60) | closed | Bugfix for autocrafters | 0 |
| [#75](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/75) | closed | 1.18.2 support | 0 |
| [#76](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/76) | closed | Possible fix for saving issues | 0 |
| [#82](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/82) | closed | Ability to disable/enable AutoCrafters, ChestLinks and HopperFilters | 0 |
| [#83](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/83) | closed | 1.19 support | 3 |
| [#86](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/86) | closed | Rearrange linked chest-to-hopper logic | 1 |
| [#101](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/101) | closed | Reload command | 1 |
| [#104](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/104) | closed | Reset a save key's failure count when it is given up on | 0 |
| [#105](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/105) | closed | Keep AutoCraft recipe key when it fails to resolve at load, and retry after server load | 0 |
| [#106](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/106) | closed | Clone a hopper-touched ChestLink's slots once per snapshot | 0 |
| [#107](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/107) | closed | Preserve deleted group IDs across restarts | 0 |
| [#108](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/108) | closed | Reject member changes after a group is deleted | 0 |
| [#109](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/109) | closed | Link placed items after protection plugins finish | 0 |
| [#110](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/110) | closed | Validate stale nodes in already-loaded chunks | 0 |
| [#111](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/111) | closed | Remove the global hopper cooldown map | 0 |
| [#112](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/112) | closed | Reuse owner names across group search and rendering | 0 |
| [#113](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/113) | closed | Hide and deactivate filters while the feature is disabled | 0 |
| [#114](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/114) | closed | Fix copper golem E2E stalls at chunk boundaries | 0 |
| [#115](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/115) | closed | Refuse adding an existing member or removing a non-member | 0 |
| [#116](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/116) | closed | Make disabled ChestLink and AutoCraft features fully inactive | 0 |
| [#117](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/117) | closed | Refund link signs with configurable consumption | 0 |
| [#118](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/118) | closed | Keep AutoCraft batches running on errors and let protection plugins decide clicks first | 0 |
| [#119](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/119) | closed | Load config.yml with ConfigLib so new keys reach existing files | 0 |
| [#120](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/120) | closed | Check Modrinth for updates and publish releases there | 0 |
| [#121](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/121) | closed | Claim node and hopper clicks at MONITOR so every protection plugin decides first | 0 |
| [#122](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/122) | closed | Close open ChestLinks when a viewer loses access | 0 |
| [#123](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/123) | closed | Close ChestsPlusPlus inventories before disabling the plugin | 0 |
| [#124](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/124) | closed | Save the v2 import and its completion marker as one unit | 0 |
| [#125](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/125) | closed | Ask AutoCraft's checks about products, and plan crafts by matching | 0 |
| [#126](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/126) | closed | Close views of a block's own inventory when it is linked | 0 |
| [#127](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/127) | closed | Never back a failed crafter off for less than its interval | 0 |
| [#128](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/128) | closed | Rebuild a v2 key-only recipe matrix once its recipe registers | 0 |
| [#129](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/129) | closed | Link from a sign only after protection plugins allow the edit | 0 |
| [#130](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/130) | closed | Remove a v2 hopper's filter frames only after its filters are saved | 0 |
| [#131](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/131) | closed | Keep AutoCraft wakeups linear with insertion-ordered sets | 0 |
| [#132](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/132) | closed | Wake waiting AutoCrafters after moves no event reports | 0 |
| [#133](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/133) | closed | Hand linked-chest items only to the golem that chose the chest | 0 |
| [#134](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/134) | closed | Recheck edit rights and hopper identity before each filter editor save | 0 |
| [#135](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/135) | closed | Save a recovered v2 location's node and pending-row removal together | 0 |
| [#136](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/136) | closed | Simplify persistence stores and separate batch processing | 0 |
| [#137](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/137) | closed | Reduce allocations when choosing the ChestLink display item | 0 |
| [#138](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/138) | closed | Skip disabled display refreshes and hidden label rendering | 0 |
| [#139](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/139) | closed | Discard a golem target when its access is revoked | 0 |
| [#140](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/140) | closed | Verify v2 recovery commits after repeated write failures | 0 |
| [#141](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/141) | closed | Cover filter editor access revoked by settings changes | 0 |
| [#142](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/142) | open | Respect machine extraction rules during filter stall avoidance | 0 |
| [#143](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/143) | closed | Avoid duplicate CI runs for pull requests | 0 |
| [#144](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/144) | closed | Prepare, tag and draft v3 releases from a release PR | 0 |
| [#145](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/145) | closed | Call v3 Release from the tag workflow instead of dispatching it | 0 |
| [#146](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/146) | closed | Add v3 Prepare release to the default branch | 0 |
| [#147](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/147) | closed | Release v3.0.0-alpha.1 | 0 |
| [#148](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/148) | closed | Bump org.apache.commons:commons-lang3 from 3.17.0 to 3.18.0 in /ChestsPlusPlus_Main | 1 |
| [#149](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/149) | closed | Extract small shared helpers (v3 cleanup step 2) | 0 |
| [#150](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/150) | closed | Add Error Prone, NullAway, ArchUnit, JaCoCo and Renovate to v3 | 0 |
| [#152](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/152) | closed | Drop Gradle lockfile maintenance from Renovate | 0 |
| [#153](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/153) | closed | Update build and test tooling | 0 |
| [#154](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/154) | closed | Update Gradle to v9.8.1 | 0 |
| [#155](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/155) | closed | Update Paper and MockBukkit | 0 |
| [#156](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/156) | closed | Update E2E npm packages (major) | 0 |
| [#157](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/157) | closed | Lock file maintenance | 0 |
| [#158](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/158) | closed | Resolve plugin dependencies from Maven Central before the plugin portal | 0 |
| [#159](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/159) | closed | Compile E2E tests with NodeNext resolution so TypeScript 7 accepts the config | 0 |
| [#160](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/160) | closed | Speed up PR CI | 0 |
| [#161](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/161) | closed | Keep E2E caches across updates, stop bot kicks, share waits | 0 |
| [#162](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/162) | closed | Run the E2E suite at 1000 ticks a second | 0 |
| [#163](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/163) | closed | Typed group-type handlers (v3 cleanup step 3) | 0 |
| [#164](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/164) | closed | Refusals as values (v3 cleanup step 4) | 0 |
| [#165](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/165) | closed | Stabilize high-tick-rate E2E fixture setup | 1 |
| [#166](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/166) | closed | Per-type messages and permissions (v3 cleanup step 5) | 1 |
| [#167](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/167) | closed | One group-changed signal | 1 |
| [#168](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/168) | closed | Don't hold Renovate's npm lockfile maintenance on release age | 1 |
| [#169](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/169) | closed | Update dependency io.papermc.paper:paper-api to v26.3.build.181-stable | 0 |
| [#170](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/170) | closed | Composition root (v3 cleanup step 7) | 1 |
| [#171](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/171) | closed | Split the large classes (v3 cleanup step 8) | 1 |
| [#172](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/172) | closed | Tests (v3 cleanup step 9) | 1 |
| [#173](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/173) | closed | Read v2 locations saved with world_key | 2 |
| [#174](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/174) | open | Build the v2 upgrade test bed on Paper 26.3 too | 2 |
| [#175](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/175) | closed | Release v3.0.0-alpha.2 | 0 |
| [#176](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/176) | closed | Release v3.0.0-alpha.3 | 0 |
| [#177](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/177) | closed | Accept the sign's group name in brackets, as v2 required | 1 |
| [#178](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/178) | open | Release v3.0.0-alpha.4 | 0 |
| [#179](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/179) | closed | Update Paper and MockBukkit | 1 |
| [#180](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/180) | closed | Update build and test tooling | 1 |
| [#181](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/181) | closed | Update Gradle to v9.9.4 | 0 |
| [#182](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/182) | closed | Update dependency @types/node to v26 | 0 |
| [#183](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/183) | closed | Update E2E npm packages | 1 |
| [#184](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/184) | closed | Lock file maintenance | 0 |
| [#185](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/185) | closed | Update dependency org.jdbi:jdbi3-core to v3.56.0 | 0 |
| [#186](https://github.com/ChestsPlusPlus/ChestsPlusPlus/pull/186) | open | Use Paper’s PrepareHopperTransferEvent to skip rejected hopper slots | 1 |
