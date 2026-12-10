package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.VirtualZombieManager;
import zombie.characters.*;
import zombie.iso.*;

@Exposer.LuaClass
public final class EscapeTrial {
    private static WildSurvivor actor;
    private static final IsoZombie[] pack = new IsoZombie[10];
    private static int ticks, escapedAt, firstHidden, addedAt, recoveredAt;
    private static int zx, zy;
    private static float startX, startY, lastX, lastY, fastest;
    private static Field recovery;
    private static zombie.iso.areas.IsoBuilding homeBuilding;
    private static boolean sprinted;

    private static boolean walkable(IsoGridSquare s) {
        return s != null && s.isOutside() && s.isSolidFloor() && s.isFree(false) && !s.isVehicleIntersecting();
    }

    private static boolean blocked(IsoGridSquare a, IsoGridSquare b) {
        return LosUtil.lineClear(a.getCell(),a.getX(),a.getY(),0,b.getX(),b.getY(),0,false)==LosUtil.TestResults.Blocked;
    }

    private static IsoGridSquare chooseCorner(IsoPlayer player) {
        var cell=player.getCell();
        for (int r=2;r<38;r++) for (int x=-r;x<=r;x++) for (int y=-r;y<=r;y++) {
            if (Math.max(Math.abs(x),Math.abs(y))!=r) continue;
            var s=cell.getGridSquare(player.getXi()+x,player.getYi()+y,0);
            if (!walkable(s)) continue;
            for (int ax=-1;ax<=1;ax++) for (int ay=-1;ay<=1;ay++) {
                if (Math.abs(ax)+Math.abs(ay)!=1) continue;
                var near=cell.getGridSquare(s.getX()+ax,s.getY()+ay,0);
                var far=cell.getGridSquare(s.getX()+2*ax,s.getY()+2*ay,0);
                var rear=cell.getGridSquare(s.getX()+3*ax,s.getY()+3*ay,0);
                if (!walkable(near) || !walkable(far) || !walkable(rear) || far.testCollideAdjacent(player,ax,ay,0)
                        || s.testCollideAdjacent(player,ax,ay,0)
                        || near.testCollideAdjacent(player,ax,ay,0) || blocked(s,far)) continue;
                boolean frontage=true;
                for (int d=1;d<=2;d++) for (int side=-1;side<=1;side++) {
                    var lane=cell.getGridSquare(s.getX()+d*ax-side*ay,s.getY()+d*ay+side*ax,0);
                    if (!walkable(lane) || blocked(s,lane)) frontage=false;
                }
                if (!frontage) continue;
                for (int dx=-1;dx<=1;dx++) for (int dy=-1;dy<=1;dy++) {
                    if (ax*dx+ay*dy>0 || dx==0 && dy==0) continue;
                    var step=cell.getGridSquare(s.getX()+dx,s.getY()+dy,0);
                    var end=cell.getGridSquare(s.getX()+2*dx,s.getY()+2*dy,0);
                    if (walkable(step) && walkable(end) && !s.testCollideAdjacent(player,dx,dy,0)
                            && !step.testCollideAdjacent(player,dx,dy,0) && blocked(far,end)) {
                        zx=ax; zy=ay;
                        return s;
                    }
                }
            }
        }
        throw new AssertionError("no exterior corner near player");
    }

    private static void add(int i) {
        var manager=VirtualZombieManager.instance;
        int distance=1+(i/3)%2;
        int side=i%3-1;
        var s=actor.getCell().getGridSquare((int)startX+zx*distance-zy*side,(int)startY+zy*distance+zx*side,0);
        manager.choices.clear();
        manager.choices.add(s);
        var z=manager.createRealZombieAlways(IsoDirections.W,false);
        z.speedType=IsoZombie.SPEED_SHAMBLER;
        z.doZombieSpeed(IsoZombie.SPEED_SHAMBLER);
        z.setPosition(s.getX()+.32f+.05f*(i%4),s.getY()+.45f+.04f*(i%3));
        z.setCurrentSquareFromPosition();
        z.spotted(actor,true);
        z.setTarget(actor);
        z.pathToCharacter(actor);
        pack[i]=z;
    }

    public static int tick(IsoPlayer player) throws Exception {
        if (++ticks>1600) throw new AssertionError("escape timed out: added="+addedAt+" flee="+escapedAt+" occlusion="+firstHidden+" return="+recoveredAt+" travel="+Math.hypot(actor.getX()-startX,actor.getY()-startY));
        if (actor==null) {
            var s=chooseCorner(player);
            var home=zombie.Lua.LuaManager.platform.newTable();
            for (int radius=1;radius<=10 && homeBuilding==null;radius++) {
                for (int x=-radius;x<=radius && homeBuilding==null;x++) for (int y=-radius;y<=radius;y++) {
                    var nearby=s.getCell().getGridSquare(s.getX()+x,s.getY()+y,0);
                    if (nearby!=null && nearby.getBuilding()!=null && nearby.getBuilding().getDef()!=null) {
                        homeBuilding=nearby.getBuilding();
                        break;
                    }
                }
            }
            if (homeBuilding==null) throw new AssertionError("missing actual test home");
            home.rawset("homeX",(double)homeBuilding.getDef().getX());
            home.rawset("homeY",(double)homeBuilding.getDef().getY());
            var ctor=WildSurvivor.class.getDeclaredConstructors()[0];
            ctor.setAccessible(true);
            actor=(WildSurvivor)ctor.newInstance(s,home,false,false);
            actor.setPosition(s.getX()+.5f,s.getY()+.5f);
            actor.setCurrentSquareFromPosition();
            actor.setPrimaryHandItem(actor.getInventory().AddItem("Base.Hammer"));
            startX=lastX=actor.getX(); startY=lastY=actor.getY();
            recovery=WildSurvivor.class.getDeclaredField("recoverySamples"); recovery.setAccessible(true);
            for (int i=0;i<4;i++) add(i);
            System.out.println("ESCAPETRIAL four at "+s.getX()+","+s.getY());
            return 0;
        }
        if (actor.isDead()) throw new AssertionError("died after "+ticks+" ticks, flee="+escapedAt+" hidden="+firstHidden
                +" distance="+Math.hypot(actor.getX()-startX,actor.getY()-startY));
        if (ticks==10) {
            for (int i=4;i<10;i++) add(i);
            addedAt=ticks;
        }
        if (recovery.getInt(actor)>0) {
            if (escapedAt==0) escapedAt=ticks;
            var cell=actor.getCell();
            var prev=cell.getGridSquare((int)lastX,(int)lastY,0);
            int dx=actor.getXi()-(int)lastX,dy=actor.getYi()-(int)lastY;
            if (Math.abs(dx)>1 || Math.abs(dy)>1 || (dx!=0 || dy!=0) && prev.testCollideAdjacent(actor,dx,dy,0)) throw new AssertionError("crossed blocked edge");
            fastest=Math.max(fastest,(float)Math.hypot(actor.getX()-lastX,actor.getY()-lastY));
            if (firstHidden==0) for (var z:pack) if (z!=null && z.getCurrentSquare()!=null && blocked(z.getCurrentSquare(),actor.getCurrentSquare())) {firstHidden=ticks; break;}
            sprinted |= actor.isSprinting();
            if (actor.getCurrentSquare().getBuilding()==homeBuilding) throw new AssertionError("led pack home");
        } else if (escapedAt!=0 && recoveredAt==0) {
            recoveredAt=ticks;
            if (firstHidden==0 || ticks-firstHidden<50 || !sprinted || actor.DistToSquared(startX,startY)<9f)
                throw new AssertionError("incomplete escape: hidden="+firstHidden+" recover="+ticks+" fastest="+fastest);
            for (var z:pack) if (z.getTarget()==actor && actor.DistToSquared(z)<64f)
                throw new AssertionError("returned with pursuers");
            System.out.println("ESCAPETRIAL recovered ticks="+ticks+" flee="+escapedAt+" hidden="+firstHidden+" travel="+Math.hypot(actor.getX()-startX,actor.getY()-startY)+" peakStep="+fastest);
            return 1;
        }
        lastX=actor.getX(); lastY=actor.getY();
        return 0;
    }
}
