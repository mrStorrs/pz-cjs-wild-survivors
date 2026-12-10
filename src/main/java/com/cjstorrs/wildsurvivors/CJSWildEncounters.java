package com.cjstorrs.wildsurvivors;

import me.zed_0xff.zombie_buddy.Exposer;
import zombie.characters.IsoPlayer;
import zombie.core.random.Rand;
import zombie.iso.IsoGridSquare;

@Exposer.LuaClass
public final class CJSWildEncounters {
    private static final WildSurvivor[] survivors = new WildSurvivor[2];

    private CJSWildEncounters() {}

    public static void reset() {
        java.util.Arrays.fill(survivors, null);
    }

    public static void check(IsoPlayer player) {
        if (player == null || player.isDead() || player.isAsleep() || player.getZi() != 0) return;
        for (int i = 0; i < survivors.length; i++) {
            WildSurvivor existing = survivors[i];
            if (existing != null && existing.present) continue;
            survivors[i] = null;
            if (!Rand.NextBool(4)) return;
            for (int n = 0; n < 8; n++) {
                int dx = Rand.Next(-36, 37);
                int dy = Rand.Next(-36, 37);
                int distance = dx * dx + dy * dy;
                if (distance < 20 * 20 || distance > 36 * 36) continue;
                IsoGridSquare square = player.getCell().getGridSquare(player.getXi() + dx, player.getYi() + dy, 0);
                if (square != null && square.isOutside() && square.isSolidFloor() && square.isFree(true)
                        && square.getMovingObjects().isEmpty() && !square.isCanSee(player.getPlayerNum())) {
                    survivors[i] = new WildSurvivor(square);
                    return;
                }
            }
            return;
        }
    }
}
