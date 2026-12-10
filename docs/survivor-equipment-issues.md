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

New encounters take place outdoors near buildings. Each 32 × 32 tile sector can have one resident, assigned to a building in that sector. When you come within 36 tiles of their original outdoor encounter spot, the resident can return there or on an adjacent square. During play, the ten-minute encounter check waits for an open outdoor square out of sight. A resident still asleep returns to their saved furniture when the bedside is available. Continue can restore nearby residents in view. Up to two residents can be active at once.

Leaving the area and using Continue preserve a resident’s health, appearance, clothing colors, inventory, held and attached equipment, weapon parts, and ammunition. Unloaded residents run no AI. A dead resident’s home stays vacant. Section 14 describes how a resident keeps their melee backup when an optional ranged kit is unavailable. If a required item mod is missing or a record is unreadable, that resident stays absent and the save retains the record. Restore the missing mod and reload the world to retry.

## 3. Change clothing after simulated supply runs

After a resident finishes unpacking a successful supply run at home, they have a 25% chance to replace one worn garment. Each outing counts once, even if the roll fails. Interrupted runs give no roll. A successful change starts a 72-in-game-hour cooldown that carries through Continue.

The resident tries ordinary trousers first, then shoes, then socks. A garment already in the preferred style and in full condition is skipped. For example, below 10 °C the resident prefers padded trousers, and in precipitation they prefer wellies if they reach the footwear slot. Uniform pieces such as firefighter trousers and army boots stay equipped. Replacements keep the original tint when the new garment supports it. The resident exchanges the item in their own inventory without taking world loot.

## 4. Earn melee weapon tiers at home

With supply-run completion enabled, each resident can earn one melee upgrade per successful return home. The starting tier comes from the held melee weapon’s maximum damage (see section 5). A tier 1 resident can equip a lead pipe from the third completed outing onward. A tier 2 resident can equip a machete from the twelfth completed outing onward, once 48 in-game hours have elapsed since enrollment. Existing residents enroll when first restored with an eligible melee weapon.

The find is simulated without taking world loot, and the resident keeps the previous weapon in inventory. Unloaded residents earn no outing credit. Interrupted outings and duplicate completions give no upgrade. Tier 3 is the cap. Continue restores the saved weapon and earned tier together. If an equipment write fails, the previous snapshot remains usable and a later successful return can earn the upgrade again.

Residents who earn tier 3 can find ranged equipment on later outings (section 14).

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

## 11. Food and drink at home

Each resident keeps up to three food servings and three drink servings at home. Existing residents start with zero of each unless they already have supplies recorded. When either stock falls to one serving or less, the resident favors a nearby kitchen on the next supply run. If the search finds another usable cupboard first, the resident keeps it as a fallback.

Unpacking replenishes whichever stock is lower. When both are equal, the outing count breaks the tie. A kitchen cupboard supplies two servings and another eligible cupboard supplies one, up to the storage limit. These supplies are recorded with the resident and leave world containers and player inventory untouched.

After unpacking, the resident looks for a free adjacent tile in the same room to eat an apple or drink from a bottle. If there is no suitable tile, the supplies stay at home. Finishing the animation spends one serving. A threat, unloading the area or using Continue during the meal preserves the delivery and the unspent serving.

## 12. Sleeping at home

Each home has a regular bedtime between 20:30 and 23:30 and a morning wake time between 06:30 and 09:30. Each completed outing since the last full night brings bedtime forward by half an hour, up to one hour. High fatigue can also bring bedtime forward by an hour. Residents finish their current outing and meal before turning in. Pursuit delays the trip home.

The resident closes the entrance and looks for a reachable ground-floor bed or couch in their own home. If the route or furniture is unavailable, they retry later. The same player housing protections apply as for home security. Sleep persists across unloading and Continue. When the resident returns after their scheduled wake time, they resume daytime activity.

An approaching threat or a zombie pounding a bedroom window or its barricade can wake the resident early. A quiet zombie outside a closed window leaves them asleep. If the bedside is occupied, the resident waits for a clear square before standing.

## 13. Securing the home after a supply run

On a successful return, the resident gets one opportunity to secure the ground-floor entrance room of their established home. Safehouses, the player’s last indoor sleeping building or bed building, and player-defined rooms or buildings are excluded. The resident closes an open, usable single exterior door if the player is clear of it, leaving the exit unlocked and unbarricaded.

The resident looks for one exterior window in the entrance room, checking one direction per decision and up to four tiles in each of the four directions. After their meal, the resident resumes security work. At the window, they can draw an existing open curtain. A completed outing has a 25% chance to supply one plank for an eligible closed window. The resident adds it to the inside without consuming world loot. Existing barricades, sheet ropes, moved windows or curtains, and a window someone is climbing through all prevent work there. The resident rechecks the route to the exit before modifying the window.

The job expires on its 24th decision or ends earlier if combat interrupts or the resident unloads. Each completed outing is recorded once, so Continue cannot replay it. The door, curtain, and plank are native world objects. Zombies can damage the plank.

## 14. Ranged equipment after supply runs

With Fletcher enabled, a resident who earned tier 3 and is holding a tier 3 melee weapon has a one-in-four chance to find a Simple Bow and eight wooden arrows on each successful return from outing 18 onward. The resident keeps the melee weapon. With Guns of Marz enabled, a bow owner has a one-in-twelve chance per successful return to find a suppressed M92FS from outing 30 onward, after owning the bow for 72 in-game hours and releasing at least two arrows. The pistol arrives with six rounds loaded and six in a spare magazine.

Residents can engage approaching zombies up to eight tiles away. A resident holds fire if you cross the line to its target. A released shot consumes ammunition even on a miss and makes a world sound. A close rush can interrupt drawing, aiming or reloading and bring the resident’s melee weapon back into use. An interrupted reload preserves its spare rounds.

Continue restores the resident’s equipment and remaining ammunition. If optional ranged items are unavailable, the resident can return with their melee backup and keep making progress. Re-enable the missing item mods and reload to recover the saved ranged items.
