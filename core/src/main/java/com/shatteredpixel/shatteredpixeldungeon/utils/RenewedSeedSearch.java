/* Renewed Pixel Dungeon, GPL-3.0-or-later. */
package com.shatteredpixel.shatteredpixeldungeon.utils;

import com.shatteredpixel.shatteredpixeldungeon.levels.generation.SeedContentStreams;

/** The Java layer only marshals conditions. All search and generation run in Rust. */
public final class RenewedSeedSearch {
    private static final boolean AVAILABLE;
    static {
        boolean ready = false;
        try {
            System.loadLibrary("renewed_seed_search");
            ready = nativeVersion() == SeedContentStreams.VERSION;
        } catch (LinkageError | SecurityException unavailable) {
            // Other platforms and regular builds retain the normal game.
        }
        AVAILABLE = ready;
    }
    private RenewedSeedSearch() {}
    public static boolean available() { return AVAILABLE; }
    private static native int nativeVersion();
    private static native long[] nativeScan(int category,int slot,int level,boolean uncursed,
                                           int first,int last,long start,int count,int workers);
    public static long[] scan(int category,int slot,int level,boolean uncursed,
                              int first,int last,long start,int count,int workers) {
        if (!AVAILABLE) throw new IllegalStateException("Renewed native search is unavailable");
        long[] result = nativeScan(category,slot,level,uncursed,first,last,start,count,workers);
        if (result == null || result.length == 0) throw new IllegalArgumentException("Invalid search condition or native search failed");
        return result;
    }
}
