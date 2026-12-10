package com.cjstorrs.wildsurvivors;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

public final class StartingLoadoutTest {
    public static void main(String[] args) {
        var civilian = Set.of("Generic01", "Generic02", "Grunge", "Student", "Tourist", "Retiree");
        var work = Set.of("Farmer", "Trucker", "Camper", "GigaMart_Employee");
        var emergency = Set.of("Police", "Fireman", "AmbulanceDriver");
        var weapons = Set.of("Base.Hammer", "Base.Wrench", "Base.RollingPin", "Base.Nightstick");
        var seen = new HashMap<String, Set<String>>();
        var random = new Random(1943);
        int[] count = new int[3];
        for (int i = 0; i < 100_000; i++) {
            String outfit = StartingLoadout.outfit(random::nextInt);
            String weapon = StartingLoadout.weapon(random::nextInt);
            if (civilian.contains(outfit)) count[0]++;
            else if (work.contains(outfit)) count[1]++;
            else if (emergency.contains(outfit)) count[2]++;
            else throw new AssertionError(outfit);
            seen.computeIfAbsent(outfit, key -> new HashSet<>()).add(weapon);
        }
        if (seen.size() != civilian.size() + work.size() + emergency.size()
                || seen.values().stream().anyMatch(options -> !options.equals(weapons))) {
            throw new AssertionError("missing outfit/weapon combinations");
        }
        int[] expected = {60_000, 30_000, 10_000};
        for (int i = 0; i < count.length; i++) {
            if (Math.abs(count[i] - expected[i]) > 600) throw new AssertionError(count[i]);
        }
        System.out.printf("civilian %d, work %d, emergency %d%n", count[0], count[1], count[2]);
    }
}
