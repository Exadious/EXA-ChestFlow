# Feature and release gate checklist

Reference behavior: ChestsPlusPlus default and v3 branches, README and wiki; no upstream license found. Source is independently written.

| Function | Implementation state |
|---|---|
| Shared 54–432-slot paginated group and multiple physical nodes | Implemented; configurable page count and safe resize, machine routing across pages, Paper QA covers cross-world nodes and restart |
| Experimental physical double chests | Explicit preformed empty ordinary/trapped reciprocal pairs opt-in; same group, per-half build checks, native authorized player/hopper routes, paired unlink, single survivor and downgrade cautions; automatic merge, paired machine roles and historical migration remain unsupported |
| Remote open, listing, owner and member access, public access | Implemented; actual native two-client page commands, owner management (local sneak interaction, remote command, direct membership and public toggles), stale selection and revocation tests; broader GUI paths remain |
| Create via commands, signs, named tags | Implemented; actual guarded command, native wall-sign and named-tag linking, final text and late plugin cancellation defense, WorldGuard BUILD refusal and exact survival/creative tag consumption checked |
| Unlink/deletion, rename, sorting | Implemented with safety changes; deletion requires empty contents |
| Owner-wide trust, named parties, invite/accept | Implemented; per-network selected scope, paginated owner/member/invitation GUI and actual native two-client acceptance, selective access, revocation and independent grant tests; creation/deletion remain command-based |
| Group browsing, pagination and search parameter | Implemented; native alphabetical menu and owner label, remote/menu permission isolation and revoked remote-view closure tested; exhaustive search and pagination cases pending |
| Recipe editor, shaped/shapeless automation, remainders | Implemented; atomic per-group minimum-output batches, bounded scheduler work, exact or registered ingredient choices; input-first or direct-output remainder policy with native cake/bucket, capacity/filter and restart tests |
| Hopper input/output, explicit authorized ports | Implemented with Paper search event, page selection, bounded per-network boosted mode and safe fallback; see QA report |
| Filters exact/type, allow/deny and frame/filter editor | Implemented; named material groups, supported tag catalog and fail-closed stable bindings also implemented; actual native filter conveyor conserves accepted/rejected items; all family combinations and live editor/protection UI remain unqualified |
| Overflow routing | Same-owner acyclic one-way links, full source and loaded nodes, bounded direct virtual transfer; live external plugin/load qualification pending |
| Display and Silk Touch relinking | Owned nonpersistent displays and actual unload/reload deduplication, foreign display protection; actual connected-player Silk Touch break, tag pickup, owner relink, unauthorized/protection/distance-denied placement and potential double-chest refusal tested |
| Legacy command alias conflicts | Startup-only selective disabled aliases, canonical commands retained; no modification of other plugins’ command mapping |
| Per-player limits, toggles, language | Core settings and bilingual documentation; actual independent chestlink/AutoCraft/display reload, stale editor and pending-link invalidation; exhaustive combinations and translation still pending |
| World protection | Respect cancellation; optional WorldGuard BUILD check for physical configuration, use-only region refusal; tested with WorldGuard 7.0.22 + WorldEdit 7.4.6; other integrations and region-change effects remain unqualified |
| v2 migration | Conservative schema, same-sender SHA-bound preview, exact semantic snapshot round-trip and byte-for-byte backup; named owner-wide parties and complex synthetic actual Paper migration + restart tested; historical backup corpus and old config mapping still pending |
| Copper golem integration | Implemented for explicitly authorized linked single copper and wooden chests; native single-golem transfer, permissions and conservation tested; loaded chunk-border and multi-golem regressions; real death-before-pickup, chunk unload, exact restart/legacy carrier repair and non-player death drop conservation verified; broader protection-plugin and environmental-hazard cases remain unqualified |
| Direct furnace automation | Same-owner explicitly granted adjacent input, fuel and output roles; native furnace/blast/smoker cooking and direct results/bucket extraction; XP and protection compatibility pending |
| Minecart integration | Native stopped storage/hopper minecart stations implemented; one-way grants, veto and conservation; native whole-cart depots for plain empty rideable carts and redstone dispense; direct CraftBook integration and moving storage/hopper-cart paths remain unqualified |
| Configurable chest link distance and craft result blacklist | Implemented; existing links are not retroactively altered, prohibited outputs refuse crafting before input changes |
| Dynamic recipe choices, custom plugin-specific recipes | Optional registered shaped/shapeless item choices implemented with persistent key/result; special/predicate choices and arbitrary dynamic outcomes not qualified |
| Multiword group management | Implemented; unambiguous or quoted/arrow rename, member/public/sort/remove/open and craft-batch commands tested with MockBukkit command dispatch |
| Bulk member commands, legacy permission compatibility, every GUI path | Not complete; direct owner membership GUI and pagination now verified |
| Data integrity during concurrent clicks and automation | Ordered synchronous structural checkpoint, periodic async snapshots, sticky writer failure quarantine; same-server-thread planning and bounded scheduler; two real native protocol-777 clients shared second page, actual shift-click transfer and simultaneous extraction; broader graphical and mixed-client load tests pending |
| Shutdown and restart | Real Paper QA; acknowledged structural snapshot before SIGKILL and live write-failure quarantine, exact prior state retained |
| Forced interruption / whole-world item conservation | Dirty-run marker, exclusive process lock and quarantine implemented; whole-world conservation remains a mandatory unmet gate |
| Scale and memory benchmarks | Transfer micro-benchmark, isolated 128-network/256-hopper throughput and tail-latency sample; paired 2,400-tick real Paper saturated six-crafter server-thread allocation profile with early full-output skip, exact stock and resume verified; long-duration mixed-player production memory/load qualification remains pending |
| Security / dependency checks | No runtime extra plugin dependencies; automated checks configured; review not a complete security audit |
| All old Minecraft versions | Not yet qualified |
| Stable release | **Not approved** until missing capabilities, meaningful regressions, multiple-client tests, full migration fixtures and crash recovery are addressed |
