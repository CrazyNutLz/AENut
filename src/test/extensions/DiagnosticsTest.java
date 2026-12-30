package io.github.crazynutlz.aenut;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.Collections;
import java.util.Arrays;

public final class DiagnosticsTest {
    private static JsonObject read() {
        String text = NutDiagnostics.nutSnapshotV1();
        assert text.length() < 16384;
        JsonObject result = JsonParser.parseString(text).getAsJsonObject();
        assert result.get("v").getAsInt() == 1 && "ae".equals(result.get("source").getAsString());
        assert result.get("version").getAsString().equals(AENutMod.VERSION);
        assert result.get("sampledAtMs").getAsLong() >= result.get("selectedAtMs").getAsLong();
        assert !result.has("fallbacksTotal") && !result.has("rebuildsTotal") && !result.has("lastRebuildMs");
        return result;
    }

    public static void main(String[] args) throws Exception {
        assert NutDiagnostics.class.getMethod("nutSnapshotV1").invoke(null) == null;
        NutDiagnostics.inactive("discovery failed PRIVATE_MARKER");
        assert read().getAsJsonArray("features").size() == 0;
        assert !read().toString().contains("PRIVATE_MARKER");
        NutDiagnostics.selected(Arrays.asList("NetworkGraphMixin", "PatternGroupsMixin"),
                "rv3-beta-1095-GTNH", true, true, true, true);
        JsonObject live = read();
        assert live.get("smallGroups").getAsBoolean() && live.getAsJsonArray("features").size() == 2;
        assert live.get("targetVersion").getAsString().equals("rv3-beta-1095-GTNH");
        NutDiagnostics.selected(Collections.emptyList(), "x\"\nSECRET", false, true, false, false);
        JsonObject off = read();
        assert !off.has("targetVersion") && !off.get("knownAE").getAsBoolean();
        assert off.get("reason").getAsString().equals("no_selection");
        NutDiagnostics.selected(Collections.singletonList("bad\"name"), null, false, false, false, false);
        assert NutDiagnostics.nutSnapshotV1() == null;
        NutDiagnostics.selected(Collections.nCopies(65, "Mixin"), null, true, true, true, false);
        assert NutDiagnostics.nutSnapshotV1() == null;
        System.out.println("PASS AE read-only diagnostics, discovery failures, unknown target and bounds");
    }
}
