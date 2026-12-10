package com.cjstorrs.wildsurvivors;

import zombie.characters.IsoPlayer;
import zombie.core.random.Rand;
import zombie.iso.IsoGridSquare;
import zombie.iso.fboRenderChunk.FBORenderChunk;
import zombie.iso.objects.IsoBarricade;
import zombie.iso.objects.IsoDoor;
import zombie.iso.objects.IsoWindow;
import zombie.pathfind.PolygonalMap2;

final class HomeSecurity {
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private final IsoGridSquare entrance;
    private final boolean broughtPlank;
    private int ray;
    private boolean working;
    private int checksLeft = 24;
    private IsoGridSquare start;
    private IsoGridSquare workSquare;
    private IsoWindow window;

    private HomeSecurity(IsoGridSquare entrance, boolean broughtPlank) {
        this.entrance = entrance;
        this.broughtPlank = broughtPlank;
    }

    private static boolean home(WildSurvivor actor, IsoPlayer player) {
        var here = actor.getCurrentSquare();
        if (!actor.present || actor.isDead() || player == null || player.getCurrentSquare() == null || here == null || here.getZ() != 0
                || here.isUserDefinedRoom() || here.isUserDefinedBuilding()) return false;
        var building = here.getBuildingDef();
        return SupplyRoute.home(building, actor.homeX, actor.homeY)
                && Boolean.TRUE.equals(actor.home.rawget("supplyHomeEstablished"))
                && !SupplyRoute.protectedBuilding(building, player);
    }

    private static IsoGridSquare adjacent(IsoGridSquare from, int dir) {
        return from.getCell().getGridSquare(from.getX()+DX[dir], from.getY()+DY[dir], 0);
    }

    private static IsoDoor exit(IsoGridSquare inside) {
        for (int dir = 0; dir < 4; dir++) {
            var outside = adjacent(inside, dir);
            if (outside == null || !outside.isOutside() || !outside.isSolidFloor() || !outside.isFree(false)
                    || !(inside.getDoorTo(outside) instanceof IsoDoor door)) continue;
            if (!door.isMovedThumpable() && !door.isDestroyed() && !door.isLocked() && !door.isLockedByKey()
                    && !door.isBarricaded() && IsoDoor.getDoubleDoorIndex(door) < 0
                    && IsoDoor.getGarageDoorIndex(door) < 0 && !door.isObstructed()
                    && !outside.isVehicleIntersecting()) return door;
        }
        return null;
    }

    static boolean closeHomeDoor(WildSurvivor actor, IsoPlayer player) {
        if (!home(actor, player)) return false;
        var door = exit(actor.getCurrentSquare());
        if (door == null) return false;
        if (door.isOpen() && !door.isAdjacentToSquare(player.getCurrentSquare())) {
            door.ToggleDoorSilent();
            door.getSquare().RecalcAllWithNeighbours(true);
            door.invalidateRenderChunkLevel(FBORenderChunk.DIRTY_OBJECT_MODIFY);
            PolygonalMap2.instance.squareChanged(door.getSquare());
            door.flagForHotSave();
        }
        return !door.isOpen();
    }

    static HomeSecurity afterOuting(WildSurvivor actor, IsoPlayer player) {
        Object trips = actor.home.rawget("completedOutings");
        if (!(trips instanceof Double n) || n <= 0 || actor.home.rawget("securedOuting") instanceof Double last && last >= n) return null;
        actor.home.rawset("securedOuting", trips);
        return closeHomeDoor(actor, player) ? new HomeSecurity(actor.getCurrentSquare(), Rand.NextBool(4)) : null;
    }

    private static boolean canWalk(WildSurvivor actor, IsoGridSquare from, IsoGridSquare to, int dx, int dy) {
        return to != null && to.getRoom() == from.getRoom() && to.isSolidFloor() && to.isFree(false)
                && !from.testCollideAdjacent(actor, dx, dy, 0);
    }

    private boolean available(IsoWindow w) {
        if (w == null || w.isMovedThumpable() || w.isBarricaded() || w.haveSheetRope()) return false;
        var curtain = w.HasCurtains();
        if (curtain != null && curtain.isMovedThumpable()) return false;
        boolean draw = curtain != null && !curtain.locked && !curtain.barricaded
                && curtain.isCurtainOpen();
        return draw || broughtPlank && w.isBarricadeAllowed() && !w.isOpen();
    }

    private IsoWindow findWindow(IsoGridSquare inside) {
        for (int dir = 0; dir < 4; dir++) {
            var outside = adjacent(inside, dir);
            if (outside == null || !outside.isOutside() || outside.getBuildingDef() != null
                    || inside.getWindowThumpableTo(outside) != null) continue;
            var w = inside.getWindowTo(outside);
            if (available(w)) return w;
        }
        return null;
    }

    private boolean inspectRay(WildSurvivor actor, int dir) {
        var square = actor.getCurrentSquare();
        for (int steps = 0; steps <= 4; steps++) {
            if (steps > 0 || dir == 0) {
                window = findWindow(square);
                if (window != null) {
                    workSquare = square;
                    return true;
                }
            }
            if (steps == 4) break;
            var next = adjacent(square, dir);
            if (!canWalk(actor, square, next, DX[dir], DY[dir])) break;
            square = next;
        }
        return false;
    }

    private static boolean routeOpen(WildSurvivor actor, IsoGridSquare from, IsoGridSquare to) {
        int dx = Integer.compare(to.getX(), from.getX()), dy = Integer.compare(to.getY(), from.getY());
        if (dx != 0 && dy != 0) return false;
        for (int steps = 0; from != to && steps < 4; steps++) {
            var next = actor.getCell().getGridSquare(from.getX()+dx, from.getY()+dy, 0);
            if (!canWalk(actor, from, next, dx, dy)) return false;
            from = next;
        }
        return from == to;
    }

    // One ray of the entrance room per decision, only after an actual delivery.
    boolean advance(WildSurvivor actor, IsoPlayer player) {
        if (--checksLeft <= 0 || !home(actor, player) || actor.getCurrentSquare().getRoom() != entrance.getRoom()
                || actor.getCell().getGridSquare(entrance.getX(), entrance.getY(), 0) != entrance) return false;
        if (actor.walkingToSquare()) return true;
        if (start == null) {
            start = actor.getCurrentSquare();
            if (!routeOpen(actor, start, entrance)) return false;
        }
        if (window == null && !inspectRay(actor, ray++)) return ray < 4;
        var here = actor.getCurrentSquare();
        if (here != workSquare) {
            int dx = Integer.compare(workSquare.getX(), here.getX()), dy = Integer.compare(workSquare.getY(), here.getY());
            var next = actor.getCell().getGridSquare(here.getX()+dx, here.getY()+dy, 0);
            if (Math.abs(dx)+Math.abs(dy) != 1 || !canWalk(actor, here, next, dx, dy)) return false;
            actor.walkTo(next);
            return true;
        }
        if (exit(entrance) == null || !routeOpen(actor, here, start) || !routeOpen(actor, start, entrance)
                || findWindow(here) != window || window.getFirstCharacterClimbingThrough() != null) return false;
        if (!working) {
            var square = window.getSquare();
            actor.faceLocationF(square.getX() + (window.isNorth() ? .5f : 0), square.getY() + (window.isNorth() ? 0 : .5f));
            actor.actionPose("Loot");
            working = true;
            return true;
        }
        var curtain = window.HasCurtains();
        if (curtain != null && curtain.isCurtainOpen() && !curtain.locked && !curtain.barricaded && !curtain.isMovedThumpable()) {
            curtain.ToggleDoorSilent();
            curtain.flagForHotSave();
        }
        if (broughtPlank && window.isBarricadeAllowed() && !window.isOpen() && !window.isBarricaded()) {
            var board = IsoBarricade.AddBarricadeToObject(window, window.getSquare() != here);
            if (board != null) {
                board.addPlank(null, null);
                board.flagForHotSave();
            }
        }
        return false;
    }
}
