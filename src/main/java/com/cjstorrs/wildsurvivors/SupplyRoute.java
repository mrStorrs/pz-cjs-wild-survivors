package com.cjstorrs.wildsurvivors;

import java.util.Arrays;
import zombie.characters.IsoPlayer;
import zombie.core.properties.IsoPropertyType;
import zombie.iso.BuildingDef;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.fboRenderChunk.FBORenderChunk;
import zombie.iso.areas.SafeHouse;
import zombie.iso.objects.IsoDoor;
import zombie.iso.objects.IsoThumpable;
import zombie.pathfind.PolygonalMap2;

final class SupplyRoute {
    private static final int RADIUS = 36;
    private static final int WIDTH = 2 * RADIUS + 1;
    private static final int[] DX = {0, 1, 0, -1};
    private static final int[] DY = {-1, 0, 1, 0};
    private static final int LIMIT = 1700;
    private static final int EXTRA_KITCHEN_TILES = 96;
    enum Search { LOOKING, FOUND, FAILED }

    private final short[] queue = new short[LIMIT];
    private final short[] parent = new short[WIDTH * WIDTH];
    private final byte[] seen = new byte[WIDTH * WIDTH];
    private final short[] steps = new short[65];
    private byte generation;
    private int head, tail, originX, originY, last, cursor, direction;
    private BuildingDef startingBuilding;
    private BuildingDef admittedTarget;
    private boolean followedInside;
    IsoObject cupboard;
    boolean seekBed;
    boolean preferKitchen;
    private int fallbackEnd;

    static boolean kitchen(IsoGridSquare square) {
        var room = square.getRoom();
        return room != null && room.getName() != null && room.getName().contains("kitchen");
    }

    void begin(IsoGridSquare start) {
        if (++generation == 0) {
            Arrays.fill(seen, (byte)0);
            generation = 1;
        }
        head = 0;
        tail = 1;
        last = -1;
        cupboard = null;
        seekBed = false;
        preferKitchen = false;
        fallbackEnd = -1;
        admittedTarget = null;
        followedInside = false;
        startingBuilding = start.getBuildingDef();
        originX = start.getX() - RADIUS;
        originY = start.getY() - RADIUS;
        short root = RADIUS * WIDTH + RADIUS;
        queue[0] = root;
        seen[root] = generation;
        parent[root] = -1;
    }

    static boolean home(BuildingDef building, int x, int y) {
        return building != null && building.getX() == x && building.getY() == y;
    }

    static boolean protectedBuilding(BuildingDef b, IsoPlayer player) {
        var bed = player.getBed();
        return PlayerSleepingHome.contains(b) || SafeHouse.getSafehouseOverlapping(b.getX(), b.getY(), b.getX2(), b.getY2()) != null
                || (bed != null && bed.getSquare() != null && bed.getSquare().getBuildingDef() == b);
    }

    static boolean eligibleTarget(BuildingDef b, IsoPlayer player) {
        return b != null && b != player.getCurrentSquare().getBuildingDef()
                && !protectedBuilding(b, player);
    }

    private static boolean approachable(IsoDoor door) {
        return !door.isBarricaded() && (door.isOpen() || (!door.isLocked() && !door.isLockedByKey()
                && IsoDoor.getDoubleDoorIndex(door) < 0 && IsoDoor.getGarageDoorIndex(door) < 0));
    }

    private static boolean canCross(WildSurvivor actor, IsoGridSquare from, IsoGridSquare to, int dx, int dy) {
        if (from.testCollideAdjacent(actor, dx, dy, 0)) {
            return from.getDoorTo(to) instanceof IsoDoor door && !door.isOpen() && approachable(door);
        }
        return true;
    }

    boolean walk(WildSurvivor actor, IsoPlayer player) {
        var cell = actor.getCell();
        int tile = steps[cursor];
        var next = cell.getGridSquare(originX + tile % WIDTH, originY + tile / WIDTH, 0);
        var here = actor.getCurrentSquare();
        if (next == null || !next.isSolidFloor() || !next.isFree(false)) return false;
        var building = next.getBuildingDef();
        if (building != null && protectedBuilding(building, player)) return false;
        if (direction == 1 && cupboard != null && cupboard.getSquare() != null
                && here.getBuildingDef() != building && building == cupboard.getSquare().getBuildingDef()) {
            if (!eligibleTarget(building, player)) return false;
            admittedTarget = building;
        }
        int dx = next.getX() - here.getX(), dy = next.getY() - here.getY();
        if (Math.abs(dx) + Math.abs(dy) != 1) return false;
        if (here.getBuildingDef() != building && !(here.getDoorTo(next) instanceof IsoDoor)) return false;
        if (here.testCollideAdjacent(actor, dx, dy, 0)) {
            if (!(here.getDoorTo(next) instanceof IsoDoor door) || door.isOpen() || !approachable(door) || door.isObstructed()) return false;
            // ToggleDoor(actor) dereferences a local IsoPlayer for closed doors in B42.22.
            door.ToggleDoorSilent();
            door.getSquare().RecalcAllWithNeighbours(true);
            door.invalidateRenderChunkLevel(FBORenderChunk.DIRTY_OBJECT_MODIFY);
            PolygonalMap2.instance.squareChanged(door.getSquare());
            door.flagForHotSave();
            if (!door.isOpen() || here.testCollideAdjacent(actor, dx, dy, 0)) return false;
        }
        actor.walkTo(next);
        cursor += direction;
        return true;
    }

    boolean canRummage(WildSurvivor actor, IsoPlayer player, BuildingDef building) {
        if (building == null || building != admittedTarget || protectedBuilding(building, player)) return false;
        // A player who follows the resident through an already checked entrance can watch this outing.
        if (player.getCurrentSquare().getBuildingDef() == building && actor.DistToSquared(player) < 12 * 12)
            followedInside = true;
        return followedInside || eligibleTarget(building, player);
    }

    boolean atExpected(IsoGridSquare square) {
        int tile = steps[cursor - direction];
        return square.getX() == originX + tile % WIDTH && square.getY() == originY + tile / WIDTH;
    }

    boolean finished() { return cursor < 0 || cursor > last; }

    void reverse() {
        direction = -1;
        cursor = last - 1;
    }

    private boolean trace(int tile) {
        int length = 0;
        for (int i = tile; i != -1; i = parent[i]) {
            if (++length > steps.length) return false;
        }
        last = length - 1;
        for (int i = last; i >= 0; i--) {
            steps[i] = (short)tile;
            tile = parent[tile];
        }
        direction = 1;
        cursor = 1;
        return true;
    }

    static boolean cupboard(IsoObject obj) {
        if (obj instanceof IsoThumpable || obj.isMovedThumpable() || obj.getSprite() == null) return false;
        String type = obj.getSprite().getProperty(IsoPropertyType.CONTAINER);
        return "counter".equals(type) || "overhead".equals(type) || "medicine".equals(type);
    }

    static boolean stillPresent(IsoObject target) {
        var objects = target.getSquare().getObjects();
        for (int i = 0; i < Math.min(12, objects.size()); i++) {
            if (objects.get(i) == target) return true;
        }
        return false;
    }

    private static IsoObject besideCupboard(IsoGridSquare here) {
        for (int i = 0; i < 4; i++) {
            var sq = here.getCell().getGridSquare(here.getX()+DX[i], here.getY()+DY[i], 0);
            if (sq == null || sq.getRoom() != here.getRoom() || here.isWallTo(sq) || here.isWindowTo(sq) || here.isDoorTo(sq)) continue;
            var objects = sq.getObjects();
            for (int j = 0; j < Math.min(12, objects.size()); j++) {
                var obj = objects.get(j);
                if (cupboard(obj)) return obj;
            }
        }
        return null;
    }

    private static boolean entrance(IsoGridSquare inside) {
        for (int dir = 0; dir < 4; dir++) {
            var outside = inside.getCell().getGridSquare(inside.getX() + DX[dir], inside.getY() + DY[dir], 0);
            if (outside != null && outside.isOutside() && inside.getDoorTo(outside) instanceof IsoDoor door
                    && approachable(door)) return true;
        }
        return false;
    }

    private boolean mayEnter(WildSurvivor actor, IsoPlayer player, BuildingDef from, BuildingDef to,
                             int homeX, int homeY, boolean outbound) {
        if (to == null) return !outbound || home(from, homeX, homeY);
        if (home(to, homeX, homeY)) {
            return !protectedBuilding(to, player) && (to != player.getCurrentSquare().getBuildingDef()
                    || Boolean.TRUE.equals(actor.home.rawget("supplyHomeEstablished")));
        }
        return to == startingBuilding || (outbound && eligibleTarget(to, player));
    }

    Search search(WildSurvivor actor, IsoPlayer player, int homeX, int homeY, boolean outbound) {
        long deadline = System.nanoTime() + 150_000;
        for (int work = 0; work < 24 && head < tail; work++) {
            if (work > 0 && System.nanoTime() >= deadline) return Search.LOOKING;
            if (head == fallbackEnd) return Search.FOUND;
            int tile = queue[head++];
            int x = originX + tile % WIDTH, y = originY + tile / WIDTH;
            var here = actor.getCell().getGridSquare(x, y, 0);
            if (here == null) continue;
            var building = here.getBuildingDef();
            boolean atHome = home(building, homeX, homeY);
            if (seekBed && atHome && ResidentSleep.beside(here) != null && trace(tile)) return Search.FOUND;
            if (!seekBed && !outbound && atHome && entrance(here) && !protectedBuilding(building, player) && trace(tile))
                return Search.FOUND;
            if (outbound && building != null && !atHome && eligibleTarget(building, player)) {
                boolean preferred = !preferKitchen || kitchen(here);
                if (preferred || cupboard == null) {
                    var candidate = besideCupboard(here);
                    if (candidate != null && trace(tile)) {
                        cupboard = candidate;
                        if (preferred) return Search.FOUND;
                        // Keep the first usable route while checking the next nearby squares.
                        fallbackEnd = head + EXTRA_KITCHEN_TILES;
                    }
                }
            }
            for (int dir = 0; dir < 4 && tail < LIMIT; dir++) {
                int nx = x + DX[dir], ny = y + DY[dir];
                int ax = nx - originX, ay = ny - originY;
                if (ax < 0 || ay < 0 || ax >= WIDTH || ay >= WIDTH) continue;
                int n = ax + ay * WIDTH;
                if (seen[n] == generation) continue;
                var neighbor = actor.getCell().getGridSquare(nx, ny, 0);
                if (neighbor == null || !neighbor.isSolidFloor() || !neighbor.isFree(false)) continue;
                var other = neighbor.getBuildingDef();
                if (seekBed && !home(other, homeX, homeY)) continue;
                if (other != building && (!mayEnter(actor, player, building, other, homeX, homeY, outbound)
                        || !(here.getDoorTo(neighbor) instanceof IsoDoor door) || !approachable(door))) continue;
                if (!canCross(actor, here, neighbor, DX[dir], DY[dir])) continue;
                seen[n] = generation;
                parent[n] = (short)tile;
                queue[tail++] = (short)n;
            }
        }
        if (head < tail) return Search.LOOKING;
        return cupboard != null ? Search.FOUND : Search.FAILED;
    }
}
