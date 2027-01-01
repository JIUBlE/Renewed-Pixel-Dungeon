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

## Checkpoint 2 — in-memory world codec and transaction

Implemented on the feature branch, **not enabled for gameplay**:

- `ChronoflowHistory`: 15 standard game-turn rolling history, independent
  manual anchor, immutable snapshot bytes, explicit monotonically increasing
  floor/boss epochs, stale-target rejection, reverse checkpoint order for later
  playback, discard future and pre-cost target on a successful rewind. When
  requested turns precede available history, use the earliest checkpoint within
  the requested window. The first checkpoint at or after the requested time is
  used if an exact time is unavailable; never rewind farther than requested.
  Default safety bounds: 128 rolling checkpoints, 32 MiB combined compressed
  data including the pin, 4 MiB per checkpoint. These are engineering defaults,
  not final gameplay/performance tuning. A budget limit can shorten rolling
  history; an already-pinned manual anchor is protected. Capture failure does
  not invalidate or charge an existing record by itself.
- `ChronoflowTransaction`: check safe restoration state and valid target,
  capture the present, reconstruct target, validate, apply post-restore cost to
  reconstructed objects, validate again, commit history. On a partial failure
  restore the present; if recovery also fails raise a distinct fatal exception
  rather than resume an inconsistent world or claim success. Callers must not
  apply external ledger changes until the entire transaction succeeds.
- `Dungeon.ChronoflowWorld`: shared original game/level Bundle serializers
  without disk I/O, save metadata updates or normal floor-change callbacks.
  The envelope includes run data, current level, field of view, hero viewing
  distance, absolute Actor time/IDs/priorities and entire RNG stack. Capture
  rejects unexpected actors; restore checks the run seed, floor, branch and
  seal state, and refuses to install a model until the old scene and actor
  thread have detached. The caller must also implement epoch/boundary handling.
  `Actor.restoreChronoflowSchedule` registers the reconstructed graph without
  replaying normal onAdd behavior, rejects unrecognized/missing IDs and restores
  absolute times and next ID. It does not move the hero or reset respawn timers.
- `SnapshotRandom` and `Random.captureState/restoreState` explicitly preserve
  the seeded 48-bit Java Random algorithm, nested streams and Gaussian cache.
  Invalid state never replaces the existing stack. The base unseeded generator
  still uses fresh entropy. Equal-time, equal-priority Actor ties now use Actor
  ID as a final deterministic tie-breaker on this feature branch; this is a
  behavioral change for previously unspecified ties and needs regression
  testing before merge. The existing distinction between top and base RNG
  behavior is preserved; cosmetic/render RNG call sites still require an
  audit to ensure they cannot perturb gameplay replay.

### Validation

Run `sh tools/chronoflow-tests/run.sh`. Local run: 111 existing rule checks,
44 history/transaction checks (with a synthetic world), and 3,845 PRNG
compatibility/replay checks (actual patched Random and SnapshotRandom compiled
against a test-only exception reporter). Total: 4,000 assertions. The
standalone Java compiler used source/target 11 on the available JDK 21;
full game compilation and real-world round-trip tests have not been run.
The synthetic transaction test is not a test of actual Dungeon objects.

### Required next integration gates

1. Build the actual Gradle modules; test Bundle capture/restore in real runs.
   Audit transient Hero/Mob/Item/level fields, collection traversal ordering,
   active animation callbacks, static UI/quest state, off-floor pending items,
   badges/journal and side effects from deserializers. Normal disk persistence
   alone does not prove every mutable gameplay field is captured.
2. Add stable checkpoint creation after completed actions, including first
   valid state at each floor and boss seal/unseal boundary, and a safe scene
   suspension/rebuild path. Preserve action scheduling without running the
   same hero-ready triggers twice. Validate the graph and prevent any
   rendering/input/actor race during capture or restoration. No new manual
   action, lethal-damage hook, curse trigger, or generator registration is
   enabled in this checkpoint.
3. Connect manual recording and output messages. Apply costs to the restored
   watch, not the stale instance. Keep cumulative irreversible charge
   expenditures and consumed blessing identities outside snapshot history
   (use a snapshot watermark to account for costs accrued since the target);
   keep curse cooldown, trigger RNG and monotonic elapsed time outside the
   restored world. Do not let a later curse rewind restore spent energy or a
   consumed blessing. Clear the appropriate session history on exit/boundary.
4. Integrate death and curse hooks only after scene round-trip and ordinary
   manual rewind tests pass, then reverse-playback visuals and approved audio.
   Enable artifact spawning only after completing the regression and exploit
   tests described in the design.

No generated item, live input action, automatic rewind, or save-format
migration has been added.
