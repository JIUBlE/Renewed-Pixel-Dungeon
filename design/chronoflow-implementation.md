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

## Checkpoint 3 — opt-in desktop manual interaction prototype

This checkpoint wires the original manual design to the game source, but
**requires a full Gradle build and real-game verification before enabling
normal gameplay**. Normal artifact generation is unchanged; the automatic
blessing, cursed rewind, fragment generation, and approved audio/animation
integration remain disabled.

### Start the experimental desktop fixture

From the complete feature branch checkout, use the upstream desktop debug
task (the following commands are intended for a normal development machine;
not executed in this workspace):

    ./gradlew :desktop:debug -PchronoflowPlaytest -PchronoflowLevel=0
    ./gradlew :desktop:debug -PchronoflowPlaytest -PchronoflowLevel=10

On Windows use `gradlew.bat`. The opt-in property sets the debug JVM
properties, and a **new debug run** receives a fully charged watch in the
backpack at the requested clamped level. Use a disposable test save, not an
existing valuable run. Equip the watch before trying its actions. Normal
desktop debug runs without that flag and release builds do not receive or
activate this fixture. No public APK has been built.

### Implemented path

- Equip the watch; use Record, Rewind, or Cancel Record (including the
  dynamic quickslot default). A cursed watch has no active action; execution
  checks curse/equipment/charge/magic immunity/time conflict again. No action
  spends hero time. Charge remains full when recording begins, interruption
  deducts 50 percentage points, successful restore deducts 100 from the
  **reconstructed** watch, never from a stale item reference.
- Recording state stays outside the serialized watch. The manual session
  retains its anchor and additional stable checkpoints; expiry is checked by
  actor standard game time including rest/movement, with the one-turn warning
  and the inclusive final turn. The scene uses the actual Boss seal state
  (main branch Boss floors) to select the shortened duration. Seal/unseal,
  floor transition, unequip, and normal pause/quit invalidate the record.
  The Hourglass rejects activation both at action selection and at its
  subsequent mode choice; the watch also rejects active Hourglass, TimeBubble
  and other TimeStasis effects. A newly acquired conflicting effect
  interrupts a record for safety. English and simplified Chinese messages
  include the approved poetic wording.
- Before rewind, capture the present while the current actor thread is
  parked and hero is waiting at the current input gate. Stop that thread;
  request a normal scene replacement without saving/reopening old inventory
  windows. Restore using the transactional engine in the existing
  `SceneChangeCallback.beforeCreate`, between old scene teardown and new
  scene creation. Rebuild sprites, restore the already-processed input gate
  without re-running the first hero-ready actor turn; restore RNG again after
  scene construction to discard visual initialization draws. If recovery of
  the present succeeds on a failed rewind, rebind the recording to the new
  current-world watch. No fake reverse animation is shown.
- The normal Bundle serializer intentionally skips non-static inner buffs,
  including many equipment effects; ordinary deserialization reactivates
  those item-owned effects with new IDs. Save their original payload, owner
  and class in the actor-schedule envelope; reapply to the recreated instance
  before registering the actor graph. Refuse a record when multiple
  identical-class item-owned buffs share one target, because their originating
  item identities are not yet safely distinguishable. Capture and restore
  the stable hero input/visibility lists, self-trample and resume flags in
  the memory envelope. Clear stale static action references.
- Memory schema is session-only v2, not a disk save format migration. Old
  on-disk game saves use the original serialization format. Forced process
  termination before normal save cannot yet guarantee the interruption
  expenditure is persisted; normal exit/pause paths cancel before saving.

### Local checks

`sh tools/chronoflow-tests/run.sh`: 111 rule checks + 44 history/transaction
checks + 3,845 RNG compatibility/replay checks + 24 manual-lifecycle checks =
4,024 independent assertions. A JDK syntax-only parse of the 17 Java files
in the local core subset passed. This does **not** resolve game types, compile
the game, verify rendering/thread behavior, or establish whole-world replay
determinism.

### First in-game smoke test (pending)

1. New disposable +0 debug run: equip, record with 100%, verify no turn
   elapsed; cancel with 50%, verify no turn elapsed. New +10 debug run:
   record, move just within/outside 15 standard turns; verify last-turn
   warning and exact final-turn behavior.
2. Record before killing a monster or picking up a floor item; after rewind
   the same monster ID, health, position, item count, XP, hunger, buffs, tiles,
   traps, inventory and charge should match the recorded instant except
   100-point watch cost. Repeating the same action sequence must reproduce
   the randomized results. Try equipped rings, wands, artifact buffs,
   fractional-speed actions, and rapid taps; ambiguous unsupported snapshots
   must fail without consuming charge or changing the world.
3. Verify the scene is recreated once, callbacks finish, no extra Actor.act
   occurs until new input, no duplicate pending ground items, no old UI
   windows, and no lockup/actor thread leak. Test intentional capture/restore
   failures with a disposable save and inspect logs.
4. Test the Hourglass conflict in both directions; cursed watch cannot
   record/rewind/cancel actively; boss start/end and ordinary floor change
   remove the old anchor and deduct 50 once. Boss battle +10 limit is 10
   turns; after defeating Boss cannot rewind into the battle. On normal
   exit/restart there must be no active record, and 50% charge cost is saved.
5. Only after that smoke test passes: fix unsupported equipment identity
   mapping, audit runtime/global state and cosmetic RNG streams, profile
   compressed snapshots and scene reconstruction, then implement rolling
   history for death/curse and persistent irreversible-cost/curse ledger.
   Do not turn on normal drops or release a mod until those tests pass.


## Phase 4 — full compiler and actual-game model validation (2027-01-01)

- Added a read-only GitHub Actions workflow restricted to feature-branch pushes
  and manual dispatch. The full Java build with the upstream JDK 21 passes
  for SPD-classes, core and desktop. [Initial compile run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53096912817).
- Added `core:chronoflowWorldSmoke` using the actual game classes and the
  libGDX headless backend, with a disposable fixture and isolated preferences
  and save directory. Run locally with
  `sh ./gradlew :core:chronoflowWorldSmoke`.
- [Verified CI run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53097391330)
  on commit `968b86fd8a0d166055345bc3257eaf7de73ec8b6`: full Java compile
  passed, 4,024 independent assertions passed, and 24 additional actual-world
  checks passed. The latter cover the reconstructed hero, slain rat, ground
  heap, gained inventory item, gold, terrain/exploration, buffs, item-owned
  passive identity, actor graph/respawner cooldown, RNG, the reconstructed
  watch's charge, and recovery of the present after an intentional cost
  callback failure. The save directory was unchanged.
- This is not the graphical playtest above: no scene reconstruction, actor
  thread, real combat/input, audiovisual rewind, Android build, or complete
  all-state/all-class deterministic audit has been verified. The test uses a
  simple Warrior fixture and direct model mutations. Keep normal drops and
  curse/death automation disabled until the next graphical playtest and
  remaining snapshot audit. No change to approved mechanics or release status.


## Phase 5 — desktop graphical playtest (2027-01-01)

Real Linux desktop LWJGL/OpenGL window rendered under Xvfb, with the game's
own InterlevelScene, newly generated first floor (fixed seed 123456789),
Warrior, +10 watch, disposable saves and no audio playback. The test opens
actual WndUseItem windows, dispatches real in-engine pointer down/up events,
selects an adjacent cell, waits for the game's actor thread, requests rewind
and resumes normal player input.

- [First run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53098018974)
  stalled in the loading screen before any watch interaction. Test harness now
  waits for the desktop title/resize callbacks to settle before entering the
  dungeon. No production loading or watch mechanics were changed by this fix.
- [Second run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53098278110)
  passed 31 graphical checks. Inspection found the early item-window screenshots
  showed only the backing rectangle, so the test was strengthened to wait for
  the window's camera and real rendered frames.
- [Final verified run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53098618457)
  on `9b8194e5e02c9597353c5ff192d7677fe29b84fa`: 4,024 independent checks,
  full game and desktop Java compile, 24 actual-world checks, and **36 graphical
  checks** passed. In simplified Chinese, the artifact name, action buttons,
  item-window framebuffer and pointer event delivery were checked. Start and
  cancel cost no game time; cancel costs 50 energy, rewind 100, restores hero
  position / HP / XP / gold / time, creates new real sprites and scene, removes
  stale window, remains at the same input gate over idle rendered frames,
  and resumes the actor thread on a subsequent wait.
- [Seven actual screenshots (14-day CI artifact)](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53098618457/artifacts/18385521058).
  Permanent selected, visually inspected screenshots from that run:

  ![Record action](chronoflow-playtest/02-record-action.png)
  ![Active recording actions](chronoflow-playtest/03-recording-actions.png)
  ![World after rewind](chronoflow-playtest/06-world-after-rewind.png)

Run with a desktop display:
`sh ./gradlew :desktop:chronoflowGraphicalSmoke`.
On Linux CI: `xvfb-run -a sh ./gradlew :desktop:chronoflowGraphicalSmoke`.
The test task is a separate test-source entrypoint, does not ship in the
normal game, and isolates user data. This verifies the basic manual path,
not every boss/floor boundary, all classes/equipment, real combat, last-turn
expiry, physical hardware input, Android, audio or a reverse-playback animation.
Blessed death protection, curse automation and natural generation remain disabled;
the approved mechanics remain unchanged. Do not release or merge yet.


## Phase 6 — boundary and time-interlock verification (2027-01-01)

[Passing full CI run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53099392243)
on `b748267281126d1dde0618284210210491c7f27d`:
4,024 independent rule/RNG checks, full Java compile, 24 actual world round-trip
checks, and **198 desktop graphical checks** (36 original + 162 new) passed.

- Actual standard-turn waits: +0 warns at 1, succeeds on exactly 2 (with
  reconstructed scene and full cost), expires on 3 with 50% charge. +10 regular
  warns at 14, remains valid at 15, expires on 16. Warning and expiry messages
  each appear once, and stale rewind commands do not charge again.
- Both artifacts equipped: real hourglass freeze and stasis option buttons
  deliver pointer events, the active watch blocks opening the hourglass mode
  selection and its stale callback, and both active hourglass modes block
  watch recording, emit the appropriate poetic message and preserve watch
  full charge. Stasis then completes through real actor scheduling.
- Cursed watch: active buttons and quickslot default absent, forced active
  execution fails without cost, blessing with *full* waterskin is refused
  without draining it. This does not enable curse automation or blessing action.
- Real generated second floor entered via the level transition API; the
  previous anchor is cancelled before save and 50% remains after transition.
- Real generated SewerBossLevel (#5) reached via normal return/teleport scene
  path: actual seal discards pre-Boss record, +10 warns at 9, rewinds on exactly
  10 within the still-sealed restored floor, expires on 11, and actual unseal
  discards the in-battle anchor. Stale action cannot restore either boundary.
- Normal GameScene pause/save hook followed by the actual Continue loader:
  restored hero has 50% charge, no session anchor and unchanged unsealed
  Boss-floor context.

Test-only setup immobilizes monsters with the game's Paralysis buff, refills
the watch with its artifact charge API, sets +0/+10 for separate test cases,
invokes the floor-exit API and actual Boss seal/unseal methods rather than
walking the entire dungeon or defeating Goo in live combat. This verifies
the runtime boundary integration, not the full Boss AI/fight or all Boss
variants. No new production mechanism or balance value was changed.
[Eleven actual screenshots (14-day CI artifact)](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53099392243/artifacts/18385338630).
The next implementation is the reverse-visual replay and approved three
sound effects, followed by the separate blessed/curse history and ledger.


## Phase 7 — real reverse film and approved sound integration (2027-01-01)

Final implementation commit: `d971846404b219c3151b82a3c2cda5a867aa3426`.
[Passing final CI run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53101331528)
compiled SPD-classes, core and desktop, passed 4,024 independent rule/RNG
assertions, 24 real-world round-trip checks and **242 real desktop graphical
and boundary checks** (80 graphical + 162 boundary). Earlier intermediate
runs [219 checks](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53100383156)
and [240 checks](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53100858297)
also passed.

### Presentation implementation

- The already-tested rewind transaction still restores the original world
  and charges the reconstructed watch exactly once. The film is **visual
  only**: it shows actual previously rendered, clean dungeon frames in
  reverse order, including movement, combat, pickups, camera and historical
  HUD. It never advances or resimulates the game or consumes gameplay RNG.
  The restored scene and actor input gate stay locked until the film ends.
- A tape exists only while recording; windows are excluded. Capture at
  stable input boundaries and at most about 15 motion samples/second.
  Opaque RGB pixel frames use integer-ratio nearest-neighbour reduction,
  at most 640 pixels on the long side. Keep at most 72 frames and a 32 MiB
  budget of retained RGB frame bytes; thin older intermediate frames while
  retaining the anchor. Temporary full-screen GL readback and the current
  GPU texture are additional allocations, not included in this budget.
  The completed film lasts 2.10 seconds and ends on the original anchor.
- The three **exact approved WAVs** are included under
  `core/src/main/assets/sounds/`: record V2, rewind V1, completion V2.
  Use the ordinary Sample API and game sound-volume/mute settings; no new
  sound generation or pitch changes. Record plays only on successful
  start, rewind only after the underlying transaction succeeds, completion
  after the film reaches its anchor. Cancellation/expiry do not play rewind
  or completion. Individual rewind audio stops when a committed film is
  interrupted. The test verifies byte-for-byte SHA-256 and dispatch timing
  using the audio-disabled desktop backend, not physical speaker output.
- Pointer, key and scroll listeners consume input during the film; normal
  scene/actor updates are suspended. Pause or scene destruction releases
  all visual resources and unlocks input; an already committed rewind is
  not undone or charged again. A recording without a clean anchor image
  (e.g. same-frame action) or unsupported capture falls back to the restored
  world with timed sound/input lock, rather than inventing historical images.
  No visual frames are serialized into game saves. The ordinary message log
  retains its history across rewind; it is not a gameplay-state snapshot.

### Real combat/pickup footage

The desktop fixture placed a one-HP, temporarily paralyzed Rat and a
13-gold heap on an adjacent visible cell of the actual generated dungeon.
Normal hero cell selection, weapon attack and item pickup killed the rat and
collected the heap. The reverse film showed the actual later frame (13 gold,
rat defeated), then the original anchor (0 gold, living rat and ground heap).
The restored world contained the same rat ID, HP, cell and live sprite, plus
the original gold heap and sprite; hero gold, position, XP and game time were
restored; only the watch's full charge was spent. Verified actual framebuffer
orientation, descending frame indexes, endpoint similarity, input lock,
asset hashes, three-sound order, mute, interruption during a committed film,
visual budget, and all previous boundary regressions.

| Real playback start | Real playback anchor | Restored actual world |
| --- | --- | --- |
| ![Reverse film starts after combat and pickup](screenshots/chronoflow-replay/18-combat-replay-present.png) | ![Reverse film returns to recorded anchor](screenshots/chronoflow-replay/19-combat-replay-anchor.png) | ![Actual world after rewind](screenshots/chronoflow-replay/20-combat-restored-world.png) |

[All 20 original test screenshots (Actions artifact, 14-day retention)](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53101331528/artifacts/18385864960).

The desktop run is a disposable deterministic fixture, not a completed
normal playthrough or an Android hardware performance/audio test. Short
films are sampled rather than lossless high-FPS screen recordings; mobile
GL readback performance, physical audio latency, and orientation changes
remain to be reviewed. The experimental watch remains debug opt-in, normal
drops unchanged. Next: rolling history and blessed automatic death rewind,
then cursed rewind and fragment discovery. Do not merge or release yet.

## Phase 8 — blessed lethal-hit rewind, not resurrection (2027-01-01)

Implementation commit: `b785bb6a371b36967dcb13c308e8e73904061b24`.
[Passing CI run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53103433636):
4,024 independent assertions, 24 actual Dungeon snapshot round-trip checks,
and **327 real desktop graphical and boundary checks** (including 85 new
blessing/lethal-hit checks), all passed; core and desktop compiled.

- Full Waterskin blessing uses the original blessed Ankh's one-turn
  interaction model. It empties the Waterskin, adds a golden glow and
  the independent English/Chinese blessed description. A cursed watch
  cannot be blessed. A partially charged watch can receive a blessing,
  but cannot trigger it until fully charged.
- The watch intercepts truly lethal HP loss at entry to `Hero.die`,
  before native Ankh selection or the death UI/ranking path. A pending
  request freezes the actor and input gates and transfers the atomic
  restore to the render thread. This is prevention of death by reversing
  the world, not resurrection; a successful rewind leaves an existing
  blessed Ankh intact. It uses the real rewind film and approved rewind
  and completion sounds. The reconstructed watch loses its single-use
  blessing and all energy. No extra active-recording interruption cost.
- Maintain a rolling, bounded history of the equipped, blessed, noncursed
  watch's safe gameplay states even before its charge is full. Target a
  state 15 standard turns in the past regardless of watch level, or the
  earliest available safe state within the current floor and Boss
  boundary. Boss seal and unseal discard prior history. The history is
  in memory, starts after blessing/equipping, and rebuilds after scene
  or save reload; therefore it cannot restore the water already spent to
  obtain the current blessing. Stable player input and eligible
  automatic hero-turn checkpoints supply mechanical targets. Keep a
  separate rolling visual tape, with the phase 7 timed fallback when the
  exact clean anchor frame is not captured. History cannot cross a
  floor, invalid boundary, or current time-power conflict.
- If no strictly earlier valid snapshot exists, charge is insufficient,
  or the watch is otherwise ineligible, use the vanilla death/Ankh path
  without spending the blessing. A fatal recovery snapshot allows the
  transaction to roll back and then invoke native death on restore failure
  when recovery succeeds.

Real desktop fixture results: +0 watch rewound exactly 15 turns on lethal
damage without consuming the separate blessed Ankh; restored HP, gold,
time, position and world context; charged to 0% and became unblessed.
Actual scheduled poison damage in a sealed Boss fight after five turns
rewound only to the sealed fight's start despite more than fifteen
preceding turns outside combat. After unsealing, another lethal hit
could not return to the finished fight. Undercharged and fully charged
but history-less blessed watches both fell back to a real vanilla blessed
Ankh while preserving the watch's blessing and charge.

[26 real test screenshots (14-day CI artifact)](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53103433636/artifacts/18387546801).

These are controlled desktop fixtures; long mobile auto-rest/pathing,
Android performance, abrupt process termination during a lethal
transaction, and forced failure of the fatal recovery path have not been
independently validated. The watch remains debug opt-in; no normal drop
pool changes or release/merge. Next: cursed rolling rewind and
nonrewindable trigger/cooldown ledger, then temporal fragment generation.

## Phase 9 — cursed rolling rewind and the non-rewindable curse ledger (2027-01-01)

The mechanic is implemented on the experimental feature branch. The initial
implementation was `8b10d2286ce7ecce8dcfa773a00948e989ba67b0`, followed by
visual-anchor retention and exact serialized RNG verification fixes. Normal
artifact generation is still unchanged.

- An equipped cursed watch cannot be used actively or blessed. It never
  naturally charges while cursed. It can trigger with **0% energy**.
  At an eligible safe standard-turn gate with sufficient history the chance
  is 1.5%; a separate unbiased draw chooses 1–5 turns uniformly. If the full
  interval is unavailable, clamp to the oldest safe checkpoint within the
  requested interval, requiring at least one full standard turn. Unsafe
  or missed gates do not queue a burst of later probability rolls.
- Maintain a separate five-turn rolling history (up to 32 checkpoints,
  8 MiB retained mechanical snapshot budget) only for the equipped cursed
  watch in an unsealed floor. Clear it at floor/Boss/exit, unequip and
  conflicting time abilities. Sealed combat and magic immunity block the
  curse. Boss end starts a fresh history; no completed battle can be restored.
- The run-owned SplitMix64 curse RNG, remaining 30-turn cooldown, and
  fractional pending opportunity are saved in the ordinary disk run bundle,
  deliberately excluded from in-memory world snapshots. Actual standard
  actor time advances the ledger; restore rebases its clock without rolling
  back its state. It can count down during ineligible periods, but those
  periods cannot consume curse random draws. Detaching/cleansing/re-equipping
  never resets the run ledger. No game-owned RNG calls are used to roll curse
  events. No energy or blessing cost is applied to the reconstructed watch.
- The actor or stable input request stops further actions before reconstruction.
  The same atomic world transaction restores character, dungeon, items,
  scheduler and actual snapshot RNG. No input is accepted during the
  reverse playback. The rolling visual tape favors stable frames; when exact
  historical framebuffer capture is missing, it shows only real frames at
  or after the target before revealing the restored world. If no suitable
  image exists, the restored world and timed sound/input lock are the fallback.
  The short 1.2-second replay uses the approved rewind effect at 1.75x
  playback speed and the approved unchanged completion effect, no record sound.
  Playback retains/restores the reconstructed gameplay RNG stream.
- A failed restoration does not debit watch energy. The already consumed
  independent trigger/cooldown remains to avoid looping failed events, with
  backup recovery when possible.

Independent checks: 151 new checks of the ledger, isolated RNG, probability
distribution and bounded history; seed-fixed 200,000 eligible opportunities
without cooldown produced 2,974 triggers (1.487%), lengths 1–5 counted
606, 579, 617, 595, 577. These statistics are a test of the specified
Bernoulli and length draws, not a normal playthrough frequency measurement.

The first real desktop trial passed actual five-turn world rewind,
zero-charge/unchanged blessing, independent RNG/cooldown retention and
all earlier graphical tests, but did not capture the expected exact visual
anchor. The second trial captured the real curse reverse film and restored
the five-turn world, but the RNG assertion compared a later rendered
frame rather than the serialized mechanical anchor. The refined test uses
the exact serialized RNG and inspects it at playback start and end.

Final passing implementation commit: `6791a93d94cea6899a9a65fc5a76c96c0783707f`.
[Passing CI run](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53105545493)
compiled the real game and desktop, passed **4,175 independent assertions**,
24 actual Dungeon round-trip checks, and **408 real desktop graphical and
boundary checks** (81 new curse checks in addition to the preceding 327).
The final run verified exact checkpoint RNG at the beginning and end of the
real curse film, only rewind/completion sound dispatch and shortened timing,
five-turn return of gold and zero-charge blessed-but-cursed watch state,
full cooldown after rewind, decrement across three replayed turns without
a reroll, real pause/save/reload preservation of 27 remaining turns and the
independent RNG, 28 sealed combat turns with no curse draws or history,
and a seeded five-turn curse during auto-rest that clamped to the one
available turn after Boss unseal.

[31 actual graphical test screenshots (14-day CI artifact)](https://github.com/JIUBlE/Shattered-PD-Workshop/actions/runs/53105545493/artifacts/18387762492).
These are deterministic desktop fixtures with software GL and an audio
dispatch probe, not Android performance tests, physical audio playback,
a complete normal run, or abrupt process termination during reconstruction.
Very fast/fractional actions or transient unsupported checkpoints can skip
a roll or use the partial/timed visual fallback. A failure of both world
restore and its recovery is still fail-closed rather than continued play.
The opt-in debug gate and normal artifact drop pool remain unchanged.
Next stage: temporal fragment discovery, level generation and direct
absorption, then artifact drop weight and full run balance integration.

## Phase 10 — natural Temporal Fragment generation and direct absorption (2027-01-01)

Initial implementation `f947d51ad08f0b6a9bff44ee6f18d7a8c3520f6e`.
The follow-up `962be227849467051c029c14d91c4788d664f438` corrected a
vanilla integration detail identified by the real level-generation test:
`LevelTransition.inside(int)` relies on the active global floor, which is
not yet assigned when a new floor is generated. Check each transition
against a point computed from the new floor itself; preserve the game RNG
around both candidate search and placement.

- Each main region derives a reproducible uniform pair of two distinct
  ordinary floors from the run seed (six equally likely pairs). The
  schedule is independent of the gameplay RNG and need not persist a
  second copy of the seed-derived pairs. No Boss/branch/final floor is
  eligible. No retroactive placement on old floors: the hook is in the
  first-generation path of `Dungeon.newLevel` after ordinary map, mobs,
  items and all original rewards have been generated.
- A watch held in the backpack or equipment slot can spawn fragments;
  no watch means no spawn. Normal selected slots generate one unless the
  budget is exhausted. Late acquisition/failed placement can catch up by
  ceil(max(0, earlier scheduled slots - used budget) / 3) per subsequent
  eligible floor, plus the normal slot if selected. The actual total
  physical drops cannot exceed ten; level +10 stops generation. No
  late-acquisition guarantee to reach +10 if few floors remain.
- Placement rolls are 70% ordinary ground, 20% new unlocked chest, 10%
  secret-room ground. Scan genuinely empty eligible room interiors, avoid
  traps, mobs, plants, transitions, hazardous/pit terrain and entrance/exit
  rooms. Never replace or modify ordinary loot, key chests, shops or
  existing map terrain. Unavailable secret placement falls back to ordinary
  ground; if no eligible space exists, do not consume the placement budget.
  Therefore the 70/20/10 figures describe requested placement draws;
  realized secret frequency depends on the actual room layout.
- `Dungeon.LimitedDrops.CHRONOFLOW_FRAGMENTS` stores the run-wide budget
  in vanilla saves and world snapshots, but the present budget overrides
  any historical count on rewind. Reconcile with the existing watch
  marker and its level for transfer/old-fixture compatibility. Only a
  successfully placed fragment commits a slot. Swapping the watch or
  revisiting an old floor cannot reset or duplicate the budget.
- The existing approved 16x16 fragment atlas tile is used in real dungeon
  heaps. A normal pickup absorbs directly into the possessed artifact,
  spends the game's native pickup delay, uses the existing dew/petal-style
  effect and localized message, and never enters a bag. Generic bag
  collection returns false. If no watch is possessed, leave the fragment
  in the world. Match original rose treatment of excess at max level:
  consume the old fragment with a message and ordinary pickup delay, no
  +11. Suppress the redundant vanilla inventory pickup/failure message.
- Revised per designer direction: present watch attributes (including level,
  integer and fractional charge, blessing, curse/identification and fragment
  budget) persist through manual, blessed and cursed rewinds. Reconcile them
  to the reconstructed watch before applying the specific rewind cost once.
  Each fragment has a stable per-run identity. Absorbed identities are stored
  in a disk-only ledger, outside rewind snapshots, and removed from historical
  heaps or pending floor drops during reconstruction. Preserve other loot
  and unabsorbed fragments. A max-level discard is consumed too. Run-wide
  generation usage persists. Blessing during active recording is disabled
  to avoid restoring spent dew while retaining the blessing. An active
  record keeps its original length; permanent upgrades benefit later records.

Independent verification: 5,000 fixed seeds, 430,055 new schedule/late
catch-up/cap/placement checks, all passed; every region always selected
two ordinary floors. 100,000 placement draws gave 69,865 ground, 19,950
chest and 10,185 secret requests. The first CI run compiled the real game
and passed 27 actual Dungeon snapshot checks (including fragment and
budget recovery), then exposed the detached transition-coordinate bug
during real seed generation. A subsequent run passed 86 actual generation
and upgrade checks; the desktop pickup assertion required further investigation.
The revised tests check persistent upgrade, disappearance and save/load.

### R6 blessing rule supersedes historical R2–R5 charge-gate notes
The paid blessing now intercepts lethal damage at any charge (including 0%). The one-time blessing and all remaining whole/fractional charge are cleared on success. Ordinary manual record still requires 100%. Lethal chasm landing retains the source-floor exception. The item description is only the updated poetic paragraph; the old mechanics and debug-history paragraphs are no longer appended to item info. All other earlier restrictions remain.

## R7 curse rebalance
Supersedes the historical 1.5% / uniform 1–5-turn rule above. Eligible
standard-turn chance is 3%, with a fixed requested eight-turn rewind and
an eight-turn mechanical/visual window. Short history clamps to the oldest
valid checkpoint. Independent cooldown is now 20 turns (old saved cooldowns
clamp to 20 without changing the RNG state); other boundaries and watch
invariants remain unchanged. No extra random draw chooses length.
