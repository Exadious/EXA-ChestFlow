<div align="center">
<img src="docs/brand/exadious.png" width="136" alt="Exadious">
<h1>EXA-ChestFlow</h1>
<hr>
<p>Persistent storage and automation for Minecraft Paper servers.</p>

![Latest pre-release](https://img.shields.io/github/v/release/Exadious/EXA-ChestFlow?include_prereleases&style=for-the-badge&color=E8212B&labelColor=1B191A)
![Paper 26.3](https://img.shields.io/badge/Paper-26.3-1B191A?style=for-the-badge&labelColor=B81721)
![Java 25](https://img.shields.io/badge/Java-25-E8212B?style=for-the-badge&labelColor=1B191A)

[Downloads](https://github.com/Exadious/EXA-ChestFlow/releases) · [Test report](TEST_REPORT.md) · [Issue analysis](ISSUE_ANALYSIS.md)

[English](README.md) · [Deutsch](README_DE.md)
</div>

> **Pre-release / alpha.** Intended for isolated testing, not production worlds. Full compatibility and crash-consistency testing remain release gates. Back up your world and plugin data before testing.

## About the project

EXA-ChestFlow lets Minecraft server operators organize a distributed storage room or farm as one logical inventory network, accessed locally or remotely. For example, several input stations can share an inventory and feed a crafting system while only authorized hoppers may move its contents.

## Features

<p align="left"><img src="docs/features/en/storage.svg" width="367" alt="Shared storage: Linked chests share one virtual inventory.">&nbsp;&nbsp; <img src="docs/features/en/crafting.svg" width="367" alt="Automatic crafting: Ghost recipes and safe item transactions."></p>

<p align="left"><img src="docs/features/en/filters.svg" width="367" alt="Hopper routing: Native routing and exclusive port grants.">&nbsp;&nbsp; <img src="docs/features/en/sharing.svg" width="367" alt="Access and parties: Owner, member, public and invitation access."></p>

<p align="left"><img src="docs/features/en/controls.svg" width="367" alt="Flexible controls: Search, sorting, limits and displays.">&nbsp;&nbsp; <img src="docs/features/en/migration.svg" width="367" alt="Storage migration: Dry-run and verified legacy data backup."></p>

- Persistent 54–432-slot virtual inventories shared by single chests and barrels, even across worlds.
- Linked crafting tables that share a ghost recipe and automate registered shaped/shapeless recipes.
- Owner, member, public and trust access; named parties with invitation acceptance.
- Original-style commands and aliases, signs, named tags, Silk Touch relinking, item displays, paginated/filterable group menus.
- Copper golems can extract from an explicitly authorized linked copper chest and sort into another authorized linked wooden chest; no inventory staging.
- Native storage and hopper minecart load/unload stations with one-way per-node grants, stopped carts and transfer vetoes.
- Whole-cart depots for ordinary empty rideable minecarts: collect arrivals into virtual storage and dispense on a fresh redstone edge.
- Optional maximum distance between linked nodes and an AutoCraft result blacklist.
- Hopper acceptance/rejection rules (exact item or material family), legacy frame rotation rules, a ghost-item editor and explicit owner-authorized automation ports.
- Paper-native hopper inventory routing, configurable feature flags, numeric per-player group limits and bounded scheduling.
- Conservative, opt-in v2 storage import with dry-run, SHA-256 source copy, and a one-time completion marker. Original data is never rewritten.

## Requirements

Paper **26.3** (build 278 tested), Java **25** LTS. No NMS or additional runtime plugin required. Other server versions and platforms have not been qualified. Paper 26.4.1 was beta when this version was built.

## Installation

1. Stop the test server and back up worlds and plugin configuration.
2. Place only the release **EXA-ChestFlow** JAR in `plugins/` (not the QA harness).
3. Start Paper and inspect the server log for the plugin initialization message.
4. Configure `plugins/EXA-ChestFlow/config.yml` and use `/chestflow reload` when needed.
5. Before any conversion, stop the old plugin. Do not run competing linked-storage plugins on the same blocks.

## Quick start

Create an empty single chest or barrel, look at it and run `/cl add "Iron Ore"`. Repeat on another empty container to share the same inventory. Normal right-click opens it; `/cl open "Iron Ore"` works remotely with permission.

Use a named tag while sneaking, or attach a wall sign with `[ChestLink]` / group name on lines 1 and 2 (`[AutoCraft]` for crafting tables). The actual sign edit must remain allowed, with the same final text, loaded attachment and build access at both blocks; a canceled, rewritten, removed or out-of-range sign does not create a network. An ordinary survival name tag is consumed only after a successful link when `consume-name-tags: true`; creative players and failed links retain the tag. A protected server may require a right-click instead of a command-only link.

**Copper golems (Paper 26.3):** link an empty single copper chest (waxed and oxidized variants supported) using `/cl add "Iron Ore"`. Link a wooden chest to the same network for player access, and look at the copper node and run `/cl golem "Iron Ore"` to allow extraction by nearby golems. For linked wooden destinations use the same command with the destination network name. Only empty networks or those containing a matching item with room for the entire held stack are accepted. A golem will not return its extracted stack to the same network. Authorize only chests you intend **all nearby golems** to access; run the command again to revoke. The physical node remains empty; Paper's real container opening identifies the golem and transfer target. Vanilla sorting handles unlinked chests. Disable integration via `features.copper-golems: false`. Protection plugins can refuse initial target selection; full coexistence testing remains pending.

**Physical links and Silk Touch:** an authorized owner may reclaim and place a Silk Touch-tagged storage block to reconnect the same virtual group, subject to current build permission and distance limit. Other players cannot link the private group by placing its tagged block. Ordinary chests may stand beside a linked barrel or crafting table; potentially merging linked chests remain forbidden, and an adjacent linked chunk must already be loaded rather than being force-loaded. Actual entity/block explosions and piston push/pull cannot destroy or move known linked nodes in the tested native engine paths. Use a protected, backed-up test server; other plugins that bypass normal events are not qualified.

**Experimental physical double chests:** Set `features.double-chests: true` in the configuration and reload. Build an ordinary or trapped double chest before linking; both reciprocal halves must be loaded, empty, unlocked, without loot tables and unlinked. Both halves must permit building and meet the link distance limit. Right-click either half when registering the network; both are attached atomically to the same virtual group, not a second inventory page. Normal player and explicitly authorized hopper access works through either half. Unlinking targets both loaded halves while retaining the virtual group; breaking one authorized half leaves the remaining single node. Linking by placing a second chest next to an already linked chest is still forbidden. Paired nodes are not golem, minecart, whole-cart depot or furnace stations. Disabling the feature blocks physical paired access; authorized remote recovery and explicit safe unlink remain available. Back up the entire state and unlink all paired nodes before downgrading. Legacy import is also experimental: both actual reciprocal halves must be explicitly listed in the same legacy group; no missing half is inferred.

**Runtime settings and displays:** `/chestflow reload` applies supported configuration changes without replacing saved networks. Pending configuration clicks and ghost editors are discarded on reload; affected virtual inventory views close. Deferred automation rechecks the settings generation and persistence state. Linked raw inventories that unexpectedly contain items or are locked refuse native hopper routing until safe again. Owned item displays are ephemeral and tagged to the exact node; duplicate cleanup does not remove other plugins' or players' displays. Use a clean server restart when upgrading older alphas, since untagged old decorations cannot safely be distinguished from foreign displays.

**Copper Golem item preservation:** virtual pickups use Paper's native preserved equipment drop behavior. Tagged carriers from earlier alphas are repaired when loaded. No extra manual death drops are produced. In Alpha 15 and older a reproduced non-player death could lose carried virtual items; upgrade before using golem automation. Dropped items remain subject to ordinary world hazards and third-party changes; whole-world crash atomicity is not guaranteed.

**Minecart stations (vanilla Paper):** place a flat rail directly beside an empty linked single chest or barrel, at the same height. Look at the linked node and run `/cl cart load "Iron Ore"` to load a stopped chest/hopper minecart from the virtual network, or `/cl cart unload "Iron Ore"` to unload it into the network. `/cl cart off "Iron Ore"` revokes the grant. Grants apply to every eligible cart stopping on an adjacent rail; only grant access where you intend automatic transfers. One item per cart per `minecart-interval-ticks` (default 8), provided the whole move fits. Ambiguous grants, locked/nonempty physical nodes, disabled hopper carts, moving carts, slopes, and ungenerated loot carts are refused. An ordinary inventory-move event permits plugins to veto the transfer; the station's authorization is checked again after the event. Toggle `features.minecart-stations: false` to stop all station transfers. These item stations do not convert the cart entity itself. Use a separate whole-cart depot for that.

**Crafting remainders:** Existing AutoCraft networks keep the input-first behavior by default, returning empty buckets or other recipe remainders to input storage where they fit, then to the authorized output. Set `/ac remainders output <name>` to route all recipe remainders directly to output (for example one cake and three empty buckets); `/ac remainders input <name>` restores input-first mode. The full result and every output remainder must fit and satisfy the output filter or nothing is consumed. The setting is persisted per named crafter. Back up state before downgrade; old versions ignore the explicit output option. Fully saturated output pages skip recipe planning until any stack capacity becomes available.

**AutoCraft batches:** `/ac batch 64 "Iron Blocks"` requires enough ingredients and output capacity for a batch of at least 64 result items. The recipe is repeatedly planned on detached inventory snapshots; only a complete batch is committed. A four-item recipe with a minimum of five produces eight items, not five. The range is 1–64; `1` restores normal single-recipe behavior. A blocked or full output consumes nothing. Crafting remainders are included, and `craft-batch-work-budget` reserves at most a bounded number of craft attempts per server tick (64 by default). Existing networks default to 1 after updating.

**Names with spaces:** `/cl open Building Mats 1`, `/cl public Building Mats 1 true`, `/cl sort Building Mats 1 name` and `/cl members add Building Mats 1 Player` work directly. For renaming, use `/cl rename "Building Mats 1" "New Group"` or `/cl rename Building Mats 1 -> New Group`. Ambiguous unquoted prefixes are rejected rather than renaming the wrong group. Removing the group still requires empty storage and owner permission.

**Reusable named hopper filters:** create a private material set with `/chestflow filter create Iron Items`, then `/chestflow filter add Iron Items minecraft:iron_ingot` and `/chestflow filter add Iron Items minecraft:iron_ore`. Run `/chestflow filter apply allow Iron Items`, then right-click an eligible hopper within 30 seconds; use `deny` instead to exclude the set. The same set can be attached to many hoppers, and updates propagate without reapplying. `filter show`, `list`, `remove <name> <material>`, `delete <name>` and `clear` (right-click) manage the sets and references. Each hopper holds one named reference alongside its existing frame/ghost rules; material-type membership ignores item metadata, allow rules are combined and deny wins. Only the owner can manage a set; foreign authorized network ports are refused. Empty, deleted or invalid references reject all items until explicitly cleared/rebound. Limits: 64 groups per owner, 128 materials per group. Existing unnamed filter rules remain intact.

**Whole-cart depot (native Paper):** next to one empty linked barrel or single chest, place exactly one straight, level rail on the same height. Run `/cl depot collect "Iron Ore"` and right-click the linked node within 30 seconds; the owner must have build access at the node and rail. Passing ordinary empty rideable minecarts are collected as a plain minecart item. Set another depot to `/cl depot dispense "Iron Ore"` to spawn one plain minecart on a free rail on each new observed low-to-high redstone transition; maintain each level for at least one full automation rotation (default interval eight ticks, longer on heavily loaded servers). A held-high signal, power already present at startup, occupied track, missing/ambiguous rail, full storage, custom/named or passenger carts, tagged entity data, or vetoed conversion does not spend or collect a cart. Custom minecart items are skipped. `/cl depot off "Iron Ore"` revokes the exact rail binding, and `features.minecart-depots: false` stops depots. Grants persist in block data; no raw physical staging. Other plugins can cancel `MinecartDepotEvent` and native `VehicleCreateEvent` for spawn. Do not mix with payload stations or CraftBook dispenser signs on the same rail; this is a native alternative, not direct CraftBook interoperability. As with other automation, world and plugin save files are not one atomic transaction.

**Separate browsing and remote access:** The `chestflow.chestlink.menu` / `chestflow.autocraft.menu` permissions allow browsing. Their `remote` permissions independently control opening through a command or the browse menu; removing remote access still allows authorized physical interaction. A local-only entry is labeled as such. Already opened remote storage, management, page-selector and recipe views close when the remote permission is lost (item movement is refused immediately). Browsing uses deterministic case-insensitive name ordering and distinguishes other owners. Removing the menu permission invalidates later browse clicks. Use per-player numeric override nodes `chestflow.limit.chestlink.3` or `chestflow.limit.autocraft.2`, for example; the highest explicitly granted nonnegative number overrides the configured limit, denied nodes are ignored, and adding nodes to an existing network does not create another group.

**Owner management:** Empty-hand sneak-right-click on an owned linked node opens a management inventory, or use `/cl manage <name>` / `/ac manage <name>` remotely (requires remote, open and members permissions). Choose direct members, public/private access, or storage pages/recipe. The member list shows online players and existing offline grants, with 45 entries per page; ordinary left-click grants or revokes the displayed direct permission. Unknown offline players cannot be newly granted from the GUI. A stale selection refreshes instead of silently reversing a newer permission change. Revoking a direct membership does not revoke independent public, trust or party access. Non-owner authorized chest users retain the empty-hand sneak page chooser.

**Larger paginated storage:** `/cl resize 4 Iron Ore` expands an owned chest network to four real 54-slot pages (216 slots), up to eight pages/432 slots by default. Existing inventories retain their first page and default to one. Use `/cl pages Iron Ore` to open a page selector, `/cl page 3 Iron Ore` to open a specific page, or sneak-right-click a linked chest with an empty hand and choose Storage pages as owner (other authorized users reach the page chooser directly). Titles show the page number. Authorized native hoppers select an eligible source/destination page; cart and furnace stations, Copper Golems, overflow and AutoCraft also access additional pages. AutoCraft can atomically spread a batch over output pages. Sorting covers the entire storage. Shrinking refuses to discard nonempty or currently open removed pages. Owners require `chestflow.chestlink.resize` and the configured `limits.storage-pages` (1–8), which never forcibly shrinks existing networks. Back up state before updating; do not downgrade a state containing multiple pages to pre-pagination builds. Hopper speed scaling is configured separately as described below.

**Configurable hopper throughput:** `/cl hopper-rate 8 Iron Ore` sets up to eight items per authorized physical hopper per automation interval. Values 1–64; `1` restores ordinary Paper-native timing and amount. For faster rates, ChestFlow exclusively routes adjacent hopper input/output directly to the appropriate storage page, honoring power, actual destination capacity, filters, explicit owner port grants, event veto/mutations and post-event revalidation. It does not change all vanilla hoppers or move a second native batch. The effective direct rate is capped by `limits.hopper-rate`; reducing the cap limits existing rates without discarding items. `features.boosted-hoppers: false` stops direct boosted movement (set rate 1 to restore native routing). Permission `chestflow.chestlink.hopperrate`. This is a per-network item amount, not a global server tick speed.

**Filter family catalog:** `/chestflow filter families` lists the exact supported Paper material tags. `/chestflow filter family logs` (or `minecraft:logs`) shows every actual item material in that family on the running server, with no hard-coded version-specific material list. The filter matcher and catalog use the same set of supported tags: logs, planks, wooden doors/trapdoors/fences/fence gates/stairs/slabs, wool, wool carpets and beds. Named groups allow arbitrary custom sets of item types independent of these families.

**Direct furnace links:** place an empty linked chest/barrel above a furnace, blast furnace or smoker for ingredients, beside it for fuel and below it for the output. Use `/cl furnace input Ore Feed`, `/cl furnace fuel Fuel Feed` and `/cl furnace output Smelted Output`, each followed by a right-click on the allowed furnace within 30 seconds. The groups must have the same owner, and output must use a separate group from input/fuel. The owner authorizes the real accessible furnace: users who can open that furnace may access its actual slots, so only grant trusted/protected machines. Direct transfers select one valid recipe ingredient or fuel per configured automation interval; Paper performs real cooking, fuel consumption and recipe timing. Completed items and empty fuel buckets move into the output network when capacity exists. Rejected ingredients, full slots/targets, other plugin transfer vetoes, revoked grants and disabled feature consume nothing in the relevant transfer. `/cl furnace off Ore Feed` removes roles assigned to that network; `/cl furnace clear` clears the owner's machine bindings (including stale references). Both require the right-click. Alternatively, after creating the corresponding owned adjacent network, edit a wall sign attached directly to the furnace: line 1 `[FurnaceLink]`, line 2 `INPUT`, `FUEL` or `OUTPUT`, line 3 the exact owned storage group name, line 4 blank. The final edited text, physical attachment, player range, owned group identity and both sign/furnace build permissions are rechecked before configuring the same persistent machine grant. A cancelled, rewritten, removed or out-of-range sign cannot configure a grant. Removing the instruction sign does not revoke a saved grant; use the explicit commands above. Toggle `features.furnace-links: false` to stop all direct transfers. ChestFlow does not award XP for automatic output. In the native Paper 26.3 test, three automatically extracted gold ingots retained their furnace recipe usage; after output permission was revoked, manually extracting the fourth ingot awarded all four accumulated XP once. WorldGuard use-only furnace access permitted opening but refused configuration; a foreign player could not clear the owner’s grants. A second native test configured all three roles via signs, smelted two gold ingots automatically, revoked output, and verified the third ingot plus all three accumulated XP exactly once after a clean restart. Other XP recipes, crash recovery and protection plugins remain unqualified.

**Overflow routing:** `/cl overflow Source Ore -> Overflow Ore` links two chest networks you own, one way, by stable network ID. When every slot in the source is at stack capacity, one stack (up to 64 items, limited by target capacity) can move directly into the target per automation interval. Both networks need eligible loaded physical nodes; no chunks are loaded by this feature and no temporary physical hopper storage is used. Self-links, cycles, and foreign ownership are rejected. `/cl overflow off Source Ore` removes the link, and deleting an empty target clears inbound links. Choose destination access deliberately: anyone allowed to open it can withdraw transferred items. A standard cancellable `InventoryMoveItemEvent` is dispatched between the selected virtual pages with the exact planned stack; a veto, changed event item, updated route/settings, invalid loaded node or changed planned inventory prevents the stale transfer. No physical inventory is used for staging. The owner’s route can transfer into a shared destination, so review its members. Disable via `features.overflow: false`; individual third-party protection plugins and retroactive region changes are not fully qualified.

**Party management menu:** Create a named party with `/chestflow party create Farm Workers`, then use `/chestflow party menu`, `/cl party` or `/ac party`. The paginated list distinguishes invitations, owned parties and memberships. Ordinary left-click accepts a pending invitation or opens its detail screen. Owners can invite online players, cancel invitations or remove existing members (including known offline UUIDs), switch between all/selected networks, and grant or revoke their own chest and crafting network IDs. Members can leave from their detail view, not administer the party. These are explicit displayed actions rather than blind toggles; stale icons refresh and changed permissions, closed views or removed parties are rechecked before applying changes. Other independent grants still apply. Party creation/deletion by name remains command-based; 45 entries per list page.

**Scoped parties:** Existing parties and newly created parties default to owner-wide access for compatibility. Restrict a party using `/chestflow party scope Farm Workers selected`; then `/chestflow party grant Farm Workers -> chest Iron Farm` shares only that chest network with its accepted members. Use `craft` for AutoCraft networks, `revoke` to remove one selection, and `show Farm Workers` to inspect the scope and selected networks. `scope Farm Workers all` restores owner-wide access; the selected IDs are retained for switching back. Invited players must accept first. A group rename preserves its stable ID; deletion removes the selection; foreign networks cannot be granted. Changing scope or revoking a grant closes affected open views unless another valid public, membership, trust or party permission still allows access.

**Legacy command conflicts:** To release `/ac` for another plugin or proxy command, set `disabled-legacy-aliases: [ac]` in config.yml and restart the server. Lists can also include `cl` or `cpp`; canonical `/autocraft`, `/chestlink`, `/chestflow` remain available. Only command-map entries owned by ChestFlow are removed; another plugin's command is never removed or replaced. Restart is required because the server builds its command tree at startup. Other plugins or the proxy may still need their own conflict configuration.

**Limits:** `limits.chestlink-distance: -1` means unlimited. Any nonnegative number limits all pairs of newly linked chest nodes to that distance in blocks, in the same world. Existing links remain intact. Silk Touch relinking is subject to the same rule. `autocraft-result-blacklist` lists item/material IDs (such as `minecraft:tnt`); a denied result cannot consume ingredients, including recipes created before a config reload.

**Automation safety:** look at a hopper or crafting input/output container touching your network and run `/cl port "Iron Ore"` or `/ac port "Recipe"` to authorize it. Run again to revoke. Authorizations belong to the physical block entity, not just its coordinate. A linked chest cannot be drained by an unapproved hopper by default.

Create a crafting table group with `/ac add Recipe`, open the table, use ordinary left/right click in your own inventory to pick up a sample, then left-click one of the nine ghost slots to copy one item. Return the actual items to your inventory and select Save. A ghost slot never grants another item. Shift transfers, collect/double-click, hotbar swapping and drag are blocked in ghost editors. A stale recipe edit does not overwrite a newer recipe. Add authorized input containers above/beside the table and an authorized hopper beneath. A non-hopper output requires redstone power. Exact-item matching remains the default; metadata and container remnants are preserved when the craft can fit completely. **Optional registered recipe alternatives:** after saving a valid recipe, its owner can use `/ac ingredients choices Recipe` to allow the server's registered item-type/material and exact-metadata choices. The saved recipe key and complete output item (including count and components) are bound. Shifted/mirrored shaped patterns and shapeless choices are supported; overlapping ingredient choices are allocated without consuming items twice. If the registered recipe disappears, changes its result or the actual combination is rejected by Paper, no ingredients are consumed. It does not search for every possible output or support arbitrary dynamic/predicate recipes. Use `/ac ingredients exact Recipe` to restore exact matching.

Sneak-right-click a hopper with an empty hand to edit up to eight ghost rules. Pick up a real sample using ordinary left/right click in your own inventory, then left-click a ghost slot to select a one-item copy. Return the sample to your own inventory. Left-clicking a mode cycles exact allow, exact deny, family allow, family deny. Empty/shift-click removes a rule. A second editor opened before a newer saved change must be reopened instead of overwriting it. Existing item-frame rules are also supported; deny rules take precedence. Supported families include logs, planks, wooden doors/trapdoors/fences/gates/stairs/slabs and colored wool, carpets and beds.

## Commands

| Command | Purpose |
| --- | --- |
| `/cl add <name>` / `/ac add <name>` | Link a block / crafting table |
| `/cl open <name>` / `/ac open <name>` | Open remotely (or `owner:name`) |
| `/cl menu [search]` / `/ac list` | Browse or list groups |
| `/cl port <name>` / `/ac port <name>` | Authorize/revoke an adjoining machine port |
| `/cl golem <name>` | Authorize/revoke golem access at the linked chest you look at |
| `/cl cart <load/unload/off> <name>` | Configure a one-way payload station at the linked node you look at |
| `/cl depot <collect/dispense/off> <name>` | Right-click an owned linked node to bind an exact adjacent rail |
| `/ac remainders input\|output <name>` | Return recipe remainders to input first or explicitly route them to output |
| `/ac batch <1-64> <name>` | Minimum result items for an atomic AutoCraft batch |
| `/ac ingredients exact\|choices <name>` | Owner-only registered alternatives or default exact matching |
| `/cl hopper-rate <1-64> <name>` | Configure per-network direct hopper transfer amount |
| `/cl resize <pages> <name>` | Owner-only capacity change (54 slots per page) |
| `/cl manage <name>` / `/ac manage <name>` | Owner management and direct member permissions |
| `/cl pages <name>` / `/cl page <number> <name>` | Browse or open a storage page |
| `/cl furnace input\|fuel\|output\|off <name>` / `/cl furnace clear` | Direct furnace links; right-click to configure |
| `/cl overflow <source> -> <destination>` / `/cl overflow off <source>` | Owner-only overflow link |
| `/chestflow filter create/add/remove/show/list/delete/apply/clear/families/family` | Reusable material sets, right-click to apply or clear |
| `/cl unlink` / `/ac unlink` | Unlink the targeted physical block; keep group and items |
| `/cl remove <name>` | Delete only an **empty** group |
| `/cl rename <name> <new-name>` | Rename; use quotes for spaces |
| `/cl public <name> true\|false` | Public access (`setpublic` alias) |
| `/cl members add\|remove\|list <name> [player]` | Member access (`member` alias) |
| `/cl members add-many\|remove-many <name> -> <players>` (also `/ac`) | Atomic validation of 1–32 direct membership changes |
| `/cl members add-to-all\|remove-from-all <player>` (also `/ac`) | One-time direct membership changes across current owned groups of the selected kind |
| `/cl sort <name> off\|name\|amount_asc\|amount_desc` | Sorting |
| `/chestflow trust add\|remove\|list [player]` | Owner-wide sharing |
| `/chestflow trust add-many\|remove-many <players>` | 1–32 owner-wide trust changes |
| `/chestflow party create\|invite\|accept\|leave\|kick\|delete\|list\|scope\|grant\|revoke\|show [name] [value]` | Parties; use `owner:name` to accept/leave |
| `/cl party` / `/ac party` | Paginated party management, invites and selected-network menu |
| `/chestflow migrate [confirm]` | Dry-run / explicitly apply v2 storage import |
| `/chestflow reload`, `version` | Configuration/release information |

Player lookup uses currently known players or UUIDs; no network lookup is done from the game thread.

**Bulk membership:** `/cl members add-many Building Materials -> Alice Bob` adds two direct members; `/cl members remove-many Building Materials -> Alice Bob` removes both. The `->` separates the entire group name from individual names or full UUIDs. Unknown, self, repeated, already included or absent removal targets reject the entire batch before a single structural checkpoint. The same applies to `/ac members` and `/chestflow trust add-many|remove-many Alice Bob` (owner-wide trust). `members add-to-all Alice` and `members remove-from-all Alice` deliberately affect only already existing groups owned by the sender, of the invoked chest/craft kind. Future groups, foreign groups, and independent public/party/trust grants are unaffected. This is not a cross-file crash transaction.

## Permissions

`chestflow.chestlink.{create,open,remote,menu,remove,members,sort,resize,hopperrate}`, `chestflow.autocraft.{create,open,remote,menu,remove,members}`, `chestflow.filter`, `chestflow.trust`, `chestflow.party` default to players. `chestflow.admin.{bypass,reload,migrate}` default to operators. Set `chestflow.limit.chestlink.<n>` or `chestflow.limit.autocraft.<n>` to override the configured default number of groups.

Optional `compatibility.legacy-permission-denials: true` respects explicitly effective denied old nodes for documented chestlink create (`chestlink.add`), open, remote-open, menu, remove, member and sort; AutoCraft add/open/remote-open/remove (`chestlink.autocraft.*`); and party create/invite/accept_invite (`chestlink.party.*`). Canonical permissions remain required, and legacy allows do not grant new permissions or interpret `chestlink.openall` as a new admin bypass. Existing canonical bypass semantics are unchanged. Off by default; review permission mappings manually before migrating a live server. Unmapped actions use only canonical permissions. Local and remote open remain distinct.

## Storage and migration

The state file is serialized on the server thread; byte writes are coalesced on one worker and atomically replace the previous complete file. Regular shutdown flushes pending snapshots. This is **not** a cross-file transaction with vanilla player/chunk persistence; abrupt kill/power-loss duplication/loss tests remain necessary.

Migration requires the original plugin disabled and an empty, never-imported ChestFlow catalog. The source path is `plugins/ChestsPlusPlus/data/storage.yml`. Run `/chestflow migrate` to validate the supported v2 aliases, fields, group/item/party data, exact complete state round-trip and loaded, empty, unlocked physical nodes. Run `/chestflow migrate confirm` from the same sender within ten minutes; confirmation is bound to the exact source SHA-256, equivalent resolved snapshot and exact physical block data at all listed positions. A changed source, resolved data or block topology requires another dry-run. Import refuses blacklisted worlds, unloaded chunks, raw items, locks and pending loot tables without generating loot or loading chunks. When the experimental double-chest setting is enabled, a real ordinary or trapped pair can be imported only if both reciprocal halves were explicitly listed in the same legacy group. Player-issued migration also checks WorldGuard build access at each node when installed; a deliberate server-console import is an administrative operation. Recognized legacy chest names, owner, direct membership/privacy/sort, ghost recipe key and named owner-wide parties are retained; unsupported fields/aliases, conflicting owner/names/node lists, unsupported quantities, unknown worlds, missing/ambiguous recipes and unexpected serialization abort instead of discarding data. Original source and archived checksum-named backup remain byte-for-byte identical. The successful synthetic Paper corpus covers an old Bukkit item map plus current Paper-serialized complex metadata and nested storage; no claim of testing every historical file or the original user's production data. v2 configuration and old display cleanup/filter-frame conversion still require manual review.

## Build and verification

```bash
./gradlew clean build
./gradlew qaJar
```

With JDK 25 this produces `build/libs/EXA-ChestFlow-<version>.jar`. The QA harness is separate; never install it on a live server. The opt-in **Paper blocked-crafter memory QA** GitHub Actions workflow runs 72,000 (one hour) or optionally 360,000 (five hours) isolated Paper ticks with six saturated two-page crafters, 6,000- or 12,000-tick explicit-GC heap and stock samples streamed to the job, and final exact recipe resumption. The five-hour mode leaves setup and artifact time within the six-hour hosted runner limit. It requires the Minecraft EULA acknowledgement and the SHA-256 of the previously qualified production JAR, retains the server log and input checksums, and does not publish an artifact as a release. The corresponding script can be run with `PAPER_QA_PROFILE_TICKS=72000 PAPER_QA_PROFILE_SAMPLE_TICKS=6000 PAPER_QA_LOG_DIR=./profile-logs RUN_PAPER_QA_EULA=true bash scripts/supplemental-qa.sh craft-profile` after building on a disposable test system. Periodic explicit GC and whole-server allocations are controlled measurements, not production load or leak-proof qualification. `RUN_PAPER_QA_EULA=true scripts/block-qa.sh` exercises actual explosion and piston protection. The separate `scripts/silk-client-qa.py` accepts the same pinned Paper runtime and WorldGuard/WorldEdit binaries as the client-protection suite, plus `--qa-jar build/libs/EXA-ChestFlow-QA.jar`, and tests native Silk Touch break/placement paths with two protocol-777 clients. `RUN_PAPER_QA_EULA=true scripts/feature-qa.sh` exercises independent runtime toggles and display unload/reload; the persistence suite includes the actual delayed-hopper fault race. `RUN_PAPER_QA_EULA=true scripts/golem-life-qa.sh` tests actual Copper Golem death, unload, exact restore and transfer across a clean restart. `RUN_PAPER_QA_EULA=true scripts/depot-scale-qa.sh` exercises whole-cart depot conversion, restart edge handling and 128-network isolated load QA. `RUN_PAPER_QA_EULA=true scripts/migration-qa.sh` exercises the supported synthetic legacy migration, preview mismatch and restart in a separate disposable server; append `pair` to qualify explicit ordinary/trapped pairs and refusal cases. Real Paper integration tests can be run with `RUN_PAPER_QA_EULA=true scripts/paper-qa.sh` only after agreeing to the Minecraft EULA; it creates a fresh loopback-only test server. `RUN_PAPER_QA_EULA=true scripts/persistence-qa.sh` exercises injected structural and periodic write failures, frozen native hopper behavior and exact prior state plus marker preservation in disposable servers. Set `PLUGIN_JAR` to the exact built production JAR path. Native two-client/WorldGuard regression coverage is reproducible with `RUN_PAPER_QA_EULA=true python3 scripts/client-protection-qa.py --paper-runtime <extracted Paper 26.3 runtime> --plugin "$PLUGIN_JAR" --worldguard <WorldGuard 7.0.22 JAR> --worldedit <WorldEdit 7.4.6 JAR>`. The script verifies both EngineHub releases by SHA-256, creates a new local whitelist-only test world, and retains its full log. The opt-in Paper integration workflow also runs `scripts/furnace-client-qa.py` and `scripts/browse-client-qa.py` with the same pinned runtime and QA-JAR to verify native furnace ownership, XP, and searchable multi-page network browsing. It uses minimal protocol-777 clients, not the graphical Minecraft client.

## Recovery after an unexpected stop

ChestFlow takes an exclusive process lock (`state.lock`) and records `state.running` before enabling inventory operations. Structural changes (e.g. creating/linking a network or changing membership) wait for the ordered writer to commit an atomic, forced file snapshot before reporting success. Periodic item snapshots remain asynchronous. If an observed write fails, ChestFlow freezes linked inventories/automation and editors, retains the dirty marker and does not retry potentially uncertain writes. A normal plugin shutdown removes the marker only after the final ordered snapshot is written successfully and its writer has stopped. If a persistence worker cannot terminate, its exclusive data lock is retained to avoid competing writers. If the marker remains, the next startup loads the last complete snapshot in quarantine: known linked inventories cannot be opened, changed or used by native hoppers, automation is stopped, and the snapshot and marker are left untouched.

While quarantined, the **local server console** can run `chestflow recovery list [page]` and `chestflow recovery inspect <network UUID> [page]`. Each page shows up to 20 known groups or nodes, stable IDs, virtual occupied slots and total item counts, and loaded physical node status: raw item counts, locks, changed blocks, uninspected loot tables, unresolved pairs, missing worlds and unloaded/out-of-bounds locations. It never opens a live inventory, loads a chunk, resolves a loot table, changes a file, or clears quarantine. It is not available to players (including operators) or remote console senders. A runtime writer fault may leave the frozen in-memory catalog ahead of durable data; the report labels its source. If the catalog itself cannot be loaded, the plugin will not enable and offline backup inspection is still required. Totals are an inspection aid, not a proof of item conservation or an automatic restoration.

**Optional server-wide recovery maintenance:** Set `recovery.lockdown-player-logins: true` in config.yml and reload on a healthy server (default false). When a readable catalog enters quarantine, all connected players are disconnected using the normal server path and new logins, including operators, are refused. Local-console recovery inspection remains available. This contains further player movement, not the underlying cross-file inconsistency: normal disconnects may save player data, other plugins may interfere with login/kick events, and this does not stop world simulation or cover a catalog that failed to load. Stop the server for offline reconciliation.

**Optional read-only offline material audit:** [recovery audit guide](docs/RECOVERY_AUDIT.md). On explicitly selected stopped-server copies, compare a known material count in exact storage group UUIDs and player main-inventory files against an independent baseline or expected count. It reports fingerprints and slot counts without modifying the files. Nested items, equipment, other groups/players and world data are excluded; equal selected counts are not proof of consistency. This is diagnostic only, never automatic restoration.

**Experimental controlled transfers (Alpha.32; disabled by default):** A narrowly
scoped explicit command can move **one entire item stack** between one
survival player's main inventory and one owned, unsorted, single-page
virtual storage group. It refuses merges, nonempty destination slots,
equipment, open inventories/cursor items, other online players, overflow
routes and pending work. It requires the owner, ordinary open/remote
permissions, and `chestflow.experimental.transfer` (operator by default).
Only the pinned Paper **26.3-278** runtime, local Linux ext4/POSIX files and
an explicitly configured relative player-data directory under the server
root are accepted. Test it on an isolated copy with:

```yaml
recovery:
  experimental-controlled-transfer: true
  experimental-player-data-directory: "world/players/data"
```

The example directory is specific to the tested Paper layout; a unique
save nonce must prove that the configured file actually receives the exact
player save. The command is
`/chestflow transfer <deposit|withdraw> <owned network UUID> 1 <player slot 0–35> <storage slot 0–53>`.
Use owned network UUID tab completion. Slots are zero-based; page must be 1.
The exact inventory snapshots, typed item bytes, participant markers,
durability checks and bounded latest completion witness must all succeed
before acknowledgement. Access is temporarily frozen during the synchronous
operation; an uncertain result retains quarantine and evidence. This may
block the server thread while saving; it is **not recommended for production**
or a general replacement for normal GUI/hopper/world transfers.

A pending or unreadable `transfer-intent.pending`, or a missing, mismatched
or corrupt `transfer-completion.last` paired with the persisted storage marker,
forces quarantine even if the previous stop appeared clean. A receipt records
hashes at completion, not the consistency of later ordinary saves. Storage
format 2 binds a transaction UUID to the same snapshot as virtual stock;
older releases may refuse it or may not enforce the new receipt gate. Do not
downgrade after using the experimental protocol. Normal GUI/automation
transfers remain outside it. **Alpha.33 exact evidence review:** New immutable version-2 intents bind the
relative player file path actually proved by the save nonce, the exact
before-state/player SHA-256 values, and the previous completion witness hash
or its verified absence. Earlier version-1 intents remain readable but have
no bound path and are diagnostic only. At a quarantined startup with **no
players online**, the local console can run `chestflow recovery classify`
for V2, or explicitly select a relative UUID.dat copy using
`chestflow recovery classify <relative player UUID.dat>` for legacy V1.
It compares complete typed player-main and virtual-page slot evidence plus
markers, checks the exact bound before hashes and receipt evidence, and
re-reads selected files for changes. It reports BEFORE, AFTER or UNKNOWN
without changing anything. Unknown evidence stays quarantined. No automatic
repair or whole-world guarantee. See [protocol and limitations](docs/RECOVERY_PROTOCOL.md).

**Alpha.34 read-only recovery preview:** On a fresh quarantined startup
with `recovery.lockdown-player-logins: true`, no successful player join or
online player, held exclusive process lock and the pinned local Linux ext4 /
Paper 26.3-278 runtime, the local console may run
`chestflow recovery preview`. Only exact bound V2 evidence qualifies; a
server reload, missing or changed evidence, an existing resolution witness,
or an unexpected persistence order returns UNKNOWN_RETAIN. The planner
reconstructs the complete recorded before-catalog hash and proposes a
detached exact virtual page matching the durable player file (BEFORE or
AFTER). If both participants are already AFTER, no catalog rewrite would be
required. A full server stop/start is required; forced hot plugin disable/enable is not supported. The isolated forced hot-cycle probe reproduced a catalog reload failure, so do not use that route. It never writes the plan, alters items, rewrites player data,
replays or exits quarantine. An existing or unreadable
`transfer-resolution.pending` forces quarantine even without the original
intent or dirty marker; controlled transfers also refuse it.

**Alpha.35 explicit experimental resolution (default off):** Before using this
path, stop and back up *all* affected plugin, player and world data. Confirm
that the selected player's file was never logged into, saved, or externally
modified after the interruption. The plugin cannot prove the operator's backup
or broader world history. Enable both `recovery.lockdown-player-logins` and
`recovery.experimental-explicit-resolution` in the stopped server config,
then start into existing quarantine under the pinned Linux ext4/Paper runtime.
From the **local console only**, use:

1. `chestflow recovery preview` to capture a fresh exact qualified plan and
   expiring confirmation. Refusal means keep the server offline.
2. `chestflow recovery stage <preview challenge> backup-confirmed no-player-activity-confirmed`
   to stage only a private immutable resolution envelope. The catalog,
   player file and prior receipt are not written by staging.
3. `chestflow recovery status` to inspect the exact staged phase/hash.
4. `chestflow recovery resume <exact envelope SHA-256> backup-confirmed no-player-activity-confirmed`
   to explicitly execute or resume the same selected plan. The exact catalog
   page can be aligned to the durable player file, never the other way
   around. A distinct resolution receipt precedes ordered removal of selected
   intents. Any uncertainty retains quarantine; after a write fault stop
   and restart only into qualified maintenance, never blindly retry.

Even after success, the dirty marker and quarantine remain and the loaded
startup view may be stale. Stop the whole server and separately reconcile
unrelated world/physical/player data from the complete backup; no automatic
unlock is provided. Ordinary GUI/hopper/world transfers cannot use this
protocol. Do not hot-reload the plugin; same-instance re-enable is forced
into quarantine rather than resuming operations.

**Do not simply delete `state.running`, `transfer-intent.pending`,
`transfer-completion.last` or `transfer-resolution.pending`.** Shut down the server, back up the entire plugin
data directory and all relevant world and player data, then reconcile the
last complete snapshot with physical and player inventories. Restore a
consistent complete backup or reconcile manually offline; only when the
whole affected data set and its witnesses are consistent may the server
resume. If data cannot be reconciled, keep it offline. Never remove the
lock file while another instance may be running.

This is a conservative safety guard and a narrow experimental two-participant
transaction, not whole-world crash reconciliation. An unacknowledged
operation or a node absent from the last snapshot cannot be identified by a
subsequent quarantine, and a crash after a normal plugin disable but before
vanilla saves finish is not detected. There is **no automatic recovery**,
and a crash between participant saves can still leave different totals.

## WorldGuard compatibility

When WorldGuard is installed, changing a physical node, automation port, golem/cart station, depot and its rail, furnace binding or hopper filter requires WorldGuard build permission at that block. Opening a chest alone is not sufficient to claim it. Its own configured bypass permission is respected; ChestFlow admin bypass alone is not a WorldGuard bypass. Missing or incompatible WorldGuard API blocks physical configuration, while servers without WorldGuard work normally. Ordinary virtual group access still follows ChestFlow membership and permission rules, including intentionally remote access; region changes do not retroactively revoke previously configured automation. Review existing bindings when region ownership changes. Other protection plugins are handled through their ordinary event cancellations and are not individually qualified.

## Current limitations

This alpha is an independent implementation, not a fully qualified drop-in replacement. Not yet verified: full graphical client and exhaustive multi-user UI tests, further copper golem complex competition and environmental hazards, moving storage/hopper-cart interactions, direct CraftBook minecart collector compatibility, arbitrary third-party storage/protection plugins, arbitrary special/predicate recipes and exhaustive alternate-combination search, exhaustive feature-toggle combinations, old-version compatibility, all original issue reproductions, every historical migration format and real backups, large-server TPS and full cross-file crash reconciliation. The safe import rejects unresolved/unloaded nodes and incomplete, unlisted, non-reciprocal or conflicting chest pairs; real historical double-chest backups remain unqualified. See the [test report](TEST_REPORT.md) and [parity checklist](docs/PARITY.md).

## License

MIT for this independently written code, to the extent applicable. Functionality was researched from the public ChestsPlusPlus reference project; no code from that unlicensed repository is included. This project is not affiliated with it.

## Contributors

Exadious

<div align="center">

EXADIOUS

BUILDING TOOLS. CREATING EXPERIENCES.

Made with passion by Exadious.

</div>
