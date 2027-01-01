# 革新寻种 / Renewed Seed Search

革新的像素地牢独立查种器项目，属于本游戏仓库。没有其他查种器项目的代码、构建、发布或仓库依赖；不共享目录、游戏规则或运行时。我们的既有革新专用实验代码、测试向量、主题和原创批准素材迁移至此。

## 当前状态

- 独立 Rust crate（无需任何外部 crate），提供基于本游戏 Java 源码的 PRNG、房间随机流、牌组抽取、诊断 CLI。
- CI 从同一游戏提交重新生成 10,000 个 Java RNG 种子的牌组测试数据，由独立 Rust 实现读取并逐项比较。
- `tools/compare-actual-manifest.mjs`：严格的真实游戏/独立预测对照工具，默认要求整整 10,000 个连续种子、每种子 20 个普通楼层，原始物品属性逐项相等。
- `ui/index.html`：独立前端主题原型，保留已批准的石门图标和时光洪流怀表贴图；真实搜索入口在完整预测器验收前关闭。

## 构建和验证

从游戏仓库根目录：

```sh
cargo test --locked --manifest-path seed-search/Cargo.toml
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- inspect-stream 0123456789abcdef 0
sh tools/loot-tests/run.sh --deck-vectors > /tmp/renewed-deck-vectors.tsv
RENEWED_DECK_VECTORS=/tmp/renewed-deck-vectors.tsv cargo test --release --locked --manifest-path seed-search/Cargo.toml java_live_deck_vectors -- --ignored --nocapture
```

## 不应混淆的验收

牌组抽签一致性不等于实际掉落一致性。目前尚未完成全部物品来源、完整 Rust 生成器、神器跨楼层预留、Android JNI 或实机搜索性能验证。只有在 Java 实际游戏和 Rust 独立预测对一万个完整基准种子逐项零差异后，才开放本游戏真实查种入口。

## v4 实验：全局神器预留及无布局审计

- Java/Rust 均实现唯一神器预留掩码：内容牌组保留原权重与 RNG，游戏中的神器抽取屏蔽未来内容已预留的类。
- Java 实际建层与内容审计共用前置阶段；一趟独立的新游戏可跳过建图，规划 20 个普通层的自然物品、房间和任务奖励。审计消耗静态游戏状态，**不得在真实存档运行**。
- v4 秘密藏宝室在几何布局前决定金币总量（八次金币计算，之后均匀分配），植物室提前抽取最多四颗种子而不改变牌组。旧算法不变。
- CI 默认比较 16 个基准种子的每层内容牌组（可用 `-PauditCount=N` 扩大至 10,000），再仅对零差异种子启用预留测试，混入游戏抽签、比较实际物品清单并反复存取牌组；输出 `CONTENT_AUDIT`（差异类别、耗时）和 `RESERVED_CONTENT`（通过证据）。差异出现时不会开放完整预测。商店背包评分相同时，v4 固定按声明顺序打破平分，避免 Java 对象哈希导致同种子库存不一致。
- v4 尚未作为默认生成版本，不包含自动开局预留、完整物品属性预测、Boss/支线以及玩家动态状态。牌组审计不是 10,000 种子真实物品清单验收。

## 独立 Rust 热路径与速度基准

Java 内容审计是正确性的基准，不是正式查种引擎；其实例化物品和房间，不能作为百万级搜索的性能指标。

- 卡牌热路径改为固定容量 32 槽的栈内存（当前表最大 17 槽），缓存整型总权重、连续推进 48 位 LCG；不再每次抽签重复 scramble/jump 或每个牌组分配 Vec。新分数权重表将显式拒绝，不能静默改变概率。神器预留使用单个 u32。
- 第一层自然掉落抽取次数过滤器直接计算真实游戏的楼层 seed 与自然物品流，不建图、不创建 Java/Rust 物品，不每个种子调用 JNI。Java 重新生成 10,000 个种子向量给 Rust 核对。
- 发布优化构建扫描 10,000,000 个连续种子，分别单线程和全部可用核；输出匹配数、耗时、每秒候选种子。过滤谓词仅为“第一层有五次自然物品抽取”，**不是完整装备、神器或全地牢查种吞吐**。后续完整搜索应使用已证明安全的条件逐级剪枝，只在候选命中时深入生成；不可将这个前缀数字包装成完整查种性能。

```sh
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- bench-prefix 10000000 1
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- bench-prefix 10000000 4
```

## v5：真实第一层自然物品搜索（实验）

v5 独立内容牌组初始化与每次自然主物品 RNG，保留类别权重、装备等级与诅咒/附魔概率；种子映射会与 v1–v4 不同，因此默认游戏版本及旧存档不迁移。Rust 从同一 `Generator.java` 和装备附魔/刻印数组自动生成静态目录。

```sh
python3 seed-search/tools/generate-catalog.py --check
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- search-first ChronoflowPocketWatch 0 uncursed 10000000 4
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- search-first LeatherArmor 2 uncursed 10000000 4
```

查询只针对第一层自然主物品，不是特殊房间、商店、任务、拟态怪额外掉落、后续楼层或完整游戏的查种入口。目前核对类别、真实类、等级、诅咒、附魔/刻印、金币数量和所有自然主物品堆叠数量。CI 使用 10,000 个真实 Java 前置物品清单及 同样 10,000 个独立实际建层检查（包括精确堆叠数量）验证上述范围，通过后才运行实际物品性能测试。UI 与正式版仍保持禁用完整查种入口。

审计区分物品一致性与地图落点一致性：普通房间内相同的物品落在不同普通房间时，记录 `PLACEMENT_ONLY_DIFF`，不把地图随机布局当作物品不匹配。命名的特殊房间、商店、任务来源及物品字段仍须一致。原始实际物品 TSV 和严格外部对照工具仍保留实际房间名；目前不承诺准确预测物品所在格子或具体普通房间。

## v5：普通层跨区域独立查种（实验）

`WorldPlan` 从单一数值种子开始，纯 Rust 重建五个区域的 20 个普通楼层：保底物品、自然主物品及容器、特殊房间和隐藏房间、商店、任务奖励，以及楼层之间的牌组状态。房间选择和牌组状态均无需 Java 输入；Java 只在 CI 中作为独立对照基准。查询无需 Java、JNI、游戏地图、预存种子表或网络。匹配目标来自生成计划，不代表能同时取得互斥奖励。

```sh
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- search-world ChronoflowPocketWatch 0 uncursed 10000 4
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- search-world WandOfFireblast 3 any 10000 4
# Impossible target level: force all 20 floors per candidate.
cargo run --release --locked --manifest-path seed-search/Cargo.toml -- search-world WandOfFireblast 99 any 10000 4
```

默认从数值种子 0 开始；输出匹配总数、最早 32 个匹配数值种子及实际扫描速度。匹配时流式处理已生成的来源，提前结束；审计模式走同一算法但输出所有来源。初始物品视图及容器内最终物品不重复计数，植物室的候选种子不视作保证掉落。

CI 对 10,000 个种子 × 20 个普通楼层逐一核对物品类、等级、诅咒、附魔/刻印、金币和堆叠数量、来源顺序、容器类型、保底物品和每层牌组状态。测试将未识别的房间类型视为错误；已识别但不提供前置清单的房间用 `?` 标识，不声称没有后续物品。

**适用范围**：仅 v5 实验内容算法，战士，无挑战、无饰物，无玩家拾取／库存变化的固定基准。Boss 层、矿洞等支线、依赖实际地形或角色状态的绘制期物品、玩家行为引起的出现条件与掉落（含隐含奖励可获得性）、真实物品坐标及手机 JNI/UI 集成未纳入此验收。正式版及旧档保持不变。不能把前置来源一致性当作逐格实际建图一致性。

实际建层补充验证：`renewed-physical-v5.yml` 对 10 个独立分片（每 1,000 种子各 20 层）执行 Java 真实建层，逐层检查内容牌组以及所有预生成目录物品的类／等级／诅咒／数量是否存在。实际额外物品独立计数，金币、任务附魔及非目录物品不属于该补充测试的严格覆盖范围。地狱祭坛出入口继承普通祭坛奖励、实际只放楼梯的丢失奖励问题已在 v5 源规则中修正，早期实验版本不变。

### 固定辅助物品与神器专用投影

v5 普通层的房间奖励之外，23 类房间的解谜药水、钥匙和任务用品统一由 `Room.auxiliaryContent()` 提供：游戏在原绘制位置调用同一规则，Java 对照记录新增 `RoomAux`，Rust 按房间 ID 独立推算，不提前把它们混入保底牌组。第一次新增规则后的 10,000 种子/200,000 实际楼层检查中，2,848,426 个测试目录物品单位全部匹配，缺失与额外单位均为 0，内容牌组零差异（2027-01-01，GitHub Actions 53165182861）。测试不覆盖金币总量、非目录物品、附魔的实际落地、地图坐标、玩家行为、Boss/分支。

神器查询使用独立精确投影，遍历全部有关的普通层掉落来源，保留普通掉落和神器牌组顺序、房间序号、诅咒和金色拟态怪净化逻辑。唯一神器被抽中但不符合条件时可以安全提前拒绝。禁止使用概率近似跳过种子。对 10,000 个种子逐个核对所有神器的预测属性及存在性；每次修改投影必须通过完整 Java/Rust 源清单验收。

### R5 游戏内查种实验入口

`R5:AAA-AAA-AAA` 是显式版本标记，不改变普通种子或旧存档的生成规则。自定义 R5 种子选择战士并关闭挑战；预生成模型按照固定无饰物、无库存变更基准预测普通楼层。主界面“革新寻种”在加载对应版本的本地 Rust 库后打开，支持物品、最低等级、诅咒、楼层区间、候选起点和数量。计算在后台分块执行，可以停止，输出总匹配数量与最早 32 个种子。普通楼层之前的抽卡仍会依次计算，避免跳过前序牌组状态造成误判。

JNI 仅传输数值和结果，Rust 不调用 Java 生成器；没有网络和数据库。`native/build-android.sh` 使用 NDK 将库打包进四种 Android ABI；`native/build-linux.sh` 构建 Linux 桌面库（启动 JVM 时需设置 `-Djava.library.path=...`）。CI 构建独立 INDEV 测试包，不发布或合并正式版本。Boss、矿洞、金库、地图坐标、战斗、库存/饰物动态规则仍不在搜索承诺范围内。
