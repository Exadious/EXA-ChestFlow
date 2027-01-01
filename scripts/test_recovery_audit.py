"""Small synthetic parser/refusal tests; native crash-copy QA is separate."""
import argparse
import gzip
import hashlib
import json
from pathlib import Path
import runpy
import struct
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import uuid

import yaml

SCRIPT = Path(__file__).with_name("recovery-audit.py")
module = runpy.run_path(str(SCRIPT))
AuditError = module["AuditError"]
audit = module["audit"]
read_nbt = module["read_nbt"]
inspect_state = module["inspect_state"]
inspect_player = module["inspect_player"]
read_file = module["read_file"]
GROUP = "3bf9d722-7049-4262-925d-2cf318498b07"
OWNER = "c0136c95-fd10-36b9-b14f-0d5454b95692"
OTHER = "7867e513-cf8d-3eff-b160-334635dc6fc2"
DIAMOND = "minecraft:diamond"


def pack_string(value):
    b = value.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def named(tag, name, payload):
    return bytes([tag]) + pack_string(name) + payload


def compound(*parts):
    return b"".join(parts) + b"\x00"


def nbt_stack(slot, material, count, details=False):
    fields = [named(1, "Slot", struct.pack(">b", slot)),
              named(8, "id", pack_string(material)),
              named(3, "count", struct.pack(">i", count))]
    if details:
        fields.append(named(10, "components",
                            compound(named(8, "minecraft:custom_name", pack_string("fixture")))))
    return compound(*fields)


def player_file(player=OWNER, items=(), version=5023, trailing=b"", extra=()):
    ident = struct.pack(">i", 4) + uuid.UUID(player).bytes
    inv = bytes([10]) + struct.pack(">i", len(items)) + b"".join(items)
    return gzip.compress(named(10, "", compound(
        named(3, "DataVersion", struct.pack(">i", version)),
        named(11, "UUID", ident), named(9, "Inventory", inv), *extra)) + trailing)


def plugin_stack(material=DIAMOND, count=16, details=None):
    item = {"==": "org.bukkit.inventory.ItemStack", "DataVersion": 5023,
            "id": material, "count": count, "schema_version": 1}
    if details is not None:
        item["components"] = details
    return item


def catalog(items=(), pages=1, name="Vault", owner=OWNER, kind="CHEST"):
    return {"format": 1, "networks": {GROUP: {"owner": owner, "kind": kind, "name": name,
            "pages": pages, "items": list(items) + [None] * (54 * pages - len(items))}}}


TX = "e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe"
def intent_frame(group=GROUP, player=OWNER, prior=None, page=0, version=1, direction=2, before=b"before", after=b"after"):
    def participant(identity, marker, old, new):
        return uuid.UUID(identity).bytes + bytes([marker is not None]) + (uuid.UUID(marker).bytes if marker else b"") + struct.pack(">I",len(old)) + old + struct.pack(">I",len(new)) + new
    body = struct.pack(">II",0x45584154,version) + uuid.UUID(TX).bytes + pack_string("paper-26.3-item-bytes-v1") + bytes([direction,page]) + participant(player,None,before,after) + participant(group,prior,b"virtual-before",b"virtual-after")
    return struct.pack(">I",len(body)) + body + hashlib.sha256(body).digest()


def bound_intent_frame(path=None, prior=None, receipt=None):
    raw=intent_frame(prior=prior,version=2)
    body=raw[4:-32]
    path=path if path is not None else "world/players/data/"+OWNER+".dat"
    body+=pack_string(path)+bytes.fromhex("1"*64)+bytes.fromhex("2"*64)+bytes([receipt is not None])
    if receipt is not None:body+=bytes.fromhex(receipt)
    return struct.pack(">I",len(body))+body+hashlib.sha256(body).digest()


def receipt_frame(tx=TX,journal="0"*64,state="1"*64,player="2"*64):
    body=f"version=1\ntransaction={tx}\njournal-sha256={journal}\nstate-sha256={state}\nplayer-sha256={player}\n".encode("ascii")
    return body+b"receipt-sha256="+hashlib.sha256(body).hexdigest().encode("ascii")+b"\n"


class RecoveryAuditTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.state = self.root / "state.yml"
        self.player = self.root / (OWNER + ".dat")
        self.state.write_text(yaml.safe_dump(catalog([plugin_stack()])), encoding="utf-8")
        self.player.write_bytes(player_file())

    def tearDown(self):
        self.temp.cleanup()

    def args(self, **kw):
        base = dict(state=self.state, player=[self.player], group=[GROUP], material=DIAMOND,
                    expected_total=16, baseline_state=None, baseline_player=None)
        return argparse.Namespace(**(base | kw))

    def test_bound_v2_exact_path_and_prior_receipt_hash(self):
        legacy=module["inspect_intent"](intent_frame())
        self.assertEqual(legacy["format"],1);self.assertIsNone(legacy["bound_before_files"])
        v2=module["inspect_intent"](bound_intent_frame())
        self.assertEqual(v2["format"],2);self.assertEqual(v2["bound_before_files"]["relative_player_file"],"world/players/data/"+OWNER+".dat")
        self.assertEqual(v2["bound_before_files"]["before_state_sha256"],"1"*64)
        self.assertEqual(v2["bound_before_files"]["before_player_sha256"],"2"*64)
        self.assertIsNone(v2["bound_before_files"]["prior_receipt_sha256"])
        prior=str(uuid.uuid4())
        again=module["inspect_intent"](bound_intent_frame(prior=prior,receipt="3"*64))
        self.assertEqual(again["bound_before_files"]["prior_receipt_sha256"],"3"*64)

    def test_bound_v2_relative_path_and_receipt_presence_refusals(self):
        for bad in ["../"+OWNER+".dat","/world/"+OWNER+".dat","world/../"+OWNER+".dat","world//"+OWNER+".dat",
                    "world/"+OTHER+".dat","C:/world/"+OWNER+".dat","world/./"+OWNER+".dat","x"*257]:
            with self.subTest(path=bad),self.assertRaises(AuditError):module["inspect_intent"](bound_intent_frame(path=bad))
        with self.assertRaises(AuditError):module["inspect_intent"](bound_intent_frame(prior=str(uuid.uuid4())))
        with self.assertRaises(AuditError):module["inspect_intent"](bound_intent_frame(receipt="3"*64))
        with self.assertRaises(AuditError):module["inspect_intent"](bound_intent_frame()[:-1])

    def test_receipt_structure_and_hash_matches_are_not_consistency_claim(self):
        rr=module["inspect_receipt"](receipt_frame())
        self.assertEqual(rr["transaction_id"],TX)
        self.assertIn("NOT prove",rr["assessment"])
        path=self.root/"transfer-completion.last"
        fixture=catalog([plugin_stack()])|{"format":2,"last-recovery-transaction":TX}
        self.state.write_text(yaml.safe_dump(fixture))
        path.write_bytes(receipt_frame(state=hashlib.sha256(self.state.read_bytes()).hexdigest(),
                                       player=hashlib.sha256(self.player.read_bytes()).hexdigest()))
        before=path.read_bytes()
        out=audit(self.args(receipt=path))["completion_receipt"]
        self.assertTrue(out["storage_marker_matches"]);self.assertTrue(out["selected_state_sha256_matches"])
        self.assertEqual(out["matching_selected_player_sha256_ids"],[OWNER])
        self.assertIsNone(out["pending_sha256_matches"])
        self.assertEqual(path.read_bytes(),before)
        self.player.write_bytes(player_file(items=[nbt_stack(0,DIAMOND,1)]))
        out=audit(self.args(receipt=path))["completion_receipt"]
        self.assertEqual(out["matching_selected_player_sha256_ids"],[])

    def test_receipt_corrupt_noncanonical_oversized_refused(self):
        inspect=module["inspect_receipt"]
        valid=receipt_frame()
        for bad in [valid[:-1],valid[:-10]+b"0"*10,receipt_frame(tx=TX.upper()),b"x"*513,valid+b"junk"]:
            with self.subTest(bad=bad[:32]),self.assertRaises(AuditError):inspect(bad)

    def test_distinct_resolution_receipt_and_matching_selected_hashes(self):
        def frame(resolution="11111111-2222-3333-4444-555555555555",alignment="before",tx=TX):
            body=(f"version=2\ntransaction={tx}\nresolution={resolution}\nalignment={alignment}\n"
                  f"journal-sha256={'0'*64}\nresolution-sha256={'3'*64}\n"
                  f"state-sha256={hashlib.sha256(self.state.read_bytes()).hexdigest()}\n"
                  f"player-sha256={hashlib.sha256(self.player.read_bytes()).hexdigest()}\n").encode("ascii")
            return body+b"receipt-sha256="+hashlib.sha256(body).hexdigest().encode("ascii")+b"\n"
        encoded=frame();parsed=module["inspect_receipt"](encoded)
        self.assertEqual(parsed["format"],2);self.assertEqual(parsed["kind"],"aligned-before")
        self.assertIn("not ordinary completion",parsed["assessment"])
        path=self.root/"resolution.last";path.write_bytes(encoded)
        # Match only selected hashes; the optional receipt is not a completion proof.
        output=audit(self.args(receipt=path))
        self.assertNotIn("completion_receipt",output)
        self.assertTrue(output["resolution_receipt"]["selected_state_sha256_matches"])
        self.assertEqual(module["inspect_receipt"](frame(alignment="after"))["kind"],"aligned-after")
        for bad in (frame(resolution=TX),frame(alignment="unknown"),encoded[:-1],b"x"*1025):
            with self.assertRaises(AuditError):module["inspect_receipt"](bad)

    def test_receipt_pending_match_only_comparisons(self):
        path=self.root/"transfer-completion.last";pending=self.root/"transfer-intent.pending"
        pending.write_bytes(intent_frame())
        path.write_bytes(receipt_frame(journal=hashlib.sha256(pending.read_bytes()).hexdigest()))
        result=audit(self.args(receipt=path,intent=pending))["completion_receipt"]
        self.assertTrue(result["pending_transaction_matches"]);self.assertTrue(result["pending_sha256_matches"])
        self.assertFalse(result["storage_marker_matches"])
        path.write_bytes(receipt_frame(journal="5"*64))
        self.assertFalse(audit(self.args(receipt=path,intent=pending))["completion_receipt"]["pending_sha256_matches"])

    def test_cli_selected_total_equal_and_no_writes(self):
        before = {p.name: p.read_bytes() for p in self.root.iterdir()}
        p = subprocess.run([sys.executable, str(SCRIPT), "--stopped-copy", "--state", str(self.state),
                            "--player", str(self.player), "--group", GROUP, "--material",
                            DIAMOND, "--expected-total", "16"], capture_output=True, text=True)
        self.assertEqual(p.returncode, 0, p.stderr)
        output = json.loads(p.stdout)
        self.assertEqual(output["comparison"]["result"], "equal_selected_total")
        self.assertEqual(output["current"]["selected_total"], 16)
        self.assertEqual(before, {p.name: p.read_bytes() for p in self.root.iterdir()})

    def test_cli_requires_explicit_stopped_copy(self):
        p = subprocess.run([sys.executable, str(SCRIPT), "--state", str(self.state),
                            "--player", str(self.player), "--group", GROUP,
                            "--material", DIAMOND], capture_output=True, text=True)
        self.assertEqual(p.returncode, 2)
        self.assertFalse(p.stdout)

    def test_top_level_material_count_in_multiple_pages_and_players(self):
        items = [plugin_stack("minecraft:shulker_box", 1, {"minecraft:container": [{"id": DIAMOND, "count": 64}]}),
                 plugin_stack(DIAMOND, 3, {"minecraft:custom_name": "fixture"})] + [None] * 52 + [plugin_stack(DIAMOND, 2)]
        self.state.write_text(yaml.safe_dump(catalog(items, pages=2)))
        self.player.write_bytes(player_file(items=[nbt_stack(0, DIAMOND, 1, True)]))
        other = self.root / (OTHER + ".dat")
        extra = named(9, "EnderItems", bytes([10]) + struct.pack(">i", 1) + nbt_stack(0, DIAMOND, 64))
        other.write_bytes(player_file(OTHER, [nbt_stack(35, DIAMOND, 4)], extra=[extra]))
        output = audit(self.args(player=[self.player, other], expected_total=10))
        self.assertEqual(output["current"]["virtual_count"], 5)
        self.assertEqual(output["current"]["player_main_inventory_count"], 5)
        self.assertEqual(output["current"]["selected_total"], 10)
        group = output["current"]["groups"][0]
        self.assertEqual(group["matching_slots"][-1]["location"], "page:2/slot:0")
        self.assertTrue(group["matching_slots"][0]["has_components"])
        self.assertEqual(group["occupied_stacks_with_components"], 2)

    def test_baseline_rename_and_surplus(self):
        old = self.root / "baseline"; old.mkdir()
        state = old / "state.yml"; state.write_bytes(self.state.read_bytes())
        player = old / self.player.name; player.write_bytes(self.player.read_bytes())
        self.state.write_text(yaml.safe_dump(catalog([plugin_stack()], name="Renamed")))
        self.player.write_bytes(player_file(items=[nbt_stack(0, DIAMOND, 16)]))
        out = audit(self.args(expected_total=None, baseline_state=state, baseline_player=[player]))
        self.assertEqual(out["comparison"]["delta"], 16)
        self.assertEqual(out["comparison"]["result"], "excess")
        self.assertEqual(out["baseline"]["selected_total"], 16)

    def test_manual_shortfall(self):
        out = audit(self.args(expected_total=32))
        self.assertEqual(out["comparison"], {"expected_selected_total": 32, "delta": -16, "result": "shortfall"})

    def test_no_expected_total_does_not_make_comparison(self):
        self.assertNotIn("comparison", audit(self.args(expected_total=None)))

    def test_duplicate_group_rejected(self):
        with self.assertRaises(AuditError):
            audit(self.args(group=[GROUP, GROUP]))

    def test_duplicate_player_rejected(self):
        with self.assertRaises(AuditError):
            audit(self.args(player=[self.player, self.player]))

    def test_unknown_group_refused(self):
        with self.assertRaises(AuditError):
            audit(self.args(group=[OTHER]))

    def test_non_storage_group_refused(self):
        self.state.write_text(yaml.safe_dump(catalog([], kind="CRAFT")))
        with self.assertRaises(AuditError):
            audit(self.args())

    def test_baseline_owner_mismatch(self):
        old = self.root / "baseline"; old.mkdir()
        state = old / "state.yml"; state.write_text(yaml.safe_dump(catalog([plugin_stack()], owner=OTHER)))
        player = old / self.player.name; player.write_bytes(self.player.read_bytes())
        with self.assertRaises(AuditError):
            audit(self.args(expected_total=None, baseline_state=state, baseline_player=[player]))

    def test_baseline_player_set_mismatch(self):
        old = self.root / "baseline"; old.mkdir()
        state = old / "state.yml"; state.write_bytes(self.state.read_bytes())
        player = old / (OTHER + ".dat"); player.write_bytes(player_file(OTHER))
        with self.assertRaises(AuditError):
            audit(self.args(expected_total=None, baseline_state=state, baseline_player=[player]))

    def test_format_two_with_canonical_storage_marker_counted_only(self):
        c=catalog([plugin_stack()])
        c["format"]=2;c["last-recovery-transaction"]="e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe"
        self.state.write_text(yaml.safe_dump(c))
        report=audit(self.args())
        self.assertEqual(report["current"]["selected_total"],16)
        self.assertEqual(report["comparison"]["result"],"equal_selected_total")
        self.assertEqual(report["current"]["storage_transaction_id"],c["last-recovery-transaction"])

    def test_missing_or_ambiguous_format_two_marker_refused(self):
        c=catalog([plugin_stack()]);c["format"]=2
        for changes in ({},{"last-recovery-transaction":"bad"},{"last-recovery-transaction":"E9ED110E-BF6C-4C3A-A9C2-62CC80FD7ABE"}):
            self.state.write_text(yaml.safe_dump(c | changes))
            with self.subTest(changes=changes),self.assertRaises(AuditError):
                audit(self.args())
        self.state.write_text(yaml.safe_dump(catalog([plugin_stack()]) | {"last-recovery-transaction":"e9ed110e-bf6c-4c3a-a9c2-62cc80fd7abe"}))
        with self.assertRaises(AuditError):audit(self.args())

    def test_pending_intent_envelope_only_and_no_writes(self):
        journal = self.root / "transfer-intent.pending";journal.write_bytes(intent_frame())
        before = {p.name:p.read_bytes() for p in self.root.iterdir()}
        out = audit(self.args(intent=journal))["pending_intent"]
        self.assertEqual(out["transaction_id"],TX)
        self.assertEqual(out["page"],1)
        self.assertEqual(out["direction"],"withdraw")
        self.assertEqual(out["player"]["before_sha256"],hashlib.sha256(b"before").hexdigest())
        self.assertIn("NOT verified",out["assessment"])
        self.assertNotIn("before",out["player"])
        self.assertEqual(before,{p.name:p.read_bytes() for p in self.root.iterdir()})

    def test_pending_intent_corrupt_or_unselected_evidence_refused(self):
        journal=self.root/"transfer-intent.pending"
        valid=intent_frame()
        for bad in (valid[:-1],valid[:-32]+b"x"*32,intent_frame(version=2),intent_frame(direction=3),
                    intent_frame(page=1),intent_frame(group=OTHER),intent_frame(player=OTHER),intent_frame(prior=TX),
                    intent_frame(before=b"x",after=b"x"),intent_frame(before=b"",after=b"x")):
            journal.write_bytes(bad)
            with self.subTest(length=len(bad)),self.assertRaises(AuditError):
                audit(self.args(intent=journal))
            self.assertEqual(journal.read_bytes(),bad)

    def test_unknown_player_version_rejected(self):
        self.player.write_bytes(player_file(version=5022))
        with self.assertRaises(AuditError):
            audit(self.args())

    def test_unknown_item_version_or_missing_count_rejected(self):
        for changed in ({"DataVersion": 5022}, {"count": None}, {"count": True}, {"count": -1}):
            self.state.write_text(yaml.safe_dump(catalog([plugin_stack() | changed])))
            with self.subTest(changed=changed), self.assertRaises(AuditError):
                audit(self.args())

    def test_mixed_legacy_item_fields_refused(self):
        with self.assertRaises(AuditError):
            inspect_state(yaml.safe_dump(catalog([plugin_stack() | {"amount": 1}])).encode(), [GROUP], DIAMOND)

    def test_unexpected_inventory_length_refused(self):
        c = catalog([]);c["networks"][GROUP]["items"] = [None]
        with self.assertRaises(AuditError):
            inspect_state(yaml.safe_dump(c).encode(), [GROUP], DIAMOND)

    def test_yaml_duplicate_and_alias_rejected(self):
        for bad in (b"format: 1\nformat: 1\n", b"format: 1\nnetworks: &a {}\nother: *a\n"):
            with self.subTest(bad=bad), self.assertRaises(AuditError):
                inspect_state(bad, [GROUP], DIAMOND)

    def test_yaml_unsafe_tags_and_base60_numbers_refused(self):
        for scalar in ("1:23:45", "1:23.5", "0123", "0x10", "9" * 100):
            payload=f"format: 1\nnetworks: {{}}\nextra: {scalar}\n".encode()
            with self.subTest(scalar=scalar), self.assertRaises((AuditError, yaml.YAMLError)):
                inspect_state(payload, [GROUP], DIAMOND)
        with self.assertRaises(yaml.YAMLError):
            inspect_state(b"format: 1\nnetworks: !!python/object/apply:os.system ['echo not-run']\n", [GROUP], DIAMOND)

    def test_yaml_excessive_scalar_refused(self):
        with self.assertRaisesRegex(AuditError, "scalar"):
            inspect_state(b"format: 1\nnetworks: {}\nextra: " + b"a" * (1024*1024+1), [GROUP], DIAMOND)

    def test_cli_malformed_gzip_refuses_without_json(self):
        self.player.write_bytes(b"not gzip")
        p = subprocess.run([sys.executable, str(SCRIPT), "--stopped-copy", "--state", str(self.state),
                            "--player", str(self.player), "--group", GROUP,
                            "--material", DIAMOND], capture_output=True, text=True)
        self.assertEqual(p.returncode, 2)
        self.assertFalse(p.stdout)
        self.assertIn("refused", p.stderr)

    def test_wrong_player_identity_rejected(self):
        with self.assertRaises(AuditError):
            inspect_player(player_file(OTHER), OWNER, DIAMOND)

    def test_nbt_duplicate_slot_and_out_of_scope_slot_rejected(self):
        for items in ([nbt_stack(0, DIAMOND, 1), nbt_stack(0, DIAMOND, 1)],
                      [nbt_stack(100, DIAMOND, 1)]):
            with self.subTest(items=items), self.assertRaises(AuditError):
                inspect_player(player_file(items=items), OWNER, DIAMOND)

    def test_nbt_duplicate_compound_key_rejected(self):
        additional = named(3, "DataVersion", struct.pack(">i", 5023))
        with self.assertRaises(AuditError):
            read_nbt(player_file(extra=[additional]))

    def test_nbt_trailing_and_truncated_rejected(self):
        with self.assertRaises(AuditError):
            read_nbt(player_file(trailing=b"x"))
        with self.assertRaises(AuditError):
            read_nbt(gzip.compress(b"\x0a\x00\x00\x03"))

    def test_nbt_oversized_list_refused(self):
        raw = named(10, "", compound(named(9, "Inventory", b"\x0a" + struct.pack(">i", 500001))))
        with self.assertRaises(AuditError):
            read_nbt(gzip.compress(raw))

    def test_symlink_and_directory_refused(self):
        with self.assertRaises(AuditError):
            read_file(self.root)
        sym = self.root / "symlink"
        try:
            sym.symlink_to(self.state)
        except (OSError, NotImplementedError):
            self.skipTest("symlink not available")
        with self.assertRaises(AuditError):
            read_file(sym)

    def test_changed_input_detected_on_recheck(self):
        real = module["read_file"]
        seen = {}
        def changed(path):
            result = real(path)
            seen[path] = seen.get(path, 0) + 1
            if seen[path] == 2:
                return result[0], result[1], "different"
            return result
        with patch.dict(audit.__globals__, {"read_file": changed}):
            with self.assertRaisesRegex(AuditError, "changed"):
                audit(self.args())


if __name__ == "__main__":
    unittest.main()
