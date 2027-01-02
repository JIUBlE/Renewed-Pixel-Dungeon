# Renewed INDEV testing and title interface

## Test tools (opt-in)

Select **Test mode (INDEV)** in the challenge picker when starting a new independent development run. Open the in-game menu and choose **Test tools**. The test bit is saved with the run, cleared from the next run's default selection, excluded from the ordinary challenge count and never applied to daily or R5 runs. Test saves are labelled in the load menu. A release build masks the option and refuses copied test saves; no starting test item or tool is given to ordinary runs. Ranking submission, badge unlocking and new catalog/bestiary/document discoveries are suppressed for test runs.

Version 1: restore HP/hunger or set HP to 1, add 1000 gold or one strength, create chosen items from the real Generator class tables with explicit level/quantity, place a selected ordinary mob into a safe nearby cell, and jump to a real main-dungeon floor 1–25. Boss floors are loaded through the normal transition system; no arbitrary boss spawning on an incompatible level. Tool calls are checked again at a parked actor input gate and cannot operate during a pending/active time power or bypass a locked boss floor. Test mode is not part of the Rust static seed contract. It is intentionally not a general reflection console or external command executor.

## Title and project info

The title screen uses the approved original English antique-gold serif pixel-art wordmark (native 160×35 landscape, 92×51 portrait) and the existing fire animation on either side (24 frames, original frame geometry, red-orange-gold palette with preserved alpha), a two-column mobile/four-column landscape menu, and no support/development donation button. Changes and news describe only the Renewed project, bundled locally; the upstream automatic update/news service is not used for Renewed. About puts JIUBlE's independent project attribution first, and retains all upstream author, contributor, music, artwork and sound credit information and licensing.

Keep release and test signing/app identities separate. No production release or change of default generation is implied.
