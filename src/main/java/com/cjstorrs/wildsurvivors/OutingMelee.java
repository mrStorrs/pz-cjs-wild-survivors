package com.cjstorrs.wildsurvivors;

import zombie.inventory.InventoryItemFactory;
import zombie.inventory.types.HandWeapon;
import zombie.inventory.types.WeaponType;

final class OutingMelee {
    private OutingMelee() {}

    static void onCompleted(WildSurvivor actor, double hours) {
        var home = actor.home;
        if (!(home.rawget("completedOutings") instanceof Double completed) || completed < 1) return;
        if (home.rawget("meleeOuting") instanceof Double last && completed <= last) return;
        home.rawset("meleeOuting", completed);
        int held = actor.equippedMeleeTier();
        if (held == 0) return;
        int current = Math.max(actor.earnedMeleeTier, held);
        if (!(home.rawget("meleeEnrolledAt") instanceof Double enrolled)) return;
        String type = nextType(current, completed, hours - enrolled);
        if (type == null) return;
        if (!(InventoryItemFactory.CreateItem(type) instanceof HandWeapon next) || !next.isMelee()
                || next.isRanged() || WeaponType.getWeaponType(next) == WeaponType.THROWING
                || MeleeProfile.tierForDamage(next.getMaxDamage()) != current + 1) return;
        var previous = actor.getPrimaryHandItem();
        actor.getInventory().AddItem(next);
        if (actor.getSecondaryHandItem() == previous) actor.setSecondaryHandItem(null);
        actor.setPrimaryHandItem(next);
        actor.earnedMeleeTier = current + 1;
    }

    static String nextType(int tier, double completed, double hoursEnrolled) {
        if (tier == 1 && completed >= 3) return "Base.LeadPipe";
        if (tier == 2 && completed >= 12 && hoursEnrolled >= 48) return "Base.Machete";
        return null;
    }
}
