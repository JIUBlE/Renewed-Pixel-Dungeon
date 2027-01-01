# Chronoflow Pocket Watch — implementation checkpoint 1

Feature branch only. The normal artifact generator remains unchanged until the
world rewind implementation has passed in-game tests. There is no substitute
heal/teleport action and no fake playback of an unimplemented rewind.

## Foundation implemented

- Standalone rule and manual-record lifecycle classes, validated without game dependencies.
- Original watch and fragment adapter classes: +0..+10, initial full charge,
  inherited artifact charge persistence, passive natural charge,
  existing ArtifactRecharge interface, immediate fragment absorption with normal
  pickup time, curse-aware blessing and names/descriptions.
- Custom item atlas populated exclusively with the approved watch and fragment
  sprites. Sprite sheet registration in its original reserved custom section.
- English and simplified Chinese localization seeds.
- Standalone test command: `sh tools/chronoflow-tests/run.sh`.

The initial external charge conversion is 4 percentage points per unit of
ArtifactRecharge (following the rose's rate). Natural gain is nominally
100/600 per standard tick, subject to the usual regeneration and recharge
multiplier. Actual balance must be validated in the game. The fragment rule
uses the fixed two-of-four regional schedule plus a rose-inspired gradual
catch-up of ceil(unfilled prior scheduled slots / 3); global cap ten. The
level placement adapter and saved region slot pairs are not yet wired.

## Integration sequence (not implemented yet)

1. Implement the snapshot format and a transaction-safe rollback engine for
   the live level, hero, actors, inventory, heap and item identities, traps,
   tiles, blobs, scheduling, RNG streams, and other mutable run state.
   Do not use a save/load that accidentally advances gameplay or commits
   temporary save-file state. Explicitly lift current artifact energy,
   consumed blessing, and independent curse cooldown/RNG across restoration.
2. Connect a monotonic timeline epoch to floor changes, boss start and end;
   enable the normal manual record action, one-turn warnings, time conflict
   guards, cancellation and save/exit handling. No cross-epoch snapshots.
3. Connect rolling history, curse trigger and blessing priority before the
   normal fatal-damage/Ankh path. Do not mutate charge or blessing until a
   full valid restore is confirmed. On failure leave the normal death path
   unchanged.
4. Implement the actual fragment drop and placement adapter, configure the
   artifact pool with weight 1, finish catalog registration and integrate the
   three approved audio resources. Enable live spawning only after rollback
   regression tests pass.
5. Verify complete game build and test actual Android/desktop inventory,
   rewind animation, mid-boss recording, boss boundary, fatal damage priority,
   transmutation, save/load, and deterministic replay. Tune the charging and
   fragment catch-up rates against playtests.

This checkpoint's Java rule tests run independently. Full game compilation
and integration tests require the upstream Gradle dependencies and development
environment; they have not been run in this workspace.
