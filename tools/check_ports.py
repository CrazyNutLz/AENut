"""Read stopped synthetic AE test worlds only. Uses Crucible nut/tests cold NBT reader."""
import re
import struct
from decimal import Decimal
import hashlib
from pathlib import Path


def require(ok, what):
    if not ok:
        raise ValueError(what)


def cell(value, ident, entries):
    tag = value[b"tag"]
    require(value == {b"id": ident, b"Count": 1, b"Damage": 0, b"tag": tag}, "wrong FILL cell")
    seen = set()
    for i in range(entries):
        n = str(i).encode("ascii")
        entry = tag[b"#" + n]
        kind = entry[b"tag"][b"NutKind"]
        require(1 <= kind <= 256 and kind not in seen and tag[b"@" + n] == 24576
                and entry == {b"Craft": 0, b"Cnt": 24576, b"id": 1, b"Count": 0,
                              b"tag": {b"NutKind": kind}, b"Damage": 0, b"Req": 0}, "changed item or amount")
        seen.add(kind)
    if entries:
        require(tag[b"ic"] == 24576 * entries and tag[b"it"] == entries and len(tag) == 2 + entries * 2,
                "wrong ME totals")
    else:
        require(not tag, "unexpected second FILL cell contents")
    return seen


def verify(folder: Path, text, cold, elapsed, first_transfer=None, *, endurance=False):
    import ae_check
    require(folder.resolve() == folder and folder.name.startswith("nut-pack-hP")
            and (folder / ".isolated").read_text() == "256" and (folder / ".matrix").read_text() == "restart"
            and (folder / ".industry15").read_text() == ("2" if cold else "1")
            and "Stopping server" in text and "NutMatrix COMPLETE" in text and "NutMatrix FAILED" not in text,
            "require stopped industrial fixture")
    ids = ae_check.registry(folder / "World", False)
    logs = re.findall(r"AENutFill tick=(-?\d+) grids=64 moved=(\d+) min=(\d+) max=(\d+) charge=([\d.E]+) digest=(-?\d+)", text)
    require(not (endurance and cold), "unsupported combination")
    fresh = [1390, 5300, 7200, 14400, 18800, 25000, -1] if endurance else [1390, 5300, -1]
    require([int(row[0]) for row in logs] == ([180, 490, 1310, -1] if cold else fresh), "fill checkpoints")
    if endurance:
        require(len({row[5] for row in logs[2:]}) == 1, "blocked inventory changed")
    # Observe the existing activation phase on separate EMPTY grids.
    # In FILL the transfer begins 140+d ticks later. Never infer the
    # expected phase from the FILL counts being checked.
    require(cold or first_transfer in (841, 842), "unobserved activation tick")
    idle = Decimal("230.46875")
    for row in logs:
        tick = int(row[0])
        now = elapsed + 1 if tick < 0 else tick
        received = [1253376 if cold else min(1253376, (now - first_transfer - 140 - n) * 256) for n in range(64)]
        if not cold:
            expected = sum(max(0, 16000000 - idle * (now - 950 - d) - 10 * value)
                           for d, value in enumerate(received))
            require(Decimal(row[4]) == expected, "FILL charge at " + str(now))
        require(tuple(map(int, row[1:4])) == (sum(received), min(received), max(received)), "unexpected ME progress")
    signature = hashlib.sha256()
    total = 0.0
    digest = 1
    charges = []
    for d in range(64):
        tag = ae_check.snapshot(folder / "World", d)
        tiles = {(t[b"x"], t[b"y"], t[b"z"]): t for t in tag[b"TileEntities"]}
        require(len(tiles) == len(tag[b"TileEntities"]), "duplicate tile")
        index = ae_check.sections(tag[b"Sections"])
        power, drive, port = (tiles[x, 218, 7] for x in range(6, 9))
        for i, kind in enumerate((ids.power_tile, b"BlockDrive", b"BlockIOPort")):
            pos = (6 + i, 218, 7)
            block, meta = ae_check.block(index, *pos)
            require(tiles[pos][b"id"] == kind and block == ids.blocks[i] and 0 <= meta <= (8 if not i else 0),
                    "missing FILL block")
        eu = power[b"internalCurrentPower"]
        require(eu == 0 if endurance else 0 < eu < 16000000, "FILL charge")
        if not cold:
            require(eu == max(0, 16000000 - idle * (elapsed + 1 - 950 - d) - 10 * 1253376), "FILL grid energy")
        total += eu
        charges.append(eu)
        require(port[b"OPERATION_MODE"] == b"FILL" and port[b"FULLNESS_MODE"] == b"FULL"
                and not any(port[b"moveQueue"]), "FILL mode")
        for part, occupied, count in ((drive, 8, 10), (port, 2, 12)):
            inv = part[b"inv"]
            require(len(inv) == count and all(bool(inv[b"item%d" % i]) == (i < occupied)
                                               for i in range(count)), "moved cell")
        require(port[b"cells"] == {b"#%d" % i: port[b"inv"][b"item%d" % i] for i in range(2)},
                "different I/O port inventory and cell contents")
        moved = cell(port[b"cells"][b"#0"], ids.item, 51)
        cell(port[b"cells"][b"#1"], ids.item, 0)
        for i in range(8):
            value = drive[b"inv"][b"item%d" % i]
            original = set(range(32 * i + 1, 32 * i + 33))
            left = original - moved
            require(cell(value, ids.item, len(left)) == left, "individual drive contents")
        signature.update(bytes(int(j in moved) for j in range(1, 257)))
        for j in range(1, 257):
            digest = (31 * digest + (24576 if j in moved else 0)) & 0xffffffffffffffff
    digest = struct.unpack(">q", struct.pack(">Q", digest))[0]
    require(digest == int(logs[-1][5]) and total == float(logs[-1][4]), "shutdown and disk differ")
    return dict(grids=64, moved=64 * 1253376, checked=64 * 256 * 24576, charge=total, charges=charges,
                signature=signature.hexdigest(), digest=digest, checkpoints=logs)


def empty_startup(text, old_text, elapsed):
    """Predict the FILL start using only the separate EMPTY networks.

    In this controllerless fixture EnergyGridCache and PathGridCache are
    updated in Grid.caches.values() order. A first-tick drain can precede
    the initial channel calculation. Require one common phase across all
    128 EMPTY meters, including t100 before the first FILL observation.
    No per-grid fitting, rounding or tolerance.
    """
    import ae_check
    import candidate_check

    prior = candidate_check.final_readings(old_text)
    require(ae_check.states(text, 16, 8, 16000000, "aeLoaded") == prior,
            "wrong EMPTY charge or clock on cold load")
    epochs = {data[0] for data in prior.values()}
    require(len(epochs) == 1 and elapsed > 0, "inconsistent cold clocks")
    epoch, = epochs
    start = sum(Decimal(str(q)) for _, values in prior.values() for q in values)
    idle = Decimal("87.34375")
    # Dense battery + drive + four ports, five channel consumers.
    usage = Decimal(10)
    fee = 6 * 5 * usage / 128
    rows = re.findall(r"NutMatrix ae round=\d+ grids=\d+ delivered=66978048 finished=512 charge=([0-9.E+]+)"
                      r" ports=4 items=16744704,16744576,16744448,16744320(?: mid=0)? tick=(\d+)", text)
    require([int(t) for _, t in rows] == [100, 1100, 1650], "cold EMPTY inventory trace")
    extra = Decimal(rows[0][0]) - (start - 128 * idle * 99)
    require(extra in (0, 128 * fee), "unexpected EMPTY startup channel charge")
    shift = int(extra != 0)
    for amount, tick in rows:
        require(Decimal(amount) == start - 128 * (idle * (int(tick) - 1) - shift * fee),
                "cold EMPTY trace drift")

    def exact(d, ticks, values):
        require(len(values) == 8, "incomplete EMPTY checkpoint")
        for init, actual in zip(prior[d][1], values):
            require(Decimal(str(init)) - Decimal(str(actual)) == idle * ticks - shift * fee,
                    "cold EMPTY meter drift " + str(d))

    samples = re.findall(r"NutProbe aeStored index=(\d+) clock=(\d+) energy=([0-9,.E+]+)", text)
    want = {(d, t) for d in range(16) for t in range(400, 1601, 400)}
    for index, clock, values in samples:
        d, tick = int(index), int(clock) - epoch
        require((d, tick) in want, "unexpected cold checkpoint")
        want.remove((d, tick))
        # In this fixture WorldSaveEvent is before the next grid update.
        exact(d, tick - 1, values.split(","))
    require(not want, "missing cold checkpoint")
    last = candidate_check.final_readings(text)
    for d, (clock, values) in last.items():
        require(clock - epoch == elapsed, "cold stop clock")
        exact(d, elapsed, values)
    return epoch, shift


def reload_balance(text, old_text, old, new):
    """Check all 64 pre-tick readings, idle units and the stopped inventory across a cold load."""
    old_clock, shift = empty_startup(text, old_text, new["elapsed"])
    for name in ("grids", "moved", "checked", "signature", "digest"):
        require(old[name] == new[name], "FILL reload changed " + name)
    samples = re.findall(r"NutFillLoaded index=(\d+) tick=(\d+) clock=(\d+) charge=([0-9.E+]+)", text)
    require(len(samples) == 64 and sorted(int(s[0]) for s in samples) == list(range(64)),
            "incomplete cold FILL readings")
    idle = Decimal("230.46875")
    # Dense battery + drive + one port. Both consumers use one channel.
    once = shift * Decimal(3 * 2 * 10) / 128
    consumed = []
    for i, tick, clock, amount in samples:
        d = int(i)
        require(int(tick) == 0 and int(clock) == old_clock, "late FILL reload observation " + i)
        start = Decimal(old["charges"][d])
        end = Decimal(new["charges"][d])
        require(start == Decimal(amount), "FILL reload did not restore exact energy " + i)
        length, rem = divmod(start - end + once, idle)
        require(rem == 0 and length == new["elapsed"] > 0, "invalid idle cost " + i)
        consumed.append(int(length))
    points = new["checkpoints"]
    require(all(int(row[5]) == old["digest"] for row in points), "FILL reload inventory drift")
    require(Decimal(points[0][4]) == Decimal(old["charge"]) - 64 * (idle * 179 - once), "first FILL charge")
    for earlier, later in zip(points, points[1:]):
        stop = int(later[0])
        delta = (new["elapsed"] + 1 if stop < 0 else stop) - int(earlier[0])
        require(Decimal(earlier[4]) - Decimal(later[4]) == idle * 64 * delta, "FILL idle delta")
    return dict(restored=len(samples), firstChannelDelay=shift, minIdle=min(consumed), maxIdle=max(consumed), totalIdle=sum(consumed))
