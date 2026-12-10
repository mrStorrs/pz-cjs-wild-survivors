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

Associate a resident with their home. Preserve their appearance, clothing colors, weapons, attachments, ammo, and death across unloading and Continue. Loading twice must preserve the same inventory. Unloaded residents have no active AI.

## 3. Change clothing after simulated supply runs

At home after a successful outing, try a 25% chance to replace one useful clothing item, capped at one change per three in-game days. Respect clothing slots, weather, and recognizable outfits. Interrupted runs earn no roll. Never inspect or remove world loot. Record completion once.

## 4. Upgrade weapons at home

Progress from melee to a Fletcher bow, then more rarely to a compatible suppressed Guns of Marz pistol. Track successful outings per resident and require time using the bow before firearm eligibility. Failed or repeated completion gives no progress. Equip at home with finite ammo. Persist progression without offscreen scans.

Deliver bows first. Verify aiming, misses, ammunition consumption, and switching to melee when crowded or empty. Deliver pistols after the bow milestone. Verify suppressor fit, magazine compatibility and the equipped weapon's configured sound. Recognition must never fire a shot. Hold fire when the player is between the survivor and the zombie.

The current NPC melee attack passes a constant 0.34 damage. Validate the combat path for each weapon class before treating equipment changes as damage upgrades.
