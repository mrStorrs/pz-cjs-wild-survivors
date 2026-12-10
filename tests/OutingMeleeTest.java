package com.cjstorrs.wildsurvivors;

import java.util.Objects;

public final class OutingMeleeTest {
    private static void expect(String type, int tier, int completed, double hours) {
        if (!Objects.equals(type, OutingMelee.nextType(tier, completed, hours)))
            throw new AssertionError("tier=" + tier + " outings=" + completed + " hours=" + hours);
    }

    public static void main(String[] args) {
        expect(null, 1, 2, 200);
        expect("Base.LeadPipe", 1, 3, 0);
        expect("Base.LeadPipe", 1, 12, 48);
        expect(null, 2, 3, 48);
        expect(null, 2, 11, 200);
        expect(null, 2, 12, 47.999);
        expect("Base.Machete", 2, 12, 48);
        expect(null, 3, 100, 200);
    }
}
