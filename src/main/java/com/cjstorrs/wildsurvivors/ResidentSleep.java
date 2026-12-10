package com.cjstorrs.wildsurvivors;

import se.krka.kahlua.vm.KahluaTable;
import zombie.GameTime;
import zombie.ai.states.ThumpState;
import zombie.characters.CharacterStat;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.core.properties.IsoPropertyType;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.objects.IsoBarricade;
import zombie.iso.objects.IsoWindow;
import zombie.seating.SeatingManager;
import zombie.iso.SpriteDetails.IsoFlagType;

final class ResidentSleep {
    private final WildSurvivor actor;
    private final double bedtime;
    private double retryAt;
    private double restedOutings;
    private double wakeAt;
    private IsoGridSquare bedside;

    ResidentSleep(WildSurvivor actor) {
        this.actor = actor;
        bedtime = bedtime(actor.homeX, actor.homeY);
        if (actor.home.rawget("sleepRestedOutings") instanceof Double count) restedOutings = count;
        if (actor.home.rawget("sleepRetryHour") instanceof Double value) retryAt = value;
    }

    static double bedtime(int x, int y) { return 20.5 + Math.floorMod(x * 31 + y, 7) * 0.5; }

    boolean due(double now) {
        double hour = GameTime.getInstance().getTimeOfDay();
        if (now < retryAt) return false;
        if (hour >= bedtime || hour < 4) return true;
        if (hour < bedtime - 1) return false;
        double earlier = Math.min(1, Math.max(0, outings() - restedOutings) * 0.5);
        return hour >= bedtime - earlier || actor.getStats().get(CharacterStat.FATIGUE) > 0.65f;
    }

    private double outings() {
        return actor.home.rawget("completedOutings") instanceof Double count ? count : 0;
    }

    static IsoObject furniture(IsoGridSquare square) {
        if (square == null) return null;
        var objects = square.getObjects();
        for (int i = 0; i < Math.min(12, objects.size()); i++) {
            var obj = objects.get(i);
            var sprite = obj.getSprite();
            if (sprite == null) continue;
            String type = sprite.getProperty(IsoPropertyType.CUSTOM_NAME);
            if ("Couch".equals(type) || "Sofa".equals(type)
                    || type != null && type.endsWith("Bed") && obj.getProperties().has(IsoFlagType.bed)) return obj;
        }
        return null;
    }

    static IsoObject beside(IsoGridSquare here) {
        for (var dir : DIRECTIONS) {
            var next = here.getAdjacentSquare(dir);
            if (next == null || next.getRoom() != here.getRoom() || here.isWallTo(next)
                    || here.isDoorTo(next) || here.isWindowTo(next)) continue;
            var bed = furniture(next);
            if (bed != null) return bed;
        }
        return null;
    }

    private static final IsoDirections[] DIRECTIONS = {IsoDirections.N, IsoDirections.E, IsoDirections.S, IsoDirections.W};

    static boolean pending(KahluaTable home, double now) {
        return home.rawget("sleepWakeHour") instanceof Double wake && wake > now && wake <= now + 15;
    }

    private static IsoObject savedBed(KahluaTable home, IsoGridSquare here) {
        if (!(home.rawget("sleepBedX") instanceof Double x) || !(home.rawget("sleepBedY") instanceof Double y)
                || Math.abs(x - here.getX()) + Math.abs(y - here.getY()) != 1) return null;
        var tile = here.getCell().getGridSquare(x.intValue(), y.intValue(), 0);
        return tile != null && tile.getRoom() == here.getRoom() ? furniture(tile) : null;
    }

    static IsoGridSquare savedSpot(KahluaTable home, IsoPlayer player) {
        if (!(home.rawget("sleepX") instanceof Double x) || !(home.rawget("sleepY") instanceof Double y)) return null;
        var spot = player.getCell().getGridSquare(x.intValue(), y.intValue(), 0);
        if (spot == null || !(home.rawget("homeX") instanceof Double hx) || !(home.rawget("homeY") instanceof Double hy)
                || !SupplyRoute.home(spot.getBuildingDef(), hx.intValue(), hy.intValue())
                || SupplyRoute.protectedBuilding(spot.getBuildingDef(), player) || savedBed(home, spot) == null) return null;
        return spot;
    }

    void resume(IsoGridSquare square) {
        if (!(actor.home.rawget("sleepWakeHour") instanceof Double wake)) return;
        var bed = savedBed(actor.home, square);
        if (bed != null && pending(actor.home, GameTime.getInstance().getWorldAgeHours())) lieDown(bed, wake);
        else wake(false);
    }

    void begin(IsoObject bed, double now) {
        var here = actor.getCurrentSquare();
        double morning = bedtime - 14;
        double duration = (morning - GameTime.getInstance().getTimeOfDay() + 24) % 24;
        actor.home.rawset("sleepWakeHour", now + duration);
        actor.home.rawset("sleepX", (double)here.getX());
        actor.home.rawset("sleepY", (double)here.getY());
        actor.home.rawset("sleepBedX", (double)bed.getSquare().getX());
        actor.home.rawset("sleepBedY", (double)bed.getSquare().getY());
        lieDown(bed, now + duration);
    }

    private void lieDown(IsoObject bed, double end) {
        wakeAt = end;
        actor.walkTo(null);
        bedside = actor.getCurrentSquare();
        var tile = bed.getSquare();
        var sprite = bed.getSprite();
        var grid = sprite.getSpriteGrid();
        float x = tile.getX() + 0.5f, y = tile.getY() + 0.5f;
        if (grid != null) {
            x += (grid.getWidth()-1) * 0.5f - grid.getSpriteGridPosX(sprite);
            y += (grid.getHeight()-1) * 0.5f - grid.getSpriteGridPosY(sprite);
        }
        actor.setCollidable(false);
        actor.setPosition(x,y,tile.getZ());
        actor.setCurrentSquareFromPosition();
        actor.setMovingSquareNow();
        String facing = SeatingManager.getInstance().getFacingDirection(bed);
        var direction = facing == null || facing.isEmpty() ? IsoDirections.S : IsoDirections.fromString(facing);
        if (grid != null && grid.getWidth() > grid.getHeight() && direction != IsoDirections.W) direction = IsoDirections.E;
        if (grid != null && grid.getHeight() > grid.getWidth() && direction != IsoDirections.N) direction = IsoDirections.S;
        var forward = direction.ToVector();
        actor.setTargetAndCurrentDirection(forward.x, forward.y);
        actor.setBed(bed);
        actor.setSitOnFurnitureObject(bed);
        actor.setOnBed(true);
        actor.setAsleep(true);
        actor.setVariable("OnBedAnim", "Asleep");
        actor.actionPose("sleep");
    }

    boolean resting(IsoPlayer player, double now) {
        var here = actor.getCurrentSquare();
        var bed = actor.getBed();
        if (now < wakeAt && bed != null && bed.getObjectIndex() >= 0 && bed.getSquare() != null
                && bed.getSquare().getRoom() == here.getRoom() && here.getBuildingDef() != null
                && !SupplyRoute.protectedBuilding(here.getBuildingDef(), player)) return true;
        wake(false);
        return actor.isOnBed();
    }

    void wakeForPounding(IsoZombie zombie) {
        if (!zombie.isCurrentState(ThumpState.instance())) return;
        Object target = zombie.getThumpTarget();
        if (target instanceof IsoBarricade barricade) target = barricade.getBarricadedObject();
        if (target instanceof IsoWindow window && window.getSquare() != null) {
            var inside = window.getIndoorSquare();
            if (inside != null && inside.getRoom() == actor.getCurrentSquare().getRoom()) wake(true);
        }
    }

    void postpone(double hours) {
        retryAt = GameTime.getInstance().getWorldAgeHours() + hours;
        actor.home.rawset("sleepRetryHour", retryAt);
    }

    void releaseBed() {
        if (!actor.isOnBed()) return;
        actor.setCollidable(true);
        bedside = null;
        actor.setAsleep(false);
        actor.setOnBed(false);
        actor.setSitOnFurnitureObject(null);
        actor.setBed(null);
        actor.clearVariable("OnBedAnim");
        actor.actionPose(null);
    }

    boolean getUp() {
        var exit = bedside;
        if (exit == null) return true;
        if (!exit.isFree(false) || !exit.getMovingObjects().isEmpty()) {
            exit = null;
            var here = actor.getCurrentSquare();
            for (var dir : DIRECTIONS) {
                var next = here.getAdjacentSquare(dir);
                if (next != null && next.getRoom() == bedside.getRoom() && next.isFree(false)
                        && next.getMovingObjects().isEmpty() && !here.isBlockedTo(next)) {
                    exit = next;
                    break;
                }
            }
        }
        if (exit == null) return false;
        actor.setPosition(exit.getX()+0.5f,exit.getY()+0.5f,exit.getZ());
        actor.setCurrentSquareFromPosition();
        actor.setMovingSquareNow();
        releaseBed();
        return true;
    }

    void wake(boolean danger) {
        if (!danger && actor.home.rawget("sleepWakeHour") instanceof Double due && GameTime.getInstance().getWorldAgeHours() >= due) {
            restedOutings = outings();
            actor.home.rawset("sleepRestedOutings", restedOutings);
            actor.getStats().set(CharacterStat.FATIGUE, 0);
        }
        if (actor.isOnBed()) {
            actor.setAsleep(false);
            actor.setVariable("OnBedAnim", "Awake");
            actor.actionPose("sleep");
            getUp();
        }
        actor.home.rawset("sleepWakeHour", null);
        actor.home.rawset("sleepX", null);
        actor.home.rawset("sleepY", null);
        actor.home.rawset("sleepBedX", null);
        actor.home.rawset("sleepBedY", null);
        postpone(danger ? 1 : 2);
    }
}
