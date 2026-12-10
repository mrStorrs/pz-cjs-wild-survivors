package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.characters.*;
import zombie.iso.*;
import zombie.VirtualZombieManager;

@Exposer.LuaClass
public final class KitingTrial {
    private static WildSurvivor actor;
    private static boolean incomingVerified;
    private static final IsoZombie[] pack = new IsoZombie[4];
    private static final float[] lastHealth = new float[4];
    private static final boolean[] dead = new boolean[4];
    private static int trial, hits, wins, frames, shoves, maxPursuing, totalShoves;
    private static float totalRetreat;
    private static float lastShove, lastX, lastY, retreat;
    private static Field shoveDelay, backpedaling;

    private static IsoGridSquare street(IsoPlayer player) {
        for (int radius = 0; radius < 24; radius++) {
            for (int dx = -radius; dx <= radius; dx++) for (int dy = -radius; dy <= radius; dy++) {
                if (Math.max(Math.abs(dx), Math.abs(dy)) != radius) continue;
                var sq = player.getCell().getGridSquare(player.getXi()+dx,player.getYi()+dy,0);
                if (sq == null || sq.getFloor()==null) continue;
                var name = sq.getFloor().getSprite().getName();
                if (name==null || !name.contains("street")) continue;
                boolean usable = true;
                for (int x=-4; x<=4 && usable; x++) for (int y=-2; y<=2; y++) {
                    var s=player.getCell().getGridSquare(sq.getX()+x,sq.getY()+y,0);
                    if (s==null || !s.isOutside() || !s.isSolidFloor() || !s.isFree(false)
                            || (x<4 && s.testCollideAdjacent(player,1,0,0)) || (y<2 && s.testCollideAdjacent(player,0,1,0))
                            || s.isVehicleIntersecting()) { usable=false; break; }
                }
                if (usable) return sq;
            }
        }
        throw new AssertionError("No paved open street in loaded area");
    }

    private static void start(IsoPlayer player) throws Exception {
        var sq=street(player);
        var constructor=WildSurvivor.class.getDeclaredConstructor(IsoGridSquare.class, se.krka.kahlua.vm.KahluaTable.class, boolean.class, boolean.class);
        constructor.setAccessible(true);
        actor=constructor.newInstance(sq,zombie.Lua.LuaManager.platform.newTable(),trial%2==0,false);
        actor.setPosition(sq.getX()+.5f,sq.getY()+.5f);
        actor.setCurrentSquareFromPosition();
        actor.setPrimaryHandItem(actor.getInventory().AddItem("Base.Hammer"));
        shoveDelay=WildSurvivor.class.getDeclaredField("shoveDelay"); shoveDelay.setAccessible(true);
        backpedaling=WildSurvivor.class.getDeclaredField("backpedaling"); backpedaling.setAccessible(true);
        for (int i=0;i<4;i++) {
            var manager=VirtualZombieManager.instance;
            manager.choices.clear();
            var zs=player.getCell().getGridSquare(sq.getX()+ (i<2 ? 1:3), sq.getY()+(i%2),0);
            manager.choices.add(zs);
            var z=manager.createRealZombieAlways(IsoDirections.W,false);
            z.speedType=IsoZombie.SPEED_SHAMBLER; z.doZombieSpeed(IsoZombie.SPEED_SHAMBLER);
            z.setPosition(zs.getX()+.45f,zs.getY()+(i%2==0 ? .45f : .05f));
            z.setCurrentSquareFromPosition();
            z.spotted(actor,true);
            z.timeSinceSeenFlesh=0f;
            z.setTarget(actor);
            z.pathToCharacter(actor);
            pack[i]=z; dead[i]=false; lastHealth[i]=z.getHealth();
            if (z.getHealth()<1.5f || z.getHealth()>2.1f) throw new AssertionError("abnormal starting HP "+z.getHealth());
        }
        trial++;
        hits=frames=shoves=maxPursuing=0; retreat=lastShove=0; lastX=actor.getX(); lastY=actor.getY();
        System.out.println("KITETRIAL start "+trial+" at "+sq.getX()+","+sq.getY());
    }

    private static void cleanup() {
        for (int i=0;i<4;i++) if (!dead[i]) { pack[i].removeFromWorld(); pack[i].removeFromSquare(); }
        if (!actor.isDead()) { actor.removeFromWorld(); actor.removeFromSquare(); }
        actor=null;
    }

    private static int verifyIncoming(IsoPlayer player) throws Exception {
        if (actor==null) {
            start(player);
            actor.setPrimaryHandItem(null);
        }
        actor.setPosition(lastX,lastY);
        actor.setCurrentSquareFromPosition();
        if (actor.getHealth()<2f) {
            System.out.println("KITETRIAL stationary control bitten after "+frames+" ticks");
            cleanup();
            trial=0;
            incomingVerified=true;
        } else if (++frames>900) {
            throw new AssertionError("four zombies could not hurt an unarmed resident standing still");
        }
        return 0;
    }

    public static int tick(IsoPlayer player) throws Exception {
        if (!incomingVerified) return verifyIncoming(player);
        if (actor==null) { start(player); return 0; }
        frames++;
        int killed=0, pursuing=0;
        for (int i=0;i<4;i++) {
            if (!dead[i]) {
                if (pack[i].getTarget()==actor) pursuing++;
                float hp=pack[i].getHealth();
                if (hp<lastHealth[i]) hits++;
                lastHealth[i]=hp;
                dead[i]=pack[i].isDead() || hp<=0;
            }
            if (dead[i]) killed++;
        }
        if (frames>10) maxPursuing=Math.max(maxPursuing,pursuing);
        float shove=shoveDelay.getFloat(actor);
        if (shove>lastShove && "shove".equals(actor.getAnimationStateName())) {
            for (int i=0;i<4;i++) {
                if (!dead[i] && pack[i].isStaggerBack()) { shoves++; break; }
            }
        }
        lastShove=shove;
        if (backpedaling.getBoolean(actor)) retreat+=Math.hypot(actor.getX()-lastX, actor.getY()-lastY);
        lastX=actor.getX(); lastY=actor.getY();
        if (killed<4 && !actor.isDead() && frames<2400) return 0;
        if (killed==4 && hits>=8 && hits<=12 && !actor.isDead() && maxPursuing==4) wins++;
        totalRetreat+=retreat; totalShoves+=shoves;
        System.out.printf("KITETRIAL result %d kills=%d hits=%d hp=%.2f shoves=%d retreat=%.2f pursuing=%d ticks=%d wins=%d%n",
                trial,killed,hits,actor.getHealth(),shoves,retreat,maxPursuing,frames,wins);
        cleanup();
        return trial<5 ? 0 : wins>=3 && totalShoves>0 && totalRetreat>1f ? 1 : -1;
    }
}
