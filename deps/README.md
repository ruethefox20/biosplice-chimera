# deps/ — local dependency jars for this build

This folder is the **only** place `build.gradle` loads local (non-Maven) jars from.
The jars themselves are git-ignored (third-party, not ours to redistribute), so verify yours against the SHA-256 values below.

Don't compile against BioSplice jars from anywhere else. BioSplice keeps the same version string (`0.1.0+26.3`) across
ABI-incompatible builds, so the file name says nothing. Compiling against variant A while running variant B is what
caused the `DnaVialComponent` creative-tab crash.

## Source of truth

**`compile/biosplice-0.1.0+26.3.jar` (variant B)** is the BioSplice jar we compile against. It is byte-identical to the
jar in the Lunar Client runtime profile (`.lunarclient/profiles/biosplice-26.3/mods/`), so compile-time and runtime match.

## Contents

| Path | What | BioSplice variant | Source copied from | File date | SHA-256 |
|---|---|---|---|---|---|
| `compile/biosplice-0.1.0+26.3.jar` | BioSplice | **B**: `DnaVialComponent.stage` is `enum DnaLifeStage`; has `MorphManager.activeMorphId` | Lunar runtime profile (same bytes as the old project-root copy) | 2026-12-20 23:14 | `4488475096b92965b44c13fcffb987ea34a3edc087bd27cf78afeacc170de70b` |
| `compile/walkers-fabric-8.4.0.jar` | Walkers 8.4.0 | n/a | `../horizon-mods/` (identical in Lunar profile) | 2026-12-20 23:04 | `82545a7e13603ac3e004534cfc432404938cce5298e9f05c0a50fd9ea95f5cfc` |
| `compile/craftedcore-fabric-8.3.2.jar` | CraftedCore 8.3.2 (needed by Walkers) | n/a | old `libs/` (identical in horizon-mods and Lunar profile) | 2026-12-21 01:35 | `e8e58f85a05c6ef275a0a426ed96967ca2ce292b9bdebc802a9118db631a6c3f` |
| `runtime/pehkui-rebuilt-fabric-3.9.1+26.3.jar` | Pehkui Rebuilt (runtime only) | n/a | `../horizon-mods/` (identical in Lunar profile) | 2026-12-20 23:04 | `949f66ac8adae44546c875ab276463000354d76fc10f9c89d1af896b0fdb28d8` |
| `runtime/azurelib-fabric-26.3-4.1.16.jar` | AzureLib 4.1.16 (runtime only) | n/a | Lunar runtime profile (horizon-mods has the older 4.1.13) | see file | `38140ddffc11c609c82435692ec7ed535019aab85036a464e6ac8e76bbbb99e2` |
| `reference/biosplice-0.1.0+26.3-variantA.jar` | BioSplice, **not on any classpath** | **A (legacy)**: `DnaVialComponent.stage` is a `String` with `STAGE_*` constants | `../horizon-mods/` | 2026-12-20 23:04 | `306e3bc3fa6a7c7b226ff09ad70d4e99f94159a46d8b17bce7bfda738ccf1b0a` |

`compile/` goes on the compile classpath and the dev runtime classpath. `runtime/` goes on the dev runtime classpath only.
`reference/` is only for ABI comparisons.

## Known BioSplice variants

- **A**: older build; `String stage`. Was the compile target until 2026-12-22. Kept in `reference/` only.
- **B**: current runtime build; `enum DnaLifeStage stage`, `MorphManager.activeMorphId(UUID)`. **Compile source of truth.**
- **Upstream** (`github.com/Darkiee12/BioSplice`, `main`, checked 2026-12-22): matches B for `DnaVialComponent`, but
  replaced `MorphManager.activeMorphId(UUID)` with `activeMorph(UUID)` returning a sealed `ActiveMorph` (commit `70aa1bd`).
  Not built locally; no jar here. `compat/MorphStateProbe` handles both morph APIs at runtime.

## Updating

1. Drop the new jar into `compile/` (or `runtime/`) and delete the one it replaces.
2. Update this table: variant, source, date and `sha256sum` output.
3. Run `gradle build` and `gradle runClientGameTest`. The log line `BioSplice morph-state API: ...` shows which
   `MorphManager` API was detected.
