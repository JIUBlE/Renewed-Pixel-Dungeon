# Phase 2 · Troll blacksmith

The standing pose uses `phase2-D-large-ready-65x73.png` (RGBA, native pixels, scaled to 2/3, including the raised hammer). The sprite keeps the damage from phase one.

| Asset | Contents |
| --- | --- |
| phase2-candidates-256x64.png | A/B/C/D, 4×64×64 bottom-anchored candidates |
| phase2-large-candidates-160x80.png | E (larger C), F (larger D), 2×80×80 |
| phase2-D-large-ready-65x73.png | F/D-large, cropped to the sprite bounds |
| phase2-transition-strip-1520x80.png | 19 frames at 80×80, from broken armor to the raised hammer |
| transition-frames.json | per-pose tight size, foot anchor, and visual rehearsal hold timings |

See [design specification](../../../../design/troll-blacksmith-phase2.md) for investigation text, anvil-centered shockwave design, ground debris persistence, and implementation boundaries. Comparison [Actions 53314025589](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53314025589) and transformation [Actions 53315083399](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53315083399). The [ten-strike sequence](https://github.com/JIUBlE/Renewed-Pixel-Dungeon/actions/runs/53325392151) uses a desktop GameScene on floor 15. Damage, status effects and save handling are outside the scope of this preview.
