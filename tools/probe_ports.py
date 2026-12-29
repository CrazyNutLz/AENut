"""Add dense, independently charged FILL networks to staged copies of the joint probe."""
from pathlib import Path


def ports(source, dest):
    from probe_phase import phased
    from probe_sources import ROOT as gt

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
        if (tick == (pass == 1 ? 5400 : 160)) tesla = new TeslaProbe(regular, pass == 1,
                Boolean.getBoolean("nut.lab.verifyTesla"));
        if (tick == (pass == 1 ? 5520 : 220)) tesla.audit(tick, true);""").replace(end, end + "\n            fill.audit(-1);\n            tesla.audit(-1, false);")
    file.write_text(text, "utf8", newline="\n")
    return [*files, gt / "src/test/expanded/nut/test/TeslaProbe.java",
            Path(__file__).resolve().parents[1] / "src/test/industrial/nut/test/PortProbe.java"]
