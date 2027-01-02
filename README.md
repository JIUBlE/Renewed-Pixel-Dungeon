<p align="center"><img src="artwork/branding/renewed-icon.png" width="96" alt="革新的像素地牢"></p>

# 革新的像素地牢 · Renewed Pixel Dungeon

《革新的像素地牢》是基于[《破碎的像素地牢》](https://github.com/00-Evan/shattered-pixel-dungeon)的独立开源改版。游戏保留了回合制战斗和随机生成的地牢，新增了可以回溯时间的神器「时光洪流怀表」。

## 时光洪流怀表

你可以在地牢中找到这枚怀表。装备后，在推门或迎战前记录当前时刻。只要记录仍然有效，你就能回到那一刻，换一种方式应对眼前的局面。你的生命值、敌人的位置和地上的物品也会随之恢复。

收集时光残片可以延长记录时间。用一整囊露珠祝福怀表后，它还能在你受到致命伤害时自动回溯一次。受诅咒的怀表则可能自行回溯。

## 开发中

实验版提供离线寻种和测试工具。巨魔铁匠的可选挑战目前仅有桌面演示，尚未加入常规游戏。

## 构建

- 桌面版运行 `./gradlew :desktop:debug`
- Android 版运行 `./gradlew :android:assembleRelease`

## 来源与许可

《革新的像素地牢》由 [JIUBlE](https://github.com/JIUBlE) 维护，独立于上游项目。Evan Debenham 开发的《破碎的像素地牢》源自 Oleg Dolya 的《像素地牢》。上游代码和资源保留原署名及许可，新增代码采用 [GPL-3.0-or-later](LICENSE.txt)。

[上游项目原文](docs/UPSTREAM-README.md) · [构建工作流](.github/workflows/chronoflow-apk.yml)

---

**Renewed Pixel Dungeon** is an independent, open-source variant of Shattered Pixel Dungeon. Its Chronoflow Pocket Watch lets you record a moment and rewind to it. An optional encounter with the troll blacksmith is in development.
