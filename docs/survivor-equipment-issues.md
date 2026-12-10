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
| No counted zombies and no active withdrawal | Continues its routine, including ordinary wandering, rest, and player recognition. |
| 1–2 points | Closes on the priority zombie when ready, swings in reach, and gives ground during recovery. |
| 3–5 points, or flanked at lower pressure | Backpedals while flanked or recovering. Once ready and clear of the flank, closes on the lead zombie or swings if already in reach. |
| 6–8 points | Tries to split the group by stepping sideways or away. It favors lateral movement among safe sideways and backward steps. |
| 9 or more points | Breaks contact and sprints for an escape route. Withdrawal continues after pressure drops, as described in section 9. |

Kiting and splitting select one neighboring square per decision. If no suitable sideways or backward step exists for splitting, the survivor uses the clearest exit. If there is no usable exit at all, a survivor trying to make space holds position and may defend itself against a target already in reach.

## 7. Kiting and shoving

When backpedaling during a fight, the survivor keeps facing the lead zombie. A flanking threat can interrupt an opportunity to finish a wounded zombie. Once the flank clears, the survivor can reengage. If retreat stalls with a target in reach, the survivor can stand and defend itself.

With at least two threats closer than 1.3 tiles, the survivor can shove the lead zombie if it is standing, in melee reach, and within 1.2 tiles. A shove staggers it without dealing weapon damage. The survivor waits at least three game-speed-adjusted seconds between shoves and at least 0.4 seconds after a shove before starting a melee swing.

Switching attack targets lets other zombies continue their pursuit. A survivor tracks up to nine pursuers and can alert up to two nearby untargeted zombies per threat assessment. It releases remembered zombies when they die, lose their square, change target or floor, or move beyond the tracking radius (eight tiles in ordinary combat, 24 during withdrawal). Removing the survivor releases its remaining pursuers.

A pursuing zombie can land a bite through its animation event, or after two consecutive combat decisions in bite range while attacking and facing the resident. Both paths use the same per-zombie recovery period. A staggered or toothless zombie cannot land the sustained-contact bite.

## 8. Crossing fences and windows

A resident trying to split a group, recover between swings, or escape a flank can vault an adjacent low fence or climb through an open window, a smashed window with the glass removed, or a climbable empty frame. The crossing must lead away from the pursuing zombie. Both the landing and the tile beyond it need clear, solid footing. If the window closes or the landing becomes blocked before the resident crosses the edge, the resident abandons the attempt. Breaking contact takes priority over a crossing.

After crossing, the resident moves one tile beyond the landing and briefly waits for the pursuer. If the zombie follows and falls on the landing, the resident can take one ground swing with its equipped melee weapon. A lunge, an obstructed landing, or another zombie closing in can cancel the swing before impact. The zombie uses its own movement, so a crossing does not guarantee a fall or a hit.

## 9. Breaking contact

At nine or more pressure points, a resident turns to run. Each decision considers up to eight directions and up to two consecutive tiles in one direction. The resident favors distance from the lead threat and clearance from nearby zombies. Within six tiles of the lead threat, it can check up to three routes for cover that blocks the zombie’s view. It avoids vehicle-occupied steps, disfavors running toward its nearby home, and skips routes that would enter its home building from outside.

A resident already within grabbing distance can take a step that opens space without moving toward a zombie within reach. Taking an escape route cancels a pending swing. A trapped resident may strike a reachable threat, then resume flight when a route opens. While fleeing, the resident checks sight for up to two remembered pursuers per decision. Two consecutive blocked checks release that pursuer. The resident stands still to recover once there are no counted threats or remembered pursuers. Ten consecutive clear decisions (about 5.5 game-speed-adjusted seconds) end withdrawal. Renewed pursuit resets that countdown.

## 10. Resident supply runs

A calm, loaded resident can leave through their home entrance, walk to a nearby building on the ground floor and face a fixed kitchen counter, overhead cupboard or medicine cabinet to rummage. An ordinary house or shop you have already visited remains eligible. Residents skip buildings you currently occupy, claimed safehouses, the building containing your bed and the last building where you slept indoors. Sleeping on the floor counts. That last building stays protected after you leave and across Continue. You can follow a resident inside after they enter and watch them rummage.

Residents identify cupboards by their sprite properties and skip moved furniture and player-built storage. The action is simulated and leaves world loot untouched. Only unpacking back at home adds one to the resident’s saved outing count. A threat interrupts the trip and discards the pickup. After withdrawal and quiet recovery the resident can return empty. Unloading or using Continue during a trip also discards the unfinished outing.

## 13. Securing the home after a supply run

On a successful return, the resident gets one opportunity to secure the ground-floor entrance room of their established home. Safehouses, the building containing the player’s bed, and player-defined rooms or buildings are excluded. The resident closes an open, usable single exterior door if the player is clear of it, leaving the exit unlocked and unbarricaded.

The resident looks for one exterior window in the entrance room, checking one direction per decision and up to four tiles in each of the four directions. At the window, they can draw an existing open curtain. A completed outing has a 25% chance to supply one plank for an eligible closed window. The resident adds it to the inside without consuming world loot. Existing barricades, sheet ropes, moved windows or curtains, and a window someone is climbing through all prevent work there. The resident rechecks the route to the exit before modifying the window.

The job expires on its 24th decision or ends earlier if combat interrupts or the resident unloads. Each completed outing is recorded once, so Continue cannot replay it. The door, curtain, and plank are native world objects. Zombies can damage the plank.
