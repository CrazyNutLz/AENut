package io.github.crazynutlz.aenut;

import java.util.Properties;

/** A fresh class loader for each original, split or repacked dependency. */
public final class FastutilOrigins {
    public static void main(String[] args) throws Exception {
        String digest = Compatibility.fastutilDigest();
        boolean expected = "original".equals(args[0]);
        boolean chosen = !Compatibility.select(true, Compatibility.AE, Compatibility.UNI, digest,
                new Properties()).isEmpty();
        if (expected != chosen) throw new AssertionError("unexpected fastutil selection for " + args[0]);
        if ("split".equals(args[0]) && !digest.isEmpty()) throw new AssertionError("mixed class origins");
        if ("repacked".equals(args[0]) && (digest.isEmpty() || Compatibility.FASTUTIL.equals(digest)))
            throw new AssertionError("unverified repack");
        System.out.println("PASS fastutil " + args[0]);
    }
}
