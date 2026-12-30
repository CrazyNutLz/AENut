package io.github.crazynutlz.aenut;

import com.gtnewhorizon.gtnhmixins.ILateMixinLoader;
import com.gtnewhorizon.gtnhmixins.LateMixin;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.ModContainer;
import cpw.mods.fml.relauncher.FMLLaunchHandler;
import cpw.mods.fml.relauncher.Side;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.Properties;

/** Late discovery only. No block, item, network, save or world registration. */
@LateMixin
public final class AENut implements ILateMixinLoader {
    @Override public String getMixinConfig() {
        return "mixins.aenut.json";
    }

    @Override public List<String> getMixins(Set<String> mods) {
        try {
            if (FMLLaunchHandler.side() != Side.SERVER || !mods.contains("appliedenergistics2")) return off("side or target");
            Properties settings = Compatibility.switches(Loader.instance().getConfigDir(), System.getProperties());
            if (!Compatibility.enabled(settings, "enabled")) return off("master disabled or config unavailable");
            ModContainer mod = Loader.instance().getIndexedModList().get("appliedenergistics2");
            if (mod == null) return off("target unavailable");
            String ae = Compatibility.digest(mod.getSource());
            String uni = Compatibility.digest(Compatibility.archiveOf(ILateMixinLoader.class));
            String fast = Compatibility.fastutilDigest();
            List<String> mixins = Compatibility.select(true, ae, uni, fast, settings);
            String version = mod.getVersion();
            boolean small = mixins.contains("PatternGroupsMixin") && Boolean.getBoolean("aenut.smallGroups");
            System.out.println("[AENut] " + AENutMod.VERSION + " AE=" + version
                    + " knownAE=" + Compatibility.AE.equals(ae) + " knownLoader=" + Compatibility.UNI.equals(uni)
                    + " knownFastutil=" + Compatibility.FASTUTIL.equals(fast)
                    + " smallGroups=" + small
                    + " selected=" + mixins);
            NutDiagnostics.selected(mixins, version, Compatibility.AE.equals(ae),
                    Compatibility.UNI.equals(uni), Compatibility.FASTUTIL.equals(fast), small);
            return mixins;
        } catch (Exception | LinkageError e) {
            return off("discovery failed " + e.getClass().getSimpleName());
        }
    }

    private static List<String> off(String why) {
        System.out.println("[AENut] inactive: " + why);
        NutDiagnostics.inactive(why);
        return Collections.emptyList();
    }
}
