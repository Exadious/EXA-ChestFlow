#!/usr/bin/env python3
"""Read-only, bounded material-count comparison for stopped Paper 26.3-278 copies.

This is not a restorer, an item-identity comparator, or proof of consistency.
Only explicitly selected ChestFlow storage pages and player Inventory slots
0-35 are counted. The intended total must come from an independent checkpoint
or operator evidence, not from assumptions about a crash.
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import re
import stat
import struct
import sys
import uuid
import zlib

try:
    import yaml
except ModuleNotFoundError:
    print("Recovery audit requires the optional pinned dependency: scripts/requirements-recovery-audit.txt", file=sys.stderr)
    sys.exit(2)

DATA_VERSION = 5023
MAX_BYTES = 64 * 1024 * 1024
MAX_NODES = 500_000
MAX_DEPTH = 64
MATERIAL = re.compile(r"minecraft:[a-z0-9_./-]+")
INTENT_MAX_SNAPSHOT = 1 << 20
INTENT_MAX_FRAME = 4 * INTENT_MAX_SNAPSHOT + 1024


class AuditError(ValueError):
    """Malformed, unsupported, or changing recovery input."""


class StrictYaml(yaml.SafeLoader):
    """No aliases, duplicate keys, excessive nesting or arbitrary constructors."""

    def __init__(self, stream):
        super().__init__(stream)
        self.depth = self.nodes = 0

    def compose_node(self, parent, index):
        if self.check_event(yaml.AliasEvent):
            raise AuditError("YAML aliases are unsupported in recovery inputs")
        if self.check_event(yaml.ScalarEvent) and len(self.peek_event().value) > 1024 * 1024:
            raise AuditError("YAML scalar exceeds audit limits")
        self.depth += 1
        self.nodes += 1
        try:
            if self.depth > MAX_DEPTH or self.nodes > MAX_NODES:
                raise AuditError("YAML size or nesting exceeds audit limits")
            return super().compose_node(parent, index)
        finally:
            self.depth -= 1

    def decimal_int(self, node):
        value = self.construct_scalar(node)
        # Paper emits ordinary decimal integers. Refuse YAML 1.1 base-60,
        # hexadecimal and enormous integer forms rather than evaluating them.
        if len(value) > 32 or not re.fullmatch(r"[+-]?(?:0|[1-9][0-9]*)", value):
            raise AuditError("Unsupported YAML integer form")
        return int(value, 10)

    def bounded_float(self, node):
        value = self.construct_scalar(node)
        if len(value) > 128 or ":" in value:
            raise AuditError("Unsupported YAML floating point form")
        return yaml.SafeLoader.construct_yaml_float(self, node)

    def construct_mapping(self, node, deep=False):
        result = {}
        for key_node, value_node in node.value:
            key = self.construct_object(key_node, deep=deep)
            if not isinstance(key, (str, int, float, bool, bytes, type(None))):
                raise AuditError("Complex YAML mapping key is unsupported")
            if key in result:
                raise AuditError("Duplicate YAML mapping key")
            result[key] = self.construct_object(value_node, deep=deep)
        return result


StrictYaml.add_constructor("tag:yaml.org,2002:int", StrictYaml.decimal_int)
StrictYaml.add_constructor("tag:yaml.org,2002:float", StrictYaml.bounded_float)


class NbtArray:
    """Retain a bounded view rather than expanding every numeric array to Python objects."""

    def __init__(self, tag: int, count: int, data: memoryview):
        self.tag, self.count, self.data = tag, count, data


class NbtReader:
    """Bounded big-endian named-binary-tag reader, no world mutation or execution."""

    def __init__(self, data: bytes):
        self.data = memoryview(data)
        self.pos = self.nodes = 0

    def take(self, n: int) -> memoryview:
        if n < 0 or self.pos + n > len(self.data):
            raise AuditError("Truncated or invalid NBT payload")
        result = self.data[self.pos:self.pos + n]
        self.pos += n
        return result

    def number(self, fmt: str):
        return struct.unpack(fmt, self.take(struct.calcsize(fmt)))[0]

    def string(self) -> str:
        # Java modified UTF-8 represents NUL as C0 80 and may use encoded
        # UTF-16 surrogate code units in names; neither is executed.
        raw = bytes(self.take(self.number(">H"))).replace(b"\xc0\x80", b"\x00")
        return raw.decode("utf-8", errors="surrogatepass")

    def length(self) -> int:
        n = self.number(">i")
        if not 0 <= n <= MAX_NODES:
            raise AuditError("NBT collection length exceeds audit limits")
        return n

    def value(self, tag: int, depth: int):
        self.nodes += 1
        if depth > MAX_DEPTH or self.nodes > MAX_NODES:
            raise AuditError("NBT size or nesting exceeds audit limits")
        if 1 <= tag <= 6:
            return self.number({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[tag])
        if tag == 7:
            n = self.length()
            return NbtArray(tag, n, self.take(n))
        if tag == 8:
            return self.string()
        if tag == 9:
            child, n = self.number(">B"), self.length()
            if child not in range(1, 13) and not (child == 0 and n == 0):
                raise AuditError("Invalid NBT list type")
            return [self.value(child, depth + 1) for _ in range(n)]
        if tag == 10:
            result = {}
            while (child := self.number(">B")) != 0:
                name = self.string()
                if name in result:
                    raise AuditError("Duplicate NBT compound key")
                result[name] = self.value(child, depth + 1)
            return result
        if tag in (11, 12):
            n = self.length()
            return NbtArray(tag, n, self.take(n * (4 if tag == 11 else 8)))
        raise AuditError("Unknown NBT tag")

    def root(self) -> dict:
        if self.number(">B") != 10:
            raise AuditError("NBT root is not a compound")
        self.string()
        result = self.value(10, 0)
        if self.pos != len(self.data):
            raise AuditError("Trailing bytes after NBT root")
        return result


def read_nbt(blob: bytes) -> dict:
    with gzip.GzipFile(fileobj=io.BytesIO(blob), mode="rb") as stream:
        raw = stream.read(MAX_BYTES + 1)
    if len(raw) > MAX_BYTES:
        raise AuditError("Expanded NBT exceeds audit size limit")
    return NbtReader(raw).root()


def read_file(path: Path) -> tuple[bytes, tuple, str]:
    initial = path.stat(follow_symlinks=False)
    if not stat.S_ISREG(initial.st_mode):
        raise AuditError("Only regular, non-symlink input files are supported")
    # NONBLOCK prevents an input swapped to a pipe from blocking open on Unix.
    fd = os.open(path, os.O_RDONLY | getattr(os, "O_NOFOLLOW", 0)
                 | getattr(os, "O_NONBLOCK", 0) | getattr(os, "O_BINARY", 0))
    with os.fdopen(fd, "rb") as stream:
        before = os.fstat(stream.fileno())
        if ((initial.st_dev, initial.st_ino) != (before.st_dev, before.st_ino)
                or not stat.S_ISREG(before.st_mode) or not 0 <= before.st_size <= MAX_BYTES):
            raise AuditError("Input must be a regular file within audit size limit")
        blob = stream.read(MAX_BYTES + 1)
        after = os.fstat(stream.fileno())
    stamp = lambda s: (s.st_dev, s.st_ino, s.st_size, s.st_mtime_ns, s.st_ctime_ns)
    if len(blob) != before.st_size or stamp(before) != stamp(after):
        raise AuditError("Input changed during read")
    return blob, stamp(after), hashlib.sha256(blob).hexdigest()


def canonical_uuid(value) -> str:
    if not isinstance(value, str):
        raise AuditError("Expected UUID string")
    try:
        result = str(uuid.UUID(value))
    except ValueError as error:
        raise AuditError("Invalid UUID") from error
    if result != value.lower() or len(value) != 36:
        raise AuditError("Use a canonical UUID")
    return result


def exact_int(value, label: str, minimum: int, maximum: int) -> int:
    if type(value) is not int or not minimum <= value <= maximum:
        raise AuditError("Invalid " + label)
    return value


def stack_info(stack, location: str, material: str, *, plugin: bool):
    if not isinstance(stack, dict):
        raise AuditError("Unsupported item map")
    if plugin:
        if stack.get("==") != "org.bukkit.inventory.ItemStack":
            raise AuditError("Unsupported ChestFlow item serialization")
        if exact_int(stack.get("DataVersion"), "item DataVersion", 0, 2**31 - 1) != DATA_VERSION:
            raise AuditError("Unsupported item DataVersion")
        if exact_int(stack.get("schema_version"), "item schema version", 0, 2**31 - 1) != 1:
            raise AuditError("Unsupported item schema version")
    item_id = stack.get("id")
    if not isinstance(item_id, str) or not MATERIAL.fullmatch(item_id):
        raise AuditError("Unsupported item material ID")
    # Explicit count only. Unknown serialization is not silently assumed to
    # contain one item or be empty.
    count = exact_int(stack.get("count"), "item count", 1, 2**31 - 1)
    if "components" in stack and not isinstance(stack["components"], dict):
        raise AuditError("Unsupported item components")
    common = {"id", "count", "components"}
    known = common | ({"==", "DataVersion", "schema_version"} if plugin else {"Slot"})
    if stack.keys() - known:
        raise AuditError("Unsupported additional item serialization fields")
    has_details = bool(stack.get("components"))
    matched = {"location": location, "count": count, "has_components": has_details} if item_id == material else None
    return matched, has_details


def inspect_state(blob: bytes, groups: list[str], material: str) -> tuple[list[dict], str | None]:
    state = yaml.load(blob, Loader=StrictYaml)
    if not isinstance(state, dict) or type(state.get("format")) is not int or state["format"] not in (1, 2):
        raise AuditError("Unsupported ChestFlow state format")
    marker = None
    if state["format"] == 2:
        marker = canonical_uuid(state.get("last-recovery-transaction"))
        if marker != state["last-recovery-transaction"]:
            raise AuditError("Non-canonical storage transaction ID")
    elif "last-recovery-transaction" in state:
        raise AuditError("Unexpected recovery transaction ID in format 1")
    networks = state.get("networks")
    if not isinstance(networks, dict):
        raise AuditError("Missing or invalid network catalog")
    result = []
    for group in groups:
        record = networks.get(group)
        if not isinstance(record, dict) or record.get("kind") != "CHEST":
            raise AuditError("Selected storage group is missing or not CHEST")
        name = record.get("name")
        owner = canonical_uuid(record.get("owner"))
        if not isinstance(name, str) or not name:
            raise AuditError("Selected group has invalid name")
        pages = exact_int(record.get("pages"), "storage page count", 1, 8)
        items = record.get("items")
        if not isinstance(items, list) or len(items) != pages * 54:
            raise AuditError("Selected group has unexpected inventory size")
        matches, detailed = [], 0
        for slot, item in enumerate(items):
            if item is None:
                continue
            match, has_details = stack_info(item, f"page:{slot // 54 + 1}/slot:{slot % 54}", material, plugin=True)
            detailed += has_details
            if match:
                matches.append(match)
        result.append({"group_id": group, "owner_id": owner, "name": name, "pages": pages,
                       "material_count": sum(m["count"] for m in matches),
                       "occupied_stacks_with_components": detailed, "matching_slots": matches})
    return result, marker


def inspect_player(blob: bytes, player_id: str, material: str) -> dict:
    root = read_nbt(blob)
    if exact_int(root.get("DataVersion"), "player DataVersion", 0, 2**31 - 1) != DATA_VERSION:
        raise AuditError("Unsupported player DataVersion")
    ident = root.get("UUID")
    if (not isinstance(ident, NbtArray) or ident.tag != 11 or ident.count != 4
            or str(uuid.UUID(bytes=bytes(ident.data))) != player_id):
        raise AuditError("Player UUID does not match chosen file")
    items = root.get("Inventory")
    if not isinstance(items, list) or len(items) > 36:
        raise AuditError("Unsupported player Inventory list")
    result, seen, detailed = [], set(), 0
    for item in items:
        if not isinstance(item, dict):
            raise AuditError("Unsupported player item")
        slot = exact_int(item.get("Slot"), "player Inventory slot", 0, 35)
        if slot in seen:
            raise AuditError("Duplicate player Inventory slot")
        seen.add(slot)
        match, has_details = stack_info(item, f"slot:{slot}", material, plugin=False)
        detailed += has_details
        if match:
            result.append(match)
    return {"player_id": player_id, "material_count": sum(m["count"] for m in result),
            "occupied_stacks_with_components": detailed, "matching_slots": result}


def inspect_intent(blob: bytes) -> dict:
    """Verify the immutable Alpha.31 binary envelope, NOT the embedded Paper item codec."""
    if not 60 <= len(blob) <= INTENT_MAX_FRAME:
        raise AuditError("Incomplete or oversized pending intent")
    size = struct.unpack_from(">I", blob)[0]
    body, digest = blob[4:-32], blob[-32:]
    if size != len(body) or hashlib.sha256(body).digest() != digest:
        raise AuditError("Pending intent size or checksum mismatch")
    r = NbtReader(body)  # Bounded big-endian reads only; this is not NBT.
    if r.number(">I") != 0x45584154:
        raise AuditError("Unknown pending intent magic")
    version=r.number(">I")
    if version not in (1,2) or (version==1 and len(blob)>4*INTENT_MAX_SNAPSHOT+512):
        raise AuditError("Unknown or oversized legacy pending intent format")
    ident = lambda: str(uuid.UUID(bytes=bytes(r.take(16))))
    tx = ident()
    # The Java codec field is explicitly bounded ASCII; no arbitrary modified UTF.
    length = r.number(">H")
    if not 1 <= length <= 128:
        raise AuditError("Invalid pending intent codec size")
    codec = bytes(r.take(length)).decode("ascii")
    if not re.fullmatch(r"[A-Za-z0-9._+:-]{1,128}", codec):
        raise AuditError("Invalid pending intent codec")
    direction, page = r.number(">B"), r.number(">B")
    if direction not in (1, 2) or not 0 <= page < 8:
        raise AuditError("Invalid pending intent direction or page")

    def snapshot_bytes():
        n = r.number(">I")
        if not 1 <= n <= INTENT_MAX_SNAPSHOT:
            raise AuditError("Invalid pending intent snapshot size")
        return r.take(n)

    def participant():
        pid, flag = ident(), r.number(">B")
        if flag not in (0, 1):
            raise AuditError("Invalid pending intent marker flag")
        prior = ident() if flag else None
        before, after = snapshot_bytes(), snapshot_bytes()
        if prior == tx or before == after:
            raise AuditError("Pending intent repeats marker or unchanged snapshot")
        return {"id": pid, "prior_marker": prior,
                "before_sha256": hashlib.sha256(before).hexdigest(),
                "after_sha256": hashlib.sha256(after).hexdigest(),
                "before_bytes": len(before), "after_bytes": len(after)}

    player, storage = participant(), participant()
    binding=None
    if version==2:
        n=r.number(">H")
        if not 1<=n<=256:raise AuditError("Invalid bound relative player path size")
        path=bytes(r.take(n)).decode("ascii");parts=path.split("/")
        if (not re.fullmatch(r"[A-Za-z0-9_. /-]+",path) or len(parts)<2
                or any(not part.strip() or part in (".","..") for part in parts)
                or parts[-1]!=player["id"]+".dat"):
            raise AuditError("Invalid bound relative player path")
        binding={"relative_player_file":path,"before_state_sha256":bytes(r.take(32)).hex(),
                 "before_player_sha256":bytes(r.take(32)).hex()}
        flag=r.number(">B")
        if flag not in (0,1) or bool(flag)!=(storage["prior_marker"] is not None):raise AuditError("Invalid bound prior receipt flag")
        binding["prior_receipt_sha256"]=bytes(r.take(32)).hex() if flag else None
    if player["id"] == storage["id"] or r.pos != len(body):
        raise AuditError("Pending intent participant identity or trailing bytes invalid")
    return {"format":version,"bound_before_files":binding,"transaction_id": tx, "codec": codec, "direction": "deposit" if direction == 1 else "withdraw",
            "page": page + 1, "player": player, "storage": storage,
            "assessment": "envelope_only; embedded item bytes and participant consistency NOT verified"}


def inspect_receipt(blob: bytes) -> dict:
    """Strict bounded distinct ordinary/resolution witnesses, never a replay decision."""
    if len(blob)>1024:
        raise AuditError("Oversized latest witness")
    text=blob.decode("ascii")
    ordinary=re.fullmatch(r"version=1\ntransaction=([0-9a-f-]{36})\njournal-sha256=([0-9a-f]{64})\n"
                          r"state-sha256=([0-9a-f]{64})\nplayer-sha256=([0-9a-f]{64})\nreceipt-sha256=([0-9a-f]{64})\n",text)
    resolved=re.fullmatch(r"version=2\ntransaction=([0-9a-f-]{36})\nresolution=([0-9a-f-]{36})\n"
                          r"alignment=(before|after)\njournal-sha256=([0-9a-f]{64})\nresolution-sha256=([0-9a-f]{64})\n"
                          r"state-sha256=([0-9a-f]{64})\nplayer-sha256=([0-9a-f]{64})\nreceipt-sha256=([0-9a-f]{64})\n",text)
    if ordinary and len(blob)<=512:
        tx,journal,state,player,checksum=ordinary.groups()
        result={"format":1,"kind":"ordinary-completion","transaction_id":tx,"journal_sha256":journal,
                "state_sha256":state,"player_sha256":player,
                "assessment":"receipt_only; matching selected hashes do NOT prove later save or whole-world consistency"}
    elif resolved:
        tx,resolution,alignment,journal,plan,state,player,checksum=resolved.groups()
        if canonical_uuid(resolution)!=resolution or tx==resolution:
            raise AuditError("Noncanonical or conflicting resolution ID")
        result={"format":2,"kind":"aligned-"+alignment,"transaction_id":tx,"resolution_id":resolution,
                "alignment":alignment,"journal_sha256":journal,"resolution_sha256":plan,"state_sha256":state,"player_sha256":player,
                "assessment":"resolution_receipt_only; not ordinary completion; matching hashes do NOT authorize replay, unlock or prove whole-world consistency"}
    else:
        raise AuditError("Malformed latest witness")
    if canonical_uuid(tx)!=tx:
        raise AuditError("Noncanonical witness transaction ID")
    body=blob[:blob.rindex(b"receipt-sha256=")]
    if hashlib.sha256(body).hexdigest()!=checksum:
        raise AuditError("Latest witness checksum mismatch")
    return result


def snapshot(state: Path, players: list[Path], groups: list[str], material: str):
    inputs = []
    blob, stamp, digest = read_file(state)
    inputs.append((state, stamp, digest))
    found_groups, storage_marker = inspect_state(blob, groups, material)
    found_players = []
    seen = set()
    for path in players:
        if path.suffix != ".dat":
            raise AuditError("Use an explicitly selected UUID.dat player copy")
        player = canonical_uuid(path.stem)
        if player in seen:
            raise AuditError("Duplicate player UUID selection")
        seen.add(player)
        data, stamp, value = read_file(path)
        inputs.append((path, stamp, value))
        found_players.append(inspect_player(data, player, material) | {"sha256": value})
    virtual = sum(g["material_count"] for g in found_groups)
    personal = sum(p["material_count"] for p in found_players)
    return {"state_sha256": digest, "storage_transaction_id": storage_marker,
            "groups": found_groups, "players": found_players,
            "virtual_count": virtual, "player_main_inventory_count": personal,
            "selected_total": virtual + personal}, inputs


def audit(args):
    if len(args.group) > 256 or len(args.player) > 128 or len(args.baseline_player or []) > 128:
        raise AuditError("Selection exceeds audit scope limit (256 groups/128 players)")
    groups = [canonical_uuid(g) for g in args.group]
    if len(set(groups)) != len(groups):
        raise AuditError("Duplicate storage group selection")
    material = args.material
    if not MATERIAL.fullmatch(material):
        raise AuditError("Use exact minecraft:material ID")
    current, inputs = snapshot(args.state, args.player, groups, material)
    result = {"scope": "selected top-level storage pages and player Inventory slots 0-35",
              "material": material, "data_version": DATA_VERSION,
              "limitations": [
                  "Material ID is supplied by the operator and is not checked against the live registry; metadata variants are combined",
                  "Nested contents, cursor, equipment/offhand, ender chest, other players/groups and world inventories/entities are excluded",
                  "A matching total or recorded storage transaction ID does not prove a matching player save or a consistent backup",
                  "A difference only identifies the selected copies; no repair, blame, or missing-item location is inferred"
              ], "current": current}
    intent_path = getattr(args, "intent", None)
    if intent_path is not None:
        blob, stamp, digest = read_file(intent_path)
        intent = inspect_intent(blob)
        selected = next((g for g in current["groups"] if g["group_id"] == intent["storage"]["id"]), None)
        if selected is None or intent["page"] > selected["pages"] or not any(
                p["player_id"] == intent["player"]["id"] for p in current["players"]):
            raise AuditError("Pending intent participants/page not included in selected copies")
        inputs.append((intent_path, stamp, digest))
        result["pending_intent"] = intent | {"sha256": digest}
    receipt_path = getattr(args, "receipt", None)
    if receipt_path is not None:
        blob, stamp, digest = read_file(receipt_path)
        receipt = inspect_receipt(blob)
        inputs.append((receipt_path, stamp, digest))
        pending = result.get("pending_intent")
        result["completion_receipt" if receipt["format"]==1 else "resolution_receipt"] = receipt | {
            "sha256": digest,
            "storage_marker_matches": receipt["transaction_id"] == current["storage_transaction_id"],
            "selected_state_sha256_matches": receipt["state_sha256"] == current["state_sha256"],
            "matching_selected_player_sha256_ids": [p["player_id"] for p in current["players"] if p["sha256"] == receipt["player_sha256"]],
            "pending_transaction_matches": None if pending is None else receipt["transaction_id"] == pending["transaction_id"],
            "pending_sha256_matches": None if pending is None else receipt["journal_sha256"] == pending["sha256"]
        }
    expected = args.expected_total
    if args.baseline_state is not None:
        baseline, previous = snapshot(args.baseline_state, args.baseline_player, groups, material)
        if {p["player_id"] for p in baseline["players"]} != {p["player_id"] for p in current["players"]}:
            raise AuditError("Baseline and current must select the same player UUIDs")
        if {g["group_id"]: g["owner_id"] for g in baseline["groups"]} != {g["group_id"]: g["owner_id"] for g in current["groups"]}:
            raise AuditError("Baseline and current storage group ownership differs")
        result["baseline"] = baseline
        inputs.extend(previous)
        expected = baseline["selected_total"]
    # Re-read every explicitly selected file. This is detection only, not a file
    # lock or proof that files were from the same stopped server/checkpoint.
    for path, stamp, digest in inputs:
        _, now, current_digest = read_file(path)
        if stamp != now or digest != current_digest:
            raise AuditError("Input changed during multi-file inspection")
    if expected is not None:
        delta = current["selected_total"] - expected
        result["comparison"] = {"expected_selected_total": expected,
                                "delta": delta,
                                "result": "excess" if delta > 0 else "shortfall" if delta < 0 else "equal_selected_total"}
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stopped-copy", action="store_true", required=True,
                        help="Acknowledge inputs are stopped-server copies; tool cannot verify server state")
    parser.add_argument("--state", required=True, type=Path)
    parser.add_argument("--group", required=True, action="append", help="Exact stable storage group UUID; repeat")
    parser.add_argument("--player", required=True, action="append", type=Path, help="Explicit UUID.dat; repeat")
    parser.add_argument("--material", required=True)
    parser.add_argument("--intent", type=Path, help="Optional explicitly selected pending intent copy; envelope only, no item verification or replay")
    parser.add_argument("--receipt", type=Path, help="Optional explicitly selected latest completion witness; hash comparisons only, never restore/replay")
    choice = parser.add_mutually_exclusive_group()
    choice.add_argument("--expected-total", type=int, help="Known independent selected material total")
    choice.add_argument("--baseline-state", type=Path, help="Previously captured state.yml copy")
    parser.add_argument("--baseline-player", action="append", type=Path, help="Corresponding baseline UUID.dat; repeat")
    args = parser.parse_args()
    if yaml.__version__ != "6.0.5":
        parser.error("Use pinned PyYAML 6.0.5 from scripts/requirements-recovery-audit.txt")
    if bool(args.baseline_state) != bool(args.baseline_player):
        parser.error("Provide baseline state and baseline player copies together")
    if args.expected_total is not None and not 0 <= args.expected_total <= 2**63 - 1:
        parser.error("Invalid expected total")
    try:
        result = audit(args)
    except (AuditError, OSError, ValueError, UnicodeError, EOFError, struct.error,
            yaml.YAMLError, zlib.error, RecursionError) as error:
        print(f"Recovery audit refused: {error}", file=sys.stderr)
        return 2
    print(json.dumps(result, indent=2, ensure_ascii=True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
