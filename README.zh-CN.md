# Litematica Tweaks

[English](README.md) | **简体中文**

客户端 Fabric 模组，自动建造 Litematica 投影，并把一批建造辅助功能收进同一个 jar。

本项目 fork 自 [Yur1Ca/litematica-printer](https://github.com/Yur1Ca/litematica-printer)（AGPL-3.0）。上游打印机原本的功能全部保留，下面只列新增部分。

## 新增内容

**小工具分组** —— 工作台标签页顶部新增一节：

| 选项 | 作用 |
| --- | --- |
| 自动点火 | 点亮投影里需要、世界里还没有的地狱门 |
| 自动灭火 | 熄灭玩家周围的野火，不碰传送门方块 |
| 自动进食 | 饥饿值低于阈值时自动吃食物 |
| 等效方块替换 | 投影里的方块背包没有时，用等效方块代替 |
| 自定义等效映射 | 手写 `目标=候选1,候选2` |

**等效方块**的判定顺序：世界已是原方块 → 背包有原方块 → 自定义映射 → 标签族（`SLABS`、`STAIRS`、`PLANKS`、`WALLS`、`FENCES`、`WOOL`、`WOOL_CARPETS`、`TERRACOTTA`、`CONCRETE`）。方块状态属性会逐项搬运，所以台阶仍是下半砖，楼梯保留朝向、半砖位和形状。替换发生在任何比较之前，匹配、Guide 选择、物品查找全流程都看到替代方块——这是它能配合自动建造、而不只是手动放置的原因。

**破基岩** —— 并入 [bunnyi116/fabric-bedrock-miner](https://github.com/bunnyi116/fabric-bedrock-miner)（AGPL-3.0）。破基岩标签页现在驱动合并后的实现，而不是打印机自带的版本。合并进来的代码保留自己的配置文件 `config/bedrockminer/`；标签页里暴露的四个选项（禁用、快速模式、调试日志、并发上限）双向同步。

## 依赖

- [Fabric Loader](https://fabricmc.net/)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- [MaLiLib](https://modrinth.com/mod/malilib)
- [Litematica](https://modrinth.com/mod/litematica)

## 构建

```bash
./gradlew :26.3:build
```

用 `TARGET_MC_VERSIONS` 限定要构建的 Minecraft 版本。需要 JDK 25。


**QuickCraft** —— 并入 [qk-yiyihehe/quickcraft](https://github.com/qk-yiyihehe/quickcraft)（MIT）。它的配置界面仍走自己的 ModMenu 入口；快捷合成、自动潜影盒补货、自动收集投影材料、容器高亮都在那边开启。

## 许可

AGPL-3.0，见 [LICENSE.md](LICENSE.md)。

上游：[Yur1Ca/litematica-printer](https://github.com/Yur1Ca/litematica-printer)，作者 aleksilassila、zhaixianyu、BlinkWhite、Yur1Ca。破基岩模块作者 bunnyi116。QuickCraft 作者 yiyihehe。
