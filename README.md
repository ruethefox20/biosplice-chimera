# BioSplice: Chimera (`biosplice_chimera`)

> **Disclaimer:** **BioSplice: Chimera** is an **unofficial, independent addon** for **BioSplice** (a separate mod by its respective authors). This repository contains only original addon code and assets — it does **not** include or redistribute any BioSplice, Walkers, Pehkui, AzureLib, or CraftedCore code or assets.

A Fabric **Minecraft 26.3** addon mod (`biosplice_chimera`) that extends BioSplice's DNA economy with **modular 7-slot creature limb grafting** (`Head`, `Torso`, `Left Arm`, `Right Arm`, `Left Leg`, `Right Leg`, `Tail`), true vanilla mob limb replacement with procedural secondary animation, a dedicated **Equipment** slot (Saddle), **32 craftable/obtainable genomes** (including a boss-tier decaying Ender Dragon genome), an in-game **Chimera Field Manual**, and two permanent **Ooze** curse variants (**Dark Ooze** & **White Ooze**) with absorbed-form Walkers transformations.

For full feature documentation, genome tables, and architecture notes, see **[DOCUMENTATION.md](DOCUMENTATION.md)**.

## Prerequisites to Build & Run

1. **JDK 25** (required by Minecraft 26.3 / Java 25 classfiles).
2. **Gradle 9.2+**.
3. **Sibling `../horizon-mods/` JARs** (not included in this repo; obtain separately):
   - `biosplice-0.1.0+26.3.jar`
   - `walkers-fabric-8.4.0.jar`
   - `pehkui-rebuilt-fabric-3.9.1+26.3.jar`
   - `azurelib-fabric-26.3-4.1.13.jar`
4. **`craftedcore >= 8.3.1` for MC 26.3** (required at runtime by Walkers; place into `libs/` for `runClient` and into your Fabric instance's `mods/` folder).

## Build Commands

```bash
gradle build
```

Built JAR outputs to `build/libs/biosplice-chimera-0.1.0+26.3.jar`.
