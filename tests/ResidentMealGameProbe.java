package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.characters.IsoPlayer;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.areas.IsoRoom;

@Exposer.LuaClass
public class ResidentMealGameProbe {
    private static final IsoDirections[] DIRECTIONS = {IsoDirections.N, IsoDirections.E, IsoDirections.S, IsoDirections.W};

    private static IsoObject select(WildSurvivor actor, IsoPlayer player, int food, int drink) throws Exception {
        var loader = actor.getClass().getClassLoader();
        var runType = Class.forName("com.cjstorrs.wildsurvivors.SupplyRun", true, loader);
        var planner = Class.forName("com.cjstorrs.wildsurvivors.SupplyRoute", true, loader);
        var phase = Class.forName("com.cjstorrs.wildsurvivors.SupplyRun$Phase", true, loader);
        var ctor = runType.getDeclaredConstructor(WildSurvivor.class);
        var begin = runType.getDeclaredMethod("search", phase);
        var routeField = runType.getDeclaredField("route");
        var search = planner.getDeclaredMethod("search", WildSurvivor.class, IsoPlayer.class, int.class, int.class, boolean.class);
        var cupboard = planner.getDeclaredField("cupboard");
        for (var member : new java.lang.reflect.AccessibleObject[]{ctor, begin, routeField, search, cupboard}) {
            member.setAccessible(true);
        }
        var home = ResidentGameProbe.home(actor);
        Object oldFood = home.rawget("foodServings"), oldDrink = home.rawget("drinkServings");
        Object route;
        try {
            home.rawset("foodServings", (double)food);
            home.rawset("drinkServings", (double)drink);
            var run = ctor.newInstance(actor);
            var outbound = java.util.Arrays.stream(phase.getEnumConstants()).filter(x -> x.toString().equals("OUT")).findFirst().orElseThrow();
            begin.invoke(run, outbound);
            route = routeField.get(run);
        } finally {
            home.rawset("foodServings", oldFood);
            home.rawset("drinkServings", oldDrink);
        }
        int x = ((Double)home.rawget("homeX")).intValue(), y = ((Double)home.rawget("homeY")).intValue();
        for (int i = 0; i < 1800; i++) {
            String result = search.invoke(route, actor, player, x, y, true).toString();
            if (result.equals("FOUND")) return (IsoObject)cupboard.get(route);
            if (result.equals("FAILED")) break;
        }
        throw new AssertionError("No route to test cupboards");
    }

    public static boolean kitchenPreference(WildSurvivor actor, IsoPlayer player) throws Exception {
        var here = actor.getCurrentSquare();
        var regular = select(actor, player, 2, 2);
        var room = here.getRoom();
        String original = room.roomDef;
        var kitchen = new IsoRoom();
        kitchen.roomDef = "kitchen";
        kitchen.building = room.building;
        // Use a second fixture room beside the real cupboard so the travel budget stays deterministic.
        for (var dir : DIRECTIONS) {
            var approach = here.getAdjacentSquare(dir);
            if (approach == null || approach.getRoom() != room || !approach.isFree(false)
                    || here.testCollideAdjacent(actor, approach.getX()-here.getX(), approach.getY()-here.getY(), 0)) continue;
            for (var face : DIRECTIONS) {
                var square = approach.getAdjacentSquare(face);
                if (square == null || square == here || square == regular.getSquare() || square.getRoom() != room
                        || approach.isWallTo(square) || approach.isDoorTo(square) || approach.isWindowTo(square)) continue;
                var extra = new IsoObject(here.getCell(), square, regular.getSprite());
                try {
                    room.roomDef = "storage";
                    square.setRoom(kitchen);
                    approach.setRoom(kitchen);
                    square.getObjects().add(extra);
                    return select(actor, player, 2, 2) == regular && select(actor, player, 1, 2) == extra
                            && select(actor, player, 2, 1) == extra;
                } finally {
                    square.getObjects().remove(extra);
                    square.setRoom(room);
                    approach.setRoom(room);
                    room.roomDef = original;
                }
            }
        }
        throw new AssertionError("No space for second fixture room");
    }

    public static boolean playing(WildSurvivor actor, boolean food) {
        var animator = actor.getAdvancedAnimator();
        if (!"actions".equals(animator.getCurrentStateName()) || actor.getAlpha(0) < 0.2f
                || !actor.getCurrentSquare().isCanSee(0)) return false;
        String expected = food ? "Bob_IdleEating1H_Small" : "Bob_DrinkFromBottle";
        var tracks = animator.getRootLayer().getAnimationTrack();
        for (int i = 0; tracks != null && i < tracks.getTrackCount(); i++) {
            var track = tracks.getTrackAt(i);
            if (expected.equalsIgnoreCase(track.getName()) && track.getCurrentTrackTime() > 0) return true;
        }
        return false;
    }
}
