# BioSplice: Chimera (`biosplice_chimera`)

> **Disclaimer:** **BioSplice: Chimera** is an **unofficial, independent addon** for **BioSplice** (a separate mod by its respective authors). This repository contains only original addon code and assets — it does **not** include or redistribute any BioSplice, Walkers, Pehkui, AzureLib, or CraftedCore code or assets.

A Fabric **Minecraft 26.3** addon mod (`biosplice_chimera`) that extends BioSplice's DNA economy with **modular 7-slot creature limb grafting** (`Head`, `Torso`, `Left Arm`, `Right Arm`, `Left Leg`, `Right Leg`, `Tail`), true vanilla mob limb replacement with procedural secondary animation, a dedicated **Equipment** slot (Saddle), **79 craftable/obtainable genomes** (including a boss-tier decaying Ender Dragon genome), an in-game **Chimera Field Manual**, and two permanent **Ooze** curse variants (**Dark Ooze** & **White Ooze**) with absorbed-form Walkers transformations.

For full feature documentation, genome tables, and architecture notes, see **[DOCUMENTATION.md](DOCUMENTATION.md)**.

## Prerequisites to Build & Run

1. **JDK 25** (required by Minecraft 26.3 / Java 25 classfiles).
2. **Gradle:** nothing to install; the included wrapper (`./gradlew`, or `gradlew` in a Windows command prompt) downloads 9.9.4.
3. **Local dependency JARs in [`deps/`](deps/README.md)** (git-ignored; obtain separately and check them against the SHA-256 values in `deps/README.md`):
   - `deps/compile/`: `biosplice-0.1.0+26.3.jar` (**variant B**), `walkers-fabric-8.4.0.jar`, `craftedcore-fabric-8.3.2.jar`
   - `deps/runtime/`: `pehkui-rebuilt-fabric-3.9.1+26.3.jar`, `azurelib-fabric-26.3-4.1.16.jar`

## Build Commands

```bash
./gradlew build   # also runs the unit tests
```

Built JAR outputs to `build/libs/biosplice-chimera-0.1.0+26.3.jar`.

## Testing (dev client, no external launcher)

Every jar in `deps/compile/` and `deps/runtime/` is on the dev client's classpath, so the addon, BioSplice, Walkers,
CraftedCore, Pehkui and AzureLib all load together. There's nothing to copy into a launcher's `mods/` folder.

```bash
./gradlew runClientWorld                       # launches straight into run/saves/"New World"
./gradlew runClientWorld -PtestWorld="My World" # another save in run/saves/
./gradlew runClient                            # title screen instead
./gradlew runClientGameTest                    # automated: opens a world, grafts, saves screenshots to build/run/clientGameTest/screenshots/
```

`-PonlyGameTest=<text>` runs only the game tests whose class name contains the text.
`-PonlyGameTest=ChimeraVisual -PvisualGenomes=GOAT,SHEEP` takes screenshots of the genomes you name.
`MobTraitsMultiplayerClientGameTest` runs the newer abilities on a dedicated server with a second player.

Two snapshot tests pin the stats, effects and models of the original genomes (`src/test/resources/golden/` and
`src/gametest/resources/golden/`). If one fails, an original genome changed. For an intended change, re-record with
`-PwriteGolden` on `test` or `runClientGameTest`, and check the diff before committing.

Dev worlds live in `run/saves/` (git-ignored). The log line `BioSplice morph-state API: ...` shows which BioSplice
morph API was detected at startup.
