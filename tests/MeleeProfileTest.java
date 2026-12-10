package com.cjstorrs.wildsurvivors;

import java.util.Random;

public final class MeleeProfileTest {
    public static void main(String[] args) {
        var improvised = MeleeProfile.fromStats(0.5f, 1.1f, 3, 1.2f);
        var hammer = MeleeProfile.fromStats(1f, 1.1f, 3, 1);
        var wrench = MeleeProfile.fromStats(1f, 1.1f, 4, 1);
        var bat = MeleeProfile.fromStats(1.1f, 1.25f, 3, 1);
        var axe = MeleeProfile.fromStats(2f, 1.2f, 3, 1);
        if (hammer.tier() != wrench.tier() || hammer.tier() != bat.tier()
                || hammer.recovery() >= wrench.recovery() || hammer.reachSquared() >= bat.reachSquared()) {
            throw new AssertionError("equal tiers lost distinct reach or recovery");
        }

        var random = new Random(7791);
        for (var profile : new MeleeProfile[]{improvised, hammer, axe}) {
            int min = 10, max = 0, oneHit = 0;
            for (int i = 0; i < 100_000; i++) {
                float health = 1.5f + random.nextFloat() * 0.6f;
                int hits = 0;
                while (health > 0) {
                    health -= profile.damage(random.nextFloat());
                    hits++;
                }
                min = Math.min(hits, min);
                max = Math.max(hits, max);
                if (hits == 1) oneHit++;
            }
            if (min != 4 - profile.tier() || max != 5 - profile.tier()) throw new AssertionError(profile);
            if (profile.tier() == 3 && (oneHit < 9000 || oneHit > 11000)) throw new AssertionError(oneHit);
            System.out.printf("tier %d: %d–%d hits, %d first-hit kills%n", profile.tier(), min, max, oneHit);
        }
    }
}
