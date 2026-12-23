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
- **90 craftable/obtainable genomes** (covering BioSplice's custom mob-part drops, vanilla-drop `MobDnaProfile` mobs, Bio-Swab mobs such as Fox, Goat and the zombies, and a boss-tier Ender Dragon genome with a unique potency/decay mechanic).
- **Chimera Field Manual** (`biosplice_chimera:chimera_manual`) — an in-game visual reference book styled after BioSplice's Lab Manual. Each genome card shows your discovery status (ACTIVE in which slots, spliced before, or dimmed "not yet spliced"), with spliced counts per category and overall. Slot effects sit in an aligned, striped column with your active slots highlighted. Long effects wrap onto a second line, cards grow with their text, and each page holds as many cards as fit. The mouse wheel, arrow keys and Page Up/Down turn pages. Discovery comes from `spliced_history` in the player's Chimera state: every genome ever grafted, including the Ender Dragon. It's backfilled from current grafts and absorbed history for saves created before it existed.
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
| `biosplice_chimera:chimera_manual` | Right-click Field Manual (`minecraft:book + biosplice:empty_vial`) browsing all 90 genomes by category. |
| `biosplice_chimera:dragon_egg_vial` | Decaying Ender Dragon DNA vial (swabbed from a placed Dragon Egg). |
| `biosplice_chimera:dragon_breath_vial` | Permanent 100%-potency Ender Dragon DNA vial (`minecraft:dragon_breath + biosplice:empty_vial`). |
| `biosplice_chimera:dark_ooze_vial` | Secret curse vial (`slime_ball + soul_sand + nether_star`, stacks to 16). |
| `biosplice_chimera:dark_ooze_cleanser` | Creative-only **Dark Ooze Purge Serum** (uncraftable; resets Corruption to `0%`). |
| Keybind **`J`** | Opens the **Dark Ooze Absorbed Forms** selection menu (unbound in vanilla MC 26.3; `O` was skipped due to vanilla's `key.friends`). |
| `config/biosplice_chimera.json` | `persistOnDeath` toggle controlling whether grafts & state survive player death. |

---

## 3. Complete Catalog of All 90 Genomes

The original 32 genomes only have benefits. Genomes added since (Mule, Trader Llama, Ocelot, Sheep, Mooshroom, Goat, Cave Spider, Glow Squid and all of Undead) have a benefit **and** a drawback in every slot, written as "benefit / drawback". A "-" means the mob has no such body part, so Station and Graft Needle don't offer that slot.

### Visual Approach Legend
- **Replace (3D):** Hides the vanilla player limb (+ outer skin layer) via `ChimeraPlayerModelMixin` and renders the real baked vanilla mob `ModelPart` with its vanilla entity texture.
- **Additive (Mob Part):** Keeps the vanilla player limb visible and attaches the real vanilla mob `ModelPart` (used for 0px-thick 2D planes like Axolotl/Bat fins & wings, tiny limbs like Parrot talons, or limbless mobs like Guardian spikes & Blaze rods).
- **Additive (Geo):** Keeps the vanilla player limb visible and renders a lightweight geometric fallback from `ChimeraAttachmentGeometry` (used for mobs with no vanilla tail part, or Option A Ender Dragon horns).

### Flier (10 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Bat** | `biosplice:bat_wing` | Echolocation (mobs within 16 blocks glow periodically) | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | -25% fall dmg, sneak slow-fall | -20% gravity, -25% fall dmg | Head/Torso: Replace; Arms/Legs/Tail: Additive (2D wings & feet) |
| **Parrot** | `biosplice:parrot_feather` | Fall-damage immunity | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms: Replace (wings); Legs: Additive (talons); Tail: Additive (tail) |
| **Allay** | `biosplice:allay_dust` | -75% fall dmg, +0.5 reach | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms: Replace; Legs/Tail: Additive (wing wisps) |
| **Chicken** | `minecraft:feather` | -75% fall dmg, +0.5 reach | -25% fall dmg, -10% gravity | +0.35 reach, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo feather fan) |
| **Blaze** | `minecraft:blaze_rod` | -75% fall dmg, -60% burn time | -25% fall dmg, -40% burn time | +1 melee dmg, +5% atk speed | +5% speed, +2 safe fall | -25% gravity, +3 safe fall, +1.5 dmg | Head: Replace; Torso/Arms/Legs/Tail: Additive (floating flame rods) |
| **Bee** | `biosplice:bio_swab` | Helps nearby crops grow / -1 heart | -15% gravity / -1 heart | - | +2 safe fall / -2% speed | Poison on hit / each sting costs you half a heart | Head/Torso: Replace (face with antennae; striped body with wings); Legs: Additive; Tail: Additive (stinger) |
| **Phantom** | `biosplice:bio_swab` | Night Vision / burns in sunlight without a helmet | Weak glide / -2 hearts | - | - | -20% gravity / -10% KB resist | Head: Replace; Torso: Replace, with moving wings; Tail: Additive (tail) |
| **Breeze** | `biosplice:bio_swab` | Deflects some projectiles / -1 heart | Wind Burst / -1.5 hearts | - | +19% jump power, +2 safe fall / -8% KB resist | - | Head: Replace; Torso: Additive (three rods); Legs: Replace (translucent wind) |
| **Ghast** | `biosplice:bio_swab` | Fireball / -2 hearts | Fire Resistance / +30% projectile dmg taken | +0.5 attack reach / -0.45 melee dmg | -12% gravity / -3% speed | -20% gravity / -5% KB resist | Head/Torso: Replace (shrunken body); Arms/Legs: Replace (tentacles); Tail: Additive (tentacle) |
| **Happy Ghast** | `biosplice:bio_swab` | +1 attack reach / -5% atk speed | Slow Falling while sneaking / -6% speed | +0.5 attack reach / -0.45 melee dmg | -12% gravity / -3% speed | -20% gravity / -4% speed | Head/Torso: Replace (shrunken body); Arms/Legs: Replace (tentacles); Tail: Additive (tentacle) |

### Swimmer (13 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Axolotl** | `biosplice:axolotl_gill` | Water Breathing + Night Vision +1 O₂ | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +16.5% swim | +33% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (2D fins & tail) |
| **Frog** | `biosplice:frog_mucus` | +0.05 jump strength | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +0.06 jump strength | +25% swim | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Dolphin** | `biosplice:dolphin_scale` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +22.5% swim | +45% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (fins & fluke) |
| **Squid** | `minecraft:ink_sac` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim | +35% swim | Head/Torso/Arms/Legs: Replace (mantle & tentacles); Tail: Additive (tentacle) |
| **Salmon** | `minecraft:salmon` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim | +35% swim | Head/Torso: Replace; Arms/Legs/Tail: Additive (fins & back segment) |
| **Pufferfish** | `minecraft:pufferfish` | +2 O₂, +40% submerged mining | +1.5 O₂, +15% swim | +35% submerged mining, +6% break speed | +17.5% swim, +0.75 armor | +35% swim | Head/Torso: Replace (puffed body); Arms/Legs/Tail: Additive (fins) |
| **Glow Squid** | `biosplice:bio_swab` | Water Breathing / hostile mobs notice you from farther | Ink burst when hurt / -4% speed on land | +35% submerged mining / -0.25 dmg | +17% swim / -2% speed on land | +35% swim / -3% speed on land | Head/Torso/Arms/Legs: Replace (glows in the dark); Tail: Additive (tentacle) |
| **Cod** | `biosplice:bio_swab` | Water Breathing / dries out on land (Slowness) | +15% swim speed / -1 heart | +35% underwater mining / -0.25 melee dmg | +15% swim speed / -2% speed on land | +30% swim speed / -3% speed on land | Head/Torso: Replace; Arms/Legs: Additive (fins); Tail: Additive (tail fin) |
| **Tropical Fish** | `biosplice:bio_swab` | Water Breathing / dries out on land (Slowness) | Dolphin's Grace near coral / -1.5 hearts | +6% break speed / -0.25 melee dmg | +17% swim speed / -2% speed on land | +35% swim speed / -3% speed on land | Head/Torso: Replace, orange with white stripes; Arms/Legs: Additive (fins); Tail: Additive (tail fin) |
| **Tadpole** | `biosplice:bio_swab` | Water Breathing / dries out on land (Slowness) | -20% size / -2 hearts | - | - | +30% swim speed / -3% speed on land | Head/Torso: Replace; Tail: Additive (tail) |
| **Turtle** | `biosplice:bio_swab` | +2 oxygen / -5% atk speed | +4 armor, +1 toughness / -8% speed | +25% underwater mining / -5% atk speed | +20% swim speed / -4% speed on land | - | Head/Torso/Arms/Legs: Replace (shell on the back, flippers) |
| **Nautilus** | `biosplice:bio_swab` | +2 oxygen / -0.25 attack reach | +3 armor, Underwater Dash / -6% speed on land | - | - | - | Head/Torso: Replace (shell as Torso) |
| **Zombie Nautilus** | `biosplice:bio_swab` | Undead ignore you / burns in sunlight without a helmet | +2 armor, +1 heart / Instant Health harms you, Harming heals | - | - | - | Head/Torso: Replace (shell as Torso) |

### Agile Land (12 Genomes)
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
| **Mule** | `biosplice:bio_swab` | +0.4 step height / -5% atk speed | +2 hearts, Saddle slot / -4% speed | +0.4 KB / -4% atk speed | +5% speed / -0.02 jump | +3 safe fall / -3% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Trader Llama** | `biosplice:bio_swab` | +0.4 step height / -0.25 reach | +1 heart / -4% speed | +0.3 KB / -4% atk speed | +6% speed / -0.5 safe fall | +3 safe fall / -3% atk speed | Head/Torso/Arms/Legs: Replace, with the trader's blanket; Tail: Additive (Geo stub) |
| **Ocelot** | `biosplice:bio_swab` | Night Vision / -1 heart | +8% speed / -1 heart | +8% atk speed / -0.25 dmg | +7% speed / -5% KB resist | -50% fall dmg / -5% dmg | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Goat** | `biosplice:bio_swab` | Goat Charge (key `B`) / -1 heart | +15% KB resist / -0.5 heart | +0.5 KB / -4% atk speed | +0.06 jump, +2 safe fall / -2% speed | -20% fall dmg / -3% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |

### Armored (4 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Guardian** | `biosplice:guardian_spine` | +60% submerged mining, +1 O₂ | +3 armor, +1 toughness | +1 armor, +0.75 dmg | +1.5 armor, +12.5% KB resist | +33% swim, +2 armor | Head/Torso: Replace; Arms/Legs/Tail: Additive (spikes & tail) |
| **Elder Guardian** | `biosplice:elder_guardian_eye` | +3 toughness, +60% submerged mining, +1.5 O₂ | +4 armor, +2 toughness | +1.5 armor, +30% submerged mining | +2 armor, +12.5% KB resist | +33% swim, +3 armor | Head/Torso: Replace; Arms/Legs/Tail: Additive (spikes & tail) |
| **Armadillo** | `minecraft:armadillo_scute` | +2 armor toughness | +3 armor, +1 toughness | +1 armor, +0.75 dmg | +1.5 armor, +12.5% KB resist | +2 armor, +25% KB resist | Head/Torso: Replace; Arms/Legs: Additive (scute bracers/greaves); Tail: Additive (tail) |
| **Shulker** | `biosplice:bio_swab` | Levitation Bolt / -5% speed | +6 armor while sneaking / -10% speed | - | - | - | Head/Torso: Replace (shell as the torso) |

### Ambusher (7 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Spider** | `minecraft:spider_eye` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak, +0.25 step | +1.5 dmg, -35% fall dmg | Head/Torso/Arms/Legs: Replace (arachnid legs); Tail: Additive (abdomen) |
| **Vex** | `biosplice:vex_essence` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak | +1.5 dmg, -35% fall, -15% gravity | Head/Torso/Arms: Replace; Legs/Tail: Additive (wing wisps) |
| **Endermite** | `biosplice:endermite_shell` | +12% atk speed, +0.5 reach | +0.5 heart, +6% speed, +15% sneak | +1 melee dmg, +6% atk speed | +5% speed, +12.5% sneak | +1.5 dmg, -35% fall dmg | Head/Torso: Replace; Arms/Legs/Tail: Additive (carapace segments) |
| **Cave Spider** | `biosplice:bio_swab` | Night Vision / -1 heart | +15% sneak / -1 heart | Poison on hit / -0.25 dmg | Wall climb with both legs / -0.5 heart | +1 dmg / -0.5 heart | Head/Torso/Arms/Legs: Replace (arachnid legs); Tail: Additive (abdomen) |
| **Silverfish** | `biosplice:bio_swab` | +10% break speed / -1 heart | +15% sneak speed / -1.5 hearts | - | - | +1 melee dmg / -0.5 heart | Head/Torso: Replace (segments); Tail: Additive (last segments) |
| **Creeper** | `biosplice:bio_swab` | Creepers ignore you / cats scare you (Slowness) | Blast / the Blast costs you 4 hearts | +0.5 knockback / -0.4 melee dmg | +15% sneak speed / -2% speed | - | Head/Torso/Arms/Legs: Replace (its feet, lengthened, as arms and legs) |
| **Creaking** | `biosplice:bio_swab` | +10% atk speed at night / -8% speed in daylight | -20% dmg taken while standing still / +60% burn time | +1 melee dmg, +0.5 attack reach / -5% atk speed | +0.3 step height / -3% speed | - | Head/Torso/Arms/Legs: Replace (torso evened out to cover both hips) |

### Default / Misc (13 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Cow** | `minecraft:beef` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso\*/Arms/Legs: Replace; Tail: Additive (Geo tufted tail) |
| **Polar Bear** | `biosplice:polar_bear_fur` | +1 max heart | +2 hearts, +20% KB resist | +1.5 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +2.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Panda** | `biosplice:panda_fur` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Pig** | `biosplice:bio_swab` | +1 max heart | +2 hearts, +20% KB resist | +1 melee dmg, +0.3 KB | +12.5% KB resist, +10% terrain speed | +1.5 dmg, +1 heart | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub) |
| **Slime** | `minecraft:slime_ball` | +1 heart, -60% fall dmg | +1 heart, -40% fall dmg | +1 melee dmg, +0.3 KB | +12.5% KB resist, +0.05 jump, +2 safe fall | +1.5 dmg, +1 heart | Head/Torso: Replace; Arms/Legs/Tail: Additive (slime cubes) |
| **Sheep** | `biosplice:bio_swab` | Cold immunity / -0.25 reach | +2 hearts, cold immunity / +50% burn time | +0.3 KB / -0.25 dmg | +10% terrain speed / -2% speed | +2 safe fall / +15% burn time | Head/Torso/Arms/Legs: Replace, with a wool layer; Tail: Additive (Geo stub) |
| **Mooshroom** | `biosplice:bio_swab` | +1 heart / -5% atk speed | Slow regeneration when fed / -6% speed | +0.75 dmg / -4% atk speed | +10% KB resist / -3% speed | +1 heart / -3% speed | Head/Torso/Arms/Legs: Replace, with red mushrooms; Tail: Additive (Geo tufted tail) |
| **Hoglin** | `biosplice:bio_swab` | Hits throw the target up / warped fungus scares you (Slowness) | +2.5 hearts / -6% speed | +0.5 knockback / -5% atk speed | +12% KB resist / -3% speed | - | Head/Torso/Arms/Legs: Replace |
| **Strider** | `biosplice:bio_swab` | -60% burn time / cold slows you | Fire Resistance / water and rain hurt you | - | Walk on lava with both legs / -4% speed | - | Head/Torso/Legs: Replace (the box of the body serves as both Head and Torso) |
| **Ravager** | `biosplice:bio_swab` | Roar / -10% atk speed | +4 hearts / -10% speed | +1.5 melee dmg / -8% atk speed | +15% KB resist / -5% speed | - | Head/Torso/Arms/Legs: Replace |
| **Sniffer** | `biosplice:bio_swab` | Sniff Out Seeds / -8% speed | +3 hearts / -8% speed | +8% break speed / -5% atk speed | +0.3 step height / -4% speed | - | Head/Torso/Arms/Legs: Replace |
| **Magma Cube** | `biosplice:bio_swab` | Fire Resistance / -5% atk speed | +2 armor / water and rain hurt you | Sets targets on fire / -5% atk speed | +14% jump power, +2 safe fall / -2% speed | -40% fall dmg / -4% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (cube shapes) |
| **Sulfur Cube** | `biosplice:bio_swab` | +50% blast KB resist / -5% atk speed | +60% bounce when landing / +30% explosion dmg taken | +0.4 knockback / -0.4 melee dmg | +12% jump power / -25% grip on the ground | -40% fall dmg / -4% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (inner cube in a translucent shell) |

\* *Cow Torso strips the secondary udder cube cleanly — see Section 6.*

### Undead (15 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Zombie** | `biosplice:bio_swab` | Undead ignore you / burns in sunlight without a helmet | +3 hearts / undead healing | +1 melee dmg / -5% atk speed | +12% KB resist / -3% speed | - | Head/Torso/Arms/Legs: Replace |
| **Husk** | `biosplice:bio_swab` | Undead ignore you / -5% speed | +2 hearts, -30% burn time / undead healing | +0.5 dmg, Hunger on hit / -5% atk speed | +10% terrain speed / -3% speed | - | Head/Torso/Arms/Legs: Replace |
| **Drowned** | `biosplice:bio_swab` | Water Breathing / burns in sunlight without a helmet | +15% swim / -4% speed on land | +35% submerged mining / -4% atk speed | +17% swim / -3% speed on land | - | Head/Torso/Arms/Legs: Replace, with the ragged outer layer |
| **Zombie Villager** | `biosplice:bio_swab` | Undead ignore you / Villagers charge a quarter more | +2 hearts / undead healing | +0.75 dmg / -4% atk speed | +8% KB resist / -2% speed | - | Head/Torso/Arms/Legs: Replace, with plains clothes |
| **Zombified Piglin** | `biosplice:bio_swab` | Zombified Piglins never gang up on you / -5% speed | Fire Resistance / -1 heart | +1 dmg / -4% atk speed | +4% speed, -10% burn time / -5% KB resist | - | Head/Torso/Arms/Legs: Replace |
| **Giant** | `biosplice:bio_swab` on a summoned Giant, or the BioSplice Creative Tab | +1 reach / -10% atk speed | +5 hearts / -10% speed | +1.5 dmg, +0.5 reach / -8% atk speed | +0.4 step height / -5% speed | - | Head/Torso/Arms/Legs: Replace, bulkier than a Zombie's |
| **Skeleton** | `biosplice:bio_swab` | Undead ignore you / burns in sunlight without a helmet | -20% projectile dmg taken / -2 hearts | +15% arrow dmg / -0.4 melee dmg | +4% speed / -0.5 heart | - | Head/Torso/Arms/Legs: Replace |
| **Stray** | `biosplice:bio_swab` | Cold immunity / burns in sunlight without a helmet | -20% projectile dmg taken / +40% burn time | Slowness on hit / -0.25 melee dmg | +4% speed, +4% speed on snow / -0.5 heart | - | Head/Torso/Arms/Legs: Replace, with the ragged outer layer |
| **Bogged** | `biosplice:bio_swab` | Poison immunity / burns in sunlight without a helmet | Poison spores when hurt / -2 hearts | Poison on hit / -0.25 melee dmg | +10% terrain speed / -0.5 heart | - | Head/Torso/Arms/Legs: Replace, with mushrooms and the mossy outer layer |
| **Parched** | `biosplice:bio_swab` | -30% burn time / -1 heart | -20% projectile dmg taken / water and rain hurt you | Weakness on hit / -0.25 melee dmg | +4% speed on sand / -0.5 heart | - | Head/Torso/Arms/Legs: Replace |
| **Wither Skeleton** | `biosplice:bio_swab` | Wither immunity / Piglins attack you | Fire Resistance / -2 hearts | Wither on hit / -5% atk speed | +4% speed, +0.2 step height / -0.5 heart | - | Head/Torso/Arms/Legs: Replace |
| **Skeleton Horse** | `biosplice:bio_swab` | Undead ignore you / -1 heart | Water Breathing, Saddle slot / -1.5 hearts | +0.3 knockback / -0.25 melee dmg | +8% speed / -0.5 heart | +3 safe fall / -5% KB resist | Head/Torso/Arms/Legs: Replace; Tail: Additive (Geo stub, the vanilla tail is invisible) |
| **Zombie Horse** | `biosplice:bio_swab` | Undead ignore you / burns in sunlight without a helmet | +2.5 hearts, Saddle slot / Instant Health harms you, Harming heals | +0.3 knockback / -4% atk speed | +12% jump power / -2% speed | +15% KB resist / -3% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Camel Husk** | `biosplice:bio_swab` | +0.6 step height / -5% speed | +2 hearts, Saddle slot / Instant Health harms you, Harming heals | +0.3 knockback / -4% atk speed | +0.3 step height / -2% speed | +3 safe fall / -3% speed | Head/Torso/Arms/Legs: Replace; Tail: Additive (tail) |
| **Zoglin** | `biosplice:bio_swab` | +2 melee dmg / neutral mobs attack you | Fire Resistance / Instant Health harms you, Harming heals | +1 melee dmg / -5% atk speed | +10% KB resist / -3% speed | - | Head/Torso/Arms/Legs: Replace |

### Humanoid (9 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Villager** | `biosplice:bio_swab` | Villagers charge a fifth less / Illagers and zombies notice you from farther | +1 heart / -4% melee dmg | +8% break speed / -0.4 melee dmg | +3% speed / -5% KB resist | - | Head/Torso/Arms/Legs: Replace (arms cut from the folded sleeves), in plains clothes |
| **Wandering Trader** | `biosplice:bio_swab` | Invisible while sneaking at night / -1 heart | Llamas ignore you / -1 heart | +0.35 attack reach / -0.4 melee dmg | +5% speed / -5% KB resist | - | Head/Torso/Arms/Legs: Replace (arms cut from the folded sleeves) |
| **Witch** | `biosplice:bio_swab` | -50% magic dmg taken / -5% atk speed | Short regeneration when hurt / -1.5 hearts | Potion Throw / -0.4 melee dmg | +3% speed / -0.5 safe fall | - | Head/Torso/Arms/Legs: Replace (arms cut from the folded sleeves), with the hat |
| **Pillager** | `biosplice:bio_swab` | Raiders ignore you / Iron Golems attack you | +1.5 hearts / Villagers refuse to trade with you | +15% arrow dmg / -4% atk speed | +4% speed / -0.5 safe fall | - | Head/Torso/Arms/Legs: Replace |
| **Vindicator** | `biosplice:bio_swab` | +1.5 melee dmg / Iron Golems attack you | +1.5 hearts / Villagers refuse to trade with you | +1.5 melee dmg / -6% break speed | +5% speed / -5% KB resist | - | Head/Torso/Arms/Legs: Replace |
| **Evoker** | `biosplice:bio_swab` | Fang Attack / -1.5 hearts | -30% magic dmg taken / Villagers refuse to trade with you | +0.5 attack reach / -0.45 melee dmg | +3% speed / -5% KB resist | - | Head/Torso/Arms/Legs: Replace |
| **Illusioner** | `biosplice:bio_swab` | Vanish / -1.5 hearts | Blinds attackers when hurt / -1 heart | +15% arrow dmg / -0.4 melee dmg | +5% speed / -0.5 heart | - | Head/Torso/Arms/Legs: Replace, with the hood |
| **Piglin** | `biosplice:bio_swab` | Piglins ignore you / soul fire scares you (Slowness) | +1 heart / -10% melee dmg in the Overworld | +1 melee dmg / -4% atk speed | +4% speed / -5% KB resist | - | Head/Torso/Arms/Legs: Replace |
| **Piglin Brute** | `biosplice:bio_swab` | +1.5 melee dmg / Piglins won't barter with you | +3 hearts / -6% speed | +1.5 melee dmg / -6% atk speed | +10% KB resist / -3% speed | - | Head/Torso/Arms/Legs: Replace |

### Construct (3 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Iron Golem** | `biosplice:bio_swab` | +2 toughness / -8% atk speed | +5 armor / -10% speed | +2 melee dmg, hits throw the target up / -8% atk speed | +20% KB resist / -5% speed | - | Head/Torso/Arms/Legs: Replace |
| **Snow Golem** | `biosplice:bio_swab` | Cold immunity / heat hurts you | Leaves a trail of snow / heat hurts you, water and rain hurt you | Throw Snowballs / -0.4 melee dmg | - | - | Head/Torso/Arms: Replace (face without the pumpkin, sticks as arms) |
| **Copper Golem** | `biosplice:bio_swab` | +0.5 attack reach / lightning seeks you | +2 armor / -9% speed once oxidized | +8% break speed / -0.4 melee dmg | +0.2 step height / -2% speed | - | Head/Torso/Arms/Legs: Replace (always shiny) |

### Special (4 Genomes)
| Genome | DNA Source | Head | Torso | Arm (each) | Leg (each) | Tail | Visual Approach |
|---|---|---|---|---|---|---|---|
| **Enderman** | `minecraft:ender_pearl` | +1.5 block & entity reach | +1 heart, +0.5 reach | +0.75 block & entity reach | +6% speed, +0.25 step | +2 dmg, +1 reach | Head/Torso/Arms/Legs: Replace (Y-compressed limbs); Tail: Additive (Geo void paddle) |
| **Ender Dragon** | `dragon_egg_vial` / `dragon_breath_vial` | +1.5 reach, +2 toughness, Night Vision | +4 armor, +2 hearts, -35% fall, -15% gravity | +2 dmg, +0.5 KB, +8% atk speed | +8% speed, +0.06 jump, +3 safe fall | +2.5 dmg, +35% KB resist, +1 reach | Head: Additive (Geo horns); Torso: Replace fuselage + Additive dual wings; Arms/Legs: Replace 3-segment clawed limbs; Tail: Additive 4-segment chained tail |
| **Warden** | `biosplice:bio_swab` | Sonic Boom / darkness now and then | +5 hearts / -10% speed | +2.5 melee dmg / -10% atk speed | +20% KB resist / -5% speed | - | Head/Torso/Arms/Legs: Replace |
| **Wither** | `biosplice:bio_swab` | Wither Skull / undead notice you from farther | +3 armor, wither immunity / natural healing halved | Wither on hit / -5% atk speed | - | -25% gravity / -1 heart | Head/Torso: Replace; Arms: Additive (side heads on the shoulders); Tail: Additive |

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
Every Walkers-morphable genome a player has ever grafted (all but the Ender Dragon, Wither, Warden and Giant) is recorded in `absorbedHistory`.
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
- **Dragon-wing gliding (Torso):** sprint + jump launches you upward and forward (peak about 4.5 blocks above the ground) and deploys the wings; jumping in mid-air also deploys them, as with an elytra. Vanilla glide physics apply. Unpowered, the wings are weaker than an elytra: horizontal speed capped at 1.0 blocks/tick, always sinking at least 0.03 blocks/tick after a 12-tick launch window, and extra drag. Firework rockets boost exactly as with an elytra: while boosting (plus 10 ticks) the cap rises to 1.7 blocks/tick (vanilla's own rocket cruising speed) and climbing is allowed; afterwards excess speed bleeds back to 1.0 over ~9 ticks. Takeoff has a 1.5 s cooldown and costs a little hunger (food must be above 6). Wearing a real elytra restores normal elytra behaviour.
- **Dragon Breath (Head + empty main hand, key `B`):** a channelled cone (6 blocks, 25 degree half-angle, 1.5 s at 100% potency; range and duration scale linearly with the Head graft's potency) sets everything it reaches on fire (vanilla burn damage over time; no direct hit, no block fire; respects PvP and teams and needs line of sight), then a 5 s cooldown shown as a HUD bar.
- **Dragon Head (cosmetic):** vanilla `minecraft:dragon_head` (the real dragon head model) is craftable from a Skeleton Skull + Dragon Breath DNA Vial; the vial leaves a `biosplice:dirty_vial` behind, the same as the Chimera Station. The additive Dragon horns hide while any mob head is worn.
- **Walkers Exclusion:** Like the Giant, the Ender Dragon is intentionally excluded from `absorbedHistory` (`isWalkersMorphable() == false`) — it is strictly a partial-graft boss genome with no full-body Dragon morph.

---

## 5b. Abilities of the Newer Genomes

All of these are decided on the server and work the same in multiplayer. None of them acts while you are morphed.

- **Goat Charge (Goat Head, key `B`):** a short dash of about 5 blocks where you look. The first creature in the way takes 4 damage and is thrown back. You need solid ground under your feet. 5 s cooldown, shown on the HUD. Other players are only hit where PvP is allowed.
- **Graft Ability key (`B`):** uses the active ability of your grafts, such as Dragon Breath or Goat Charge. With several, sneak and press it to pick the next one; the HUD shows a bar for each and marks the one picked. The client only names the ability it wants; the server checks graft, morph and cooldown.
- **Poison on hit (Cave Spider Arms):** your melee hits poison the target for 3 s per grafted arm. Arrows, thorns and the Goat Charge don't. Undead and spiders are immune, as always.
- **Wall climb (both Cave Spider Legs):** push against a wall to climb it at ladder speed. Falling after letting go hurts as usual. As with ladders, the climbing player's own client moves them; the server applies the same rule and also checks that there is a wall.
- **Ink burst (Glow Squid Torso):** whoever hurts you from within 6 blocks gets 3 s of Slowness II and Blindness. 10 s cooldown. Blindness only affects players; mobs are just slowed.
- **Noticed from farther (Glow Squid Head, drawback):** hostile mobs without a target go for you from 1.5 times their normal range. Line of sight, sneaking and invisibility still count. Neutral mobs, and spiders in daylight, stay calm.
- **Cold immunity (Sheep Head or Torso):** powder snow doesn't freeze you.
- **Slow regeneration (Mooshroom Torso):** half a heart every 5 s with at least 7 hunger bars, if `natural_health_regeneration` is on.
- **Undead ignore you (Zombie, Husk or Zombie Villager Head):** undead mobs don't target you, and those already chasing you give up. One you hurt fights back until 30 s after your last hit, but its friends stay out of it. The Wither ignores the truce.
- **Zombified Piglins never gang up (Zombified Piglin Head):** the same rule for Zombified Piglins alone: only the one you hit turns on you.
- **Burns in sunlight (Zombie or Drowned Head, drawback):** the same rule as for a Zombie. Anything worn on the head, shade, rain, water or Fire Resistance prevents it. The helmet doesn't wear out.
- **Undead healing (Zombie, Husk or Zombie Villager Torso, drawback):** Instant Health harms you, and Harming heals you. Regeneration and natural healing work as usual.
- **Hunger on hit (Husk Arms):** your melee hits give Hunger for 5 s per grafted arm. It only matters against players, because mobs have no food bar.
- **Worse trades (Zombie Villager Head, drawback):** Villagers add a quarter of the base price, at least one item and at most a full stack. Only you see the higher price.
- **Fire Resistance (Zombified Piglin Torso):** the vanilla effect, for as long as you wear the graft.
- **Speed on land (Glow Squid, Drowned):** this penalty is lifted while you are in water.
- **Slowness, weakness and wither on hit (Stray, Parched and Wither Skeleton Arms):** same rules as poison on hit, 3 s per grafted arm.
- **Poison and wither immunity (Bogged and Wither Skeleton Head):** the effect ends when the graft goes in and can't be applied again.
- **Poison spores (Bogged Torso):** whoever hurts you from within 6 blocks is poisoned for 4 s. 10 s cooldown, like the ink burst.
- **Projectile damage taken, arrow damage dealt (Skeleton, Stray, Parched):** a percentage of the damage before armor. Arrow damage covers any arrow you shoot, from a bow or a crossbow, but not tridents.
- **Water and rain hurt you (Parched Torso, drawback):** half a heart per second.
- **Piglins attack you (Wither Skeleton Head, drawback):** adult Piglins within 16 blocks that see you get angry, whatever armor you wear.
- **Speed on snow or sand (Stray and Parched Legs):** goes by the block under you and lasts through a jump.
- **Potion Throw (Witch Arm):** throws a splash potion of harming, poison, slowness or weakness, picked at random. 5 s cooldown, shared by both arms.
- **Fang Attack (Evoker Head):** a line of 8 fangs along the ground in front of you, 10 blocks long. They spare you, and other players while PvP is off. 6 s cooldown.
- **Vanish (Illusioner Head):** 6 s of invisibility. Mobs within 24 blocks that were after you lose track of you for 3 s, except the Warden and the Wither. 30 s cooldown.
- **Better trades (Villager Head):** Villagers charge a fifth less, never below one item. Other players are not affected.
- **Villagers refuse to trade (Pillager, Vindicator and Evoker Torso, drawback):** they shake their head instead. Wandering Traders still trade.
- **Iron Golems attack you (Pillager and Vindicator Head, drawback):** those within 16 blocks that see you, but not golems that a player built.
- **Illagers and zombies notice you from farther (Villager Head, drawback):** 1.5 times their usual range, like the Glow Squid Head does for all hostile mobs.
- **Raiders and llamas ignore you (Pillager Head, Wandering Trader Torso):** same rules as the undead truce; hitting one ends it for 30 s.
- **Invisible while sneaking at night (Wandering Trader Head):** ends half a second to a second after you stand up.
- **Magic damage taken (Witch Head, Evoker Torso):** covers what Witches resist, for example potions of harming, Evoker fangs and Guardian beams.
- **Regeneration or blindness when hurt (Witch Torso, Illusioner Torso):** 5 s of Regeneration for you, or 4 s of Blindness for an attacker within 6 blocks. A blinded mob loses track of you for as long. 10 s cooldown.
- **Dries out on land (Cod, Tropical Fish and Tadpole Head, drawback):** after a minute without water or rain you get Slowness until you are wet again.
- **Dolphin's Grace near coral (Tropical Fish Torso):** in water with living coral, or a living coral block, within 5 blocks.
- **Underwater Dash (Nautilus Torso):** a dash of about 6 blocks where you look, only in water. 3 s cooldown.
- **Smaller body (Tadpole Torso):** a fifth smaller in every direction, hitbox and eye height included.
- **Piglins ignore you (Piglin Head):** same rules as the undead truce. Brutes attack anyway.
- **Piglins won't barter (Piglin Brute Head, drawback):** they refuse gold from your hand and leave gold you threw on the ground.
- **Hits throw the target up (Hoglin Head):** your melee hits, less the target's knockback resistance.
- **Neutral mobs attack you (Zoglin Head, drawback):** wolves, polar bears, bees, Endermen, Iron Golems and so on within 16 blocks that see you. Not tamed pets, and not golems that a player built.
- **Soul fire or warped fungus scares you, cold slows you (Piglin, Hoglin and Strider Head, drawbacks):** Slowness while such a block is within 5 blocks, or in biomes where it snows and in powder snow. The blocks are those that Piglins and Hoglins themselves avoid.
- **Less melee damage in the Overworld (Piglin Torso, drawback):** normal in the Nether and the End.
- **Walk on lava (both Strider Legs):** you stand on still lava, half a block deep like a Strider, without burning. Flowing lava and going deeper still burn.
- **Roar (Ravager Head):** throws everyone within 6 blocks back, without damage. Spares your pets, and other players while PvP is off. 10 s cooldown.
- **Sniff Out Seeds (Sniffer Head):** digs up what a Sniffer would. You must stand on ground where Sniffers dig, such as dirt, grass or moss. 5 min cooldown.
- **Helps nearby crops grow (Bee Head):** about every 5 s one crop within 4 blocks grows by one stage. Works on what bees pollinate, except cave vines.
- **Poison sting (Bee Tail):** poison on hit, but every hit costs you half a heart. It never takes the last one.
- **Weak glide (Phantom Torso):** jump in mid-air to glide, as with an elytra. Slower than the Dragon's wings (0.6 blocks/tick), always sinking, and without a takeoff. Rockets work, up to 1 block/tick.
- **Deflects some projectiles (Breeze Head):** a 30% chance to send one back.
- **Wind Burst (Breeze Torso):** shoots a wind charge like the item. Shot at the ground, it lifts you without fall damage. 3 s cooldown.
- **Fireball (Ghast Head):** hurts what it hits. It breaks no blocks and lights no fires. 4 s cooldown.
- **Slow Falling while sneaking (Happy Ghast Torso):** in the air only.
- **Sets targets on fire (Magma Cube Arms):** 3 s per grafted arm, on melee hits.
- **Heat hurts you (Snow Golem Head and Torso, drawback):** half a heart every 2 s in biomes where a Snow Golem melts, including the Nether. Fire Resistance prevents it.
- **Trail of snow (Snow Golem Torso):** as the Snow Golem leaves it, so not where `mob_griefing` is off or you may not build.
- **Throw Snowballs (Snow Golem Arms):** one every half second, without using up snowballs.
- **Lightning seeks you (Copper Golem Head, drawback):** a bolt that would strike within 32 blocks strikes you instead if you stand under open sky. Lightning rods still come first, and there are not more bolts than usual.
- **Slower once oxidized (Copper Golem Torso, drawback):** 3% slower after each Minecraft day since grafting, up to 9%. A new graft starts shiny again.
- **Bounce and grip (Sulfur Cube Torso and Legs):** use the vanilla attributes for bounciness and friction.
- **Blast (Creeper Torso):** explodes like a Creeper around you, but only hurts opponents: no blocks, items or decorations, no pets, and no players you can't fight. Costs 4 hearts and needs more than that. 20 s cooldown.
- **Cats scare you (Creeper Head, drawback):** Slowness while a cat or ocelot is within 6 blocks.
- **Standing still (Creaking Torso):** 20% less damage once you have not moved for half a second.
- **Levitation Bolt (Shulker Head):** a Shulker bullet that follows the opponent you look at, up to 16 blocks away. 6 s cooldown.
- **Sonic Boom (Warden Head):** 10 damage through armor to the opponent you look at, up to 15 blocks away. 30 s cooldown. In return, darkness for 6 s every 30 s.
- **Wither Skull (Wither Head):** 8 damage and Wither for 10 s; breaks no blocks. 2 s cooldown.
- **Undead notice you from farther (Wither Head, drawback):** at 1.5 times their usual range.
- **Natural healing halved (Wither Torso, drawback):** only healing from food; potions and other healing work in full.
- **Potency of bosses:** Wither and Warden grafts are as potent as the DNA in the vial is pure (25 to 100%), in the Station and with the Graft Needle. Both show it beforehand. All other genomes stay at 100%, and the Ender Dragon works as before.

---

## 6. Known Limitations, Architecture & Quirks

1. **Minimal-Mixin Architecture:** The mod uses five small mixins. `ChimeraPlayerModelMixin` (client) hides replaced vanilla player limbs (+ 2nd-layer clothing overlays) and applies morph-transition shudder. `LivingEntityDragonGlideMixin` and `FireworkRocketEntityDragonBoostMixin` (common) let Ender Dragon wings glide without an elytra and use firework rockets. `LivingEntityMobTraitsMixin` (common) adds wall climbing, immunities, truces, undead healing and the damage percentages. `VillagerPricesMixin` (common) raises Villager prices. All rendering layers, data sync, block hooks, and attribute reconciliation use standard Fabric APIs.
2. **Cow Torso Udder Fix & Proactive Model Audit:**
   - Vanilla `ModelLayers.COW`'s `/body` `ModelPart` contains two cubes directly (no child part): `/body[0]` (`12×18×10` main hide) and `/body[1]` (`4×6×1` pink udder at `z:-8..-7`).
   - `VanillaMobPartCache.keepOnlyFirstCube(...)` reconstructs a clean `ModelPart` containing only `/body[0]` using MC 26.3's public `ModelPart.visit(...)` + `new ModelPart(cubes, Map.of())` (zero reflection), removing the box that stuck out of humanoid torsos. The udder that is also painted on the hide texture (Cow and Mooshroom) is still visible as a flat patch.
   - **Proactive audit of all other torso models:** Cow was the **only** one of the original 32 genomes with an udder/organ cube. Donkey's `left_chest`/`right_chest` and Frog's `croaking_body` were already hidden via `hideChildren(...)`. Camel's `/body/hump` (`9×5×11`) is intentionally left visible as a dorsal hump silhouette.
3. **2D-Plane & Limbless Fallbacks:** Mobs whose vanilla limbs are zero-thickness 2D planes (Axolotl legs, Bat wings/feet) or non-existent (Guardian, Blaze, Slime, Endermite) use additive attachments (`hidePlayerPart = false`) so the player's limbs never disappear into invisible/paper-thin geometry.
4. **Scale-Clamp Exceptions:** General limb normalization clamps scales to `0.45×–1.85×`, with explicit manual exceptions for extreme vanilla rigs: **Enderman** (`2×30×2` limbs compressed to `~0.41×` in Y so legs don't clip underground) and **Ender Dragon** (`0.13×–0.42×` across fuselage, wings, legs, and tail).
5. **Walkers & Pehkui Coordination:** `ChimeraGuard` automatically suppresses Chimera attribute modifiers and limb visuals whenever a player is full-body morphed via Walkers, restoring them immediately on unmorph. The mod never touches Pehkui `WIDTH`, `HEIGHT`, or `EYE_HEIGHT` attributes to avoid conflicting with BioSplice's `MorphShapeApplier`.
6. **Static Limbs:** Replaced limbs follow vanilla player limb swing/rotation via `translateAndRotate`, but individual mob sub-animations (wing flapping, independent tail wagging, ear twitching) are currently static.
7. **Figura / NoFigura (optional, client only):** while a player's Figura avatar hides the vanilla head, nothing of this mod is drawn on the head: no Head graft, Ooze shell, Ooze preview or Graft Needle glow. All other slots, effects and abilities are unaffected. There is no dependency: `FiguraCompat` uses reflection, checked against NoFigura 0.1.6.14+26.3, and switches itself off with one log warning if a Figura version doesn't fit.

---

### How a genome is defined

- `Genome` is only the identity: saved name, colour, category, DNA source. Saves store the name, so never rename a constant.
- `GenomeDefinitions` holds one entry per genome with the stats (`Stat`) and behaviours (`Trait`) of each body row. Arm and leg values are per limb. A row that is left out isn't offered: the Station and Graft Needle grey the slot out, and the server refuses it without using up the vial or needle.
- `VanillaMobPartCache` bakes the model parts, with shared helpers for four-legged and humanoid mobs. If one mob fails to bake, only that mob falls back to simple shapes.
- Saves are read leniently: a graft or history entry this version doesn't know is skipped with a log warning, and the rest of the player's Chimera state is kept.
- `en_us.json` holds the names of genomes and categories and the phrases used to build effect text. The hand-written effect text of the first 32 genomes is still English-only; newer genomes only use translatable text.

---

## 7. Suggested Future Work *(Not Yet Implemented)*

- **Per-Genome Active / World Interactions:**
  - **Cow Torso:** Allow other players (or self) to right-click with an empty bucket to collect Milk.
  - **Horse / Camel Legs:** Allow another player to saddle/ride or boost mount synergy.
  - **Blaze Arms / Head:** Short-cooldown ember/fire-charge active or melee ignite chance.
  - **Pufferfish Torso:** Reactive thorns/poison puff when struck in melee.
  - **Fox Legs:** Sweet-berry bush movement & damage immunity.
- **Secondary Limb Animation:** Procedural idle/movement animation for grafted wings, tails, ears, and Dragon tail segments.
- **Instability Mechanics:** Turn the currently cosmetic Instability counter (`0–70`) into an actual risk/reward system (e.g., high-instability synergy vs. occasional mutation quirks).
- **Survival Dark Ooze Cure (Optional):** If desired later, an endgame multi-step purification ritual to replace or complement the Creative-only Purge Serum.
- **Visual Potency Indicator:** Subtle desaturated/faded tint or particle cue on low-potency Ender Dragon grafts (`< 50%`).
