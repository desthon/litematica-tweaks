# Litematica Tweaks

**English** | [简体中文](README.zh-CN.md)

A client-side Fabric mod that builds Litematica schematics automatically, plus a set of building utilities collected into one jar.

This is a fork of [Yur1Ca/litematica-printer](https://github.com/Yur1Ca/litematica-printer) (AGPL-3.0). Everything the upstream printer does still works; the additions are listed below.

## What this fork adds

**Tweaks group** — a new section at the top of the Workbench tab:

| Option | What it does |
| --- | --- |
| Auto Ignite | Lights nether portals the schematic wants but the world does not have yet |
| Auto Extinguish | Puts out stray fire around the player; portal blocks are untouched |
| Auto Eat | Eats when hunger drops below a configurable threshold |
| Equivalent Blocks | Places an equivalent block when the schematic block is not carried |
| Custom Equivalence Map | Explicit `required=candidate,candidate` pairs |

**Equivalent blocks** resolves in this order: the world already holds the real block → carry the real block → user map → block tags (`SLABS`, `STAIRS`, `PLANKS`, `WALLS`, `FENCES`, `WOOL`, `WOOL_CARPETS`, `TERRACOTTA`, `CONCRETE`). Block state properties are carried across, so a slab stays a bottom slab and stairs keep facing, half and shape. Substitution happens before any comparison, so the whole pipeline — matching, guide selection, item search — sees the substitute. That is what makes it work with automatic building rather than only with manual placement.

**Bedrock miner** — [bunnyi116/fabric-bedrock-miner](https://github.com/bunnyi116/fabric-bedrock-miner) (AGPL-3.0) is merged in. The Bedrock tab now drives the merged implementation instead of the printer's own. The merged code keeps its own config file under `config/bedrockminer/`; the four options exposed in the Bedrock tab (disable, fast mode, debug log, concurrent limit) are synced both ways.

## Requirements

- [Fabric Loader](https://fabricmc.net/)
- [Fabric API](https://modrinth.com/mod/fabric-api)
- [MaLiLib](https://modrinth.com/mod/malilib)
- [Litematica](https://modrinth.com/mod/litematica)

## Building

```bash
./gradlew :26.3:build
```

Set `TARGET_MC_VERSIONS` to limit which Minecraft versions get built. Requires JDK 25.


**QuickCraft** — [qk-yiyihehe/quickcraft](https://github.com/qk-yiyihehe/quickcraft) (MIT) is merged in. Its config screen stays under its own ModMenu entry; quick crafting, auto shulker restock, auto material collection and container highlights are all reachable there.

## License

AGPL-3.0. See [LICENSE.md](LICENSE.md).

Upstream: [Yur1Ca/litematica-printer](https://github.com/Yur1Ca/litematica-printer) by aleksilassila, zhaixianyu, BlinkWhite and Yur1Ca. Bedrock miner by bunnyi116. QuickCraft by yiyihehe.
