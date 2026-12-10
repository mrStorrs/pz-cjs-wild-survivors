# Survivor equipment issues

## 1. Starting loadouts

Each newly spawned survivor rolls an outfit category once, then chooses uniformly within that category.

| Category | Chance | Outfits |
| --- | ---: | --- |
| Everyday civilian | 60% | Generic01, Generic02, Grunge, Student, Tourist, Retiree |
| Work or outdoor | 30% | Farmer, Trucker, Camper, GigaMart_Employee |
| Emergency services | 10% | Police, Fireman, AmbulanceDriver |

Every outfit has the same four starting weapon choices. A separate roll gives the hammer, wrench, rolling pin, and nightstick a 25% chance each. The survivor equips the selected weapon at spawn. Section 2 covers persistence across unloading and Continue.

## 2. Remember the resident and their equipment

New encounters take place outdoors near buildings. Each 32 × 32 tile sector can have one resident, assigned to a building in that sector. When you come within 36 tiles of their original outdoor encounter spot, the resident can return there or on an adjacent square. During play, the ten-minute encounter check waits for an open outdoor square out of sight. Continue can restore nearby residents in view. Up to two residents can be active at once.

Leaving the area and using Continue preserve a resident’s health, appearance, clothing colors, inventory, held and attached equipment, weapon parts, and ammunition. Unloaded residents run no AI. A dead resident’s home stays vacant. If a required item mod is missing or a record is unreadable, that resident stays absent and the save retains the record. Restore the missing mod and reload the world to retry.

## 3. Change clothing after simulated supply runs

At home after a successful outing, try a 25% chance to replace one useful clothing item, capped at one change per three in-game days. Respect clothing slots, weather, and recognizable outfits. Interrupted runs earn no roll. Never inspect or remove world loot. Record completion once.

## 4. Upgrade weapons at home

Progress from melee to a Fletcher bow, then more rarely to a compatible suppressed Guns of Marz pistol. Track successful outings per resident and require time using the bow before firearm eligibility. Failed or repeated completion gives no progress. Equip at home with finite ammo. Persist progression without offscreen scans.

Deliver bows first. Verify aiming, misses, ammunition consumption, and switching to melee when crowded or empty. Deliver pistols after the bow milestone. Verify suppressor fit, magazine compatibility and the equipped weapon's configured sound. Recognition must never fire a shot. Hold fire when the player is between the survivor and the zombie.

## 5. Melee damage against zombies

A survivor’s equipped melee weapon determines damage, reach, and recovery time against zombies. The weapon’s maximum damage selects its tier. These hit counts assume a full-health zombie on Normal toughness.

| Weapon maximum damage | Successful hits to kill |
| --- | --- |
| Below 0.8 | 3–4 |
| 0.8 to below 1.6 | 2–3 |
| 1.6 or higher | 1–2, with a 10% chance of a one-hit kill |

Each hit uses the zombie’s remaining health, including damage already dealt by a player. If the target moves out of reach, behind the attacker, or behind a barrier during the swing, the strike misses. Changing the held item cancels a pending strike. Empty hands, ranged weapons, and throwing weapons are ineligible for melee damage. Retaliation against a player retains the existing 0.34 damage input and 1.5-second recovery.

## 6. Responding to nearby zombies

Every 0.55 game-speed-adjusted seconds, a loaded survivor without a player aggressor checks up to 49 same-floor squares (7 × 7), inspecting up to six moving occupants per square. A visible zombie less than four tiles away counts if it is closing, targeting the survivor, or within 1.5 tiles. To estimate which threat will arrive first, the survivor treats runners and sprinters as moving 2.5 times as fast as shamblers.

Each counted zombie adds one point of pressure. Health below 1.2, endurance below 0.35, or fatigue above 0.7 adds two points total. Having at most one usable adjacent escape square adds another two. The survivor checks the eight neighboring squares for reachable, open floor and clearance from approaching zombies.

| Situation | Survivor behavior |
| --- | --- |
| No counted zombies | Continues its routine, including ordinary wandering, rest, and player recognition. |
| 1–2 points | Steps toward the priority zombie and swings when it is in reach. Approaches from separated directions trigger kiting instead. |
| 3–5 points, or flanked at lower pressure | Kites by stepping toward the clearest exit when flanked, recovering from a swing, or out of reach. Otherwise holds position and can swing. |
| 6–8 points | Tries to split the group by stepping sideways or away. It favors lateral movement among safe sideways and backward steps. |
| 9 or more points | Withdraws one step toward the clearest exit, breaking ties in favor of moving away from the priority zombie. |

Each escape decision selects one neighboring square. If no suitable sideways or backward step exists for splitting, the survivor uses the clearest exit. If there is no usable exit at all, a survivor trying to make space holds position and may defend itself against a target already in reach.
