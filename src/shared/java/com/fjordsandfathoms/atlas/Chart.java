package com.fjordsandfathoms.atlas;

import java.util.HashMap;
import java.util.Map;

/** Which parts of the Skerries someone has seen, and what is marked there. Both the server and the client keep one. */
public final class Chart {
    /** Chunks are remembered in squares of this many, one bit each. */
    public static final int REGION = 32;
    private static final int WORDS = REGION * REGION / 64;

    public static final int UNKNOWN = 0;
    /** Seen from afar. */
    public static final int SIGHTED = 1;
    /** Someone has been there. */
    public static final int EXPLORED = 2;

    private final Map<Long, long[]> seen = new HashMap<>();
    private final Map<Long, Integer> marks = new HashMap<>();

    public static long region(int regionX, int regionZ) {
        return (long) regionX << 32 | regionZ & 0xFFFFFFFFL;
    }

    public static int regionX(long region) {
        return (int) (region >> 32);
    }

    public static int regionZ(long region) {
        return (int) region;
    }

    public static long regionOf(int chunkX, int chunkZ) {
        return region(Math.floorDiv(chunkX, REGION), Math.floorDiv(chunkZ, REGION));
    }

    private static int bit(int chunkX, int chunkZ) {
        return Math.floorMod(chunkZ, REGION) * REGION + Math.floorMod(chunkX, REGION);
    }

    /** @return whether it was not seen before */
    public boolean see(int chunkX, int chunkZ) {
        long[] words = seen.computeIfAbsent(regionOf(chunkX, chunkZ), none -> new long[WORDS]);
        int bit = bit(chunkX, chunkZ);
        long before = words[bit >> 6];
        words[bit >> 6] |= 1L << (bit & 63);
        return words[bit >> 6] != before;
    }

    public boolean isSeen(int chunkX, int chunkZ) {
        long[] words = seen.get(regionOf(chunkX, chunkZ));
        int bit = bit(chunkX, chunkZ);
        return words != null && (words[bit >> 6] >> (bit & 63) & 1) != 0;
    }

    /** By region, one bit for each chunk. */
    public Map<Long, long[]> seen() {
        return seen;
    }

    /** By {@link com.fjordsandfathoms.terrain.Landmark#id()}. */
    public Map<Long, Integer> marks() {
        return marks;
    }

    public int mark(long landmark) {
        return marks.getOrDefault(landmark, UNKNOWN);
    }

    public void replaceRegion(long region, long[] words) {
        if (words.length == WORDS) {
            seen.put(region, words);
        }
    }

    /** Adds everything that another chart shows. What is explored on one of them stays explored. */
    void join(Chart other) {
        other.seen.forEach((region, words) -> {
            long[] own = seen.computeIfAbsent(region, none -> new long[WORDS]);
            for (int i = 0; i < WORDS; i++) {
                own[i] |= words[i];
            }
        });
        other.marks.forEach((landmark, state) -> marks.merge(landmark, state, Math::max));
    }

    // --- saving

    void save(String prefix, Map<String, String> into) {
        seen.forEach((region, words) -> {
            StringBuilder text = new StringBuilder(WORDS * 16);
            for (long word : words) {
                text.append(String.format("%016x", word));
            }
            into.put(prefix + "seen/" + Long.toHexString(region), text.toString());
        });
        marks.forEach((landmark, state) -> into.put(prefix + "mark/" + Long.toHexString(landmark), Integer.toString(state)));
    }

    /** @param key what is left of the key after the prefix */
    void load(String key, String value) {
        if (key.startsWith("seen/") && value.length() == WORDS * 16) {
            long[] words = new long[WORDS];
            for (int i = 0; i < WORDS; i++) {
                words[i] = Long.parseUnsignedLong(value.substring(i * 16, i * 16 + 16), 16);
            }
            seen.put(Long.parseUnsignedLong(key.substring(5), 16), words);
        } else if (key.startsWith("mark/")) {
            marks.put(Long.parseUnsignedLong(key.substring(5), 16), Integer.parseInt(value));
        }
    }
}
