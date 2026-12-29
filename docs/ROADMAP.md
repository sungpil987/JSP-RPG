# JSP-RPG Roadmap

Progress measures implemented and verified player-facing scope, not the number of classes or files. CI compilation and asset checks do not count as in-game verification. The prior 42% estimate was optimistic for the stated MMORPG-sized target and is replaced below.

## Current checkpoint

| Update | Status | Evidence and remaining work |
| --- | --- | --- |
| 0.1 Foundation | Partial | Paper plugin and Windows launcher exist. Backup/restore and upgrade safety need real-world checks. |
| 0.2 Combat | Partial | Skills and MythicMobs hooks exist. Confirm damage, targeting, cooldowns, multiplayer behavior, and balance in Paper. |
| 0.3 Equipment | Partial | Gear, enhancement, and drops exist. Sets, accessories, crafting, and end-to-end save compatibility are missing. |
| 0.4 Visual | Partial | Pack generation validates 48 weapon model/rank bindings and texture references in CI. Client rendering, pack delivery, and all-class weapon appearance still need in-game checks. |
| 0.5 World & Art | Partial | Four regions and generated creature art exist. Region layout is mostly anchored to existing terrain; a full connected RPG world is not implemented. |
| 0.6 Town | Unverified | Build packages the 156×84×140 Mossheart schematic and WorldEdit. Actual import, spawn placement, NPCs, and travel have not been verified in Paper. |
| 0.7 Monsters | Partial | Four community models with 103 baked parts and animation frames are packaged. Hitboxes, attacks, animation, and visibility need in-game checks. |
| 0.8 Classes | Partial | Eight base jobs and skills exist. The 16 advancement branches are not yet meaningfully differentiated in play. |
| 0.9 Story | Partial | First-act quests and save data exist. Verify unlocks, choices, rewards, and reload persistence in-game. |
| 0.9.1 Quality patch | CI passed | Workflow 52525061609 generated the pack, compiled the plugin, and packaged the town files. It did not launch Paper or verify gameplay. |
| 0.9.2 Combat hitbox patch | CI passed | Custom-mob swing hit testing no longer depends on ItemDisplay rendering and no longer rejects a tagged custom mob as an obstruction. Paper gameplay remains unverified. |

## Estimated completion by area

These are conservative estimates against the full requested game, not percentages of code written.

| Area | Estimate |
| --- | ---: |
| Foundation, persistence, and packaging | 35% |
| Combat and classes | 20% |
| Equipment and economy | 12% |
| Art, HUD, and client experience | 10% |
| World, town, and travel | 8% |
| Story and quests | 10% |
| Dungeon, raid, life skills, collection, cosmetics, and endgame | 0% |
| **Overall** | **About 12%** |

## Next work

1. Run the packaged build on Paper 1.20.1 and record startup logs plus the in-game resource-pack status.
2. Reproduce each reported issue in a clean test world: all eight weapon types, melee/ranged damage, damage numbers, custom mob retaliation, and hitbox alignment.
3. Verify town schematic paste and NPC placement in its separate world. Preserve all existing world folders and player data.
4. Fix confirmed failures and add repeatable smoke checks to CI where they can test the real runtime.
5. Only after combat, pack delivery, and town import are verified, build a first solo dungeon with entry checks, waves, boss patterns, rewards, and restart-safe completion state.
6. Continue with equipment 2.0, differentiated advancement branches, connected region maps, and then client-side UI work.

No gameplay completion percentage should increase from a successful compile alone.
