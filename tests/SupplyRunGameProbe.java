package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.CJSWildEncounters;
import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.ArrayList;
import zombie.VirtualZombieManager;
import zombie.characters.IsoZombie;
import zombie.iso.IsoDirections;
import me.zed_0xff.zombie_buddy.Patch;
import me.zed_0xff.zombie_buddy.Exposer;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.characters.IsoPlayer;
import zombie.iso.IsoGridSquare;
import zombie.iso.IsoObject;
import zombie.iso.areas.SafeHouse;
import zombie.iso.objects.IsoDoor;
import zombie.world.moddata.GlobalModData;

@Exposer.LuaClass
@Patch(className="com.cjstorrs.wildsurvivors.SupplyRoute",methodName="search",strictMatch=true)
public class SupplyRunGameProbe {
    private static final long[] samples = new long[2048];
    private static final long[] cpuSamples = new long[samples.length];
    private static final ThreadMXBean threads = ManagementFactory.getThreadMXBean();
    private static int count;
    private static long start, cpuStart;
    private static WildSurvivor first, second;
    private static int firstCount, secondCount;
    public static void resetSamples() { firstCount=0; secondCount=0; count=0; }
    public static int pairSamples() { return Math.min(firstCount,secondCount); }

    public static void startSlice(WildSurvivor actor) {
        if (actor==first) firstCount++;
        if (actor==second) secondCount++;
        cpuStart=threads.getCurrentThreadCpuTime();
        start=System.nanoTime();
    }
    public static void endSlice() {
        if (count<samples.length) {
            samples[count]=System.nanoTime()-start;
            cpuSamples[count++]=threads.getCurrentThreadCpuTime()-cpuStart;
        }
    }
    @Patch.OnEnter public static void enter(@Patch.Argument(0) WildSurvivor actor) { SupplyRunGameProbe.startSlice(actor); }
    @Patch.OnExit public static void exit() { SupplyRunGameProbe.endSlice(); }

    public static String timings() {
        if (count==0) throw new AssertionError("No route search samples");
        Arrays.sort(samples,0,count);
        Arrays.sort(cpuSamples,0,count);
        return "n="+count+" residents="+firstCount+"/"+secondCount+" p95="+samples[count*95/100]+" p99="+samples[count*99/100]+" max="+samples[count-1]
                +" cpu-p95="+cpuSamples[count*95/100]+" cpu-p99="+cpuSamples[count*99/100]+" cpu-max="+cpuSamples[count-1];
    }

    private static Field field(Class<?> type, String name) throws Exception {
        var result = type.getDeclaredField(name);
        result.setAccessible(true);
        return result;
    }

    private static Object run(WildSurvivor actor) throws Exception {
        return field(WildSurvivor.class, "supplyRun").get(actor);
    }

    public static String phase(WildSurvivor actor) throws Exception {
        Object run = run(actor);
        return field(run.getClass(), "phase").get(run).toString();
    }

    public static void ready(WildSurvivor actor) throws Exception {
        Object run = run(actor);
        field(run.getClass(), "nextAttempt").setDouble(run, 0);
    }

    private static final ArrayList<IsoZombie> pursuers = new ArrayList<>(10);

    public static void surround(WildSurvivor actor) {
        var here = actor.getCurrentSquare();
        var positions = new ArrayList<IsoGridSquare>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                var sq = actor.getCell().getGridSquare(here.getX()+dx, here.getY()+dy, 0);
                if (sq != null && sq.isOutside() && sq.isFree(false) && sq.isSolidFloor()
                        && !here.testCollideAdjacent(actor,dx,dy,0)) positions.add(sq);
            }
        }
        if (positions.size()<3) throw new AssertionError("Fixture needs three clear approach squares");
        for (int i=0; i<10; i++) {
            var sq=positions.get(i%positions.size());
            var manager=VirtualZombieManager.instance;
            manager.choices.clear();
            manager.choices.add(sq);
            var z=manager.createRealZombieAlways(IsoDirections.N,false);
            z.setPosition(sq.getX()+0.5f,sq.getY()+0.5f,0);
            z.setCurrentSquareFromPosition();
            z.speedType=IsoZombie.SPEED_SHAMBLER;
            z.doZombieSpeed(IsoZombie.SPEED_SHAMBLER);
            z.setInvulnerable(true);
            z.spotted(actor,true);
            z.setTarget(actor);
            z.pathToCharacter(actor);
            pursuers.add(z);
        }
    }

    public static boolean recovering(WildSurvivor actor) throws ReflectiveOperationException {
        var method=WildSurvivor.class.getDeclaredMethod("breakingContact");
        method.setAccessible(true);
        return (boolean)method.invoke(actor);
    }

    public static void clearStreet() {
        for (var z : pursuers) {
            z.setTarget(null);
            z.removeFromWorld();
            z.removeFromSquare();
        }
        pursuers.clear();
    }

    private static float viewerX, viewerY;

    public static void followInside(WildSurvivor actor, IsoPlayer player) {
        viewerX=player.getX();
        viewerY=player.getY();
        player.setPosition(actor.getX(),actor.getY(),actor.getZ());
        player.setCurrentSquareFromPosition();
    }

    public static void leaveFixtureBuilding(IsoPlayer player) {
        player.setPosition(viewerX,viewerY,0);
        player.setCurrentSquareFromPosition();
    }

    private static IsoObject protectedCupboard;

    public static void reserveCupboard(WildSurvivor actor) throws Exception {
        Object run=run(actor);
        Object route=field(run.getClass(),"route").get(run);
        protectedCupboard=(IsoObject)field(route.getClass(),"cupboard").get(route);
        protectedCupboard.setMovedThumpable(true);
    }

    public static void releaseCupboard() {
        protectedCupboard.setMovedThumpable(false);
        protectedCupboard=null;
    }

    public static boolean checkCupboard(WildSurvivor actor, IsoPlayer player) throws Exception {
        Object run=run(actor);
        Object route=field(run.getClass(),"route").get(run);
        var target=(IsoObject)field(route.getClass(),"cupboard").get(route);
        var b=target.getSquare().getBuildingDef();
        var eligible=route.getClass().getDeclaredMethod("eligibleTarget",zombie.iso.BuildingDef.class,IsoPlayer.class);
        var cupboard=route.getClass().getDeclaredMethod("cupboard",IsoObject.class);
        eligible.setAccessible(true);
        cupboard.setAccessible(true);
        if (!(boolean)eligible.invoke(null,b,player) || !(boolean)cupboard.invoke(null,target)) return false;
        var sq=target.getSquare();
        float dx=sq.getX()+0.5f-actor.getX(), dy=sq.getY()+0.5f-actor.getY();
        var facing=actor.getForwardDirection();
        if ((dx*facing.x+dy*facing.y)/Math.sqrt(dx*dx+dy*dy)<0.9) return false;
        target.setMovedThumpable(true);
        try { if ((boolean)cupboard.invoke(null,target)) return false; }
        finally { target.setMovedThumpable(false); }
        if (!b.isHasBeenVisited()) return false;
        var claim=new SafeHouse(b.getX(),b.getY(),b.getW(),b.getH(),"fixture");
        SafeHouse.getSafehouseList().add(claim);
        try { if ((boolean)eligible.invoke(null,b,player)) return false; }
        finally { SafeHouse.getSafehouseList().remove(claim); }
        var oldBed=player.getBed();
        player.setBed(target);
        try { return !(boolean)eligible.invoke(null,b,player); }
        finally { player.setBed(oldBed); }
    }

    public static boolean protectedAfterSleep(IsoPlayer player) throws Exception {
        var b=player.getCell().getGridSquare(10836,10150,0).getBuildingDef();
        var eligible=Class.forName("com.cjstorrs.wildsurvivors.SupplyRoute").getDeclaredMethod(
                "eligibleTarget",zombie.iso.BuildingDef.class,IsoPlayer.class);
        eligible.setAccessible(true);
        return player.getBed()==null && player.getCurrentSquare().getBuildingDef()!=b
                && !(boolean)eligible.invoke(null,b,player);
    }

    public static void sleepAtFixture(IsoPlayer player) {
        float px=player.getX(),py=player.getY();
        player.setPosition(10836.5f,10150.5f,0);
        player.setCurrentSquareFromPosition();
        player.setBed(null);
        player.setAsleep(true);
        player.setAsleep(false);
        player.setPosition(px,py,0);
        player.setCurrentSquareFromPosition();
    }

    public static WildSurvivor place(IsoPlayer player) throws Exception {
        var cell = player.getCell();
        var best = cell.getGridSquare(10830,10135,0);
        var target = cell.getGridSquare(10836,10150,0);
        var b = best.getBuildingDef();
        b.setHasBeenVisited(true);
        target.getBuildingDef().setHasBeenVisited(true);
        IsoGridSquare returnSquare = null;
        for (int x = 10818; x <= 10852; x++) {
            for (int y = 10124; y <= 10164; y++) {
                var here = cell.getGridSquare(x, y, 0);
                if (here == null || here.getBuildingDef() == null) continue;
                for (int i=0;i<4;i++) {
                    int nx=x+(i==0?-1:i==1?1:0), ny=y+(i==2?-1:i==3?1:0);
                    var out=cell.getGridSquare(nx,ny,0);
                    if (out==null || !(here.getDoorTo(out) instanceof IsoDoor door)) continue;
                    door.setIsLocked(false);
                    door.setLockedByKey(false);
                    if (here==best && out.isOutside()) returnSquare=out;
                }
            }
        }
        if (returnSquare==null) throw new IllegalStateException("Home entrance is missing");
        return placeFirst(best,returnSquare);
    }

    static WildSurvivor placeFirst(IsoGridSquare door, IsoGridSquare outside) throws Exception {
        first=placeAt(door,outside,0);
        return first;
    }

    public static void occupiedNeighborhood(IsoPlayer player) throws Exception {
        var cell=player.getCell();
        second=placeAt(cell.getGridSquare(10836,10150,0),cell.getGridSquare(10836,10151,0),1);
        for (int x=player.getXi()-65;x<=player.getXi()+65;x++) {
            for (int y=player.getYi()-65;y<=player.getYi()+65;y++) {
                var sq=cell.getGridSquare(x,y,0);
                if (sq==null || sq.getBuildingDef()==null) continue;
                sq.getBuildingDef().setHasBeenVisited(true);
                var objects=sq.getObjects();
                for (int i=0;i<objects.size();i++) {
                    var obj=objects.get(i);
                    if (obj.getSprite()!=null && obj.getSprite().getProperty(zombie.core.properties.IsoPropertyType.CONTAINER)!=null)
                        obj.setMovedThumpable(true);
                }
            }
        }
        ResidentGameProbe.home(first).rawset("supplyHomeEstablished",true);
        ResidentGameProbe.home(second).rawset("supplyHomeEstablished",true);
    }

    public static void repeatSearches() throws Exception {
        if ("IDLE".equals(phase(first))) ready(first);
        if ("IDLE".equals(phase(second))) ready(second);
    }

    private static WildSurvivor placeAt(IsoGridSquare best,IsoGridSquare returnSquare,int slot) throws Exception {
        var b=best.getBuildingDef();
        var home=LuaManager.platform.newTable();
        home.rawset("homeX",(double)b.getX());
        home.rawset("homeY",(double)b.getY());
        home.rawset("returnX",(double)returnSquare.getX());
        home.rawset("returnY",(double)returnSquare.getY());
        home.rawset("female",false);
        home.rawset("supplyFixture",true);
        var constructor=WildSurvivor.class.getDeclaredConstructor(IsoGridSquare.class,KahluaTable.class,boolean.class,boolean.class);
        constructor.setAccessible(true);
        var actor=constructor.newInstance(best,home,false,false);
        ((WildSurvivor[])field(CJSWildEncounters.class,"survivors").get(null))[slot]=actor;
        GlobalModData.instance.getOrCreate("CJSWildSurvivorHomes").rawset(Math.floorDiv(b.getX(),32)+","+Math.floorDiv(b.getY(),32),home);
        ready(actor);
        return actor;
    }
}
