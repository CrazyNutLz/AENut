"""Check stopped disposable StockingProbe worlds. No production inputs."""
from decimal import Decimal
import re


def require(ok, reason):
    if not ok:
        raise ValueError(reason)


def verify(folder, text, elapsed):
    import ae_check
    require(folder.resolve() == folder and folder.name.startswith("nut-pack-hPL")
            and (folder / ".isolated").read_text() == "256" and (folder / ".industry15").read_text() == "1"
            and (folder / ".matrix").read_text() == "restart"
            and "Stopping server" in text and "NutMatrix COMPLETE" in text and "NutMatrix FAILED" not in text,
            "not a stopped stocking-bus fixture")
    rows = re.findall(r"NutStock tick=(-?\d+) id=(\d+) buses=16 calls=(\d+) debited=(\d+) power=([\d,.E]+)", text)
    require([int(r[0]) for r in rows] == [5800, 6000, 15640, 25600, -1] and len({r[1] for r in rows}) == 1,
            "bus checkpoints")
    powers = [[Decimal(n) for n in row[4].split(",")] for row in rows]
    require(all(len(r) == 16 for r in powers), "missing battery")
    idle = {(x - y) / 200 for x, y in zip(powers[0], powers[1])}
    require(len(idle) == 1 and min(idle) > 0, "unstable idle drain")
    idle, = idle
    # Original-version baseline for these controllerless grids. This also
    # checks the initial 16,000,000 AE and staggered supply, before costing
    # any recipe. Never calibrate away a candidate idle or startup delta.
    require(idle == Decimal("230.46875"), "stocking baseline drift")
    for n, stored in enumerate(powers[0]):
        require(stored == 16000000 - idle * (5800 - 5360 - n), "stocking initial charge")
    for row, charges in zip(rows, powers):
        tick = int(row[0])
        now = elapsed + 1 if tick < 0 else tick
        cycles = max(0, min(now, 25200) - 6800) // 20
        units = 8 * (cycles // 2)
        require(int(row[2]) == 16 * cycles and int(row[3]) == 16 * units, "stocking receipt")
        for n, current in enumerate(charges):
            require(current == powers[0][n] - idle * (now - 5800) - 10 * units, "stocking AE bill")
    ids = ae_check.registry(folder / "World", False)
    for d in range(16):
        chunk = ae_check.snapshot(folder / "World", 64 + d)
        tiles = {(r[b"x"], r[b"y"], r[b"z"]): r for r in chunk[b"TileEntities"]}
        require(len(tiles) == len(chunk[b"TileEntities"]), "duplicate tile")
        power, drive, bus = (tiles[x, 218, 7] for x in (6, 7, 8))
        require(power[b"id"] == ids.power_tile and drive[b"id"] == b"BlockDrive"
                and Decimal(str(power[b"internalCurrentPower"])) == powers[-1][d], "stocking drive battery")
        require(bus[b"id"] == b"BaseMetaTileEntity" and bus[b"mID"] == int(rows[0][1])
                and bus[b"mFacing"] == 4 and not bus[b"Inventory"] and not bus[b"autoStock"]
                and bus[b"version"] == 1 and not bus[b"additionalConnection"], "stocking bus settings")
        slots = bus[b"slots"]
        require([s[b"index"] for s in slots] == list(range(16)), "stocking slot order")
        for j, slot in enumerate(slots):
            kind = 1 + 32 * (j // 2) if j % 2 == 0 else 257 + j // 2
            require(slot[b"config"] == {b"id": 1, b"Count": 1, b"Damage": 0, b"tag": {b"NutKind": kind}},
                    "stocking bus filter")
            # GT persists the last simulated recipe view independently of
            # cell contents. The cached stack has vanilla byte Count. Its
            # pre-debit extractedAmount must never be counted as inventory.
            view = {b"index": j, b"config": slot[b"config"]}
            if j % 2 == 0:
                view[b"extracted"] = {**slot[b"config"], b"Count": (24576 - 460) & 255}
                view[b"extractedAmount"] = 24576 - 459
            require(slot == view, "changed stocking view")
        inv = drive[b"inv"]
        require(len(inv) == 10 and not inv[b"item8"] and not inv[b"item9"], "unexpected drive inventory")
        for cell in range(8):
            obj = inv[b"item%d" % cell]
            require(obj[b"id"] == ids.item and obj[b"Count"] == 1 and obj[b"Damage"] == 0, "stocking cell")
            tag = obj[b"tag"]
            require(tag[b"ic"] == 32 * 24576 - 460 and tag[b"it"] == 32 and len(tag) == 66, "cell ledger")
            seen = set()
            for k in range(32):
                stack = tag[b"#%d" % k]
                item = stack[b"tag"][b"NutKind"]
                qty = 24576 - (460 if item % 32 == 1 else 0)
                require(stack == {b"Craft": 0, b"Cnt": qty, b"id": 1, b"Count": 0, b"tag": {b"NutKind": item},
                                  b"Damage": 0, b"Req": 0} and tag[b"@%d" % k] == qty, "stocking item quantity")
                seen.add(item)
            require(seen == set(range(32 * cell + 1, 32 * cell + 33)), "changed filters or transfers")
    return dict(buses=16, cycles=920, calls=14720, simulatedSlots=235520,
                chargedItems=58880, debitedAE=588800, idle=float(idle), stored=100663296-58880)
