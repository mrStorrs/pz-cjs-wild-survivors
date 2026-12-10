Findings reported — 2 items

- [high] [correctness] src/main/java/com/cjstorrs/wildsurvivors/WildSurvivor.java:22 — With audio enabled, the base constructor creates three FMOD emitters. Each registers in SoundManager's strong HashSet and retains the NPC. Base removal never unregisters them, so traveling through repeated encounters can retain every former survivor and its world references → unregister the inherited emitter at construction and use a dummy emitter for this silent NPC. Verify a spawn/despawn cycle with game audio enabled.
- [medium] [test-coverage] src/main/java/com/cjstorrs/wildsurvivors/WildSurvivor.java:53 — The isolated probe reported no survivor at frame 5. Its PASS branch prints movement, model state and health without asserting those outcomes, and it never attacks the NPC with a player → assert the exact entity is present and rendered, moves, damages a zombie, leaves an unprovoking player unharmed and retaliates after a normal player attack.

Performance gate open. The Java decision loop bounds each pass to two survivors, 49 squares and six occupants per square. The Lua hook runs every ten game minutes with at most eight spawn candidates. The audio retention above breaks the lifetime bound. No paired late-game measurements were available. Compare frame-time tails at normal and maximum speed with both slots populated, and check emitter counts after repeated despawns.

The 42.22 package includes the declared poster, Java JAR and common directory. The isolated B42.22.2 log confirms ZombieBuddy loaded the mod and exposed its Lua bridge. Lua syntax passed. During review, the author replaced the player-only equipment callback and added a renderlast override after the probe recorded a FishingHandler error and a repeated debug-render exception. Verify both fixes with the rebuilt JAR. The live link and load lists were pending.

End of handoff
