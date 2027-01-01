<p align="center"><img src="artwork/branding/renewed-icon.png" width="128" alt="Renewed Pixel Dungeon"></p>

# 革新的像素地牢 · Renewed Pixel Dungeon

一款基于 [破碎的像素地牢（Shattered Pixel Dungeon）](https://github.com/00-Evan/shattered-pixel-dungeon) 开发的独立开源 Roguelike 改版。我们希望保留像素探索的核心体验，并逐步革新神器、武器、英雄、玩法和地牢层级。

## 已实现

- 新神器 **时光洪流怀表**：主动记录与回溯、时光残片升级、祝福替命、诅咒时的非自愿回溯，以及回溯动画和音效。
- 正式游戏的正常神器生成和图鉴集成；不默认赠予怀表，不启用测试入口。
- 独立项目名称及新的石门图标。

## 开发方向

接下来将逐步重构物品生成、武器与装备、职业和地牢机制。每项改动独立讨论、验证，再合入开发主线。物品生成将优先研究与地图布局解耦，以支持高速、可复现的查种。

## 开发

默认分支为 `develop`；原始上游历史及旧项目分支均保留。旧仓库 [Shattered-PD-Workshop](https://github.com/JIUBlE/Shattered-PD-Workshop) 继续作为历史备份。

- 桌面调试：`./gradlew :desktop:debug`
- Android 构建：`./gradlew :android:assembleRelease`
- [构建工作流](.github/workflows/chronoflow-apk.yml)

## 来源、署名及许可

本项目源于 Evan Debenham 的 Shattered Pixel Dungeon，后者源于 Oleg Dolya 的 Pixel Dungeon。上游代码及资源保留其原有署名与许可；我们新增的代码按仓库 GPL-3.0-or-later 许可发布。[原上游 README](docs/UPSTREAM-README.md)。

本项目并非官方破碎地牢版本，未代表原作者发布。有关原作者的官方应用、联系方式与捐助方式，请访问其项目主页。

---

**Renewed Pixel Dungeon** is an independent, community-developed modification of Shattered Pixel Dungeon. Its first addition is the Chronoflow Pocket Watch, an artifact that rewinds time. We plan incremental changes to loot generation, weapons, artifacts, heroes, gameplay and dungeon progression. The original authors and licenses remain credited.
