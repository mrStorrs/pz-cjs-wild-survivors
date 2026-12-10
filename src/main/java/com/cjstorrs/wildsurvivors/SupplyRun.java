package com.cjstorrs.wildsurvivors;

import zombie.GameTime;
import zombie.characters.IsoPlayer;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;

final class SupplyRun {
    enum Phase { IDLE, HOME, OUT, RUMMAGE, BACK, UNPACK, SLEEP_HOME, BED, MEAL_SPOT, EAT, DRINK, INTERRUPTED, EMPTY }
    private static final IsoDirections[] MEAL_DIRECTIONS = {IsoDirections.N, IsoDirections.E, IsoDirections.S, IsoDirections.W};
    private final WildSurvivor actor;
    private SupplyRoute route;
    private HomeSecurity security;
    private final ResidentSleep sleep;
    private Phase phase = Phase.IDLE;
    private boolean planning;
    private float lastX, lastY;
    private int stalled;
    private int actionChecks;
    private double nextAttempt;
    private boolean kitchenDelivery;
    private IsoGridSquare mealSpot;

    SupplyRun(WildSurvivor actor) {
        this.actor = actor;
        sleep = new ResidentSleep(actor);
        Object scheduled = actor.home.rawget("nextOutingHour");
        nextAttempt = Math.max(hours() + 0.08, scheduled instanceof Double due ? due : 0);
    }

    private static double hours() { return GameTime.getInstance().getWorldAgeHours(); }

    void unload() {
        security = null;
        sleep.releaseBed();
        mealSpot = null;
        route = null;
        phase = Phase.IDLE;
    }

    boolean retiring() { return actor.isAsleep() || phase == Phase.SLEEP_HOME || phase == Phase.BED; }

    boolean getUp() { return sleep.getUp(); }

    void resumeSleep(IsoGridSquare square) { sleep.resume(square); }

    void wakeForPounding(zombie.characters.IsoZombie zombie) { sleep.wakeForPounding(zombie); }

    void interrupt() {
        if (security != null) {
            security = null;
            actor.actionPose(null);
            actor.walkTo(null);
        }
        if (retiring()) {
            rest(0.25);
            if (actor.isAsleep()) sleep.wake(true);
            else sleep.postpone(0.25);
            return;
        }
        if (phase == Phase.IDLE || phase == Phase.INTERRUPTED) return;
        if (mealSpot != null) {
            rest(4);
            return;
        }
        actor.actionPose(null);
        phase = Phase.INTERRUPTED;
        planning = false;
        nextAttempt = 0;
        actor.walkTo(null);
    }

    private void search(Phase next) {
        if (route == null) route = new SupplyRoute();
        route.begin(actor.getCurrentSquare());
        route.seekBed = next == Phase.BED;
        if (next == Phase.OUT) route.preferKitchen = lowSupplies();
        phase = next;
        planning = true;
    }

    private void rest(double delay) {
        mealSpot = null;
        actor.actionPose(null);
        actor.walkTo(null);
        phase = Phase.IDLE;
        nextAttempt = hours() + delay;
        actor.home.rawset("nextOutingHour", nextAttempt);
    }

    private void blocked() {
        if (phase == Phase.EMPTY) {
            interrupt();
            nextAttempt = hours() + 0.25;
        } else interrupt();
    }

    private boolean validCupboard(IsoPlayer player) {
        var obj = route.cupboard;
        var here = actor.getCurrentSquare();
        var sq = obj == null ? null : obj.getSquare();
        return sq != null && route.canRummage(actor, player, sq.getBuildingDef())
                && SupplyRoute.stillPresent(obj) && SupplyRoute.cupboard(obj)
                && sq.getRoom() == here.getRoom() && !here.isWallTo(sq) && !here.isWindowTo(sq) && !here.isDoorTo(sq)
                && Math.abs(sq.getX() - here.getX()) + Math.abs(sq.getY() - here.getY()) == 1;
    }

    private void act(Phase next) {
        phase = next;
        actionChecks = 5;
        actor.actionPose("Loot");
        if (next == Phase.RUMMAGE) {
            var sq = route.cupboard.getSquare();
            actor.faceLocationF(sq.getX()+0.5f, sq.getY()+0.5f);
        }
    }

    private void finishAction() {
        actor.actionPose(null);
        if (phase == Phase.RUMMAGE) {
            kitchenDelivery = SupplyRoute.kitchen(route.cupboard.getSquare());
            phase = Phase.BACK;
            route.reverse();
        } else {
            completeOuting();
        }
    }

    private void completeOuting() {
        rest(4);
        Object previous = actor.home.rawget("completedOutings");
        double delivered = previous instanceof Double n ? n : 0;
        actor.home.rawset("completedOutings", delivered + 1);
        security = HomeSecurity.afterOuting(actor, IsoPlayer.getInstance());
        double now = hours();
        OutingClothing.onCompleted(actor, now);
        OutingMelee.onCompleted(actor, now);
        ResidentRanged.onCompleted(actor, now);
        startMeal(delivered);
    }

    private void startMeal(double previousOutings) {
        int food = balance("foodServings"), drink = balance("drinkServings");
        if (food < 0 || drink < 0) return;
        boolean bringFood = food < drink || (food == drink && (long)previousOutings % 2 == 0);
        String supply = bringFood ? "foodServings" : "drinkServings";
        int amount = kitchenDelivery ? 2 : 1;
        actor.home.rawset(supply, (double)Math.min(3, (bringFood ? food : drink) + amount));

        // Step clear of the entrance before stopping for a meal.
        var here = actor.getCurrentSquare();
        for (var direction : MEAL_DIRECTIONS) {
            var spot = here.getAdjacentSquare(direction);
            if (spot == null || spot.getBuildingDef() != here.getBuildingDef() || spot.getRoom() != here.getRoom()
                    || !spot.isSolidFloor() || !spot.isFree(false) || !spot.getMovingObjects().isEmpty()
                    || here.isDoorTo(spot) || here.testCollideAdjacent(actor, spot.getX()-here.getX(), spot.getY()-here.getY(), 0)) continue;
            actor.walkTo(spot);
            mealSpot = spot;
            phase = Phase.MEAL_SPOT;
            return;
        }
    }

    private int balance(String key) {
        Object value = actor.home.rawget(key);
        if (value == null) return 0;
        return value instanceof Double n && n >= 0 && n <= 3 && n == n.intValue() ? n.intValue() : -1;
    }

    private boolean lowSupplies() {
        return balance("foodServings") <= 1 || balance("drinkServings") <= 1;
    }

    private void meal(IsoPlayer player) {
        var here = actor.getCurrentSquare();
        if (here != mealSpot || !SupplyRoute.home(here.getBuildingDef(), actor.homeX, actor.homeY)
                || SupplyRoute.protectedBuilding(here.getBuildingDef(), player)) {
            rest(4);
            return;
        }
        if (phase == Phase.MEAL_SPOT) {
            int food = balance("foodServings"), drink = balance("drinkServings");
            if (food < 0 || drink < 0 || food + drink == 0) {
                rest(4);
                return;
            }
            boolean eat = food > 0 && (drink == 0 || ((Double)actor.home.rawget("completedOutings")).longValue() % 2 == 1);
            phase = eat ? Phase.EAT : Phase.DRINK;
            actor.actionPose(eat ? "eat" : "drink");
            actionChecks = 6;
        } else if (--actionChecks == 0) {
            String serving = phase == Phase.EAT ? "foodServings" : "drinkServings";
            int remaining = balance(serving);
            if (remaining > 0) actor.home.rawset(serving, (double)(remaining - 1));
            rest(4);
        }
    }

    boolean calm(IsoPlayer player) {
        if (security != null && mealSpot == null) {
            if (security.advance(actor, player)) return true;
            security = null;
            actor.actionPose(null);
            actor.walkTo(null);
        }
        if (actor.homeX == Integer.MIN_VALUE || actor.homeY == Integer.MIN_VALUE || player.getCurrentSquare() == null) return false;
        double now = hours();
        if (actor.isAsleep()) return sleep.resting(player, now);
        if (retiring() && !sleep.due(now)) {
            rest(0.25);
            return false;
        }
        if (phase == Phase.IDLE && !actor.pursued() && sleep.due(now)) {
            search(Phase.SLEEP_HOME);
            actor.walkTo(null);
        }
        if ((phase == Phase.IDLE || phase == Phase.INTERRUPTED) && now < nextAttempt) return false;
        if (phase == Phase.IDLE) {
            search(Phase.HOME);
            actor.walkTo(null);
        } else if (phase == Phase.INTERRUPTED) {
            actor.walkTo(null);
            search(Phase.EMPTY);
        }
        if (actor.walkingToSquare()) {
            float x = actor.getX(), y = actor.getY();
            if (Math.abs(x-lastX) + Math.abs(y-lastY) > 0.03f) stalled = 0;
            else if (++stalled == 5) blocked();
            lastX = x;
            lastY = y;
            return true;
        }
        stalled = 0;
        if (mealSpot != null) {
            meal(player);
            return true;
        }
        if (phase == Phase.RUMMAGE || phase == Phase.UNPACK) {
            if ((phase == Phase.RUMMAGE && !validCupboard(player))
                    || (phase == Phase.UNPACK && (!SupplyRoute.home(actor.getCurrentSquare().getBuildingDef(), actor.homeX, actor.homeY)
                    || SupplyRoute.protectedBuilding(actor.getCurrentSquare().getBuildingDef(), player)))) {
                interrupt();
            } else if (--actionChecks == 0) finishAction();
            return true;
        }
        if (planning) {
            var result = route.search(actor, player, actor.homeX, actor.homeY, phase == Phase.OUT);
            if (result == SupplyRoute.Search.LOOKING) return true;
            planning = false;
            if (result == SupplyRoute.Search.FAILED) {
                if (retiring()) sleep.postpone(0.5);
                if (phase == Phase.EMPTY) blocked();
                else rest(0.5);
                return false;
            }
        }
        if (!route.atExpected(actor.getCurrentSquare())) {
            blocked();
            return true;
        }
        if (!route.finished()) {
            if (!route.walk(actor, player)) blocked();
            return true;
        }
        switch (phase) {
            case SLEEP_HOME -> {
                var building = actor.getCurrentSquare().getBuildingDef();
                if (!SupplyRoute.home(building, actor.homeX, actor.homeY) || SupplyRoute.protectedBuilding(building, player)
                        || building.isHasBeenVisited() && !Boolean.TRUE.equals(actor.home.rawget("supplyHomeEstablished"))) {
                    sleep.postpone(1);
                    rest(0.5);
                    return true;
                }
                actor.home.rawset("supplyHomeEstablished", true);
                if (HomeSecurity.closeHomeDoor(actor, player)) search(Phase.BED);
                else {
                    sleep.postpone(0.25);
                    rest(0.25);
                }
            }
            case BED -> {
                var here = actor.getCurrentSquare();
                var bed = ResidentSleep.beside(here);
                rest(0.25);
                if (bed != null && SupplyRoute.home(here.getBuildingDef(), actor.homeX, actor.homeY)
                        && !SupplyRoute.protectedBuilding(here.getBuildingDef(), player))
                    sleep.begin(bed, now);
                else sleep.postpone(0.5);
            }
            case HOME -> {
                var building = actor.getCurrentSquare().getBuildingDef();
                if (building == player.getCurrentSquare().getBuildingDef() && !Boolean.TRUE.equals(actor.home.rawget("supplyHomeEstablished"))) {
                    rest(4);
                    return true;
                }
                actor.home.rawset("supplyHomeEstablished", true);
                actor.home.rawset("nextOutingHour", hours() + 4);
                search(Phase.OUT);
            }
            case OUT -> {
                if (validCupboard(player)) act(Phase.RUMMAGE);
                else interrupt();
            }
            case BACK -> act(Phase.UNPACK);
            case EMPTY -> rest(0.5);
            default -> throw new IllegalStateException("Unexpected outing phase " + phase);
        }
        return true;
    }
}
