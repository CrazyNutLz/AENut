package io.github.crazynutlz.aenut;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/** No reference to any class in the target mod during discovery. */
public final class Compatibility {
    static final String AE = "f66e1d5db3496a209f48e6264c566264c50b0f00f071e2a29efc93611696dbea";
    static final String FASTUTIL = "9094ae67d01d0ad246f886f11ad557fc2e79c72cbf3feed83e1512a8ae90a74a";
    static final String UNI = "ad0ea4f92daf7bf7ec5c10e16258425e47929126954aea5d80df69ce26cd7318";

    private Compatibility() {}

    static String digest(File file) throws IOException, NoSuchAlgorithmException {
        if (file == null || !file.isFile()) return "";
        MessageDigest hash = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file.toPath())) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) != -1) hash.update(buf, 0, n);
        }
        StringBuilder hex = new StringBuilder(64);
        for (byte b : hash.digest()) hex.append(Integer.toHexString((b & 255) | 256).substring(1));
        return hex.toString();
    }

    static File archiveOf(Class<?> type) throws Exception {
        URL resource = type.getResource("/" + type.getName().replace('.', '/') + ".class");
        if (resource == null || !"jar".equals(resource.getProtocol())) return null;
        URI source = ((JarURLConnection) resource.openConnection()).getJarFileURL().toURI();
        return "file".equals(source.getScheme()) && source.getAuthority() == null ? new File(source) : null;
    }

    // Check the identity set used by FlatPort, its hash helper and the
    // original loader sentinel. A split package must not inherit the
    // sentinel's allowlist result. Read the shared JAR only once.
    static String fastutilDigest() throws Exception {
        File source = archiveOf(it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet.class);
        if (source == null || !source.equals(archiveOf(it.unimi.dsi.fastutil.HashCommon.class))
                || !source.equals(archiveOf(it.unimi.dsi.fastutil.objects.ObjectOpenHashSet.class))) return "";
        return digest(source);
    }

    // The reviewed core launcher need not accept additional JVM options.
    // Optional marker files have no contents. Discovery never creates them.
    static Properties switches(File configDir, Properties jvm) {
        Properties effective = new Properties(jvm);
        if (configDir == null || !Files.isDirectory(configDir.toPath(), LinkOption.NOFOLLOW_LINKS)) {
            effective.setProperty("aenut.enabled", "false");
            return effective;
        }
        Path config = configDir.toPath();
        disableIfPresent(config, effective, "enabled", "aenut-disable.flag");
        disableIfPresent(config, effective, "priorityGraph", "aenut-disable-priority-graph.flag");
        disableIfPresent(config, effective, "port", "aenut-disable-port.flag");
        disableIfPresent(config, effective, "network", "aenut-disable-network.flag");
        disableIfPresent(config, effective, "patterns", "aenut-disable-patterns.flag");
        disableIfPresent(config, effective, "graph", "aenut-disable-graph.flag");
        disableIfPresent(config, effective, "first", "aenut-disable-first.flag");
        disableIfPresent(config, effective, "owned", "aenut-disable-owned.flag");
        disableIfPresent(config, effective, "records", "aenut-disable-records.flag");
        disableIfPresent(config, effective, "rebuild", "aenut-disable-rebuild.flag");
        return effective;
    }

    private static void disableIfPresent(Path directory, Properties settings, String key, String file) {
        if (!Files.notExists(directory.resolve(file), LinkOption.NOFOLLOW_LINKS)) {
            settings.setProperty("aenut." + key, "false");
        }
    }

    static boolean enabled(Properties settings, String key) {
        return "true".equals(settings.getProperty("aenut." + key, "true"));
    }

    static List<String> select(boolean server, String ae, String uni, String fastutil, Properties settings) {
        if (!server || !AE.equals(ae) || !UNI.equals(uni) || !FASTUTIL.equals(fastutil)
                || !"21".equals(System.getProperty("java.specification.version"))
                || !enabled(settings, "enabled")) return Collections.emptyList();
        List<String> result = new ArrayList<>();
        boolean port = enabled(settings, "port");
        boolean network = enabled(settings, "network");
        if (port || network) result.add("WrappedListMixin");
        if (network) result.add("NetworkSnapshotMixin");
        if (network && enabled(settings, "graph")) {
            result.add("NetworkGraphMixin");
        }
        if (enabled(settings, "patterns")) result.add("PatternGroupsMixin");
        if (enabled(settings, "first")) result.add("FirstRecordMixin");
        if (enabled(settings, "records")) {
            result.add("RecordMergeMixin");
            if ((network || port) && enabled(settings, "owned")) result.add("OwnedRecordMixin");
        }
        if (enabled(settings, "rebuild")) result.add("RebuildListsMixin");
        if (port) {
            if (enabled(settings, "priorityGraph")) result.add("PortFilterMixin");
            result.add("PriorityViewMixin");
            result.add("PortMixin");
        }
        return result;
    }
}
