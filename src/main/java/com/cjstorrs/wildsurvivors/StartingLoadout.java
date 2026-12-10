package com.cjstorrs.wildsurvivors;

import java.util.function.IntUnaryOperator;

final class StartingLoadout {
    private static final String[] CIVILIAN = {"Generic01", "Generic02", "Grunge", "Student", "Tourist", "Retiree"};
    private static final String[] WORK = {"Farmer", "Trucker", "Camper", "GigaMart_Employee"};
    private static final String[] EMERGENCY = {"Police", "Fireman", "AmbulanceDriver"};
    private static final String[] WEAPONS = {"Base.Hammer", "Base.Wrench", "Base.RollingPin", "Base.Nightstick"};

    private StartingLoadout() {}

    static String outfit(IntUnaryOperator roll) {
        int category = roll.applyAsInt(100);
        String[] options = CIVILIAN;
        if (category >= 90) options = EMERGENCY;
        else if (category >= 60) options = WORK;
        return options[roll.applyAsInt(options.length)];
    }

    static String weapon(IntUnaryOperator roll) {
        return WEAPONS[roll.applyAsInt(WEAPONS.length)];
    }
}
