| Command | Last Run | Recommended Timeout |
| --- | --- | --- |
| `bash build.sh` | 5.4 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/StartingLoadout.java tests/StartingLoadoutTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.StartingLoadoutTest` (temporary classes directory) | 1 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/MeleeProfile.java tests/MeleeProfileTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.MeleeProfileTest` (temporary classes directory) | 1 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/ThreatAssessment.java tests/ThreatAssessmentTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.ThreatAssessmentTest` (temporary classes directory) | <1 s | 30 s |
| Disposable Build 42.22.2 debug scenario with WildAudit and TerrainTrial (including JVM startup) | 83 s | 166 s |
| Disposable Build 42.22.2 debug scenario with WildAudit and ResidentMealProbe, save and fresh-JVM Continue | 282 s | 564 s |

The melee test simulates 100,000 normal-health zombies per tier with a fixed seed. It also checks that weapons in the same tier can have different reach and recovery times.

## Optional in-game melee and threat probes

Use a disposable debug profile with ZombieBuddy and CJS Wild Survivors enabled. The scenario moves and injures its test player. Load `tests/WildProbe.lua` as client Lua in that profile.

For the native checks, compile `tests/MeleeGameProbe.java` and `tests/ThreatGameProbe.java` together against the matching game, ZombieBuddy, and CJS Wild Survivors JARs. Package the resulting classes in a separate test mod at `WildAudit/42.22/media/java/WildAudit.jar`. In that mod’s `42.22/mod.info`, set `id=WildAudit`, `name=Wild Audit`, `require=\cjsWildSurvivors`, `javaPkgName=com.cjstorrs.wildaudit`, and `javaJarFile=media/java/WildAudit.jar`. Enable WildAudit only in the disposable profile and keep its classes and the scenario out of the release package.

Launch the debug scenario and check the log for both `WILDPROBE equip, miss, cover, mixed health PASS` and `WILDPROBE PASS`. The first marker confirms both native checks ran. The threat probe uses an open street to check idle and approaching groups, sprinter priority, injury, fatigue, closing on a frontal group when ready, giving ground during recovery, and delaying a finishing blow until a flank clears. It also checks that a trapped resident can strike, cancel that strike when an exit opens, and reject a second stride that would enter grab range. The encounter scenario can still complete without the test JAR.

## Optional four-shambler street trial

Compile `tests/KitingTrial.java` into the separate WildAudit test JAR described above. Load `tests/KitingTrial.lua` as the only debug scenario in the disposable profile. The unarmed stationary control must first take damage from genuine zombie attacks. The trial then places a hammer-equipped survivor on an open paved street against four pursuing shamblers on Normal toughness.

Each of the five encounters ends when all four zombies die, the survivor dies, or 2,400 ticks elapse. The log records hits, kills, survivor health, shoves, retreat distance, and peak pursuer count under `KITETRIAL result`. A win requires the survivor to live, kill all four with 8–12 hits, and have all four pursuing together after tick 10. The scenario prints `WILDPROBE PASS` if it records at least three wins, at least one observed shove, and more than one tile of total backpedaling across the five encounters.

On Build 42.22.2 the stationary resident took a bite after 255 ticks. All five armed residents survived on the test street. They landed 10, 9, 9, 9, and 8 hits respectively, and used 3–7 shoves each. Two ended wounded at 1.44 and 1.72 of 2 HP. These trials cover a frontal group on an open street.

## Resident persistence probe (issue #2)

Use a fresh disposable debug profile for both launches. The first launch creates the residents and saves the world. The second starts a fresh JVM and continues that save with an item definition missing.

1. Set up the WildAudit test mod described above. Compile `tests/ResidentGameProbe.java` against the same three JARs and include all its generated classes in `WildAudit.jar`. Install `tests/ResidentProbe.lua` as client Lua in the disposable profile’s copy of CJS Wild Survivors. Use this as the only debug scenario. Copy `tests/ResidentProbeItem.txt` into `WildAudit/42.22/media/scripts/`.
2. Start the debug profile. Wait for `RESIDENTPROBE SAVE PASS` in the log, then close the game. This phase checks two unload and return cycles, stable inventory IDs and clothing appearance, death, and recovery from an equipment write failure.
3. Remove `ResidentProbeItem.txt` from the test mod’s scripts. Copy the profile’s `mods/default.txt` over `Saves/Sandbox/<debug-save>/mods.txt` in that profile. The probe writes the save name to `Lua/resident-continue.txt`. Keep that file so the scenario selects Continue on the next launch.
4. Relaunch the same debug profile in a fresh JVM. `RESIDENTPROBE CONTINUE PASS` confirms the surviving resident retains the saved equipment and ammo, the dead resident’s home stays vacant, and damaged records and inventory with a missing nested item are preserved.

Both launch phases passed in the isolated debug profile.

## Optional break-contact trial

Compile `tests/EscapeTrial.java` into the separate WildAudit test JAR. Load `tests/EscapeTrial.lua` as the only debug scenario in a disposable profile. The trial finds an exterior corner, starts a hammer-equipped resident against four shamblers, then adds six more at tick 10. It assigns a nearby actual building as the resident’s home.

Look for `ESCAPETRIAL recovered` followed by `WILDPROBE PASS`. The recovery line records the first withdrawal tick, the first blocked sightline, distance from the start, and peak movement per tick. The trial checks survival, movement around the corner without crossing a blocked edge or entering the assigned home, and recovery with no nearby zombie still targeting the resident. It times out after 1,600 ticks.

## Optional terrain crossing trial

Compile `tests/TerrainTrial.java` into WildAudit as described above. Load `tests/TerrainTrial.lua` as the only scenario in the disposable debug profile. It finds existing map fences and windows, opens or clears glass on the test windows, and creates a pursuing shambler for each encounter. The zombie chooses and performs its own traversal.

The trial checks that a hammer-equipped resident clears the landing and hits the fallen zombie after a low fence, open window, and cleared window. Separate checks cancel an impact for a lunge, a crowded landing, and a second nearby lunging zombie. A closed window, intact shards, and a solid wall block the corresponding actions. Closing a window during the vault cancels the chosen route. A resident already breaking contact continues to flee. Look for three `TERRAIN ground strike` lines and `WILDPROBE PASS`.

## Resident supply run and route-search trials

In a disposable B42.22.2 profile with ZombieBuddy 2.3.4, compile `tests/ResidentGameProbe.java` and `tests/SupplyRunGameProbe.java` into the WildAudit JAR described above. Run `tests/SupplyRunProbe.lua` as the only debug scenario. It unlocks fixture entrances, marks both buildings visited and checks cupboard facing, one delivery, player observation, a moved cupboard, combat interruption and unload while rummaging. It also puts the player to sleep on the target building’s floor and checks that the building stays protected after departure.

After `SUPPLYPROBE SAVE PASS`, close the game and copy the disposable profile’s `mods/default.txt` over its `Saves/Sandbox/<debug-save>/mods.txt`. The scenario writes the save name to `Lua/supply-continue.txt`. Relaunch the same profile in a fresh JVM. `SUPPLYPROBE CONTINUE PASS` verifies that the sleeping building remains protected and that the resident returns idle with exactly one completed outing.

For timing, run `tests/SupplyRouteStress.lua` as the only scenario in a separate disposable profile with the same test JAR. In a dense Muldraugh neighborhood it marks container sprites as moved so both residents keep searching. The scenario warms up at normal speed, samples at normal speed and speed 3, and prints `SUPPLYPROBE STRESS PASS`. The measurements below cover individual planner calls on a shared host.

| Game speed | Calls per resident | Elapsed p95 / p99 / max (ms) | Thread CPU p95 / p99 / max (ms) |
| --- | --- | --- | --- |
| Normal | 100 / 102 | 0.181 / 3.111 / 6.291 | 0.176 / 0.202 / 0.246 |
| 3 | 100 / 104 | 0.179 / 0.572 / 0.916 | 0.159 / 0.204 / 0.272 |

Each decision examines up to 24 squares and checks a 150 µs deadline between squares. An individual native operation can exceed that budget.

## Resident meal and pantry probe

In the disposable WildAudit profile described above, compile `tests/ResidentMealGameProbe.java` together with `tests/SupplyRunGameProbe.java` and `tests/ResidentGameProbe.java`. Load `tests/ResidentMealProbe.lua` as the only debug scenario, using the same separate cache and JVM home for both launches.

1. Start a fresh world. The probe compares two reachable cupboards with ample stock, low food and low drink. The probe positions an observer at home on the first two returns and checks the visible eating and drinking clips and the one-serving debit.
2. On the third outing the probe saves during the meal, then introduces a zombie and checks that interruption leaves the delivery and both balances intact. Wait for `MEALPROBE SAVE PASS` and close the game.
3. Copy the disposable profile’s `mods/default.txt` to its `Saves/Sandbox/<save>/mods.txt`. The scenario writes the save name to `Lua/meal-continue.txt`. Relaunch that profile in a fresh JVM. `MEALPROBE CONTINUE PASS` confirms the resident resumed idle with the recorded pre-debit balances.
