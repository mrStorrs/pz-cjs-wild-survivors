package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.characters.*;
import zombie.inventory.types.HandWeapon;

@Exposer.LuaClass
public final class MeleeGameProbe {
    private static Field field(String name) throws Exception {
        var result = WildSurvivor.class.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Method method(String name, Class<?>... args) throws Exception {
        var result = WildSurvivor.class.getDeclaredMethod(name, args);
        result.setAccessible(true);
        return result;
    }

    private static void check(boolean passed, String error) {
        if (!passed) throw new AssertionError(error);
    }

    public static IsoZombie spawnNormal(WildSurvivor npc) {
        var manager = zombie.VirtualZombieManager.instance;
        manager.choices.clear();
        manager.choices.add(npc.getCurrentSquare());
        return manager.createRealZombieAlways(zombie.iso.IsoDirections.N, false);
    }

    public static boolean verify(WildSurvivor npc, IsoZombie zombie, IsoPlayer player) throws Exception {
        if (!ThreatGameProbe.verify(npc, player)) return false;
        var original = npc.getPrimaryHandItem();
        var hammer = (HandWeapon) npc.getInventory().AddItem("Base.Hammer");
        var wrench = (HandWeapon) npc.getInventory().AddItem("Base.Wrench");
        var pending = field("pendingStrike");
        var profile = field("melee");
        var land = method("landStrike");
        var inRange = method("canStrike", IsoGameCharacter.class);
        npc.setPrimaryHandItem(hammer);
        Object hammerProfile = profile.get(npc);
        npc.setPrimaryHandItem(wrench);
        check(!hammerProfile.equals(profile.get(npc)), "swap retained hammer timing");
        npc.setPrimaryHandItem(null);
        check(profile.get(npc) == null, "empty hand has damage");
        npc.setPrimaryHandItem(npc.getInventory().AddItem("Base.Pistol"));
        check(profile.get(npc) == null, "firearm entered melee path");
        npc.setPrimaryHandItem(hammer);

        zombie.setPosition(npc.getX() + 0.1f, npc.getY(), npc.getZ());
        zombie.setCurrentSquareFromPosition();
        check((boolean) inRange.invoke(npc, zombie), "adjacent target unavailable");
        float fresh = zombie.getHealth();
        check(fresh >= 1.5f && fresh <= 2.1f, "unexpected normal zombie health: " + fresh);
        pending.set(npc, zombie);
        zombie.setPosition(npc.getX() + 4, npc.getY(), npc.getZ());
        zombie.setCurrentSquareFromPosition();
        land.invoke(npc);
        check(zombie.getHealth() == fresh && pending.get(npc) == null, "moved target took damage");

        float x = npc.getX(), y = npc.getY();
        npc.setForwardDirection(1f, 0f);
        zombie.setPosition(x - 0.1f, y);
        zombie.setCurrentSquareFromPosition();
        pending.set(npc, zombie);
        land.invoke(npc);
        check(zombie.getHealth() == fresh, "target behind the swing took damage");
        boolean wallTested = false;
        for (int dx = -20; dx <= 20 && !wallTested; dx++) {
            for (int dy = -20; dy <= 20 && !wallTested; dy++) {
                var square = npc.getCell().getGridSquare((int)x + dx, (int)y + dy, npc.getZi());
                if (square == null) continue;
                var east = npc.getCell().getGridSquare(square.getX() + 1, square.getY(), square.getZ());
                if (east == null || !square.testCollideAdjacent(npc, 1, 0, 0)) continue;
                npc.setPosition(square.getX() + .9f, square.getY() + .5f);
                npc.setCurrentSquareFromPosition();
                zombie.setPosition(east.getX() + .1f, east.getY() + .5f);
                zombie.setCurrentSquareFromPosition();
                pending.set(npc, zombie);
                land.invoke(npc);
                check(zombie.getHealth() == fresh, "blocked target took damage");
                wallTested = true;
            }
        }
        check(wallTested, "test area lacks a blocked edge");
        npc.setPosition(x, y);
        npc.setCurrentSquareFromPosition();
        zombie.setPosition(x + .1f, y);
        zombie.setCurrentSquareFromPosition();
        zombie.hitConsequences(hammer, player, false, .05f, false);
        float afterPlayer = zombie.getHealth();
        check(afterPlayer < fresh && afterPlayer > 1.05f, "player hit did not wound target");
        pending.set(npc, zombie);
        land.invoke(npc);
        float afterNpc = zombie.getHealth();
        check(pending.get(npc) == null && afterPlayer - afterNpc >= .709f && afterPlayer - afterNpc <= 1.051f,
                "NPC roll did not use remaining health exactly once");
        zombie.hitConsequences(hammer, player, false, .05f, false);
        check(zombie.getHealth() < afterNpc, "player hit did not retain survivor damage");
        pending.set(npc, zombie);
        npc.setPrimaryHandItem(wrench);
        check(pending.get(npc) == null, "weapon change kept pending strike");
        float actorHealth = npc.getHealth();
        npc.setInvulnerable(true);
        npc.receiveBite(zombie);
        check(npc.getHealth() == actorHealth, "invulnerable resident took a bite");
        npc.setInvulnerable(false);
        zombie.setNoTeeth(true);
        npc.receiveBite(zombie);
        check(npc.getHealth() == actorHealth, "toothless bite caused damage");
        zombie.setNoTeeth(false);
        npc.receiveBite(zombie);
        float afterBite = npc.getHealth();
        npc.receiveBite(zombie);
        check(afterBite < actorHealth && npc.getHealth() == afterBite, "duplicate bite event applied damage twice");
        npc.setHealth(actorHealth);
        npc.setPrimaryHandItem(original);
        return true;
    }
}
