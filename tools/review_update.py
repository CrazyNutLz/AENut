"""Compare local dependency copies. Only a byte-identical candidate passes."""
import argparse
import hashlib
from pathlib import Path
import re
import zipfile

TARGETS = {
    "ae": ("f66e1d5db3496a209f48e6264c566264c50b0f00f071e2a29efc93611696dbea", (
        "appeng/tile/storage/TileIOPort", "appeng/util/item/PrioritizedNetworkItemList",
        "appeng/helpers/PatternHelper", "appeng/helpers/UltimatePatternHelper",
        "appeng/me/cache/CraftingGridCache", "appeng/util/item/NetworkItemList", "appeng/util/inv/ItemListIgnoreCrafting",
        "appeng/util/item/HashBasedItemList", "appeng/util/item/MeaningfulItemIterator",
        "appeng/util/item/AEItemDef", "appeng/util/item/AEItemStack",
        "appeng/me/storage/NetworkInventoryHandler", "appeng/api/storage/")),
    "fastutil": ("9094ae67d01d0ad246f886f11ad557fc2e79c72cbf3feed83e1512a8ae90a74a", (
        "it/unimi/dsi/fastutil/objects/ObjectOpenHashSet",
        "it/unimi/dsi/fastutil/objects/ReferenceOpenHashSet", "it/unimi/dsi/fastutil/HashCommon")),
    "loader": ("ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318", (
        "com/gtnewhorizon/gtnhmixins/", "org/spongepowered/asm/mixin/")),
}


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def relevant(path, targets):
    result = {}
    with zipfile.ZipFile(path) as archive:
        for member in archive.infolist():
            if not member.filename.endswith(".class"):
                continue
            full = member.filename
            name = re.sub("^META-INF/versions/[0-9]+/", "", full[:-6])
            if not any(name.startswith(p) if p.endswith("/") else name == p or name.startswith(p + "$")
                       for p in targets):
                continue
            if full in result or member.file_size > 16 * 1024 * 1024 or len(result) >= 16000:
                raise ValueError("duplicate or unexpected class")
            with archive.open(member) as stream:
                result[full] = hashlib.file_digest(stream, "sha256").hexdigest()
    return result


def review(kind, old, new):
    expected, targets = TARGETS[kind]
    if digest(old) != expected:
        raise ValueError("wrong reference")
    same = digest(new) == expected
    before, after = relevant(old, targets), relevant(new, targets)
    if not before:
        raise ValueError("empty reference group")
    diff = sorted(k for k in before.keys() | after.keys() if before.get(k) != after.get(k))
    print(kind, "reference", len(before), "candidate", len(after), "selected changes", len(diff))
    for key in diff[:20]:
        if re.fullmatch(r"[a-zA-Z0-9_./$-]+", key):
            print("removed" if key not in after else "added" if key not in before else "changed", key)
    if not same or diff:
        print("STOP. Keep AENut inactive. Review and isolate the new pack even when no selected class changed.")
        return 1
    print("PASS. Exact reference for this one dependency only.")
    return 0


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("kind", choices=TARGETS)
    parser.add_argument("reference", type=Path)
    parser.add_argument("candidate", type=Path)
    arguments = parser.parse_args()
    raise SystemExit(review(arguments.kind, arguments.reference, arguments.candidate))
