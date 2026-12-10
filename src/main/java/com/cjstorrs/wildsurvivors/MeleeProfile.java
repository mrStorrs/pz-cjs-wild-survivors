package com.cjstorrs.wildsurvivors;

record MeleeProfile(int tier, float reachSquared, float recovery) {
    static int tierForDamage(float maxDamage) {
        return maxDamage < 0.8f ? 1 : maxDamage < 1.6f ? 2 : 3;
    }

    static MeleeProfile fromStats(float maxDamage, float reach, float swingTime, float speed) {
        // A normal three-unit hammer swing keeps the original 1.5-second recovery.
        float recovery = Math.max(0.3f, 0.5f * swingTime / Math.max(0.1f, speed));
        return new MeleeProfile(tierForDamage(maxDamage), reach * reach, recovery);
    }

    float damage(float roll) {
        return switch (tier) {
            case 1 -> 0.53f + 0.20f * roll;
            case 2 -> 0.71f + 0.34f * roll;
            default -> roll >= 0.9f ? 2.11f : 1.06f + 0.45f * roll;
        };
    }
}
