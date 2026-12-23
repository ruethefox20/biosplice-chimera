# Genome expansion plan

Status: **approved, including all four recommendations in section 8**. Batches 0 to 9 are done.

Sources: the entity registry, default attributes and baked model layers were dumped from the Minecraft 26.3 jar this
project builds against. BioSplice behaviour was read from `deps/compile/biosplice-0.1.0+26.3.jar`.

## 1. Scope

| | Count |
|---|---|
| Living entity types in the 26.3 registry | 93 |
| Not mobs (`player`, `armor_stand`, `mannequin`) | 3 |
| Mobs | 90 |
| Already grafted (all 32 craftable genomes match a registry id) | 32 |
| **Missing** | **58** |

DNA is already available for every missing mob: BioSplice's Bio-Swab accepts any living entity. The only thing that
rejects them today is `Genome.fromDnaVial`, because there is no matching `Genome`.

## 2. What a genome touches

| Area | Where | What a new mob needs today |
|---|---|---|
| Identity | `graft/Genome.java` | Enum constant: id, name, tag, colour, category, ingredient |
| Stats | `graft/ChimeraEffects.java` | Category default, or special cases in 5 methods |
| Effect text | `graft/ChimeraEffects.java` (`describe*`) | Hand-written separately from the stats |
| Behaviour | `graft/ChimeraEffectHandler.java`, `DragonAbilities`, `DragonWings` | Hard-coded `if genome == X` checks |
| Body slots | `state/BodySlot.java` | Nothing; every genome is assumed to support all 7 |
| Models and textures | `client/VanillaMobPartCache.java` | A `registerX` method, usually 7 hand-tuned entries |
| Fallback shapes | `client/ChimeraAttachmentGeometry.java` | A case in each switch that has no default |
| Render special cases | `client/ChimeraAttachmentLayer.java` | Slime translucency, aquatic tails, chicken tail |
| Station and needle UI | `ChimeraStationScreen`, `ChimeraNeedleScreen`, `ChimeraStationMenu` | Automatic |
| HUD | `ChimeraHudOverlay` | Automatic |
| Field Manual | `client/ChimeraManualScreen.java` | Automatic per category |
| Morph menu | `ChimeraOozeMorphScreen`, `Genome.isWalkersMorphable` | Automatic; bosses need excluding |
| Equipment | `state/EquipmentType.java` | Saddle allow-list, plus saddle model and sound |
| Vials and needles | `Genome.fromDnaVial`, `NeedleFillRecipe`, `FilledGraftNeedleItem` | Automatic |
| Creative tab | `ChimeraRegistries.registerCreativeTabs` | A hard-coded vial line (only `fox` and `pig` now) |
| Lang | `en_us.json` | Nothing; genome names and effects are English literals in Java |
| Recipes and loot | `data/` | Nothing, unless the mob gets a bespoke vial like the dragon |
| Saves | `state/ChimeraState.java`, `GraftEntry.java` | Nothing; genomes are stored by name |
| Tests | `src/gametest` | Visual test only covers `ENDER_DRAGON` unless told otherwise |

## 3. Refactor first (Batch 0)

Must do before adding mobs:

1. **One definition per genome.** Stats, supported slots, traits and accent colour move into a single
   `GenomeDefinition`. Keep the `Genome` enum as the id, so saves and item components are unaffected. Define it in
   Java rather than datapack JSON, because visuals depend on client model layers.
2. **Generate effect text from the stats**, so the two cannot disagree.
3. **Reusable traits** instead of `if genome == X` (the N1-N9 list below).
4. **Supported slots per genome.** Station and needle disable slots the mob does not have, and the server rejects them.
   Existing genomes keep all 7.
5. **Shared model rigs:** quadruped, humanoid, equine, fish, cube. A typical mob becomes one line plus tweaks.
6. **Isolate model baking.** One `try` wraps every mob now, so a single failure skips all mobs registered after it.
7. **Default fallback shapes and accent colour**, so a new mob does not need a case in every switch.

Should do in the same batch:

8. **Tolerant save decoding.** Adding genomes is safe for old saves. Going back to an older jar is not: the strict
   codecs would reject the unknown name. Skip unknown entries instead, and add a test that loads old-format saves
   (including the `legs` migration).
9. **Cheaper reconcile.** Every 15 ticks it loops all slots x all genomes x all modifiers per player. That grows from
   34 to 92 genomes. Compare against what is applied instead.
10. **Lang keys** for genome names, categories and new text, with English as the fallback.
11. **Field Manual sidebar.** It fits 8 categories and has 7. Adding Undead, Humanoid and Construct makes 10, so rows
    shrink from 25 px to 20 px.
12. **Creative vials** generated from the genome list.
13. **Stale docs.** Genome counts say 29, 31 or 32 depending on the file, and `DOCUMENTATION.md` lists 31 genomes
    (no Pig) and one mixin (there are three).

Acceptance for Batch 0: no behaviour change. A test compares the stats of all 34 genomes in every slot before and after.

## 4. Drawback rules

- None of the 32 existing genomes has a drawback; only the Ooze ones do. See decision 1.
- Drawbacks on oxygen, swim speed, armor and armor toughness are avoided. The player's base value is already the
  minimum, so a penalty would do nothing unless gear or another graft raised it.
- Usable penalties: health, speed, damage, attack speed, reach, jump, mining speed, sneak speed, step height, fall
  damage, safe fall, gravity, burn time, knockback resistance.

## 5. Mob tables

**Arm and leg values are per limb.** "-" means the slot is not offered because the mob has no such part.

**Logic:** `A` = attributes only, existing system. `E` = existing hook (potion refresh, glow pulse, breath cone, glide).
New mechanics, each built once and reused:

| Code | New mechanic |
|---|---|
| N1 | Effect on melee hit (poison, wither, hunger, slowness) |
| N2 | Reaction when hurt (thorns, ink, spores) |
| N3 | Damage-type resistance or weakness (fire, projectile, freezing, explosion) |
| N4 | Burns in sunlight unless wearing a helmet |
| N5 | Environment sensitivity (water, heat, cold, drying out) |
| N6 | Mob attitude (ignored by, or hunted by) |
| N7 | Active ability on one shared key, with cooldown (generalised Dragon Breath) |
| N8 | Movement (wall climb, lava walking) |
| N9 | Rendering (overlay layer, translucent, glowing) |

**Difficulty:** S = existing rig and logic. M = new rig or one new mechanic. L = several new mechanics or awkward anatomy.

### Batch 1: existing rigs (8)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Mule | +0.4 step / -5% attack speed | +2 hearts / -4% speed | +0.4 knockback / -4% attack speed | +5% speed / -0.02 jump | +3 safe fall / -3% speed | A | S |
| Trader Llama | +0.4 step / -0.25 reach | +1 heart / -4% speed | +0.3 knockback / -4% attack speed | +6% speed / -0.5 safe fall | +3 safe fall / -3% attack speed (fallback shape) | A | S |
| Ocelot | Night Vision / -1 heart | +8% speed / -1 heart | +8% attack speed / -0.25 dmg | +7% speed / -5% knockback resist | -50% fall dmg / -5% dmg | A, E | S |
| Sheep | Cold immunity / -0.25 reach | +2 hearts, cold immunity / +50% burn time | +0.3 knockback / -0.25 dmg | +10% terrain speed / -2% speed | +2 safe fall / +15% burn time (fallback shape) | A, N3, N9 | M |
| Mooshroom | +1 heart / -5% attack speed | Slow regeneration when fed / -6% speed | +0.75 dmg / -4% attack speed | +10% knockback resist / -3% speed | +1 heart / -3% speed (fallback shape) | A, E, N9 | M |
| Goat | Charge that knocks back / -1 heart | +15% knockback resist / -0.5 heart | +0.5 knockback / -4% attack speed | +0.06 jump, +2 safe fall / -2% speed | -20% fall dmg / -3% speed (fallback shape) | A, N7 | M |
| Cave Spider | Night Vision / -1 heart | +15% sneak speed / -1 heart | Poison on hit / -0.25 dmg | Wall climb (both legs) / -0.5 heart | +1 dmg / -0.5 heart | A, E, N1, N8 | M |
| Glow Squid | Water Breathing / hostile mobs notice you from farther | Ink burst when hurt / -4% speed on land | +35% underwater mining / -0.25 dmg | +17% swim / -2% speed on land | +35% swim / -3% speed on land | A, E, N2, N5, N6, N9 | M |

Changed while building: Cave Spider Arms cost 0.25 damage each instead of 0.5. Two arms at 0.5 took away all bare-handed
damage, and the game ignores a hit without damage, so the poison never applied. Later batches: keep the arm penalty of
any on-hit effect below 0.5. A unit test checks every pair of arms.

### Batch 2: zombies (6)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Zombie | Undead ignore you / burns in sun | +3 hearts / Instant Health harms you | +1 dmg / -5% attack speed | +12% knockback resist / -3% speed | - | A, N4, N6 | M |
| Husk | Undead ignore you, no sunburn / -5% speed | +2 hearts, -30% burn time / Instant Health harms you | Hunger on hit / -5% attack speed | +10% terrain speed / -3% speed | - | A, N1, N6 | M |
| Drowned | Water Breathing / burns in sun | +15% swim / -4% speed on land | +35% underwater mining / -4% attack speed | +17% swim / -3% speed on land | - | A, E, N4, N5, N9 | M |
| Zombie Villager | Undead ignore you / worse trades | +2 hearts / Instant Health harms you | +0.75 dmg / -4% attack speed | +8% knockback resist / -2% speed | - | A, N4, N6 | M |
| Zombified Piglin | Zombified Piglins stay neutral / -5% speed | Fire resistance / -1 heart | +1 dmg / -4% attack speed | +4% speed, -10% burn time / -5% knockback resist | - | A, E, N6 | M |
| Giant | +1 reach / -10% attack speed | +5 hearts / -10% speed | +1.5 dmg, +0.5 reach / -8% attack speed | +0.4 step / -5% speed | - | A | S |

Changed while building:

- "No sunburn" on the Husk Head is not listed as a benefit. Only heads burn in sunlight, and a player has one head.
- Undead healing works both ways, as in vanilla: Harming heals. The text says so.
- The Wither ignores the undead truce. A mob the player hits fights back, or undead could be killed without any risk.
- Hunger on hit does nothing to mobs, only to players, so Husk Arms also give +0.5 melee damage each.
- The Giant is excluded from the Ooze morph menu (section 6).

### Batch 3: skeletons and undead mounts (8)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Skeleton | Undead ignore you / burns in sun | -20% projectile dmg / -2 hearts | +15% arrow dmg / -0.4 melee dmg | +4% speed / -0.5 heart | - | A, N3, N4, N6 | M |
| Stray | Cold immunity / burns in sun | -20% projectile dmg / +40% burn time | Slowness on hit / -0.25 dmg | +4% speed, +4% speed on snow / -0.5 heart | - | A, N1, N3, N4, N9 | M |
| Bogged | Poison immunity / burns in sun | Spore burst when hurt / -2 hearts | Poison on hit / -0.25 dmg | +10% terrain speed / -0.5 heart | - | A, N1, N2, N4, N9 | M |
| Parched | -30% burn time / -1 heart | -20% projectile dmg / water hurts | Weakness on hit / -0.25 dmg | +4% speed on sand / -0.5 heart | - | A, N1, N3, N5 | M |
| Wither Skeleton | Wither immunity / Piglins attack you | Fire resistance / -2 hearts | Wither on hit / -5% attack speed | +4% speed, +0.2 step / -0.5 heart | - | A, E, N1, N6 | M |
| Skeleton Horse | Undead ignore you / -1 heart | Water Breathing, Saddle slot / -1.5 hearts | +0.3 knockback / -0.25 dmg | +8% speed / -0.5 heart | +3 safe fall / -5% knockback resist | A, E, N6 | S |
| Zombie Horse | Undead ignore you / burns in sun | +2.5 hearts, Saddle slot / Instant Health harms you | +0.3 knockback / -4% attack speed | +0.05 jump / -2% speed | +15% knockback resist / -3% speed | A, N4, N6 | S |
| Camel Husk | +0.6 step / -5% speed | +2 hearts, Saddle slot / Instant Health harms you | +0.3 knockback / -4% attack speed | +0.3 step / -2% speed | +3 safe fall / -3% speed | A, N6 | S |

Changed while building:

- No pair of arms may take away all bare-handed damage (see Batch 1), so -0.5 damage per arm became -0.4, and -0.25 where the arm has an on-hit effect. This applies to all later batches.
- Nothing slows a player on snow, so Stray Legs give a little extra speed there instead of "normal speed on snow".
- The three mounts take a Saddle, like the living horses and the Camel.
- The Skeleton Horse's own tail is transparent in the vanilla texture, so its Tail graft uses the simple tail shape.

### Batch 4: villagers and illagers (7)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Villager | Better trades / Illagers and zombies hunt you | +1 heart / -4% dmg | +8% mining speed / -0.4 dmg | +3% speed / -5% knockback resist | - | A, E, N6 | M |
| Wandering Trader | Invisible at night while sneaking / -1 heart | Llamas stay neutral / -1 heart | +0.35 reach / -0.4 dmg | +5% speed / -5% knockback resist | - | A, E, N6 | M |
| Witch | -50% magic dmg / -5% attack speed | Slow regeneration when hurt / -1.5 hearts | Throw a harmful potion / -0.4 dmg | +3% speed / -0.5 safe fall | - | A, E, N3, N7 | L |
| Pillager | Illagers stay neutral / Iron Golems attack you | +1.5 hearts / Villagers refuse to trade | +15% arrow dmg / -4% attack speed | +4% speed / -0.5 safe fall | - | A, N3, N6 | M |
| Vindicator | +1.5 dmg / Iron Golems attack you | +1.5 hearts / Villagers refuse to trade | +1.5 dmg / -6% mining speed | +5% speed / -5% knockback resist | - | A, N6 | M |
| Evoker | Fang line attack / -1.5 hearts | -30% magic dmg / Villagers refuse to trade | +0.5 reach / -0.45 dmg | +3% speed / -5% knockback resist | - | A, N3, N6, N7 | L |
| Illusioner | Brief invisibility, active / -1.5 hearts | Blind attackers when hurt / -1 heart | +15% arrow dmg / -0.4 dmg | +5% speed / -0.5 heart | - | A, E, N2, N7 | L |

Changed while building:

- The ability key now serves every active graft. With more than one, sneaking and pressing it picks the next, and the HUD shows a bar for each. With only one it works as before.
- Evoker Arms lose 0.45 damage instead of 0.75, for the bare-handed damage rule from Batch 3.
- Blindness does nothing to mobs in vanilla, so a blinded mob also loses its target.
- The refusal to trade covers Villagers only; a Wandering Trader belongs to no village.

### Batch 5: aquatic (6)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Cod | Water Breathing / dries out on land | +15% swim / -1 heart | +35% underwater mining / -0.25 dmg | +15% swim / -2% speed on land | +30% swim / -3% speed on land | A, E, N5 | S |
| Tropical Fish | Water Breathing / dries out on land | Dolphin's Grace near coral / -1.5 hearts | +6% mining speed / -0.25 dmg | +17% swim / -2% speed on land | +35% swim / -3% speed on land | A, E, N5, N9 | M |
| Tadpole | Water Breathing / dries out on land | -20% size / -2 hearts | - | - | +30% swim / -3% speed on land | A, E, N5 | M |
| Turtle | +2 oxygen / -5% attack speed | +4 armor, +1 toughness / -8% speed | +25% underwater mining / -5% attack speed | +20% swim / -4% speed on land | - | A, N5 | M |
| Nautilus | +2 oxygen / -0.25 reach | +3 armor, underwater dash / -6% speed on land | - | - | - | A, N5, N7 | M |
| Zombie Nautilus | Undead ignore you / burns in sun | +2 armor, +1 heart / Instant Health harms you | - | - | - | A, N4, N6, N9 | M |

Changed while building:

- Dead coral does not count for the Tropical Fish Torso.
- The Zombie Nautilus uses its plain look, without the corals of the warm-ocean variant.

### Batch 6: Nether and heavy beasts (7)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Piglin | Piglins stay neutral / afraid of soul fire (Slowness) | +1 heart / weakens in the Overworld | +1 dmg / -4% attack speed | +4% speed / -5% knockback resist | - | A, N5, N6 | M |
| Piglin Brute | +1.5 dmg / Piglins no longer barter | +3 hearts / -6% speed | +1.5 dmg / -6% attack speed | +10% knockback resist / -3% speed | - | A, N6 | M |
| Hoglin | Launching hit / flees warped fungus (Slowness) | +2.5 hearts / -6% speed | +0.5 knockback / -5% attack speed | +12% knockback resist / -3% speed | - | A, N1, N5 | M |
| Zoglin | +2 dmg / all mobs are hostile | Fire resistance / Instant Health harms you | +1 dmg / -5% attack speed | +10% knockback resist / -3% speed | - | A, E, N6 | M |
| Strider | -60% burn time / cold slows you | Fire resistance / water hurts | - | Walk on lava (both legs) / -4% speed off lava | - | A, E, N5, N8 | L |
| Ravager | Roar that knocks back / -10% attack speed | +4 hearts / -10% speed | +1.5 dmg / -8% attack speed | +15% knockback resist / -5% speed | - | A, N7 | L |
| Sniffer | Sniff out seeds, active / -8% speed | +3 hearts / -8% speed | +8% mining speed / -5% attack speed | +0.3 step / -4% speed | - | A, N7 | L |

Changed while building:

- "Weakens in the Overworld" is 10% less melee damage there.
- "All mobs are hostile" (Zoglin Head) covers neutral mobs. Passive mobs have no attack to use.

### Batch 7: flyers (5)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Bee | Pollinate nearby crops / -1 heart | -15% gravity / -1 heart | - | +2 safe fall / -2% speed | Poison sting / costs 1 health per sting | A, E, N1 | M |
| Phantom | Night Vision / burns in sun | Weak glide / -2 hearts | - | - | -20% gravity / -10% knockback resist | A, E, N4 | L |
| Breeze | Projectile deflection chance / -1 heart | Wind burst, active / -1.5 hearts | - | +0.08 jump, +2 safe fall / -8% knockback resist | - | A, N3, N7, N9 | L |
| Ghast | Fireball, active / -2 hearts | Fire resistance / +30% projectile dmg taken | +0.5 reach / -0.5 dmg | -12% gravity / -3% speed | -20% gravity / -5% knockback resist | A, E, N3, N7 | L |
| Happy Ghast | +1 reach / -5% attack speed | Slow Falling while sneaking / -6% speed | +0.5 reach / -0.5 dmg | -12% gravity / -3% speed | -20% gravity / -4% speed | A, E | M |

Changed while building:

- Ghast and Happy Ghast Arms lose 0.45 damage instead of 0.5, for the bare-handed damage rule from Batch 3.
- The Breeze Torso keeps the player's own body visible: the mob has only three circling rods there.

### Batch 8: constructs and cubes (6)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Iron Golem | +2 toughness / -8% attack speed | +5 armor / -10% speed | +2 dmg, launching hit / -8% attack speed | +20% knockback resist / -5% speed | - | A, N1 | M |
| Snow Golem | Cold immunity / heat hurts | Snow trail / water and heat hurt | Throw snowballs / -0.5 dmg | - | - | A, N3, N5, N7 | L |
| Copper Golem | +0.5 reach / lightning seeks you | +2 armor / slows as it oxidises | +8% mining speed / -0.5 dmg | +0.2 step / -2% speed | - | A, N5, N9 | L |
| Silverfish | +10% mining speed / -1 heart | +15% sneak speed / -1.5 hearts | - | - | +1 dmg / -0.5 heart | A | S |
| Magma Cube | Fire resistance / -5% attack speed | +2 armor / water hurts | Ignite on hit / -5% attack speed | +0.06 jump, +2 safe fall / -2% speed | -40% fall dmg / -4% speed | A, E, N1, N5, N9 | M |
| Sulfur Cube | -50% explosion knockback / -5% attack speed | Bouncy landing / +30% explosion dmg taken | +0.4 knockback / -0.5 dmg | +0.05 jump / less grip | -40% fall dmg / -4% speed | A, N3, N9 | M |

Changed while building:

- The Copper Golem graft keeps its shiny look while it oxidizes; only the speed changes.
- The Snow Golem Head shows the face under the pumpkin.
- Snow Golem, Copper Golem and Sulfur Cube Arms lose 0.4 damage instead of 0.5, for the bare-handed damage rule from Batch 3.

### Batch 9: bosses and oddities (5)

| Mob | Head | Torso | Arm | Leg | Tail | Logic | Diff. |
|---|---|---|---|---|---|---|---|
| Creeper | Creepers ignore you / cats scare you (Slowness) | Blast, active, no block damage / costs 4 hearts | +0.5 knockback / -0.5 dmg | +15% sneak speed / -2% speed | - | A, N5, N6, N7 | L |
| Creaking | +10% attack speed at night / slowed in daylight | -20% dmg while standing still / +60% burn time | +1 dmg, +0.5 reach / -5% attack speed | +0.3 step / -3% speed | - | A, N3, N5, N9 | L |
| Shulker | Levitation bolt, active / -5% speed | +6 armor while sneaking / -10% speed | - | - | - | A, N7 | L |
| Warden | Sonic boom, active, long cooldown / periodic Darkness | +5 hearts / -10% speed | +2.5 dmg / -10% attack speed | +20% knockback resist / -5% speed | - | A, E, N7, N9 | L |
| Wither | Wither skull, active / undead no longer ignore you | +3 armor, Wither immunity / natural healing halved | Side head: Wither on hit / -5% attack speed | - | -25% gravity / -1 heart | A, N1, N6, N7 | L |

Changed while building:

- Wither and Warden are left out of the full Walkers morph, like the Ender Dragon and the Giant.

## 6. Mobs that don't fit the slots

| Mob | Problem | Suggestion |
|---|---|---|
| Magma Cube, Sulfur Cube | No limbs | Copy Slime: cubes added to the player's limbs, own translucent texture |
| Ghast, Happy Ghast | One 16 px cube plus tentacles | Copy Squid: shrunken cube for head and torso, tentacles for limbs and tail |
| Cod, Tropical Fish | Paper-thin fins | Copy Salmon: attach fins, keep the player's limbs visible |
| Tadpole | Only a body and a tail | Head, Torso and Tail only |
| Nautilus, Zombie Nautilus | Shell and mouth only | Head and Torso only |
| Shulker | Head inside a box | Head and Torso (shell) only |
| Silverfish | Segments, no limbs | Head, Torso and Tail only |
| Snow Golem | No legs | Head, Torso and Arms only |
| Strider | Body and legs, no head or arms | Bristles as Head; Torso and Legs |
| Bee | Six flat legs, no separate head | Antennae as Head; stinger as Tail |
| Phantom | No legs | Wings belong to Torso, as with the dragon |
| Breeze | Lower half is a wind column | Head, Torso and wind Legs, with a translucent layer |
| Villager, Wandering Trader, Witch | Arms are one folded piece | Cut the piece into separate left and right arms |
| Humanoids | No tail | Do not offer the Tail slot |
| Wither | Three heads, no arms or legs | Centre head = Head, side heads = Arms, no Legs |
| Warden, Ravager, Sniffer, Iron Golem | Very large parts | Height-fitted limbs, as with the dragon |
| Giant, Illusioner | No spawn egg | Creative-tab vial, plus swabbing a summoned one |

**Boss balance.** Any vial with purity above zero is accepted, so one swab of a live Wither or Warden is enough for a
full-strength graft. Recommendation: scale Wither and Warden graft potency with vial purity, using the existing
potency system.

**Boss morphs.** Exclude Wither, Warden and Giant from the Ooze morph menu, as the Ender Dragon already is. Otherwise a
player could become a full Wither for 5% corruption.

## 7. Batch order

| Batch | Content | Mobs |
|---|---|---|
| 0 | Refactor and safety tests, no new mobs | 0 |
| 1 | Existing rigs | 8 |
| 2 | Zombies | 6 |
| 3 | Skeletons and undead mounts | 8 |
| 4 | Villagers and illagers | 7 |
| 5 | Aquatic | 6 |
| 6 | Nether and heavy beasts | 7 |
| 7 | Flyers | 5 |
| 8 | Constructs and cubes | 6 |
| 9 | Bosses and oddities | 5 |
| | **Total** | **58** |

Each batch is done when: `./gradlew build` passes; all game tests pass; new tests cover stats, traits, unsupported slots
and save round-trips; screenshots of every new mob have been looked at; docs and lang are updated; and it is committed.

## 8. Decisions (all recommendations accepted)

1. **Drawbacks on the existing 32?** Recommended: leave them alone for now, so existing players lose nothing, and
   balance them in a separate pass. Until then the old genomes will look stronger than the new ones.
   The list for that pass is in [DRAWBACK_BACKLOG.md](DRAWBACK_BACKLOG.md).
2. **Unsupported slots?** Recommended: disable them. The alternative is made-up parts, such as a tail on a Zombie.
3. **Boss potency tied to vial purity?** Recommended: yes.
4. **Uncommitted work.** The Graft Needle and Bio Bag work on `compat/morph-probe-and-deps` is not committed.
   Recommended: commit it on its own first, then branch for this work, so batch commits stay clean.
