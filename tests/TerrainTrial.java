package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.*;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.VirtualZombieManager;
import zombie.Lua.LuaManager;
import zombie.ai.states.ClimbOverFenceState;
import zombie.ai.states.ClimbThroughWindowState;
import zombie.characters.*;
import zombie.iso.*;
import zombie.iso.objects.IsoWindow;

@Exposer.LuaClass
public final class TerrainTrial {
    private static WildSurvivor actor;
    private static IsoZombie zombie;
    private static IsoGridSquare start, landing, clear;
    private static IsoDirections dir;
    private static IsoWindow window;
    private static int trial, ticks;
    private static boolean vaulted, cleared, fell, climbStarted, groundWindup, vetoesChecked, closedDuringVault;
    private static float fresh;

    private static Field field(String name) throws Exception {
        var f=WildSurvivor.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static void place(IsoGameCharacter actor, IsoGridSquare sq) {
        actor.setPosition(sq.getX()+0.5f,sq.getY()+0.5f,sq.getZ());
        actor.setCurrentSquareFromPosition();
        actor.setMovingSquareNow();
        actor.setLastX(actor.getX());
        actor.setLastY(actor.getY());
    }

    private static boolean free(IsoGridSquare sq) {
        return sq!=null && sq.isFree(false) && sq.isSolidFloor() && !sq.isVehicleIntersecting();
    }

    private static void choose(IsoPlayer player) throws Exception {
        var check=Class.forName("com.cjstorrs.wildsurvivors.TerrainCrossing").getDeclaredMethod("choose",WildSurvivor.class,IsoZombie.class);
        check.setAccessible(true);
        for (int radius=2;radius<=23;radius++) for (int dx=-radius;dx<=radius;dx++) for (int dy=-radius;dy<=radius;dy++) {
            if (Math.max(Math.abs(dx),Math.abs(dy))!=radius) continue;
            var from=player.getCell().getGridSquare(player.getXi()+dx,player.getYi()+dy,0);
            if (!free(from)) continue;
            for (var d:new IsoDirections[]{IsoDirections.N,IsoDirections.E,IsoDirections.S,IsoDirections.W}) {
                var to=from.getAdjacentSquare(d);
                var behind=from.getAdjacentSquare(d.Rot180());
                if (!free(to) || !free(behind) || !free(to.getAdjacentSquare(d))) continue;
                var beyond=to.getAdjacentSquare(d);
                if (to.testCollideAdjacent(player,beyond.getX()-to.getX(),beyond.getY()-to.getY(),0)
                        || from.testCollideAdjacent(player,behind.getX()-from.getX(),behind.getY()-from.getY(),0)) continue;
                var w=from.getWindowTo(to);
                if (trial==0 ? w!=null || from.getWindowFrameTo(to)!=null || from.getHoppableTo(to)==null : w==null) continue;
                if (w!=null && (w.isBarricaded() || w.isSmashed())) continue;
                place(actor,from);
                place(zombie,behind);
                if (w!=null && !w.isOpen()) w.ToggleWindow(player);
                if (check.invoke(null,actor,zombie)==null) continue;
                if (w!=null && !w.isOpen()) continue;
                start=from;landing=to;clear=beyond;dir=d;window=w;
                return;
            }
        }
        throw new AssertionError("no matching terrain for "+trial);
    }

    private static IsoZombie spawn(IsoGridSquare square) {
        var manager=VirtualZombieManager.instance;
        manager.choices.clear();
        manager.choices.add(square);
        var z=manager.createRealZombieAlways(dir,false);
        place(z,square);
        z.speedType=IsoZombie.SPEED_SHAMBLER;
        z.doZombieSpeed(IsoZombie.SPEED_SHAMBLER);
        return z;
    }

    private static void assertBarrier(IsoGridSquare a, IsoGridSquare b) throws Exception {
        int dx=b.getX()-a.getX(),dy=b.getY()-a.getY();
        actor.setPosition(a.getX()+.5f+.4f*dx,a.getY()+.5f+.4f*dy,a.getZ());
        actor.setCurrentSquareFromPosition();
        actor.setMovingSquareNow();
        zombie.setPosition(b.getX()+.5f-.4f*dx,b.getY()+.5f-.4f*dy,b.getZ());
        zombie.setCurrentSquareFromPosition();
        zombie.setMovingSquareNow();
        actor.setForwardDirection(dx,dy);
        float hp=zombie.getHealth();
        var hit=WildSurvivor.class.getDeclaredMethod("landStrike");
        hit.setAccessible(true);
        field("pendingStrike").set(actor,zombie);
        hit.invoke(actor);
        if (zombie.getHealth()!=hp) throw new AssertionError("hit through closed window or solid wall");
    }

    private static void blockedEdges(IsoPlayer player) throws Exception {
        window.ToggleWindow(player);
        if (window.isOpen()) throw new AssertionError("window did not close");
        var edge=Class.forName("com.cjstorrs.wildsurvivors.TerrainCrossing").getDeclaredMethod("usableEdge",WildSurvivor.class,IsoGridSquare.class,IsoGridSquare.class,IsoDirections.class);
        edge.setAccessible(true);
        if (edge.invoke(null,actor,start,landing,dir)!=null) throw new AssertionError("closed window selected");
        assertBarrier(start,landing);
        boolean wall=false;
        for (int dx=-8;dx<=8 && !wall;dx++) for (int dy=-8;dy<=8 && !wall;dy++) {
            var a=player.getCell().getGridSquare(start.getX()+dx,start.getY()+dy,0);
            if (!free(a)) continue;
            var b=a.getAdjacentSquare(IsoDirections.E);
            if (!free(b) || !a.isWallTo(b) || a.getHoppableTo(b)!=null || a.getWindowTo(b)!=null || a.getDoorTo(b)!=null) continue;
            assertBarrier(a,b);wall=true;
        }
        if (!wall) throw new AssertionError("no solid wall near test window");
        place(actor,start);
        place(zombie,start.getAdjacentSquare(dir.Rot180()));
        if (trial==2) {
            window.setSmashed(true);
            window.setGlassRemoved(false);
            if (edge.invoke(null,actor,start,landing,dir)!=null) throw new AssertionError("broken window with shards selected");
            window.setGlassRemoved(true);
            if (edge.invoke(null,actor,start,landing,dir)!=window) throw new AssertionError("cleared window unavailable");
            System.out.println("TERRAIN shards vetoed, cleared frame usable");
        } else {
            window.ToggleWindow(player);
            if (!window.isOpen()) throw new AssertionError("window did not reopen");
        }
        System.out.println("TERRAIN closed window and solid wall vetoes passed");
    }

    private static void start(IsoPlayer player) throws Exception {
        var ctor=WildSurvivor.class.getDeclaredConstructor(IsoGridSquare.class,se.krka.kahlua.vm.KahluaTable.class,boolean.class,boolean.class);
        ctor.setAccessible(true);
        actor=ctor.newInstance(player.getCurrentSquare(),LuaManager.platform.newTable(),false,false);

        actor.setInvulnerable(true);
        actor.setPrimaryHandItem(actor.getInventory().AddItem("Base.Hammer"));
        dir=IsoDirections.N;
        zombie=spawn(player.getCurrentSquare());
        choose(player);
        if (window!=null) blockedEdges(player);
        zombie.spotted(actor,true);
        zombie.setTarget(actor);
        zombie.pathToCharacter(actor);

        field("attackDelay").setFloat(actor,2f);
        if (trial == 4) field("recoverySamples").setInt(actor, 10);
        fresh=zombie.getHealth();ticks=0;vaulted=cleared=fell=climbStarted=groundWindup=false;
        System.out.println("TERRAIN start "+trial+" "+start.getX()+","+start.getY()+" dir="+dir+" window="+(window!=null && window.isOpen()));
    }

    private static void impactVetoes() throws Exception {
        var impact=WildSurvivor.class.getDeclaredMethod("landStrike");
        impact.setAccessible(true);
        var pending=field("pendingStrike");
        var ground=field("groundSwing");
        var route=field("crossing");
        Object original=route.get(actor);
        float hp=zombie.getHealth();
        String outcome=window==null ? "ClimbFenceOutcome" : "ClimbWindowOutcome";
        String previous=zombie.getVariableString(outcome);
        zombie.setVariable(outcome,"lunge");
        impact.invoke(actor);
        if (zombie.getHealth()!=hp || route.get(actor)!=null) throw new AssertionError("lunge did not cancel ground attack");
        zombie.setVariable(outcome,previous);
        var crowd=spawn(landing);
        if (!landing.getMovingObjects().contains(crowd)) throw new AssertionError("crowd missing from landing");
        route.set(actor,original);pending.set(actor,zombie);ground.setBoolean(actor,true);
        impact.invoke(actor);
        if (zombie.getHealth()!=hp || route.get(actor)!=null) throw new AssertionError("crowd did not cancel ground attack");
        int side = actor.getX() - actor.getXi() >= .5f ? 1 : -1;
        float x = actor.getXi() + (side == 1 ? 2.05f : -1.05f);
        crowd.setPosition(x, actor.getY(), actor.getZ());
        crowd.setCurrentSquareFromPosition();
        crowd.setMovingSquareNow();
        crowd.setVariable("ClimbFenceOutcome","lunge");
        if (Math.abs(actor.getXi() - crowd.getXi()) != 2 || actor.DistToSquared(crowd) >= 4f) throw new AssertionError("second-ring setup");
        route.set(actor,original);pending.set(actor,zombie);ground.setBoolean(actor,true);
        impact.invoke(actor);
        if (zombie.getHealth()!=hp || route.get(actor)!=null) throw new AssertionError("second-ring lunge did not cancel ground attack");
        crowd.removeFromWorld();crowd.removeFromSquare();
        route.set(actor,original);pending.set(actor,zombie);ground.setBoolean(actor,true);
        vetoesChecked=true;
        System.out.println("TERRAIN lunge and crowded landing vetoes passed");
    }

    private static void disposeActors() {
        actor.removeFromWorld();
        actor.removeFromSquare();
        zombie.removeFromWorld();
        zombie.removeFromSquare();
        actor = null;
    }

    public static int tick(IsoPlayer player) {
        try {
            if (actor==null) start(player);
            ticks++;
            if ((window==null ? "climbfence" : "climbwindow").equals(actor.getAnimationStateName())) vaulted=true;
            if (trial == 4 && ticks > 1 && field("sprinting").getBoolean(actor)) {
                if (vaulted || field("crossing").get(actor) != null) throw new AssertionError("recovery started a terrain crossing");
                disposeActors();
                System.out.println("TERRAIN withdrawal retained priority over an open window");
                return 1;
            }
            if (trial == 3 && vaulted) {
                if (!closedDuringVault) {
                    if (actor.getCurrentSquare() != start) throw new AssertionError("too late to close the window");
                    window.ToggleWindow(player);
                    closedDuringVault = true;
                }
                if (actor.getCurrentSquare() != start) throw new AssertionError("crossed newly closed window");
                if (field("crossing").get(actor) == null) {
                    if (window.isOpen() || zombie.getHealth() != fresh) throw new AssertionError("blocked route persisted");
                    disposeActors();
                    System.out.println("TERRAIN closing window during vault abandoned cached route");
                    trial++;
                    return 0;
                }
            }
            if (vaulted && actor.getCurrentSquare()==clear) cleared=true;
            if (zombie.isCurrentState(window == null ? ClimbOverFenceState.instance() : ClimbThroughWindowState.instance())) climbStarted = true;
            if (climbStarted && cleared && zombie.getCurrentSquare() == landing && zombie.isOnFloor()) fell = true;
            boolean pendingGround = fell && zombie.isOnFloor() && zombie.getCurrentSquare() == landing
                    && field("groundSwing").getBoolean(actor) && field("pendingStrike").get(actor) == zombie;
            if (!vetoesChecked && pendingGround) impactVetoes();
            if (zombie.getHealth()<fresh) {
                if (!vaulted || !cleared || !fell || !groundWindup || zombie.getAttackedBy()!=actor) throw new AssertionError("ground hit lacked a crossing, fall or survivor windup");
                System.out.println("TERRAIN ground strike "+trial+" remaining="+zombie.getHealth());
                disposeActors();
                if (++trial==3 && !vetoesChecked) throw new AssertionError("no ground attack checked at impact");
                return 0;
            }
            groundWindup = pendingGround;
            if (ticks > 750) throw new AssertionError("trial " + trial + " timed out: resident "
                    + actor.getAnimationStateName() + ", pursuer " + zombie.getCurrentStateName()
                    + ", cleared " + cleared + ", fell " + fell);
            return 0;
        } catch (Throwable ex) {
            ex.printStackTrace();
            return -1;
        }
    }
}
