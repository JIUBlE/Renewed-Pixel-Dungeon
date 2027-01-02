# Phase 1 · Independent armor damage motion atlas

Review-only assets for the Troll Blacksmith encounter. 38×39 native pixel frames; 25×26 logical render size. Nearest-neighbor sampling. No asset is a production NPC replacement.

| Resource | Layout |
| --- | --- |
| `phase1-pose-damage-atlas-1026x312.png` | 27 distinct poses × 8 damage masks, horizontal poses and vertical masks |
| `phase1-vent-damage-atlas-912x156.png` | 24 exhaust poses (8 each: toxic, corrosive, paralysis) × 4 damage masks with tank attached |
| `manifest.json` | Pose-index mapping by source strip, independent damage pixel counts and compatible pose alignments |
| `build-atlas.cjs` | Reproducible local artwork assembly using Node.js and pngjs; source frames in ../clear-glass-v2; not a production build dependency |

Damage bits: 1 = plate, 2 = coil, 4 = circulation tank. Mask 0 = intact; 7 = all destroyed. Atlas frame index = mask × 27 + pose ID. Vent frame index = mask × 24 + gas variant × 8 + pose. Each destroyed region is independent and only replaces its own pixels. Corrosive gas is orange-red, toxic green and paralysis yellow. Empty glass remains colorless. The prior 16×16 logical floor scraps are unchanged.

Original clear-glass intact frames are preserved; manually bounded per-pose replacements account for moving armor, and compatible idle/walk frames use aligned static damage source pixels. All assets remain candidates pending full visual acceptance. The material atlas may retain small damaged glass stubs matching the static base; the full working vessel must not return in a destroyed state.

Real GameScene rehearsal: [commit cc8944e](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/commit/cc8944edd7cf9b49afacd12f653c4646bb4c016a), [Actions 53311522416](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53311522416), successful. 304 motion-frame displays, 96 vent-frame displays, 108 partial-damage elemental charge/slam displays, disjoint pixel combination checks, six damage-order state checks, three successive break effects and continued motion with lasting scraps. These are isolated visual stand-ins and test-only state gates; the exhaustive frame matrix includes poses that are not legal gameplay actions after a given break. No formal enemy AI, skill simulation, combat balancing, Android release, or save migration.
