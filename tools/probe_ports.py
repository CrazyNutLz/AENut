"""Add dense, independently charged FILL networks to staged copies of the joint probe."""
from pathlib import Path


def ports(source, dest, *, long_run=False):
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
    file.write_text(text, "utf8", newline="\n")
    return [*files, gt / "src/test/expanded/nut/test/TeslaProbe.java",
            Path(__file__).resolve().parents[1] / "src/test/industrial/nut/test/PortProbe.java"]
