#!/usr/bin/env python3
"""Read the two detached native-fixture artifacts, not a production codec."""
import json
import struct
import sys
from pathlib import Path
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
        if tag == 3:
            return self.number(">i")
        if tag == 4:
            return self.number(">q")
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
        assert "gladiatorsarius/coworld/common/hash/BlockCapture.class" in jar.namelist()
        assert "gladiatorsarius/coworld/common/hash/ScheduledTickCapture.class" in jar.namelist()
        assert all("gladiatorsarius/coworld/validation/" not in path for path in jar.namelist())
    print("COWORLD_NATIVE_CAPTURE package: validated production jar excludes fixture")


if __name__ == "__main__":
    evidence, libs = map(Path, sys.argv[1:])
    verify_capture(Reader(evidence / "before.canonical").root(), Reader(evidence / "after.canonical").root())
    verify_report(evidence / "report.xml")
    verify_production_jar(libs)
