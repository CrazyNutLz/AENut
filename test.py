"""Run without FML, without a world and without replacing any input archive."""
import json
import os
import subprocess
import tempfile
import zipfile
from pathlib import Path

from build import ROOT, OUT, PKG, parser, build, compile_java, dependencies

SRC = ROOT / "src/test/extensions"


def run(tmp, cp, name, *args, flags=()):
    subprocess.run(["java", "-ea", "-Xmx512m", "-XX:ActiveProcessorCount=2", *flags, "-cp",
                    os.pathsep.join(map(str, cp)), name, *map(str, args)], cwd=tmp, check=True)


def check_fastutil(tmp, jar, library):
    # These partial classpath fixtures exist only inside the test directory.
    # The source dependency remains read-only, and no fixture is packaged.
    target = "io.github.crazynutlz.aenut.FastutilOrigins"
    base = [tmp, jar]
    compile_java(tmp, [SRC / "FastutilOrigins.java"], [*base, library], release=17)
    run(tmp, [*base, library], target, "original")
    names = ("objects/ReferenceOpenHashSet", "HashCommon", "objects/ObjectOpenHashSet")
    with zipfile.ZipFile(library) as dependency:
        groups = [(name,) for name in names] + [names]
        for i, subset in enumerate(groups):
            staged = tmp / ("origins-" + str(i) + ".jar")
            with zipfile.ZipFile(staged, "x") as fixture:
                for name in subset:
                    path = "it/unimi/dsi/fastutil/" + name + ".class"
                    fixture.writestr(path, dependency.read(path))
            run(tmp, [*base, staged, library], target, "split" if len(subset) == 1 else "repacked")


def weave(tmp, jar, deps, kit, mod, targets, layer="base", *, guava="guava-20.0"):
    libs = kit.resolve() / "libraries"

    def library(name):
        item, = libs.rglob(name + ".jar")
        return item

    cp = [tmp, jar, deps[mod], deps["uni"], *[library("asm" + k + "-9.9.1")
          for k in ("", "-tree", "-util", "-analysis", "-commons")],
          *[library(k) for k in ("launchwrapper-1.12", "jopt-simple-4.5", guava,
          "gson-2.14.0", "commons-io-2.18.0", "fastutil-8.5.18")], deps["mc"]]
    compile_java(tmp, [SRC / "WeaveExtensions.java", SRC / "Projection.java"], cp, release=17)
    with zipfile.ZipFile(deps[mod]) as z:
        for cls in targets:
            path = cls.replace(".", "/") + ".class"
            entry = path if layer == "base" else "META-INF/versions/" + layer + "/" + path
            dst = tmp / path
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_bytes(z.read(entry))
    (tmp / "targets").write_text("\n".join(targets) + "\n", "utf-8")
    with zipfile.ZipFile(jar) as z:
        spec = json.loads(z.read("mixins." + PKG.split("/")[-1] + ".json"))
    spec["mixins"] = [name for value in targets.values()
                      for name in (value if isinstance(value, tuple) else (value,))]
    (tmp / "mixins.extensions.json").write_text(json.dumps(spec), "utf-8")
    for i, resource in enumerate(("mixins.gtnhmixins.json", "mixingasm.mixin.json")):
        (tmp / resource).write_text(json.dumps({"package": "fixture.early" + str(i),
                                                "minVersion": "0.8", "mixins": []}), "utf-8")
    run(tmp, cp, "WeaveExtensions", tmp, jar, deps[mod], deps["mc"])
    return cp

if __name__ == "__main__":
    options = parser()
    options.add_argument("--bench", action="store_true", help="optional paired method timings, not server MSPT")
    options.add_argument("--legacy-guava", action="store_true",
                         help="also available for older comparison fixtures using Guava 17")
    args = options.parse_args()
    guava = "guava-17.0" if args.legacy_guava else "guava-20.0"
    print("Testing", guava, flush=True)
    jar = build(args)
    deps = dependencies(args)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        tmp = Path(folder)
        libs = args.kit.resolve() / "libraries"
        gate = [tmp, jar, deps["core"], *[next(libs.rglob(name + ".jar")) for name in
                (guava, "launchwrapper-1.12", "gson-2.14.0", "asm-9.9.1",
                 "commons-lang3-3.12.0", "jopt-simple-4.5")], deps["mc"]]
        compile_java(tmp, [SRC / "RemoteVersion.java"], gate, release=17)
        run(tmp, gate, "io.github.crazynutlz.aenut.test.RemoteVersion")
        check_fastutil(tmp, jar, deps["fastutil"])
        cache = "appeng.me.cache.CraftingGridCache"
        weave(tmp, jar, deps, args.kit, "appliedenergistics2", {cache: "PatternGroupsMixin"}, guava=guava)
        (tmp / (cache.replace(".", "/") + ".class")).rename(tmp / "previous.dat")
        cp = weave(tmp, jar, deps, args.kit, "appliedenergistics2", {
            "appeng.util.item.PrioritizedNetworkItemList": "PriorityViewMixin",
            "appeng.tile.storage.TileIOPort": "PortMixin",
            cache: ("PatternGroupsMixin", "RebuildListsMixin"),
            "appeng.util.item.ItemList": "FirstRecordMixin",
            "appeng.util.item.HashBasedItemList": ("RecordMergeMixin", "OwnedRecordMixin"),
            "appeng.util.item.NetworkItemList": ("NetworkSnapshotMixin", "NetworkGraphMixin", "PortFilterMixin"),
            "appeng.util.inv.ItemListIgnoreCrafting": "WrappedListMixin"}, guava=guava)
        run(tmp, cp, "Projection", deps["appliedenergistics2"])
        compile_java(tmp, [SRC / "Checks.java", SRC / "ChangeChecks.java", SRC / "PriorityChecks.java",
                           SRC / "SnapshotChecks.java",
                           SRC / "PatternHelper.java", SRC / "UltimatePatternHelper.java", SRC / "GroupChecks.java"],
                     cp, release=17)
        snapshot = "io.github.crazynutlz.aenut.SnapshotChecks"
        run(tmp, cp, snapshot, "false")
        run(tmp, cp, snapshot, "false", "true", "port", flags=["-Daenut.nativePortSnapshot=true"])
        for mode in ("false", "true"):
            run(tmp, cp, snapshot, mode, mode, flags=["-Daenut.nativeSnapshot=" + mode, "-Daenut.nativePortSnapshot=" + mode])
            run(tmp, cp, "io.github.crazynutlz.aenut.GroupChecks", mode, flags=["-Daenut.smallGroups=" + mode])
        run(tmp, cp, "io.github.crazynutlz.aenut.Checks", deps["appliedenergistics2"], deps["uni"], deps["fastutil"],
            *(["bench"] if args.bench else []))
        run(tmp, cp, "io.github.crazynutlz.aenut.PriorityChecks", *(["bench"] if args.bench else []))
        run(tmp, cp, "io.github.crazynutlz.aenut.ChangeChecks", "groups", flags=["-Daenut.smallGroups=true"])
        run(tmp, cp, "io.github.crazynutlz.aenut.ChangeChecks", *(["bench"] if args.bench else []))
