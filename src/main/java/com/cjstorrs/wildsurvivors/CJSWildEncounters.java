package com.cjstorrs.wildsurvivors;

import java.util.HashSet;
import me.zed_0xff.zombie_buddy.Exposer;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.characters.IsoPlayer;
import zombie.core.random.Rand;
import zombie.debug.DebugLog;
import zombie.iso.BuildingDef;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoWorld;
import zombie.world.moddata.GlobalModData;

@Exposer.LuaClass
public final class CJSWildEncounters {
    private static final WildSurvivor[] survivors = new WildSurvivor[2];
    private static final HashSet<String> unavailable = new HashSet<>();
    private static final int SECTOR = 32;

    private CJSWildEncounters() {}

    public static void reset() {
        java.util.Arrays.fill(survivors, null);
        unavailable.clear();
        PlayerSleepingHome.load(null);
    }

    public static void save() {
        for (var actor : survivors) {
            if (actor != null && actor.present) actor.remember();
        }
    }

    private static boolean active(KahluaTable home) {
        for (var actor : survivors) {
            if (actor != null && actor.present && actor.home == home) return true;
        }
        return false;
    }

    private static String key(int sectorX, int sectorY) {
        return sectorX + "," + sectorY;
    }

    private static boolean usable(IsoGridSquare square) {
        return square != null && square.isSolidFloor() && square.isFree(true) && square.getMovingObjects().isEmpty();
    }

    private static WildSurvivor restoreNearby(IsoPlayer player, KahluaTable homes, boolean loading) {
        int x = player.getXi(), y = player.getYi();
        // The home origin can be up to 16 tiles from its outdoor return square.
        for (int sx = Math.floorDiv(x - 52, SECTOR); sx <= Math.floorDiv(x + 52, SECTOR); sx++) {
            for (int sy = Math.floorDiv(y - 52, SECTOR); sy <= Math.floorDiv(y + 52, SECTOR); sy++) {
                String id = key(sx, sy);
                Object value = homes.rawget(id);
                if (value == null || unavailable.contains(id)) continue;
                try {
                    var actor = restoreHome(player, (KahluaTable)value, loading);
                    if (actor != null) return actor;
                } catch (RuntimeException failure) {
                    unavailable.add(id);
                    DebugLog.log("CJS Wild Survivors: preserving unreadable home " + id + ": " + failure);
                }
            }
        }
        return null;
    }

    private static WildSurvivor restoreHome(IsoPlayer player, KahluaTable home, boolean loading) {
        if (Boolean.TRUE.equals(home.rawget("dead")) || active(home)) return null;
        int rx = ((Double)home.rawget("returnX")).intValue();
        int ry = ((Double)home.rawget("returnY")).intValue();
        double dx = (double)rx - player.getXi(), dy = (double)ry - player.getYi();
        if (dx*dx + dy*dy > 36*36) return null;
        boolean female = (Boolean)home.rawget("female");
        if (ResidentSleep.pending(home, zombie.GameTime.getInstance().getWorldAgeHours())) {
            var sleeping = ResidentSleep.savedSpot(home, player);
            if (!usable(sleeping) || !loading && sleeping.isCanSee(player.getPlayerNum())) return null;
            return new WildSurvivor(sleeping, home, female, true);
        }
        for (int i = 0; i < RETURN_OFFSETS.length; i += 2) {
            var square = player.getCell().getGridSquare(rx + RETURN_OFFSETS[i], ry + RETURN_OFFSETS[i+1], 0);
            if (usable(square) && square.isOutside() && (loading || !square.isCanSee(player.getPlayerNum())))
                return new WildSurvivor(square, home, female, true);
        }
        return null;
    }

    private static final int[] RETURN_OFFSETS = {0,0, -1,0, 1,0, 0,-1, 0,1};
    private static final int[] BUILDING_OFFSETS = {-6,0, 6,0, 0,-6, 0,6};

    private static BuildingDef nearbyHome(IsoGridSquare square) {
        var grid = IsoWorld.instance.getMetaGrid();
        int x = square.getX(), y = square.getY();
        var building = grid.getAssociatedBuildingAt(x, y);
        for (int i = 0; building == null && i < BUILDING_OFFSETS.length; i += 2) {
            var neighbor = square.getCell().getGridSquare(x + BUILDING_OFFSETS[i], y + BUILDING_OFFSETS[i+1], 0);
            if (neighbor != null) building = neighbor.getBuildingDef();
        }
        return building != null && Math.abs(building.getX() - x) <= 16
                && Math.abs(building.getY() - y) <= 16 ? building : null;
    }

    public static void resume(IsoPlayer player) {
        PlayerSleepingHome.load(player);
        encounter(player, true);
        encounter(player, true);
    }

    public static void check(IsoPlayer player) {
        encounter(player, false);
    }

    private static void encounter(IsoPlayer player, boolean loading) {
        if (player == null || player.isDead() || player.isAsleep() || player.getZi() != 0) return;
        for (int i = 0; i < survivors.length; i++) {
            if (survivors[i] != null && survivors[i].present) continue;
            var homes = GlobalModData.instance.getOrCreate("CJSWildSurvivorHomes");
            survivors[i] = restoreNearby(player, homes, loading);
            if (survivors[i] != null || loading || !Rand.NextBool(4)) return;
            for (int n = 0; n < 8; n++) {
                int dx = Rand.Next(-36, 37);
                int dy = Rand.Next(-36, 37);
                int distance = dx * dx + dy * dy;
                if (distance < 20 * 20 || distance > 36 * 36) continue;
                IsoGridSquare square = player.getCell().getGridSquare(player.getXi() + dx, player.getYi() + dy, 0);
                if (!usable(square) || !square.isOutside() || square.isCanSee(player.getPlayerNum())) continue;
                BuildingDef building = nearbyHome(square);
                if (building == null) continue;
                String key = key(Math.floorDiv(building.getX(), SECTOR), Math.floorDiv(building.getY(), SECTOR));
                if (homes.rawget(key) != null) continue;
                var home = LuaManager.platform.newTable();
                home.rawset("homeX", (double)building.getX());
                home.rawset("homeY", (double)building.getY());
                home.rawset("returnX", (double)square.getX());
                home.rawset("returnY", (double)square.getY());
                boolean female = Rand.NextBool(2);
                home.rawset("female", female);
                survivors[i] = new WildSurvivor(square, home, female, false);
                survivors[i].remember();
                homes.rawset(key, home);
                return;
            }
            return;
        }
    }
}
