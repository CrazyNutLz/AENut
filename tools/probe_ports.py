"""Add dense, independently charged FILL networks to staged copies of the joint probe."""
from pathlib import Path


def ports(source, dest):
    from probe_phase import phased

    files = phased(source, dest)
    ae = Path(dest) / "AeProbe.java"
    ae.write_text(ae.read_text("utf8").replace("private ", ""), "utf8", newline="\n")
    file = Path(dest) / "Industry15Probe.java"
    text = file.read_text("utf8")
    start = "    private void step() throws Exception {"
    end = "            for (LiveTail tail : tails) tail.audit(-1);"
    if text.count(start) != 1 or text.count(end) != 1:
        raise ValueError("review upstream probe")
    text = text.replace(start, "    private PortProbe fill;\n\n" + start + """
        if (tick == (pass == 1 ? 815 : 101)) fill = new PortProbe(ae, pass == 1);
        if (fill != null) fill.step(tick);""").replace(end, end + "\n            fill.audit(-1);")
    file.write_text(text, "utf8", newline="\n")
    return [*files, Path(__file__).resolve().parents[1] / "src/test/industrial/nut/test/PortProbe.java"]
