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
