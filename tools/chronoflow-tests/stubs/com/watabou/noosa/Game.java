package com.watabou.noosa;
/** Test-only stand-in for Random's exception reporting; not part of the game. */
public final class Game {
    public static void reportException(Throwable e) { throw new AssertionError(e); }
}
