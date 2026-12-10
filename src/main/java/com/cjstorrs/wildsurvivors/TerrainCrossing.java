package com.cjstorrs.wildsurvivors;

import zombie.ai.states.LungeState;
import zombie.characters.IsoGameCharacter;
import zombie.characters.IsoZombie;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.objects.IsoWindow;
import zombie.iso.objects.IsoWindowFrame;

final class TerrainCrossing {
    private static final IsoDirections[] CARDINAL = {IsoDirections.N, IsoDirections.E, IsoDirections.S, IsoDirections.W};
    final IsoGridSquare takeoff, landing, clear;
    final IsoZombie pursuer;
    final IsoObject edge;
    final boolean window;
    private final IsoDirections direction;

    private TerrainCrossing(IsoGridSquare takeoff, IsoGridSquare landing, IsoGridSquare clear,
                           IsoZombie pursuer, IsoObject edge, IsoDirections direction) {
        this.takeoff = takeoff;
        this.landing = landing;
        this.clear = clear;
        this.pursuer = pursuer;
        this.edge = edge;
        this.direction = direction;
        window = edge instanceof IsoWindow || edge instanceof IsoWindowFrame;
    }

    static TerrainCrossing choose(WildSurvivor actor, IsoZombie pursuer) {
        var start = actor.getCurrentSquare();
        for (var dir : CARDINAL) {
            var next = start.getAdjacentSquare(dir);
            if (next == null) continue;
            float away = (next.getX() - start.getX()) * (actor.getX() - pursuer.getX())
                    + (next.getY() - start.getY()) * (actor.getY() - pursuer.getY());
            if (away <= 0) continue;
            var edge = usableEdge(actor, start, next, dir);
            if (edge == null) continue;
            var clear = next.getAdjacentSquare(dir);
            if (clear == null || !safeLanding(actor, next, clear, null)) continue;
            return new TerrainCrossing(start, next, clear, pursuer, edge, dir);
        }
        return null;
    }

    private static IsoObject usableEdge(WildSurvivor actor, IsoGridSquare start, IsoGridSquare end, IsoDirections dir) {
        var window = start.getWindowTo(end);
        if (window != null) {
            boolean accessible = window.isSmashed() ? window.isGlassRemoved() : window.isOpen();
            return accessible && window.canClimbThrough(actor) ? window : null;
        }
        var frame = start.getWindowFrameTo(end);
        if (frame != null) return frame.canClimbThrough(actor) ? frame : null;
        var fence = start.getHoppableTo(end);
        return fence != null && start.isPlayerAbleToHopWallTo(dir, end)
                && IsoWindow.canClimbThroughHelper(actor, start, end, dir == IsoDirections.N || dir == IsoDirections.S) ? fence : null;
    }

    boolean canCross(WildSurvivor actor) {
        return usableEdge(actor, takeoff, landing, direction) == edge && safeLanding(actor, false);
    }

    boolean safeLanding(WildSurvivor actor, boolean allowPursuer) {
        if (!safeLanding(actor, landing, clear, allowPursuer ? pursuer : null)) return false;
        if (!allowPursuer) return true;
        for (int x = actor.getXi() - 2; x <= actor.getXi() + 2; x++) for (int y = actor.getYi() - 2; y <= actor.getYi() + 2; y++) {
            var square = actor.getCell().getGridSquare(x, y, clear.getZ());
            if (square == null || square == clear || square == landing) continue;
            var moving = square.getMovingObjects();
            if (moving.size() > 6) return false;
            for (int i = 0; i < moving.size(); i++) {
                if (moving.get(i) instanceof IsoZombie other && other != pursuer && !other.isDead()
                        && (actor.DistToSquared(other) <= 2.25f || lunging(other) && actor.DistToSquared(other) < 4f)) return false;
            }
        }
        return true;
    }

    private static boolean safeLanding(WildSurvivor actor, IsoGridSquare landing, IsoGridSquare clear, IsoZombie allowed) {
        return safeFooting(landing) && safeFooting(clear)
                && !landing.testCollideAdjacent(actor, clear.getX() - landing.getX(), clear.getY() - landing.getY(), 0)
                && !occupied(landing, actor, allowed) && !occupied(clear, actor, null);
    }

    private static boolean safeFooting(IsoGridSquare sq) {
        return sq.isSolidFloor() && sq.isFree(false) && !sq.isVehicleIntersecting();
    }

    private static boolean occupied(IsoGridSquare sq, WildSurvivor actor, IsoZombie allowed) {
        var moving = sq.getMovingObjects();
        if (moving.size() > 6) return true;
        for (int i = 0; i < moving.size(); i++) {
            if (moving.get(i) instanceof IsoGameCharacter other && other != actor && other != allowed && !other.isDead()) return true;
        }
        return false;
    }

    static boolean lunging(IsoZombie z) {
        return z.isCurrentState(LungeState.instance()) || vaultLunge(z);
    }

    private static boolean vaultLunge(IsoZombie z) {
        return z.isVariable("ClimbFenceOutcome", "lunge") || z.isVariable("ClimbWindowOutcome", "lunge");
    }

    boolean lungeAtLanding() {
        return vaultLunge(pursuer) || pursuer.isCurrentState(LungeState.instance()) && (pursuer.getCurrentSquare() == landing || pursuer.getCurrentSquare() == clear);
    }

    boolean fallenOnLanding() {
        return pursuer.getCurrentSquare() == landing && pursuer.isOnFloor() && !pursuer.isCrawling()
                && !pursuer.isDead() && !lunging(pursuer);
    }
}
