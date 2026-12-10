package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.util.ArrayList;
import zombie.VirtualZombieManager;
import zombie.characters.*;
import zombie.iso.*;

public final class ThreatGameProbe {
    private static void check(boolean result, String message) {
        if (!result) throw new AssertionError(message);
    }

    private static IsoGridSquare street(WildSurvivor npc) {
        var cell = npc.getCell();
        for (int xx = -20; xx <= 20; xx++) {
            for (int yy = -20; yy <= 20; yy++) {
                int x = npc.getXi()+xx, y = npc.getYi()+yy;
                boolean clear = true;
                for (int dx = -3; dx <= 3 && clear; dx++) {
                    for (int dy = -3; dy <= 3; dy++) {
                        var s = cell.getGridSquare(x+dx,y+dy,npc.getZi());
                        if (s == null || !s.isOutside() || !s.isFree(false) || !s.isSolidFloor()
                              || (dx < 3 && s.testCollideAdjacent(npc,1,0,0)) || (dy < 3 && s.testCollideAdjacent(npc,0,1,0))) { clear=false; break; }
                    }
                }
                if (clear) return cell.getGridSquare(x,y,npc.getZi());
            }
        }
        throw new AssertionError("no open test street");
    }

    private static IsoZombie spawn(WildSurvivor npc, ArrayList<IsoZombie> group, int dx, int dy, boolean pursuing) {
        var square = npc.getCell().getGridSquare(npc.getXi()+dx,npc.getYi()+dy,npc.getZi());
        var manager = VirtualZombieManager.instance;
        manager.choices.clear();
        manager.choices.add(square);
        var z = manager.createRealZombieAlways(IsoDirections.W, false);
        z.setPosition(square.getX()+.5f,square.getY()+.5f);
        z.setCurrentSquareFromPosition();
        z.setLastX(z.getX()); z.setLastY(z.getY());
        z.speedType=IsoZombie.SPEED_SHAMBLER; z.running=false;
        z.setTarget(pursuing ? npc : null);
        group.add(z);
        return z;
    }

    public static boolean verify(WildSurvivor npc, IsoPlayer player) throws Exception {
        var assess=WildSurvivor.class.getDeclaredMethod("assessThreats"); assess.setAccessible(true);
        var decide=WildSurvivor.class.getDeclaredMethod("decide",IsoPlayer.class); decide.setAccessible(true);
        var response=WildSurvivor.class.getDeclaredField("response"); response.setAccessible(true);
        var destination=WildSurvivor.class.getDeclaredField("destination"); destination.setAccessible(true);
        var group=new ArrayList<IsoZombie>();
        float x=npc.getX(), y=npc.getY();
        var prev=destination.get(npc);
        float health=npc.getHealth();
        var street=street(npc);
        try {
            npc.setPosition(street.getX()+.5f,street.getY()+.5f);
            npc.setCurrentSquareFromPosition();
            var idle=spawn(npc,group,3,0,false);
            check(assess.invoke(npc)==null && response.get(npc).toString().equals("ROUTINE"),"idle group interrupted routine");
            idle.setTarget(npc);
            spawn(npc,group,2,0,true);
            check(assess.invoke(npc)!=null && response.get(npc).toString().equals("ENGAGE"),"two shamblers not routine");
            npc.setHealth(.8f);
            assess.invoke(npc);
            check(response.get(npc).toString().equals("KITE"),"injury ignored");
            npc.setHealth(health);
            float fatigue=npc.getStats().get(CharacterStat.FATIGUE);
            npc.getStats().set(CharacterStat.FATIGUE,.85f);
            assess.invoke(npc);
            npc.getStats().set(CharacterStat.FATIGUE,fatigue);
            check(response.get(npc).toString().equals("KITE"),"fatigue ignored");
            var sprinter=spawn(npc,group,3,1,true);
            sprinter.speedType=IsoZombie.SPEED_SPRINTER;
            spawn(npc,group,2,1,true);
            check(assess.invoke(npc)==sprinter && response.get(npc).toString().equals("KITE"),"four frontal threats or sprint priority");
            decide.invoke(npc,player);
            var step=(IsoGridSquare)destination.get(npc);
            check(step!=null && step.getX()>npc.getXi(),"ready survivor did not approach lead zombie");
            var recovery=WildSurvivor.class.getDeclaredField("attackDelay"); recovery.setAccessible(true);
            recovery.setFloat(npc,1f);
            decide.invoke(npc,player);
            step=(IsoGridSquare)destination.get(npc);
            check(step!=null && step.getX()<npc.getXi(),"recovering survivor did not give ground");
            recovery.setFloat(npc,0f);
            for (var z:group) z.setTarget(null);
            idle.setTarget(npc);
            spawn(npc,group,-2,0,true);
            assess.invoke(npc);
            check(response.get(npc).toString().equals("KITE"),"opposing pair failed to trigger reposition");
            for (var z:group) z.setTarget(npc);
            spawn(npc,group,2,-1,true);
            assess.invoke(npc);
            check(response.get(npc).toString().equals("SPLIT"),"six closers failed to trigger split");
            for (int i=0;i<3;i++) spawn(npc,group,1,1,true);
            assess.invoke(npc);
            check(response.get(npc).toString().equals("WITHDRAW"),"nine closers failed to trigger withdrawal");
            var overflow=spawn(npc,group,0,0,true);
            overflow.setNoTeeth(false);
            overflow.setVariable("AttackDidDamage",false);
            var slots=WildSurvivor.class.getDeclaredField("pursuerCount"); slots.setAccessible(true);
            check(slots.getInt(npc)==9,"pursuit table was not full");
            npc.receiveBite(overflow);
            float afterOverflow=npc.getHealth();
            npc.receiveBite(overflow);
            check(afterOverflow<health && npc.getHealth()==afterOverflow && slots.getInt(npc)==9,
                    "overflow bite was lost, duplicated or grew pursuit table");
            npc.setHealth(health);
            for (var z:group) { z.removeFromWorld(); z.removeFromSquare(); }
            group.clear();
            for (int[] offset : new int[][]{{2,0},{-2,0},{0,2},{0,-2}}) {
                var z=spawn(npc,group,offset[0],offset[1],true);
                z.setPosition(npc.getX()+.8f*offset[0],npc.getY()+.8f*offset[1]);
                z.setCurrentSquareFromPosition();
            }
            decide.invoke(npc,player);
            check(destination.get(npc)==null,"walked into grab range when no safe exit remained");
            var flight=WildSurvivor.class.getDeclaredField("recoverySamples"); flight.setAccessible(true);
            var strike=WildSurvivor.class.getDeclaredField("pendingStrike"); strike.setAccessible(true);
            var close=group.get(0);
            close.setPosition(npc.getX()+.8f,npc.getY()); close.setCurrentSquareFromPosition();
            recovery.setFloat(npc,0f);
            flight.setInt(npc,10);
            decide.invoke(npc,player);
            check(destination.get(npc)==null && strike.get(npc)==close,"trapped resident failed to defend");
            for (int i=group.size()-1;i>0;i--) {
                var z=group.remove(i); z.removeFromWorld(); z.removeFromSquare();
            }
            decide.invoke(npc,player);
            check(destination.get(npc)!=null && strike.get(npc)==null && flight.getInt(npc)>0,"resident did not resume escape");
            var twoSteps=WildSurvivor.class.getDeclaredMethod("safeSecondStep",float.class,boolean.class);
            twoSteps.setAccessible(true);
            check(!(boolean)twoSteps.invoke(null,1.4f*1.4f,false) && (boolean)twoSteps.invoke(null,7f,true),
                    "second stride allowed approach within grab range");
            flight.setInt(npc,0);
            recovery.setFloat(npc,0f);
            for (var z:group) { z.removeFromWorld(); z.removeFromSquare(); }
            group.clear();
            var front=spawn(npc,group,1,0,true);
            front.setHealth(.05f);
            var rear=spawn(npc,group,-3,0,true);
            decide.invoke(npc,player);
            var pending=WildSurvivor.class.getDeclaredField("pendingStrike"); pending.setAccessible(true);
            check(pending.get(npc)==null && front.getHealth()==.05f,"unsafe finish attempted with flank closing");
            rear.removeFromWorld(); rear.removeFromSquare(); group.remove(rear);
            decide.invoke(npc,player);
            check(pending.get(npc)==front,"did not reengage after flank cleared");
            var land=WildSurvivor.class.getDeclaredMethod("landStrike"); land.setAccessible(true);
            land.invoke(npc);
            check(front.isDead(),"did not finish wounded lead after flank cleared");
            group.remove(front);
            recovery.setFloat(npc,0f);
            return true;
        } finally {
            for (var z:group) { z.removeFromWorld(); z.removeFromSquare(); }
            npc.setHealth(health);
            npc.setPosition(x,y);
            npc.setCurrentSquareFromPosition();
            destination.set(npc,prev);
        }
    }
}
