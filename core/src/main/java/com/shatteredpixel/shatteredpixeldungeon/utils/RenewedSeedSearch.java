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
            ready = nativeVersion() == SeedContentStreams.VERSION && nativeInterfaceVersion() == 3;
        } catch (LinkageError | SecurityException unavailable) {
            // Other platforms and regular builds retain the normal game.
        }
        AVAILABLE = ready;
    }
    private RenewedSeedSearch() {}
    public static boolean available() { return AVAILABLE; }
    private static native int nativeVersion();
    private static native int nativeInterfaceVersion();
    private static native long[] nativeScanScoped(int category,int slot,int level,boolean uncursed,
                                           int first,int last,long start,int count,int workers,int scope);
    public static long[] scan(int category,int slot,int level,boolean uncursed,
                              int first,int last,long start,int count,int workers,int scope) {
        if (!AVAILABLE) throw new IllegalStateException("Renewed native search is unavailable");
        long[] result = nativeScanScoped(category,slot,level,uncursed,first,last,start,count,workers,scope);
        if (result == null || result.length == 0) throw new IllegalArgumentException("Invalid search condition or native search failed");
        return result;
    }
}
