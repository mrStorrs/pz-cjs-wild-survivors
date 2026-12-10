package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import me.zed_0xff.zombie_buddy.Exposer;
import me.zed_0xff.zombie_buddy.Patch;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.VirtualZombieManager;
import zombie.characters.IsoPlayer;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.objects.IsoBarricade;
import zombie.iso.objects.IsoDoor;
import zombie.iso.objects.IsoWindow;
import zombie.world.moddata.GlobalModData;

@Exposer.LuaClass
@Patch(className="com.cjstorrs.wildsurvivors.HomeSecurity",methodName="advance",strictMatch=true)
public final class SecurityGameProbe {
    private static final int[] DX={0,1,0,-1}, DY={-1,0,1,0};
    private static final ThreadMXBean clock=ManagementFactory.getThreadMXBean();
    private static final long[] samples=new long[256];
    private static long started;
    private static int count,ticks;
    private static WildSurvivor actor;
    private static IsoDoor door;
    private static IsoWindow window, guardWindow;
    private static Object run,job;
    private static KahluaTable home;
    private static boolean began, sawMeal;
    private static int bagSize;
    private static IsoGridSquare entrance;

    public static void begin() { started=clock.getCurrentThreadCpuTime(); }
    public static void end() { if(count<samples.length) samples[count++]=clock.getCurrentThreadCpuTime()-started; }
    @Patch.OnEnter public static void enter(@Patch.Argument(0) WildSurvivor a) { SecurityGameProbe.begin(); }
    @Patch.OnExit public static void exit() { SecurityGameProbe.end(); }

    private static Field field(Class<?> type,String name) throws Exception {
        Field f=type.getDeclaredField(name); f.setAccessible(true); return f;
    }

    private static Method method(Class<?> type,String name,Class<?>... args) throws Exception {
        var m=type.getDeclaredMethod(name,args); m.setAccessible(true); return m;
    }

    private static void check(boolean value,String text) { if(!value) throw new AssertionError(text); }

    private static IsoGridSquare adjacent(IsoGridSquare from,int dir) {
        return from.getCell().getGridSquare(from.getX()+DX[dir],from.getY()+DY[dir],0);
    }

    private static IsoGridSquare choose(IsoPlayer player) {
        for (int r=4;r<=32;r++) for (int x=-r;x<=r;x++) for(int y=-r;y<=r;y++) {
            if (Math.max(Math.abs(x),Math.abs(y))!=r) continue;
            var here=player.getCell().getGridSquare(player.getXi()+x,player.getYi()+y,0);
            if (here==null || here.getBuildingDef()==null || !here.isFree(false) || here.getRoom()==null) continue;
            door=null;
            for(int d=0;d<4;d++) {
                var out=adjacent(here,d);
                if(out!=null && out.isOutside() && out.isSolidFloor() && out.isFree(false) && here.getDoorTo(out) instanceof IsoDoor found
                        && !found.isBarricaded() && !found.isObstructed() && IsoDoor.getDoubleDoorIndex(found)<0
                        && IsoDoor.getGarageDoorIndex(found)<0) {door=found;break;}
            }
            if(door==null) continue;
            // Use the same room's actual windows. Supply an open curtain for the observation if the map has none.
            boolean found=false;
            for(int ray=0;ray<4;ray++) {
                var s=here;
                for(int n=0;n<=4;n++) {
                    for(int d=0;d<4;d++) {
                        var out=adjacent(s,d);
                        if(out==null || !out.isOutside() || out.getBuildingDef()!=null) continue;
                        var w=s.getWindowTo(out);
                        if(w==null || w.isBarricaded() || w.isOpen() || w.haveSheetRope() || !w.isBarricadeAllowed()) continue;
                        if(w.HasCurtains()==null) w.addSheet(null);
                        if(w.HasCurtains()!=null && !w.HasCurtains().isCurtainOpen()) w.HasCurtains().ToggleDoorSilent();
                        if(w.HasCurtains()!=null) {
                            found=true;
                            guardWindow=w;
                        }
                    }
                    var next=adjacent(s,ray);
                    if(next==null || next.getRoom()!=here.getRoom() || !next.isFree(false)
                            || s.testCollideAdjacent(player,DX[ray],DY[ray],0)) break;
                    s=next;
                }
            }
            if(found) return here;
        }
        throw new AssertionError("No loaded home entrance and eligible window");
    }

    private static void setup(IsoPlayer player) throws Exception {
        var tile=choose(player);
        entrance=tile;
        home=LuaManager.platform.newTable();
        home.rawset("homeX",(double)tile.getBuildingDef().getX());
        home.rawset("homeY",(double)tile.getBuildingDef().getY());
        home.rawset("supplyHomeEstablished",true);
        var constructor=WildSurvivor.class.getDeclaredConstructors()[0];
        constructor.setAccessible(true);
        actor=(WildSurvivor)constructor.newInstance(tile,home,false,false);
        actor.setPosition(tile.getX()+.5f,tile.getY()+.5f,0);
        actor.setCurrentSquareFromPosition();
        run=field(WildSurvivor.class,"supplyRun").get(actor);
        var delivered=method(run.getClass(),"completeOuting");
        var security=field(run.getClass(),"security");
        door.setLocked(false); door.setLockedByKey(false);
        if(!door.isOpen()) door.ToggleDoorSilent();
        var originalBed=player.getBed();
        player.setBed(tile.getFloor());
        delivered.invoke(run);
        check(security.get(run)==null && door.isOpen(),"touched player's home");
        player.setBed(originalBed);
        for(int n=0;n<64;n++) {
            delivered.invoke(run);
            job=security.get(run);
            if(job!=null && field(job.getClass(),"broughtPlank").getBoolean(job)) break;
            job=null;
        }
        check(job!=null && !door.isOpen() && !door.isLocked(),"no funded run or usable closed door");
        bagSize=actor.getInventory().getItems().size();
        var completed = home.rawget("completedOutings");
        check(completed.equals(home.rawget("clothingOuting")) && completed.equals(home.rawget("meleeOuting")),
                "equipment delivery callbacks missed the security outing");
        var duplicate=method(job.getClass(),"afterOuting",WildSurvivor.class,IsoPlayer.class);
        check(duplicate.invoke(null,actor,player)==null,"same completion generated more work");
        var available=method(job.getClass(),"available",IsoWindow.class);
        guardWindow.setMovedThumpable(true);
        check(!(boolean)available.invoke(job,guardWindow),"would modify a player-moved window");
        guardWindow.setMovedThumpable(false);
        var existing=IsoBarricade.AddBarricadeToObject(guardWindow,false);
        existing.addPlank(null,null);
        check(!(boolean)available.invoke(job,guardWindow) && existing.getNumPlanks()==1,"would modify a player's defenses");
        existing.getSquare().RemoveTileObject(existing);
        IsoGridSquare landing=null;
        for(int d=0;d<4;d++) {
            var next=adjacent(tile,d);
            if(next!=null && next.isOutside() && tile.getDoorTo(next)==door) {landing=next;break;}
        }
        check(landing!=null,"missing exterior landing");
        var parkedAt=landing;
        var car=LuaManager.GlobalObject.addVehicleDebug("Base.CarNormal",IsoDirections.E,null,parkedAt);
        check(car!=null,"vehicle fixture missing");
        car.setCurrentSquare(parkedAt);
        if(car.getController()==null) car.createPhysics();
        var polygon=car.getPoly();
        // Fix the test parking footprint wholly on the exterior side of the door.
        polygon.x1=polygon.x4=parkedAt.getX()+.1f;
        polygon.x2=polygon.x3=parkedAt.getX()+.9f;
        polygon.y1=polygon.y2=parkedAt.getY()+.1f;
        polygon.y3=polygon.y4=parkedAt.getY()+.9f;
        car.polyDirty=false;
        if(!parkedAt.getChunk().vehicles.contains(car)) parkedAt.getChunk().vehicles.add(car);
        var destination = field(WildSurvivor.class, "destination");
        Object savedDestination = destination.get(actor);
        destination.set(actor, null);
        try {
            check(parkedAt.isVehicleIntersecting(),"test vehicle missing from exterior chunk");
            check(method(job.getClass(),"exit",IsoGridSquare.class).invoke(null,tile)==null,
                    "accepted vehicle-blocked exterior exit");
            var blocked=job.getClass().getDeclaredConstructor(IsoGridSquare.class,boolean.class);
            blocked.setAccessible(true);
            var pending=blocked.newInstance(tile,true);
            var work=guardWindow.getIndoorSquare();
            field(job.getClass(),"window").set(pending,guardWindow);
            field(job.getClass(),"start").set(pending,tile);
            field(job.getClass(),"workSquare").set(pending,work);
            field(job.getClass(),"working").set(pending,true);
            actor.setPosition(work.getX()+.5f,work.getY()+.5f,0); actor.setCurrentSquareFromPosition();
            check(!(boolean)method(job.getClass(),"advance",WildSurvivor.class,IsoPlayer.class).invoke(pending,actor,player)
                    && !guardWindow.isBarricaded(),"blocked last exit did not prevent barricading");
        } finally {
            destination.set(actor, savedDestination);
            car.permanentlyRemove();
            parkedAt.getChunk().vehicles.remove(car);
            actor.setPosition(tile.getX()+.5f,tile.getY()+.5f,0); actor.setCurrentSquareFromPosition();
        }
        var scan=method(job.getClass(),"inspectRay",WildSurvivor.class,int.class);
        var measureJob=job.getClass().getDeclaredConstructor(IsoGridSquare.class,boolean.class);
        measureJob.setAccessible(true);
        var measured=measureJob.newInstance(tile,false);
        var timings=new long[256];
        for(int i=0;i<timings.length;i++) {
            long start=clock.getCurrentThreadCpuTime();
            scan.invoke(measured,actor,i%4);
            timings[i]=clock.getCurrentThreadCpuTime()-start;
        }
        Arrays.sort(timings);
        System.out.println("SECURITYPROBE room scan n=256 cpu p95ns="+timings[243]+" p99ns="+timings[253]+" maxns="+timings[255]);
        System.out.println("SECURITYPROBE returned indoors "+tile.getX()+","+tile.getY());
    }

    public static int tick(IsoPlayer player) throws Exception {
        if(++ticks>800) throw new AssertionError("security job timed out");
        if(actor==null) {setup(player);return 0;}
        if (field(run.getClass(),"mealSpot").get(run) != null) {
            String phase = field(run.getClass(),"phase").get(run).toString();
            if (phase.equals("EAT") || phase.equals("DRINK")) sawMeal = true;
            check(field(job.getClass(),"window").get(job) == null, "security interrupted a meal");
        }
        var work=(IsoWindow)field(job.getClass(),"window").get(job);
        if(work==null) {
            check(field(run.getClass(),"security").get(run)!=null,"job ended before finding a window");
            return 0;
        }
        if(!began) {
            check(sawMeal,"expected to see resident eat or drink before window work");
            window=work; began=true;
            System.out.println("SECURITYPROBE native window "+work.getSquare().getX()+","+work.getSquare().getY());
        }
        if(field(run.getClass(),"security").get(run)!=null) return 0;
        var board=window.getBarricadeOnSameSquare();
        if(board==null) board=window.getBarricadeOnOppositeSquare();
        check(board!=null && board.getNumPlanks()==1 && window.HasCurtains()!=null && !window.HasCurtains().isCurtainOpen(),
                "actual window, curtain or single board missing");
        check(!door.isLocked() && !door.isBarricaded() && actor.getInventory().getItems().size()==bagSize,
                "changed exit or consumed an item");
        var eligible=method(job.getClass(),"available",IsoWindow.class);
        check(!(boolean)eligible.invoke(job,window),"would alter existing board");
        var outside=window.getIndoorSquare()==window.getSquare()?window.getOppositeSquare():window.getSquare();
        var zm=VirtualZombieManager.instance;
        zm.choices.clear(); zm.choices.add(outside);
        var z=zm.createRealZombieAlways(IsoDirections.W,false);
        z.setPosition(outside.getX()+.5f,outside.getY()+.5f,0); z.setCurrentSquareFromPosition();
        window.setSmashed(true);
        check(window.getThumpableFor(z)==board,"zombie could not select the barricade");
        int initial=board.getHealth();
        board.Thump(z,1);
        int damaged=board.getHealth();
        check(damaged<initial && damaged>0,"native zombie thump caused no plank wear");
        z.removeFromWorld(); z.removeFromSquare();
        var record=GlobalModData.instance.getOrCreate("CJSecurityProbe");
        record.rawset("entranceX",(double)entrance.getX());
        record.rawset("entranceY",(double)entrance.getY());
        record.rawset("windowX",(double)window.getSquare().getX());
        record.rawset("windowY",(double)window.getSquare().getY());
        record.rawset("north",window.isNorth());
        record.rawset("hp",(double)damaged);
        record.rawset("home",home);
        actor.removeFromWorld(); actor.removeFromSquare();
        Arrays.sort(samples,0,count);
        check(count>0,"missing security CPU samples");
        System.out.println("SECURITYPROBE native zombie damaged board "+initial+"->"+damaged+" decision n="+count
                +" p95ns="+samples[count*95/100]+" maxns="+samples[count-1]);
        return 1;
    }

    public static boolean continued(IsoPlayer player) throws Exception {
        var record=GlobalModData.instance.getOrCreate("CJSecurityProbe");
        var here=player.getCell().getGridSquare(((Double)record.rawget("windowX")).intValue(),((Double)record.rawget("windowY")).intValue(),0);
        for(var o:here.getObjects()) {
            if(!(o instanceof IsoWindow w) || w.isNorth()!=(boolean)record.rawget("north")) continue;
            var board=w.getBarricadeOnSameSquare();
            if(board==null) board=w.getBarricadeOnOppositeSquare();
            var home=(KahluaTable)record.rawget("home");
            check(board!=null && board.getNumPlanks()==1 && board.getHealth()==((Double)record.rawget("hp")).intValue()
                    && w.HasCurtains()!=null && !w.HasCurtains().isCurtainOpen()
                    && home.rawget("securedOuting").equals(home.rawget("completedOutings")),"Continue altered secured home");
            var doorTile=player.getCell().getGridSquare(((Double)record.rawget("entranceX")).intValue(),
                    ((Double)record.rawget("entranceY")).intValue(),0);
            var ctor=WildSurvivor.class.getDeclaredConstructors()[0]; ctor.setAccessible(true);
            var restored=(WildSurvivor)ctor.newInstance(doorTile,home,false,true);
            restored.setPosition(doorTile.getX()+.5f,doorTile.getY()+.5f,0); restored.setCurrentSquareFromPosition();
            var routine=field(WildSurvivor.class,"supplyRun").get(restored);
            var pending=field(routine.getClass(),"security");
            check(pending.get(routine)==null && method(pending.getType(),"afterOuting",WildSurvivor.class,IsoPlayer.class)
                    .invoke(null,restored,player)==null,"restored resident recycled an old outing");
            restored.removeFromWorld(); restored.removeFromSquare();
            return true;
        }
        throw new AssertionError("saved window missing");
    }
}
