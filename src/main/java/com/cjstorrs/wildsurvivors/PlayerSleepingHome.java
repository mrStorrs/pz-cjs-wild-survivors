package com.cjstorrs.wildsurvivors;

import me.zed_0xff.zombie_buddy.Patch;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoPlayer;
import zombie.iso.BuildingDef;
import zombie.network.GameClient;
import zombie.network.GameServer;

@Patch(className = "zombie.characters.IsoGameCharacter", methodName = "setAsleep", strictMatch = true)
public final class PlayerSleepingHome {
    private static final String X = "CJSWildSleepingHomeX";
    private static final String Y = "CJSWildSleepingHomeY";
    private static int x = Integer.MIN_VALUE, y = Integer.MIN_VALUE;

    static void load(IsoPlayer player) {
        x = Integer.MIN_VALUE;
        y = Integer.MIN_VALUE;
        if (player == null) return;
        var data = player.getModData();
        if (data.rawget(X) instanceof Double savedX && data.rawget(Y) instanceof Double savedY) {
            x = savedX.intValue();
            y = savedY.intValue();
        }
    }

    static boolean contains(BuildingDef building) {
        return building.getX() == x && building.getY() == y;
    }

    @Patch.OnEnter
    public static void onSleep(@Patch.This IsoGameCharacter character, @Patch.Argument(0) boolean sleeping) {
        if (sleeping && character instanceof IsoPlayer player && !GameClient.client && !GameServer.server)
            PlayerSleepingHome.remember(player);
    }

    public static void remember(IsoPlayer player) {
        var bed = player.getBed();
        var square = bed == null ? player.getCurrentSquare() : bed.getSquare();
        var building = square == null ? null : square.getBuildingDef();
        if (building == null || contains(building)) return;
        x = building.getX();
        y = building.getY();
        var data = player.getModData();
        data.rawset(X, (double)x);
        data.rawset(Y, (double)y);
    }
}
