#!/usr/bin/env python3
"""Read the two detached native-fixture artifacts, not a production codec."""
import json
import struct
import sys
from pathlib import Path
from uuid import UUID
from xml.etree import ElementTree
from zipfile import ZipFile

LAMP = "minecraft:redstone_lamp"


class Reader:
    def __init__(self, path):
        assert 0 < path.stat().st_size < 16 * 1024 * 1024, path
        self.data = memoryview(path.read_bytes())
        self.offset = 0

    def take(self, size):
        stop = self.offset + size
        assert size >= 0 and stop <= len(self.data), (self.offset, size)
        data = self.data[self.offset:stop]
        self.offset = stop
        return data

    def number(self, form):
        return struct.unpack(form, self.take(struct.calcsize(form)))[0]

    def text(self):
        return self.take(self.number(">I")).tobytes().decode("utf-8")

    def value(self):
        tag = self.number(">B")
        primitives = {1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}
        if tag in primitives:
            return self.number(primitives[tag])
        if tag == 7:
            return bytes(self.take(self.number(">I")))
        if tag in (11, 12):
            form = ">i" if tag == 11 else ">q"
            return [self.number(form) for _ in range(self.number(">I"))]
        if tag == 8:
            return self.text()
        if tag == 9:
            return [self.value() for _ in range(self.number(">I"))]
        if tag == 10:
            fields = {}
            for _ in range(self.number(">I")):
                key = self.text()
                assert key not in fields, key
                fields[key] = self.value()
            assert list(fields) == sorted(fields, key=lambda key: key.encode("utf-8"))
            return fields
        raise AssertionError(f"unexpected fixture type {tag}")

    def root(self):
        root = self.value()
        assert self.offset == len(self.data)
        return root


def pos(row):
    return row["x"], row["y"], row["z"]


def verify_blocks(capture, expected_lamps):
    blocks = capture["blocks"]
    assert 0 < capture["sections"] <= 32
    assert len(blocks) == capture["sections"] * 16 * 16 * 16
    found = {}
    for i, block in enumerate(blocks):
        assert pos(block) == (i % 16, capture["min_y"] + i // 256, i // 16 % 16)
        x, y, z = pos(block)
        absolute = (16 * capture["chunk_x"] + x, y, 16 * capture["chunk_z"] + z)
        if absolute in expected_lamps:
            assert block["state"] == LAMP
            found[absolute] = block["properties"]["lit"]
    assert found == expected_lamps, found


def lamp_ticks(capture, selected):
    entries = [row for row in capture["block_ticks"] if row["target"] == LAMP and pos(row) in selected]
    result = {pos(row): row for row in entries}
    assert len(result) == len(entries), entries
    return result


def verify_capture(before, after):
    for key in ("chunk_x", "chunk_z", "min_y", "sections", "primary", "control", "primary_ticking"):
        assert before[key] == after[key], key
    primary, control = pos(after["primary"]), pos(after["control"])
    assert primary != control
    due = after["primary"]["due_tick"]
    assert before["level_tick"] + 1 == after["level_tick"] == due
    assert before["server_tick"] + 1 == after["server_tick"]
    assert after["primary_ticking"] in (0, 1)
    assert before["due_start_server_tick"] == -1 and before["due_start_level_tick"] == -1
    assert after["due_start_server_tick"] == after["server_tick"]
    assert due - 1 <= after["due_start_level_tick"] <= due
    verify_blocks(before, {primary: "true", control: "true"})
    verify_blocks(after, {primary: "false", control: "true"})
    before_ticks = lamp_ticks(before, {primary, control})
    after_ticks = lamp_ticks(after, {primary, control})
    assert set(before_ticks) == {primary, control}
    assert set(after_ticks) == {control}
    assert before_ticks[primary]["due_tick"] == due
    assert after_ticks[control]["due_tick"] == after["control"]["due_tick"] > due
    assert before_ticks[control] == after_ticks[control]
    print(f"COWORLD_NATIVE_CAPTURE readback: two tail artifacts, level ticks {due - 1}/{due}, "
          f"consuming tick started at level tick {after['due_start_level_tick']} and server tick {after['server_tick']}; "
          f"{len(after['blocks'])} ordered block rows each; primary consumed, future control unchanged")


def verify_full_root(root, witness):
    keys = {"hash_format", "dimension", "chunk_x", "chunk_z", "blocks", "block_entities", "entities",
            "block_ticks", "fluid_ticks", "redstone", "random", "mod_data", "extra"}
    assert root.keys() == keys, root.keys()
    assert root["hash_format"] == 1
    for key in ("dimension", "chunk_x", "chunk_z", "blocks", "block_ticks"):
        assert root[key] == witness[key], key
    assert root["redstone"] == root["mod_data"] == {}
    rng = root["random"].copy()
    assert struct.pack(">d", rng.pop("next_next_gaussian")) == bytes.fromhex("8000000000000000")
    assert rng == {"kind": "legacy", "seed": 41, "have_next_next_gaussian": 0, "position_state": -17}
    chest = [entry for entry in root["block_entities"] if pos(entry) == pos(witness["chest"])]
    assert len(chest) == 1, chest
    assert chest[0]["data"]["id"] == "minecraft:chest", chest
    assert not {"x", "y", "z", "keepPacked"} & chest[0]["data"].keys(), chest
    content = chest[0]["data"]
    name = content["CustomName"]
    assert name == "CoWorld fixture chest" or (isinstance(name, dict) and name.get("text") == "CoWorld fixture chest"), name
    inventory = {(entry["Slot"], entry["id"], entry["count"]) for entry in content["Items"]}
    second = (witness["chunk_x"] * 16 + 8, witness["chest"]["y"] + 12, witness["chunk_z"] * 16 + 6)
    second_row = [row for row in root["block_entities"] if pos(row) == second]
    assert len(second_row) == 1 and second_row[0]["data"]["id"] == "minecraft:chest", second_row
    assert len(content["Items"]) == 2 and inventory == {(4, "minecraft:diamond", 3), (19, "minecraft:copper_ingot", 2)}, inventory
    print("COWORLD_NATIVE_BLOCK_ENTITY_STAGE canonical named chest and both nonempty item stacks")
    assert len(root["entities"]) == 1
    assert root["entities"][0]["uuid"] == UUID(witness["stand_uuid"]).bytes
    assert root["entities"][0]["data"]["id"] == "minecraft:armor_stand"
    assert root["entities"][0]["data"]["Rotation"][0] == 360.0
    assert root["entities"][0]["data"]["ShowArms"] == 1
    fluid = [entry for entry in root["fluid_ticks"] if pos(entry) == pos(witness["fluid"])]
    assert len(fluid) == 1, fluid
    assert fluid[0]["due_tick"] == witness["fluid"]["due_tick"] > witness["level_tick"]
    assert fluid[0]["target"] == "minecraft:water", fluid
    extra = root["extra"]
    assert extra.keys() == {"block_events", "chunk_status", "inhabited_time", "light_correct", "sub_tick_count",
                            "biomes", "light", "heightmaps"}, extra.keys()
    assert extra["chunk_status"] == "minecraft:full" and extra["light_correct"] in (0, 1)
    assert len(extra["biomes"]) == witness["sections"]
    for section, biome in enumerate(extra["biomes"]):
        assert biome["y"] == witness["min_y"] + section * 16
        assert len(biome["data"]) == 64 and all(0 <= cell < len(biome["palette"]) for cell in biome["data"])
    mixed = extra["biomes"][(7 - witness["min_y"]) // 16]
    assert mixed["palette"] == ["minecraft:desert", "minecraft:plains"], mixed
    assert mixed["data"] == [0 if i == 45 else 1 for i in range(64)], mixed
    above = extra["biomes"][(7 - witness["min_y"]) // 16 + 1]
    assert mixed["y"] == 0 and above["y"] == 16, (mixed, above)
    assert above["palette"] == ["minecraft:desert", "minecraft:plains"], above
    assert above["data"] == [1 if i == 11 else 0 for i in range(64)], above
    print("COWORLD_NATIVE_SECTION_STAGE two distinct asymmetric biome rows at section Y 0 and 16")
    assert all(len(section["data"]) == 2048 for section in extra["light"])
    lights = [(row["y"], row["layer"]) for row in extra["light"]]
    assert lights == sorted(set(lights)), lights
    assert {kind for _, kind in lights} == {"block", "sky"}, lights
    assert any(y < witness["min_y"] for y, _ in lights), lights
    assert len(lights) < (witness["sections"] + 2) * 2, lights
    maps = {row["type"]: row["data"] for row in extra["heightmaps"]}
    assert "WORLD_SURFACE_WG" not in maps and "WORLD_SURFACE" in maps, maps.keys()
    words = maps["WORLD_SURFACE"]
    assert witness["sections"] == 24 and len(words) == 37, (witness["sections"], len(words))
    cell = 13 * 16 + 4
    transposed = 4 * 16 + 13
    unpack = lambda index: (words[index // 7] >> (9 * (index % 7))) & 511
    assert unpack(cell) + witness["min_y"] == 64 and unpack(transposed) + witness["min_y"] < 64
    print("COWORLD_NATIVE_HEIGHTMAP_STAGE canonical x=4,z=13 first available Y64, transposed lower")
    print(f"COWORLD_NATIVE_CAPTURE full root: gameTime {witness['level_tick']}, 13 fields, real armor stand and "
          f"chest, pending fluid tick, {len(extra['biomes'])} biome sections, {len(extra['light'])} light layers; "
          "RNG partition is fixture input only")


def verify_report(report):
    root = ElementTree.parse(report).getroot()
    cases = root.findall(".//testcase")
    assert cases, "empty GameTest report"
    assert all(case.find(problem) is None for case in cases for problem in ("failure", "error", "skipped")), cases
    names = [case.attrib["name"] for case in cases]
    listed = [name for name in names if "records_native_blocks_and_pending_ticks" in name.lower()]
    assert len(listed) <= 1, listed
    print(f"COWORLD_NATIVE_CAPTURE GameTest report: {len(cases)} case(s) {names}, no failure recorded; "
          f"fixture case listed {bool(listed)}")


def verify_production_jar(libs):
    jars = [p for p in libs.glob("coworld-*.jar") if not p.stem.endswith(("-sources", "-dev"))]
    assert len(jars) == 1, jars
    with ZipFile(jars[0]) as jar:
        meta = jar.read("fabric.mod.json")
        assert json.loads(meta)["id"] == "coworld"
        assert b"coworld_native_capture_validation" not in meta
        assert "gladiatorsarius/coworld/common/hash/ChunkSnapshotCapture.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/BlockSnapshotRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ChunkSectionRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ChunkLightRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ChunkHeightmapRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ChunkBlockEntityRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/SnapshotArmorStandRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/NativeScheduledTickBoundary.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/NativeScheduledQueueRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ScheduledTickCapture.class" in jar.namelist()
        assert all("gladiatorsarius/coworld/validation/" not in path for path in jar.namelist())
        assert "coworld-block-event-fixture.mixins.json" not in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkMetadataRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkBiomeRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkBlockRestore.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkSnapshotInstall.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkDeltaInstall.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ResidentChunkLightBoundary.class" in jar.namelist()
    print("COWORLD_NATIVE_CAPTURE package: validated production jar excludes fixture")


if __name__ == "__main__":
    evidence, libs = map(Path, sys.argv[1:])
    before, after = (Reader(evidence / f"{phase}.canonical").root() for phase in ("before", "after"))
    verify_capture(before, after)
    for phase, witness in (("before", before), ("after", after)):
        root = Reader(evidence / f"{phase}.full.canonical").root()
        verify_full_root(root, witness)
        slot, = [row for row in root["blocks"] if pos(row) == (7, 37, 9)]
        assert slot["state"] == ("minecraft:stone" if phase == "before" else "minecraft:andesite") and not slot["properties"]
        rows = root["extra"]["block_events"]
        if phase == "before":
            assert [(pos(row), row["block"], row["param_a"], row["param_b"]) for row in rows] == [
                (pos(witness["chest"]), "minecraft:chest", 1, 2),
                (pos(witness["chest"]), "minecraft:chest", 1, 0),
            ], rows
        else:
            assert rows == [], rows
    print("COWORLD_NATIVE_BLOCK_EVENT_RESTORE canonical readback: [2, 0] at one chest before, no rows after")
    verify_report(evidence / "report.xml")
    verify_production_jar(libs)
