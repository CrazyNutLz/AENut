"""Add dense, independently charged FILL networks to staged copies of the joint probe."""
from pathlib import Path


def ports(source, dest, *, long_run=False, stocking=False):
    from probe_phase import phased
    from probe_sources import ROOT as gt

    if long_run:
        from probe_endurance import endurance
        files = endurance(source, dest)
    else:
        files = phased(source, dest)
    ae = Path(dest) / "AeProbe.java"
    ae.write_text(ae.read_text("utf8").replace("private ", ""), "utf8", newline="\n")
    file = Path(dest) / "Industry15Probe.java"
    text = file.read_text("utf8")
    start = "    private void step() throws Exception {"
    end = "            for (LiveTail tail : tails) tail.audit(-1);"
    if text.count(start) != 1 or text.count(end) != 1:
        raise ValueError("review upstream probe")
    text = text.replace(start, "    private PortProbe fill;\n    private TeslaProbe tesla;\n\n" + start + """
        if (tick == (pass == 1 ? 815 : 101)) fill = new PortProbe(ae, pass == 1);
        if (fill != null) fill.step(tick);
        if (tick == (pass == 1 ? 1170 : 160)) tesla = new TeslaProbe(regular, pass == 1,
                Boolean.getBoolean("nut.lab.verifyTesla"));
        if (tick == (pass == 1 ? 1250 : 220) || tick == 5520) tesla.audit(tick, true);""").replace(end, end + "\n            fill.audit(-1);\n            tesla.audit(-1, false);")
    guard = "if (!done || !grids) return;"
    if text.count(guard) != 1:
        raise ValueError("review shutdown guard")
    text = text.replace(guard, "if (!done || !grids || tails == null || fill == null || tesla == null) return;")
    if not long_run:
        # Read each FILL battery on the same enable, load or chunk hook as
        # the EMPTY fixture, before AE gets to debit the first idle tick.
        seen = "    private void energy(World w, boolean loading) throws Exception {"
        observe = "        if (row != null) getLogger().info(row);"
        if text.count(seen) != 1 or text.count(observe) != 1:
            raise ValueError("review cold energy observation")
        text = text.replace(seen, "    private final boolean[] fillLoaded = new boolean[PortProbe.GRIDS];\n" + seen)
        text = text.replace(observe, observe + """
        if (!loading || !w.isChunkLoaded(0, 0)) return;
        for (int d = 0; d < fillLoaded.length; ++d) {
            if (fillLoaded[d] || !w.getName().equals(PREFIX + id(d))) continue;
            need(Bukkit.isPrimaryThread(), "async FILL snapshot");
            Object handle = AeProbe.get(w, "getHandle");
            Object power = ae.at(handle, 6, PortProbe.Y, 7, ae.powerBlock, false);
            getLogger().info("NutFillLoaded index=" + d + " tick=" + tick
                    + " clock=" + AeProbe.get(handle, "func_82737_E")
                    + " charge=" + AeProbe.get(power, "getAECurrentPower"));
            fillLoaded[d] = true;
            break;
        }""")
    if stocking:
        if not long_run:
            raise ValueError("stocking requires the complete endurance window")
        text = text.replace(start, "    private StockingProbe stock;\n\n" + start + """
        if (tick == StockingProbe.SETUP) stock = new StockingProbe(regular, fill);
        if (stock != null) stock.step(tick);""")
        text = text.replace("tails == null ||", "stock == null || tails == null ||")
        text = text.replace(end, end + "\n            stock.audit(-1);")
        files = [*files, Path(__file__).resolve().parents[1] / "src/test/industrial/nut/test/StockingProbe.java"]
    file.write_text(text, "utf8", newline="\n")
    return [*files, gt / "src/test/expanded/nut/test/TeslaProbe.java",
            Path(__file__).resolve().parents[1] / "src/test/industrial/nut/test/PortProbe.java"]
