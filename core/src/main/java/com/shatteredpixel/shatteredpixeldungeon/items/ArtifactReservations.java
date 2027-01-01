package com.shatteredpixel.shatteredpixeldungeon.items;

/** Experimental v4: a content oracle reserves unique artifact slots before gameplay.
 * The content deck retains its original weights and RNG; only gameplay is masked.
 * Unexpected content draws are rejected instead of silently invalidating seed results.
 */
public final class ArtifactReservations {
    public static final int VERSION = 4;
    private final int[] slots;

    public ArtifactReservations(int[] mask) {
        this.slots = mask.clone();
        for (int value : slots) if (value != 0 && value != 1)
            throw new IllegalArgumentException("invalid artifact mask");
    }

    public static ArtifactReservations fromPreview(RunDeck.Cards initial, RunDeck.Cards end) {
        float[] a = initial.weights(), b = end.weights();
        if (a.length != b.length) throw new IllegalArgumentException("artifact pool shape");
        int[] mask = new int[a.length];
        for (int i=0; i<a.length; i++) {
            if ((a[i] != 0 && a[i] != 1) || (b[i] != 0 && b[i] != 1) || b[i] > a[i])
                throw new IllegalArgumentException("not a unique artifact pool");
            mask[i] = a[i] > b[i] ? 1 : 0;
        }
        return new ArtifactReservations(mask);
    }

    public int[] mask() { return slots.clone(); }

    public boolean contains(int slot) { return slots[slot] == 1; }

    public RunDeck.Cards maskGameplay(RunDeck.Cards cards) {
        float[] w = cards.weights();
        if (w.length != slots.length) throw new IllegalArgumentException("artifact pool shape");
        for (int i=0; i<w.length; i++) if (contains(i)) w[i] = 0;
        return new RunDeck.Cards(w, cards.alternate, cards.seed, cards.drawn);
    }

    public void requirePlanned(int slot) {
        if (!contains(slot)) throw new IllegalStateException("unplanned content artifact slot " + slot);
    }
}
