# 革新的像素地牢：内容先行生成重构

## 目标与参考

将“这一层有哪些内容”与“这些内容放在哪里”分开，最终允许 SeedLens 在没有可渲染地图、房间实例和怪物实例的情况下查种。游戏与查种器以同一内容规则版本为准。

参考实际源码与我们的既有查种器：
- [蜕变地牢 0.3.2fix1 对应源码](https://github.com/JIUBlE/Transformation-Pixel-Dungeon-Coop/tree/91a78b3a70791d66ba56f0a96ab85f5596ef3892)
- [ContentPlan](https://github.com/JIUBlE/Transformation-Pixel-Dungeon-Coop/blob/91a78b3a70791d66ba56f0a96ab85f5596ef3892/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/ContentPlan.java): 初始职业/挑战/种子快照，房间、自然物品、任务、商店等内容清单和按层推进的状态。
- [ContentBuild](https://github.com/JIUBlE/Transformation-Pixel-Dungeon-Coop/blob/91a78b3a70791d66ba56f0a96ab85f5596ef3892/core/src/main/java/com/shatteredpixel/shatteredpixeldungeon/items/ContentBuild.java): 消费内容方案、预留神器、物化和核验。
- [SeedLens 1.1.1 接入文档](https://github.com/JIUBlE/SeedLens/blob/main/INTEGRATION.md): 0.3.2fix1、内容规则 v6、Rust 内容引擎，按需 Java 地图预览，批量查种、剪枝、线程及版本校验。

参考的是架构，而不是移植蜕变地牢的物品种类、掉率、特殊职业、挑战或平衡。当前革新地牢基于破碎 v4.0.4，两者规则不能直接混用。

## 当前第一阶段：自然随机掉落内容预生成（内容版本 1）

- 新局记录 `generation_version=1`；旧存档没有字段时仍走版本 0。版本随正常存档和怀表的 run bundle 序列化。
- 普通主地牢层（1–24，排除 Boss）先运行原有固定补给及环境逻辑，再用独立的 NATURAL1 随机流调用原有 Generator 抽取自然掉落。保留 3/4/5 件的 60/30/10 权重和大型层 +2，实际抽取的 null 结果不补抽。
- 建层前只抽一次，以局部清单保存 Item；地图重试不会再次抽取该清单。建层后用同一批物品执行原来的坐标、容器、宝箱怪和放置逻辑。
- 不改 Generator 权重；继续使用其共享消耗牌组及神器唯一性限制。怀表残片是玩家持有状态相关的动态掉落，保留原有永久吸收、掉落及回溯逻辑。
- 不改变 Boss、支线地牢、终层及旧存档逻辑。新版本种子内容会与老版本不同，这是规则版本升级的有意结果。

### 当前边界

这只是第一段解耦。Generator 目前有跨楼层的共享牌组状态；特殊房间、任务、商店、容器、装备细节及玩家动态状态尚未移入纯内容模型。当前不能保证从 seed 直接推演全局自然物品，也不能宣称已达到 SeedLens 的完整查种吞吐量。不能将本版本误标为兼容蜕变地牢的 SeedLens 引擎。

## 后续拆解

1. 将 Generator 的可变状态提取为可复制、可序列化的 RunDeck（类别、牌组、神器、计数），使纯规划器不读取 Dungeon 全局对象。显式输入初始种子、职业、挑战，使用固定域的地图/物品/房间/容器随机流。
2. 构建主地牢 ContentProfile / FloorPlan：先选房间类型、环境和任务，再抽取奖励的 item id、初始强化、诅咒、附魔/刻印、数量、来源和互斥关系；固定配额及神器预留合入事务。可顺序推演各层，而不创建格子。
3. 建层端只消费计划：按稳定 sourceId 物化对应的物品；对失败的布局尝试回滚消费索引及状态；防止漏生成、重复和神器重复。将动态掉落（怀表残片、财富戒指战斗掉落、遗物等）留在明确的运行时层。
4. 适配自己的 SeedLens 项目：新增革新地牢规则版本与独立数据目录，而不是替换蜕变规则。由纯内容引擎进行多线程搜索、稀有条件先行和按需建图；对未经支持的来源明确拒绝或走精确地图回退。

## 验收

- 单元：相同输入及同一牌组状态的自然清单一致，改变地图随机抽取次数不改变物品；抽取结束恢复外层 RNG，异常也恢复；旧存档/支线/Boss 走原逻辑。
- 平衡：100,000 个种子的自然抽取数量观察为 59,899 / 30,187 / 9,914，无权重改动。在 CI 中追加真实 Generator 对照、神器唯一性、现有怀表和楼层生成测试。
- 第二阶段完整性：至少 10,000 个不同种子，逐层比较规划器、实际游戏初始物品及来源；同时覆盖职业、挑战、Boss、钥匙/互斥奖励、神器跨楼层唯一性、布局失败重试、存档与回溯。
- 性能：固定种子范围、物品查询、机器和线程数，分别测完整建图、纯内容与早停查询的 seeds/s、峰值内存与命中一致性。先验证完全一致，再宣称性能提升。

## 自有查种器与统一 UI（补充决定）

革新地牢沿用我们自己的 [SeedLens](https://github.com/JIUBlE/SeedLens) Rust 引擎和前端，而不是移植蜕变地牢的查种器。规则兼容模块、独立 game profile 和实际内容数据待后续阶段完成；现存蜕变地牢支持保持原样。

[革新寻种 UI 主题预览分支](https://github.com/JIUBlE/SeedLens/tree/feature/renewed-profile/profiles/renewed) 已基于原 SeedLens 1.1.1 前端实现主题和预览构建脚本。使用本项目第一版石门、岩灰底色、青绿交互状态、金色标题及怀表贴图，保留查种、查一局、收藏、物品筛选、楼层规则、搜索档位与原有交互。预览只使用旧词典中的通用示例，并阻断实际查询；不能将其结果视为新规则的实现。

下一步重导真实革新词典与图集，并建立 game + generation version 的协议门禁；Rust 引擎的批量、剪枝、并行和缓存策略复用。新游戏 UI 逐步使用同一岩灰/青绿/金色像素主题，优先标题页、对话框和查种入口，避免一次性重绘所有 gameplay HUD 或物品图标。
