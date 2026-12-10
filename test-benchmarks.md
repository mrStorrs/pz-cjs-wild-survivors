| Command | Last Run | Recommended Timeout |
| --- | --- | --- |
| `bash build.sh` | 4 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/StartingLoadout.java tests/StartingLoadoutTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.StartingLoadoutTest` (temporary classes directory) | 1 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/MeleeProfile.java tests/MeleeProfileTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.MeleeProfileTest` (temporary classes directory) | 1 s | 30 s |
| `javac -d "$classes" src/main/java/com/cjstorrs/wildsurvivors/ThreatAssessment.java tests/ThreatAssessmentTest.java && java -cp "$classes" com.cjstorrs.wildsurvivors.ThreatAssessmentTest` (temporary classes directory) | <1 s | 30 s |

The melee test simulates 100,000 normal-health zombies per tier with a fixed seed. It also checks that weapons in the same tier can have different reach and recovery times.

## Optional in-game melee and threat probes

Use a disposable debug profile with ZombieBuddy and CJS Wild Survivors enabled. The scenario moves and injures its test player. Load `tests/WildProbe.lua` as client Lua in that profile.

For the native checks, compile `tests/MeleeGameProbe.java` and `tests/ThreatGameProbe.java` together against the matching game, ZombieBuddy, and CJS Wild Survivors JARs. Package the resulting classes in a separate test mod at `WildAudit/42.22/media/java/WildAudit.jar`. In that mod’s `42.22/mod.info`, set `id=WildAudit`, `name=Wild Audit`, `require=\cjsWildSurvivors`, `javaPkgName=com.cjstorrs.wildaudit`, and `javaJarFile=media/java/WildAudit.jar`. Enable WildAudit only in the disposable profile and keep its classes and the scenario out of the release package.

Launch the debug scenario and check the log for both `WILDPROBE equip, miss, cover, mixed health PASS` and `WILDPROBE PASS`. The first marker confirms both native checks ran. The threat probe uses an open street to check idle and approaching groups, sprinter priority, injury, fatigue, and the retreat step against a frontal group. The encounter scenario can still complete without the test JAR.
