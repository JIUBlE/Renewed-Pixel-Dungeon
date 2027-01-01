package com.shatteredpixel.shatteredpixeldungeon.utils;
import java.util.Arrays;
/** Real Java->JNI->Rust integration test independent from GDX. */
public class RenewedSeedSearch {
    private static native int nativeVersion();
    private static native long[] nativeScan(int category,int slot,int level,boolean uncursed,int first,int last,long start,int count,int workers);
    public static void main(String[] args){
        System.loadLibrary("renewed_seed_search");
        if(nativeVersion()!=5)throw new AssertionError("contract version");
        int watchSlot=Integer.parseInt(args[0]);
        long[] whole=nativeScan(16,watchSlot,0,true,1,24,0,10000,4);
        if(whole==null||whole[0]!=3392||whole.length!=33)throw new AssertionError(Arrays.toString(whole));
        long[] one=nativeScan(16,watchSlot,0,true,1,4,12345,10000,1);
        long[] four=nativeScan(16,watchSlot,0,true,1,4,12345,10000,4);
        if(!Arrays.equals(one,four))throw new AssertionError("parallel range");
        for(int i=1;i<four.length;i++)if(four[i]<12345||four[i]>=22345||(i>1&&four[i]<=four[i-1]))throw new AssertionError("result ordering");
        if(nativeScan(16,watchSlot,0,true,1,24,5429503678975L,2,1)!=null)throw new AssertionError("range overflow");
        if(nativeScan(999,0,0,true,1,24,0,1,1)!=null)throw new AssertionError("invalid item");
        System.out.println("JNI_SEARCH_PARITY whole=10000 hits="+whole[0]+" ranged=10000 hits="+four[0]+" ordered=true invalid_windows_rejected=true");
    }
}
