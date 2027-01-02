# 革新地牢：经典物品美术基线 / Classic item art baseline

## 美术规范

未来新增物品优先采用经典像素地牢的美术语言：16×16 画布、清晰剪影、少量高对比色阶、优先以外形和配色辨识；细节不牺牲实际游戏尺寸中的可读性。

本次是对既有开源素材的按物品恢复，不是回退 4.0.4 的游戏版本，也不是重绘官方素材。经典资源出处为 [Shattered Pixel Dungeon v3.3.8](https://github.com/00-Evan/shattered-pixel-dungeon/tree/v3.3.8)（发布提交 7b8b845），原作者、版权声明与 [GNU GPL v3 许可证](https://github.com/00-Evan/shattered-pixel-dungeon/blob/v3.3.8/LICENSE.txt) 保持原有归属。只采用官方旧版本素材；蜕变地牢仅作为只读风格对照，不从其仓库移植独立修改。

- 上游参考：`core/src/main/assets/sprites/items.png`，Git blob `f71ac701207082eb901295fa20a6d19a7565e58e`，SHA-256 `ce2496368660e9b2c4b50401fe4436656cfab5f7785f667ef32aa6a294caacaf`。
- 革新替换前：`eb2477ca2045bb78f538c736e763b7262a5817ff`，atlas Git blob `78d3b0afea15d0a5260dab9972f085a8e8f2acc7`。
- 本次恢复范围：卷轴、秘卷、符石、药剂、秘药、种子、飞镖、炼金合剂/魔药/法术，以及与其有关的占位图、能量、露珠和三个小饰品。确认 124 项匹配上游旧图（其中 123 项像素变化），未选择的 388 格 RGBA 完全保持原样。
- 七个法术按名称适配新版位置；四种新增属性元素、金库任务物品、新版地形、自定义怀表/碎片、品牌美术全部保留。仅调整 14 项图像裁切尺寸，不改变物品编号、玩法、种子、背包逻辑。
- 安卓游戏与寻种前端共同使用当前 `sprites/items.png`，构建时同步重新打包。独立前端包仅在游戏原生 Rust 引擎连接时具备寻种能力。

## 审核与维护

`tools/legacy-art/manifest.tsv` 记录经典物品的旧位置、当前编号、裁切尺寸与逐格 RGBA SHA-256。每次资源或裁切规则变化后的 CI 使用无第三方依赖的验证器，检查 124 项像素、编号和裁切边界，避免后续上游合并时意外重新引入新版图标：

```sh
python3 tools/legacy-art/verify.py
```

如以后有意替换其中某个旧图标，应同时更新对应清单及美术决策记录。
