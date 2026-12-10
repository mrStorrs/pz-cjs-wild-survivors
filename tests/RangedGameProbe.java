package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.VirtualZombieManager;
import zombie.WorldSoundManager;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.inventory.InventoryItem;
import zombie.inventory.types.HandWeapon;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.LosUtil;

@Exposer.LuaClass
public final class RangedGameProbe {
    private static Field field(Class<?> type, String name) throws Exception {
        var f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
    private static Object get(Object obj,String name) throws Exception {
        return field(obj.getClass(),name).get(obj);
    }
    private static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }
    private static Object deliver(WildSurvivor actor, int serial, double hours) throws Exception {
        var home = ResidentGameProbe.home(actor);
        home.rawset("completedOutings", (double)serial);
        var type = Class.forName("com.cjstorrs.wildsurvivors.ResidentRanged",true,actor.getClass().getClassLoader());
        Method grant = type.getDeclaredMethod("onCompleted",WildSurvivor.class,double.class);
        grant.setAccessible(true);
        grant.invoke(null,actor,hours);
        return get(actor,"ranged");
    }
    private static void move(zombie.characters.IsoGameCharacter c,IsoGridSquare sq) {
        c.setPosition(sq.getX()+.5f,sq.getY()+.5f,sq.getZ());
        c.setCurrentSquareFromPosition();
        c.setNextX(c.getX());
        c.setNextY(c.getY());
        c.setLastX(c.getX());
        c.setLastY(c.getY());
    }
    private static void decide(Object kit,IsoZombie target,boolean pressure) throws Exception {
        Method m=kit.getClass().getDeclaredMethod("decide",IsoZombie.class,IsoPlayer.class,boolean.class,boolean.class);
        m.setAccessible(true);
        m.invoke(kit,target,IsoPlayer.getInstance(),false,pressure);
    }
    private static int arrows(WildSurvivor a) {
        return a.getInventory().getNumberOfItem("Fletcher.WoodenArrow");
    }
    public static String verify(WildSurvivor a,IsoPlayer p) throws Exception {
        var home=ResidentGameProbe.home(a);
        var backup=a.getInventory().AddItem("Base.Machete");
        a.setPrimaryHandItem(backup);
        field(a.getClass(),"earnedMeleeTier").setInt(a,3);
        for(int i=0;i<18;i++) check(deliver(a,i,100)==null,"early award");
        var run=get(a,"supplyRun");
        Field phase=field(run.getClass(),"phase");
        @SuppressWarnings({"rawtypes","unchecked"})
        Object unpack=Enum.valueOf((Class)phase.getType(),"UNPACK");
        phase.set(run,unpack);
        var interrupt=run.getClass().getDeclaredMethod("interrupt");
        interrupt.setAccessible(true);
        interrupt.invoke(run);
        check(get(a,"ranged")==null && home.rawget("rangedOuting")==null && ((Double)home.rawget("completedOutings"))==17,
                "interrupted unpack advanced ranged progression");
        var completed=run.getClass().getDeclaredMethod("completeOuting");
        completed.setAccessible(true);
        Object kit=null;
        int serial=17;
        while(kit==null && serial<200) {
            completed.invoke(run);
            serial=((Double)home.rawget("completedOutings")).intValue();
            kit=get(a,"ranged");
        }
        check(kit!=null && arrows(a)==8,"eight real arrows");
        deliver(a,serial,200);
        check(arrows(a)==8 && "Fletcher.SimpleBow".equals(a.getPrimaryHandItem().getFullType()),"duplicate home arrival");
        var cell=p.getCell();
        IsoGridSquare start=null, end=null, blocked=null;
        for(int x=p.getXi()-15;x<=p.getXi()+15 && start==null;x++) for(int y=p.getYi()-15;y<=p.getYi()+15 && start==null;y++) {
            var first=cell.getGridSquare(x,y,0);var last=cell.getGridSquare(x+5,y,0);
            if(first!=null && last!=null && first.isOutside() && last.isOutside() && first.isFree(false) && last.isFree(false)
                    && LosUtil.lineClear(cell,x,y,0,x+5,y,0,false)==LosUtil.TestResults.Clear) {start=first;end=last;}
        }
        check(start!=null,"fixture firing squares");
        move(a,start);p.setInvisible(true);p.setGodMod(true);
        var manager=VirtualZombieManager.instance;manager.choices.clear();manager.choices.add(end);
        var z=manager.createRealZombieAlways(IsoDirections.W,false);move(z,end);z.setHealth(50);
        for(int dx=-5;dx<=5 && blocked==null;dx++)for(int dy=-5;dy<=5 && blocked==null;dy++){
            var sq=cell.getGridSquare(start.getX()+dx,start.getY()+dy,0);
            if(sq!=null && dx*dx+dy*dy>=9 && dx*dx+dy*dy<=64 && sq.isFree(false)
                    && LosUtil.lineClear(cell,start.getX(),start.getY(),0,sq.getX(),sq.getY(),0,false)==LosUtil.TestResults.Blocked) blocked=sq;
        }
        for(int x=p.getXi()-15;blocked==null && x<p.getXi()+15;x++) for(int y=p.getYi()-15;blocked==null && y<p.getYi()+15;y++) {
            var first=cell.getGridSquare(x,y,0);
            var last=cell.getGridSquare(x+4,y,0);
            var sight=LosUtil.lineClear(cell,x,y,0,x+4,y,0,false);
            if(first!=null && last!=null && first.isFree(false) && last.isFree(false) && sight!=LosUtil.TestResults.Clear
                    && sight!=LosUtil.TestResults.ClearThroughOpenDoor) {
                move(a,first);blocked=last;
            }
        }
        check(blocked!=null,"fixture obstructed lane");
        move(z,blocked);decide(kit,z,false);
        check(get(kit,"phase").toString().equals("IDLE") && arrows(a)==8,"obstructed shot");
        move(a,start);move(z,end);
        var bow=(HandWeapon)a.getPrimaryHandItem();
        for(int hit : new int[]{0,100}){
            bow.setHitChance(hit);float before=z.getHealth();
            decide(kit,z,false);decide(kit,z,false);decide(kit,z,false);
            check(get(kit,"phase").toString().equals("RELEASE"),"missing release");
            float after=z.getHealth();
            check(hit==0 ? after==before : after<before,"native hit or miss");
            decide(kit,z,false);
            check(after==z.getHealth(),"duplicate damage");
        }
        check(arrows(a)==6,"one arrow per release");
        double earned=(double)get(kit,"bowSince");
        for(int i=0;i<80;i++)deliver(a,++serial,earned+71);
        check(a.getPrimaryHandItem()==bow,"too early for pistol");
        for(int i=0;i<200 && a.getPrimaryHandItem()==bow;i++)deliver(a,++serial,earned+72);
        var gun=(HandWeapon)a.getPrimaryHandItem();
        check("MarzGuns.M92FS".equals(gun.getFullType()),"pistol not awarded");
        var spare=(InventoryItem)get(kit,"spare");
        check(gun.getMagazineType().equals(spare.getFullType()) && spare.getCurrentAmmoCount()==6,"incompatible spare");
        check(gun.getSoundRadius()<gun.getScriptItem().getSoundRadius(),"unsuppressed radius");
        gun.setHitChance(0);
        int loaded=gun.getCurrentAmmoCount()+(gun.isRoundChambered()?1:0);
        for(int i=0;i<loaded;i++){decide(kit,z,false);decide(kit,z,false);decide(kit,z,false);}
        check(gun.getCurrentAmmoCount()==0 && !gun.isRoundChambered(),"infinite ammunition");
        boolean heard=false;
        for(var sound:WorldSoundManager.instance.soundList)if(sound.source==a && sound.radius==gun.getSoundRadius())heard=true;
        check(heard,"native suppressed world sound");
        decide(kit,z,false);check(get(kit,"phase").toString().equals("RELOAD"),"no reload");
        decide(kit,z,true);check(a.getPrimaryHandItem()==backup && spare.getCurrentAmmoCount()==6,"interrupted reload");
        for(int i=0;i<5;i++)decide(kit,z,false);
        check(spare.getCurrentAmmoCount()==0 && gun.getCurrentAmmoCount()+(gun.isRoundChambered()?1:0)==6,"reload conservation");
        z.removeFromWorld();z.removeFromSquare();
        home.rawset("probeGun",(double)gun.getID());
        home.rawset("probeBackup",(double)backup.getID());
        home.rawset("probeMag",(double)spare.getID());
        return gun.getFullType()+" mag="+spare.getFullType()+" radius="+gun.getSoundRadius()+"/"+gun.getScriptItem().getSoundRadius()+" sound="+gun.getSwingSound()+" arrows="+arrows(a);
    }
    public static boolean secondBow(IsoPlayer player) throws Exception {
        var cell = player.getCell();
        Method place = SupplyRunGameProbe.class.getDeclaredMethod("placeAt",IsoGridSquare.class,IsoGridSquare.class,int.class);
        place.setAccessible(true);
        IsoGridSquare inside = null, outside = null;
        var first = cell.getGridSquare(10830,10135,0).getBuildingDef();
        for (int x=player.getXi()-33; x<=player.getXi()+33 && inside==null; x++) {
            for (int y=player.getYi()-33; y<=player.getYi()+33 && inside==null; y++) {
                var square=cell.getGridSquare(x,y,0);
                if (square==null || square.getBuildingDef()==null) continue;
                var b=square.getBuildingDef();
                if (first.getX()/32==b.getX()/32 && first.getY()/32==b.getY()/32) continue;
                for (var direction: new IsoDirections[]{IsoDirections.N,IsoDirections.S,IsoDirections.W,IsoDirections.E}) {
                    var next=square.getAdjacentSquare(direction);
                    if (next!=null && next.isOutside() && next.isFree(false) && next.isSolidFloor() && player.DistToSquared(next.getX()+.5f,next.getY()+.5f)<32*32) {
                        inside=square;outside=next;break;
                    }
                }
            }
        }
        check(inside!=null,"second occupied sector");
        var a = (WildSurvivor)place.invoke(null,inside,outside,1);
        var backup = a.getInventory().AddItem("Base.Machete");
        a.setPrimaryHandItem(backup);
        field(a.getClass(),"earnedMeleeTier").setInt(a,3);
        for (int i=18;i<200 && get(a,"ranged")==null;i++) deliver(a,i,100);
        check(arrows(a)==8,"bow fixture acquisition");
        var home = ResidentGameProbe.home(a);
        home.rawset("probeBow",(double)a.getPrimaryHandItem().getID());
        home.rawset("probeBackup",(double)backup.getID());
        return true;
    }

    public static boolean restored(WildSurvivor a) throws Exception {
        var home=ResidentGameProbe.home(a);var kit=get(a,"ranged");
        if (home.rawget("probeBow") instanceof Double id)
            return a.getPrimaryHandItem().getID()==id.intValue() && a.getSecondaryHandItem()==a.getPrimaryHandItem()
                    && arrows(a)==8 && a.getWornItems().contains((InventoryItem)get(kit,"rest"));
        var gun=(HandWeapon)get(kit,"weapon");var mag=(InventoryItem)get(kit,"spare");
        return gun.getID()==((Double)home.rawget("probeGun")).intValue() && mag.getID()==((Double)home.rawget("probeMag")).intValue()
                && gun.getCurrentAmmoCount()+(gun.isRoundChambered()?1:0)==6 && mag.getCurrentAmmoCount()==0 && arrows(a)==6
                && gun.getSoundRadius()<gun.getScriptItem().getSoundRadius();
    }
}
