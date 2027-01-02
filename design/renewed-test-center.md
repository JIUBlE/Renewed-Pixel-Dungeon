# INDEV test mode — physical test bags

Reference: [Transformation Pixel Dungeon, GPL-3.0](https://github.com/dongyusangyu/transformation-pixel-dungeon-master/tree/master/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/custom/testmode). Examined TestBag, TestBag1, HeroClass.doChallengeSpawn and Bag.canHold at source tree 90d76b27fd1fc8bffc4a9ee5e34f7f087654f8dd. Renewed uses its own implementation and existing upstream/Renewed item assets.

- Open by the main-menu test center or the INDEV challenge selector at hero creation. Test flag is persisted in the run; no daily/R5, no normal ranking, achievements, catalog or guide progress.
- Two actual bags in the hero's ordinary backpack, with native bag tabs: 1 (locked chest, capacity 19) and 2 (crystal chest, capacity 24), no inventory capacity cost because ordinary backpack rules grant a slot per bag. Native item action UI, save/load and quickslots. Existing test saves receive the two bags once on load; tools are reusable and not available to normal item selectors.
- Bag 1: bounded debug panel, mob placer, trap placer, state/invulnerability, backpack cleaner, floor controller, bulk supplies, armor/artifact/melee/missile/ring and wand/consumable generators, alignment, attribute viewer, buff application.
- Bag 2: terrain, blob effects, strength/level, talent (native metamorphosis and talent points), specialization (native mask and crown). Fresh test runs get the existing potion, scroll and wand bags and a full waterskin.
- Deliberately omitted: arbitrary command/reflection console, custom rat/weapon/wand, tower boss placer, alternate time door, exclusive sublimation scroll, distinct test arena and hiking backpack, non-base classes, and win-triggering Amulet from bulk supplies. Map mutation restricted to ordinary visible floors, not transitions, quest cells or boss maps; floor jumps cannot bypass sealed boss fights or active time effects. The existing watch is unchanged.
- Tool layout follows the reference's two groups, with unsupported controls hidden rather than inventing placeholders.
- Package/version name/fixed INDEV certificate unchanged. Only experimental branch.
