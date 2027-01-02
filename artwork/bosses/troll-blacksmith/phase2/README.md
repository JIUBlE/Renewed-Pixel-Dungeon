# Phase 2 · Troll blacksmith

The approved static design is `phase2-D-large-ready-65x73.png` (RGBA, original native pixels; render at 2/3 per axis; bounds include the raised hammer). No new armor modules or production NPC assets.

| Asset | Contents |
| --- | --- |
| phase2-candidates-256x64.png | A/B/C/D, 4×64×64 bottom-anchored candidates |
| phase2-large-candidates-160x80.png | E (larger C), F (larger D), 2×80×80 |
| phase2-D-large-ready-65x73.png | approved F/D-large tight frame, target for subsequent animation |
| phase2-transition-strip-1520x80.png | 19×80×80 transition pose cells, candidate awaiting animation acceptance |
| transition-frames.json | per-pose tight size, foot anchor, and visual rehearsal hold timings |

See [design specification](../../../../design/troll-blacksmith-phase2.md) for investigation text, anvil-centered shockwave design, ground debris persistence, and implementation boundaries. Comparison [Actions 53314025589](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53314025589); transformation [Actions 53315083399](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53315083399). Both run in isolated real GameScene floor-15 test fixture. No production battle logic, Android release, save migration or balance changes.
