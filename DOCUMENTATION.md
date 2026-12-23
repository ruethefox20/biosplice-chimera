# BioSplice Chimera (`biosplice_chimera`) — Project Documentation

> **Disclaimer:** **BioSplice Chimera** is an **unofficial, independent addon** for **BioSplice** (a separate mod by its respective authors). This project does **not** include or redistribute BioSplice's code or assets; BioSplice must be installed separately.  
> **Target Platform:** Minecraft 26.3 (Fabric) · Java 25  
> **Requires:** BioSplice (`biosplice-0.1.0+26.3`) · Walkers  
> **Mod ID:** `biosplice_chimera`

---

## 1. Overview

**BioSplice Chimera** is an addon for **BioSplice** that introduces **modular, slot-by-slot partial creature grafting** on top of BioSplice's existing DNA economy.

While BioSplice focuses on full-body creature transformations via its Transformation Pod, BioSplice Chimera lets players take any supported BioSplice **DNA Vial** (`biosplice:dna_vial`) to a **Chimera Station** and splice individual creature traits onto **7 independent body slots** — replacing those specific limbs with scaled, textured parts extracted directly from Minecraft's real vanilla mob models. A player can simultaneously wear, for example, **Wolf Head + Cow Torso + Enderman Left Arm + Ender Dragon Right Arm & Legs + Axolotl Tail**, receiving the combined stat modifiers and mismatched visual anatomy of every active graft.

On top of standard grafting, the mod includes:
- **32 craftable/obtainable genomes** (covering BioSplice's custom mob-part drops, vanilla-drop `MobDnaProfile` mobs, Bio-Swab Fox and Pig, and a boss-tier Ender Dragon genome with a unique potency/decay mechanic).
- **Chimera Field Manual** (`biosplice_chimera:chimera_manual`) — an in-game visual reference book styled after BioSplice's Lab Manual. Each genome card shows your discovery status (ACTIVE in which slots, spliced before, or dimmed "not yet spliced"), with spliced counts per category and overall. Slot effects sit in an aligned, striped column with your active slots highlighted. Hovering clipped text shows it in full, and the mouse wheel, arrow keys and Page Up/Down turn pages. Discovery comes from `spliced_history` in the player's Chimera state: every genome ever grafted, including the Ender Dragon. It's backfilled from current grafts and absorbed history for saves created before it existed.
- **Dark Ooze** — a rare, secret-tier curse mechanic with permanent corruption, passive graft overwrites, an absorbed-form Walkers morph menu (`J`), multi-stage engulfing transformation animations, and a Creative-only purge serum.

---

## 2. The 7-Slot Grafting System & BioSplice Integration

### Body Slots & Bilateral Limbs
Every player has **7 independent graft slots** stored in a synced Fabric Data Attachment (`biosplice_chimera:chimera_state`):

| Row | Slots | Behavior |
|---|---|---|
| **Core Row** | `Head`, `Torso`, `Tail` | Full-strength single-slot bonuses and visuals. |
| **Limb Row** | `Left Arm`, `Right Arm`, `Left Leg`, `Right Leg` | **Bilateral stacking:** each arm/leg applies 50% of a pair's effect independently. Matching both sides yields 100% strength; mixing two different genomes creates a hybrid. |

> **Legacy Save Migration:** Worlds upgrading from the older 3-slot prototype (`Head / Legs / Tail`) automatically migrate saved `"legs"` entries into both `Left Leg` and `Right Leg`.

### Chimera Station Workflow (`biosplice_chimera:chimera_station`)
1. Place a **BioSplice DNA Vial** (`biosplice:dna_vial`), **Dragon Egg/Breath Vial**, or **Dark Ooze Vial** into **Slot 0**.
   - Human blood vials and unsupported mob IDs are rejected cleanly.
2. Select any of the **7 body slots** in the 2-row station UI (`Head / Torso / Tail` on top, `L.Arm / R.Arm / L.Leg / R.Leg` below) to preview its plain-language effect.
3. Click **Graft** to apply:
   - The `biosplice:dna_vial` (or Dragon vial) is consumed and returns a **`biosplice:dirty_vial`** in Slot 0 — matching BioSplice's own machine economy.
   - The graft is recorded on the player's synced `ChimeraState` (visible to all nearby players in multiplayer) and the genome is permanently added to the player's **Absorbed History** (for Walkers-morphable genomes).
4. Click **Purge** on any selected slot to remove that graft and restore the player's vanilla limb.

### Instability & HUD (`ChimeraHudOverlay`)
- Each active graft adds **+10 Instability** (range `0–70` across 7 slots), displayed on the HUD as a clean telemetry counter. It is currently informational only (no negative mechanical penalty yet).
- When Dark Ooze Corruption is `> 0%`, a dedicated **Corruption bar** (`0–100%`) appears on the HUD.

### Items, Blocks, Keybinds & Config
| ID / Key | Description |
|---|---|
| `biosplice_chimera:chimera_station` | Crafting & grafting station block (2-row 7-slot UI). |
| `biosplice_chimera:chimera_manual` | Right-click Field Manual (`minecraft:book + biosplice:empty_vial`) browsing all 32 genomes by category. |
| `biosplice_chimera:dragon_egg_vial` | Decaying Ender Dragon DNA vial (swabbed from a placed Dragon Egg). |
| `biosplice_chimera:dragon_breath_vial` | Permanent 100%-potency Ender Dragon DNA vial (`minecraft:dragon_breath + biosplice:empty_vial`). |
| `biosplice_chimera:dark_ooze_vial` | Secret curse vial (`slime_ball + soul_sand + nether_star`, stacks to 16). |
| `biosplice_chimera:dark_ooze_cleanser` | Creative-only **Dark Ooze Purge Serum** (uncraftable; resets Corruption to `0%`). |
| Keybind **`J`** | Opens the **Dark Ooze Absorbed Forms** selection menu (unbound in vanilla MC 26.3; `O` was skipped due to vanilla's `key.friends`). |
| `config/biosplice_chimera.json` | `persistOnDeath` toggle controlling whether grafts & state survive player death. |

---

## 3. Complete Catalog of All 32 Genomes

### Visual Approach Legend
- **Replace (3D):** Hides the vanilla player limb (+ outer skin layer) via `ChimeraPlayerModelMixin` and renders the real baked vanilla mob `ModelPart` with its vanilla entity texture.
- **Additive (Mob Part):** Keeps the vanilla player limb visible and attaches the real vanilla mob `ModelPart` (used for 0px-thick 2D planes like Axolotl/Bat fins & wings, tiny limbs like Parrot talons, or limbless mobs like Guardian spikes & Blaze rods).
- **Additive (Geo):** Keeps the vanilla player limb visible and renders a lightweight geometric fallback from `ChimeraAttachmentGeometry` (used for mobs with no vanilla tail part, or Option A Ender Dragon horns).

### Flier (5 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Bat** | `biosplice:bat_wing` | Echolocation (mobs within 16 blocks glow periodically) | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | -25% fall dmg, sneak slow-fall | -20% gravity, -25% fall dmg | Head/Torso: Replace; Arms/Legs/Tail: Additive (2D wings & feet) |
| **Parrot** | `biosplice:parrot_feather` | Fall-damage immunity | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms: Replace (wings); Legs: Additive (talons); Tail: Additive (tail) |
| **Allay** | `biosplice:allay_dust` | -75% fall dmg, +0.5 reach | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms: Replace; Legs/Tail: Additive (wing wisps) |
| **Chicken** | `minecraft:feather` | -75% fall dmg, +0.5 reach | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo feather fan) |
| **Blaze** | `minecraft:blaze_rod` | -75% fall dmg, -60% burn time | -25% fall dmg, -40% burn time | +1 melee dmg, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall, +1.5 dmg | Head: Replace; Torso/Arms/Legs/Tail: Additive (floating flame rods) |

### Swimmer (6 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Axolotl** | `biosplice:axolotl_gill` | Water Breathing + Night Vision +1 O₂ | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +16.5% swim | +33% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (2D fins & tail) |
| **Frog** | `biosplice:frog_mucus` | +0.05 jump strength | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +0.06 jump strength | +25% swim | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Dolphin** | `biosplice:dolphin_scale` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +22.5% swim | +45% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (fins & fluke) |
| **Squid** | `minecraft:ink_sac` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim | +35% swim | Head/Torso/Arms/Legs: Replace (mantle & tentacles); Tail: Additive (tentacle) |
| **Salmon** | `minecraft:salmon` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim | +35% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (fins & back segment) |
| **Pufferfish** | `minecraft:pufferfish` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim, +0.75 armor | +35% swim | Head/Torso: Replace (puffed body); Arms/Legs/Tail: Additive (fins) |

### Agile Land (8 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Cat** | `biosplice:cat_whisker` | Night Vision, +0.5 reach | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +12.5% sneak | +6 safe fall, -50% fall dmg | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Wolf** | `biosplice:wolf_fur` | +2 melee dmg | +1 heart, +6% speed | +1 melee dmg, +6% atk speed | +7.5% speed, +0.2 step | +10% atk speed, +30% KB resist | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Fox** | `biosplice:bio_swab` on live Fox *(also in BioSplice Creative Tab)* | +0.4 step height | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +0.03 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (bushy tail) |
| **Horse** | `minecraft:leather` / `biosplice:horse_hair` | +0.4 step height | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +8% speed, +0.045 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Donkey** | `biosplice:donkey_hair` | +0.4 step height | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +0.03 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Camel** | `biosplice:camel_tuft` | +0.6 step height | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +0.03 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Llama** | `biosplice:llama_fur` | +0.4 step height | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +0.03 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Rabbit** | `minecraft:rabbit_hide` | +0.4 step, +0.05 jump | +1 heart, +6% speed | +6% atk speed, +0.25 KB | +6% speed, +0.05 jump | +6% speed, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (cotton tail) |

### Armored (3 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Guardian** | `biosplice:guardian_spine` | +60% submerged mining, +1 O₂ | +3 armor, +1 toughness | +1 armor, +0.75 dmg | +1.5 armor, +12.5% KB resist | +33% swim, +2 armor | Head/Torso: Replace; Arms/Legs/Tail: Additive (spikes & tail) |
| **Elder Guardian** | `biosplice:elder_guardian_eye` | +3 toughness, +60% submerged mining, +1.5 O₂ | +4 armor, +2 toughness | +1.5 armor, +30% submerged mining | +2 armor, +12.5% KB resist | +33% swim, +3 armor | Head/Torso: Replace; Arms/Legs/Tail: Additive (spikes & tail) |
| **Armadillo** | `minecraft:armadillo_scute` | +2 armor toughness | +3 armor, +1 toughness | +1 armor, +0.75 dmg | +1.5 armor, +12.5% KB resist | +2 armor, +25% KB resist | Head/Torso: Replace; Arms/Legs: Additive (scute bracers/greaves); Tail: Additive (tail) |

### Ambusher (3 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Spider** | `minecraft:spider_eye` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak, +0.25 step | +1.5 dmg, -35% fall dmg | Head/Torso/Arms/Legs: Replace (arachnid legs); Tail: Additive (abdomen) |
| **Vex** | `biosplice:vex_essence` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak | +1.5 dmg, -35% fall, -15% gravity | Head/Torso/Arms: Replace; Legs/Tail: Additive (wing wisps) |
| **Endermite** | `biosplice:endermite_shell` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak | +1.5 dmg, -35% fall dmg | Head/Torso: Replace; Arms/Legs/Tail: Additive (carapace segments) |

### Default / Misc (5 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Cow** | `minecraft:beef` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso\*/Arms/Legs: Replace; Tail: Additive (Geo tufted tail) |
| **Polar Bear** | `biosplice:polar_bear_fur` | +1 max heart | +2 hearts, +20% KB resist | +1.5 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +2.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Panda** | `biosplice:panda_fur` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Pig** | `biosplice:bio_swab` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Slime** | `minecraft:slime_ball` | +1 heart, -60% fall dmg | +1 heart, -40% fall dmg | +1 melee dmg, +0.3 KB | +12.5% KB resist, +0.05 jump, +2 safe fall | +1.5 dmg, +1 heart | Head/Torso: Replace; Arms/Legs/Tail: Additive (slime cubes) |

\* *Cow Torso strips the secondary udder cube cleanly — see Section 6.*

### Special (2 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Enderman** | `minecraft:ender_pearl` | +1.5 block & entity reach | +1 heart, +0.5 reach | +0.75 block & entity reach | +6% speed, +0.25 step | +2 dmg, +1 reach | Head/Torso/Arms/Legs: Replace (Y-compressed limbs); Tail: Additive (Geo void paddle) |
| **Ender Dragon** | `dragon_egg_vial` / `dragon_breath_vial` | +1.5 reach, +2 toughness, Night Vision | +4 armor, +2 hearts, -35% fall, -15% gravity | +2 dmg, +0.5 KB, +8% atk speed | +8% speed, +0.06 jump, +3 safe fall | +2.5 dmg, +35% KB resist, +1 reach | Head: Additive (Geo horns); Torso: Replace fuselage + Additive dual wings; Arms/Legs: Replace 3-segment clawed limbs; Tail: Additive 4-segment chained tail |

---

## 4. The Dark Ooze Curse System

**Dark Ooze** is a secret, high-risk corruption genome designed as a permanent curse with a tempting payoff: the ability to wear any creature you have ever grafted.

### Obtaining & Infusing
- **Recipe (Shapeless):** `minecraft:slime_ball` + `minecraft:soul_sand` + `minecraft:nether_star` → `biosplice_chimera:dark_ooze_vial` (stacks to 16).
- **Station Interaction:** Placing 1–16 Dark Ooze Vials in the Chimera Station changes the action button to **INFUSE**. Consuming the stack adds **+20 Corruption per vial** (capped at `100%`).
- **Uncurable by Design:** In Survival, Corruption is **strictly one-directional** and cannot be purged at the Chimera Station.

### Passive Spread & `DARK_OOZE` Overwrites
- Every **60 seconds** (`1,200` ticks) while `corruption > 0` (disabled in Creative/Spectator), the curse rolls `corruption / 250.0` (up to **40% per minute** at 100% Corruption).
- On a hit, it overwrites a random non-ooze grafted slot with **`DARK_OOZE`**, replacing its bonuses with draining penalties:
  - **Head:** -1 max heart + periodic 1.5s blindness flicker every 20s.
  - **Torso:** -1 max heart, -10% knockback resistance.
  - **Arms (each):** -6% melee damage & -6% attack speed.
  - **Legs (each):** -5% movement speed.
  - **Tail:** -10% melee damage & -10% attack speed.
- Players can still purge individual `DARK_OOZE` slots at the station, but the underlying Corruption meter remains.

### Progressive Visual Corruption
- **Human Form (`ChimeraAttachmentLayer`):** Renders a semi-transparent, dark-purple/obsidian slime shell over the player's body parts whose coverage and opacity scale progressively with Corruption %.
- **Morphed Form (`ChimeraMobOozeLayer`):** While transformed into an absorbed mob via Walkers, a matching translucent dark slime shell wraps the morphed creature's rendered model so the corruption remains visible across forms.

### Absorbed Forms Menu (`J`) & 3-Stage Morph Animation
Every Walkers-morphable genome a player has ever grafted (all 31 non-Dragon craftable genomes) is recorded in `absorbedHistory`.
- Pressing **`J`** opens **`ChimeraOozeMorphScreen`** (styled after the Chimera Manual), pinning **"Human (Unmorph)"** at the top followed by cards for every absorbed genome.
- **Morph-In (`2.50s` / 50 ticks, costs +5 Corruption):**
  1. **Stage 1 (`0–30%`, `0.00–0.75s`) — Seeping:** Slime squish + honey slide audio, swirling `PORTAL`/`SQUID_INK` particles, dark ooze sweeps upward across limbs, subtle spine hunch & limb shudder (`ChimeraPlayerModelMixin`).
  2. **Stage 2 (`30–75%`, `0.75–1.88s`) — Reshaping:** Midpoint squelch, `ITEM_SLIME` particles join the vortex, translucent ooze-forming silhouette of the target creature's anatomy grows over the player.
  3. **Stage 3 (`75–100%`, `1.88–2.50s`) — Consumed:** Near-full ooze engulfment culminating in the Walkers `PlayerShape.updateShapes(...)` swap.
- **Unmorph-Out (`1.50s` / 30 ticks, free):** Immediately restores human form with a burst of dark particles and a receding ooze wave fading back down to the player's baseline Corruption %.
- Pressing `J` during an active transition shows an action-bar notice rather than silently dropping the input.

### Creative-Only Purge Item
- **`biosplice_chimera:dark_ooze_cleanser` (Dark Ooze Purge Serum):** Uncraftable, available only in the BioSplice Creative tab. Right-clicking immediately resets Corruption to `0%`, strips all `DARK_OOZE` slot overwrites, unmorphs to human form if morphed, and plays an amethyst chime.

---

## 5. The Ender Dragon Genome & Potency/Decay System

Because BioSplice has no native Ender Dragon DNA support and the Dragon Egg is a block rather than a living mob, the Ender Dragon uses a bespoke extraction and potency system:

| Vial | How to Obtain | Potency | Decay Rate |
|---|---|---|---|
| **Dragon Egg DNA Vial** (`dragon_egg_vial`) | Right-click a placed `minecraft:dragon_egg` with `biosplice:bio_swab` while carrying a `biosplice:empty_vial` (does **not** teleport the egg). | Starts at **100%** | **-5% per in-game day** (`24,000` ticks), floored at **25%**. |
| **Dragon's Breath DNA Vial** (`dragon_breath_vial`) | Shapeless craft: `minecraft:dragon_breath` + `biosplice:empty_vial`. | Permanently **100%** | **None** |

- **Mechanical Effect of Potency:** The vial's potency at the moment of grafting is locked into the slot's `GraftEntry` (`25..100`) and linearly scales all attribute modifiers granted by that Dragon slot (`0.25×` to `1.00×`). Tooltip displays live remaining potency and decay status.
- **Visual Design:**
  - **Head (Option A):** Keeps the player's own face visible and attaches sculpted additive **Dragon Horns**.
  - **Torso:** Dragon fuselage stood upright (`rotX = -90°`: neck end up, dorsal spike row on the back; `hidePlayerPart = true`) paired with real baked left & right **Dragon Wings** (`0.13×`) anchored by the wing root on the upper back, raised and swept back.
  - **Arms & Legs:** Real 3-segment posed Dragon forelegs/hindlegs with clawed feet, centred on their *posed* bounds (child joint offsets/rotations applied) and height-fitted to the player's 12px limb (`~0.21×` / `~0.17×` in Y).
  - **Rig note:** The dragon is a horizontal flyer whose limbs are multi-joint chains, so every Dragon entry uses posed bounds (`computePosedBoundsPx`) rather than the per-cube local bounds other mobs use. Verify visual changes in-game with `gradle runClientGameTest` (screenshots in `build/run/clientGameTest/screenshots/`).
  - **Tail:** 4-segment chained & tapered Dragon tail (`tail0..tail3`).
- **Death & the Equipment slot:** with `persistOnDeath` on (default) everything carries over, including an equipped Saddle. With it off, grafts, corruption and absorbed history reset (the Field Manual's "ever spliced" discoveries always survive death) and an equipped Saddle drops as a real `minecraft:saddle` at the death spot, or is returned to the inventory on respawn if the `keep_inventory` gamerule is on.
- **Torso scales & spine:** an original scale/plate overlay texture (`textures/entity/dragon_scale_overlay.png`, regenerated by `tools/gen_dragon_overlay.py`) is drawn over the hull (vanilla's body texture has no scale detail), plus 4 tapered spine spikes cut from the dragon's own spike-plate cube.
- **Dragon-wing gliding (Torso):** sprint + jump launches you (~+2.3 blocks) and deploys the wings; jumping in mid-air also deploys them, as with an elytra. Vanilla glide physics apply. Unpowered, the wings are weaker than an elytra: horizontal speed capped at 1.0 blocks/tick, always sinking at least 0.03 blocks/tick after a 12-tick launch window, and extra drag. Firework rockets boost exactly as with an elytra: while boosting (plus 10 ticks) the cap rises to 1.7 blocks/tick (vanilla's own rocket cruising speed) and climbing is allowed; afterwards excess speed bleeds back to 1.0 over ~9 ticks. Takeoff has a 1.5 s cooldown and costs a little hunger (food must be above 6). Wearing a real elytra restores normal elytra behaviour.
- **Dragon Breath (Head + empty main hand, key `B`):** a channelled cone (6 blocks, 25 degree half-angle, 1.5 s at 100% potency; range and duration scale linearly with the Head graft's potency) sets everything it reaches on fire (vanilla burn damage over time; no direct hit, no block fire; respects PvP and teams and needs line of sight), then a 5 s cooldown shown as a HUD bar.
- **Dragon Head (cosmetic):** vanilla `minecraft:dragon_head` (the real dragon head model) is craftable from a Skeleton Skull + Dragon Breath DNA Vial; the vial leaves a `biosplice:dirty_vial` behind, the same as the Chimera Station. The additive Dragon horns hide while any mob head is worn.
- **Walkers Exclusion:** Ender Dragon is intentionally excluded from `absorbedHistory` (`isWalkersMorphable() == false`) — it is strictly a partial-graft boss genome with no full-body Dragon morph.

---

## 6. Known Limitations, Architecture & Quirks

1. **Minimal-Mixin Architecture:** The mod uses three small mixins. `ChimeraPlayerModelMixin` (client) hides replaced vanilla player limbs (+ 2nd-layer clothing overlays) and applies morph-transition shudder. `LivingEntityDragonGlideMixin` and `FireworkRocketEntityDragonBoostMixin` (common) let Ender Dragon wings glide without an elytra and use firework rockets. All rendering layers, data sync, block hooks, and attribute reconciliation use standard Fabric APIs.
2. **Cow Torso Udder Fix & Proactive Model Audit:**
   - Vanilla `ModelLayers.COW`'s `/body` `ModelPart` contains two cubes directly (no child part): `/body[0]` (`12×18×10` main hide) and `/body[1]` (`4×6×1` pink udder at `z:-8..-7`).
   - `VanillaMobPartCache.keepOnlyFirstCube(...)` reconstructs a clean `ModelPart` containing only `/body[0]` using MC 26.3's public `ModelPart.visit(...)` + `new ModelPart(cubes, Map.of())` (zero reflection), eliminating the pink patch on humanoid torsos.
   - **Proactive audit of all other torso models:** Cow was the **only** genome among all 32 with an udder/organ cube. Donkey's `left_chest`/`right_chest` and Frog's `croaking_body` were already hidden via `hideChildren(...)`. Camel's `/body/hump` (`9×5×11`) is intentionally left visible as a dorsal hump silhouette.
3. **2D-Plane & Limbless Fallbacks:** Mobs whose vanilla limbs are zero-thickness 2D planes (Axolotl legs, Bat wings/feet) or non-existent (Guardian, Blaze, Slime, Endermite) use additive attachments (`hidePlayerPart = false`) so the player's limbs never disappear into invisible/paper-thin geometry.
4. **Scale-Clamp Exceptions:** General limb normalization clamps scales to `0.45×–1.85×`, with explicit manual exceptions for extreme vanilla rigs: **Enderman** (`2×30×2` limbs compressed to `~0.41×` in Y so legs don't clip underground) and **Ender Dragon** (`0.13×–0.42×` across fuselage, wings, legs, and tail).
5. **Walkers & Pehkui Coordination:** `ChimeraGuard` automatically suppresses Chimera attribute modifiers and limb visuals whenever a player is full-body morphed via Walkers, restoring them immediately on unmorph. The mod never touches Pehkui `WIDTH`, `HEIGHT`, or `EYE_HEIGHT` attributes to avoid conflicting with BioSplice's `MorphShapeApplier`.
6. **Static Limbs:** Replaced limbs follow vanilla player limb swing/rotation via `translateAndRotate`, but individual mob sub-animations (wing flapping, independent tail wagging, ear twitching) are currently static.

---

### How a genome is defined

- `Genome` is only the identity: saved name, colour, category, DNA source. Saves store the name, so never rename a constant.
- `GenomeDefinitions` holds one entry per genome with the stats (`Stat`) and behaviours (`Trait`) of each body row. Arm and leg values are per limb. A row that is left out isn't offered: the Station and Graft Needle grey the slot out, and the server refuses it without using up the vial or needle.
- `VanillaMobPartCache` bakes the model parts, with shared helpers for four-legged and humanoid mobs. If one mob fails to bake, only that mob falls back to simple shapes.
- Saves are read leniently: a graft or history entry this version doesn't know is skipped with a log warning, and the rest of the player's Chimera state is kept.
- `en_us.json` holds the names of genomes and categories and the phrases used to build effect text. The hand-written effect text of the first 32 genomes is still English-only.

---

## 7. Suggested Future Work *(Not Yet Implemented)*

- **Per-Genome Active / World Interactions:**
  - **Cow Torso:** Allow other players (or self) to right-click with an empty bucket to collect Milk.
  - **Horse / Camel Legs:** Allow another player to saddle/ride or boost mount synergy.
  - **Blaze Arms / Head:** Short-cooldown ember/fire-charge active or melee ignite chance.
  - **Squid Torso / Tail:** Defensive ink-cloud blind burst when taking damage underwater.
  - **Pufferfish Torso:** Reactive thorns/poison puff when struck in melee.
  - **Fox Legs:** Sweet-berry bush movement & damage immunity.
- **Secondary Limb Animation:** Procedural idle/movement animation for grafted wings, tails, ears, and Dragon tail segments.
- **Instability Mechanics:** Turn the currently cosmetic Instability counter (`0–70`) into an actual risk/reward system (e.g., high-instability synergy vs. occasional mutation quirks).
- **Survival Dark Ooze Cure (Optional):** If desired later, an endgame multi-step purification ritual to replace or complement the Creative-only Purge Serum.
- **Visual Potency Indicator:** Subtle desaturated/faded tint or particle cue on low-potency Ender Dragon grafts (`< 50%`).
