package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import me.zed_0xff.zombie_buddy.Exposer;
import zombie.GameTime;
import java.util.Arrays;
import java.lang.management.ManagementFactory;
import me.zed_0xff.zombie_buddy.Patch;
import zombie.VirtualZombieManager;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.iso.IsoDirections;
import zombie.iso.IsoGridSquare;
import zombie.iso.objects.IsoDoor;
import zombie.iso.objects.IsoWindow;

@Exposer.LuaClass
@Patch(className="com.cjstorrs.wildsurvivors.ResidentSleep",methodName="resting",strictMatch=true)
public final class ResidentSleepGameProbe {
    private static final IsoDirections[] DIRECTIONS = {IsoDirections.N, IsoDirections.E, IsoDirections.S, IsoDirections.W};
    private static IsoDoor door;
    private static IsoWindow window;
    private static IsoZombie pounder;
    private static zombie.iso.IsoObject testedBed;

    private static final long[] samples = new long[1024];
    private static final java.lang.management.ThreadMXBean cpu = ManagementFactory.getThreadMXBean();
    private static int count;
    private static long start;

    @Patch.OnEnter public static void enter(@Patch.Argument(0) IsoPlayer player, @Patch.Argument(1) double hour) { ResidentSleepGameProbe.startSample(); }
    @Patch.OnExit public static void exit() { ResidentSleepGameProbe.endSample(); }
    public static void startSample() { start = cpu.getCurrentThreadCpuTime(); }
    public static void endSample() {
        if (count < samples.length) samples[count++] = cpu.getCurrentThreadCpuTime() - start;
    }

    public static String restingTimes() {
        if (count == 0) return "n=0";
        Arrays.sort(samples,0,count);
        return "n="+count+" cpu-p99-ns="+samples[count*99/100]+" max="+samples[count-1];
    }

    private static void stockGarage(IsoPlayer player, zombie.iso.sprite.IsoSprite cabinet) {
        var cell=player.getCell();
        var entrance=cell.getGridSquare(10830,10135,0);
        var site=cell.getGridSquare(10830,10134,0);
        if (entrance.getRoom()!=site.getRoom()) throw new AssertionError("garage fixture layout changed");
        var garage=entrance.getBuildingDef();
        garage.setHasBeenVisited(false);
        for (var dir : DIRECTIONS) {
            var other=entrance.getAdjacentSquare(dir);
            if (other!=null && other.isOutside() && entrance.getDoorTo(other) instanceof IsoDoor d) {
                d.setIsLocked(false);
                d.setLockedByKey(false);
            }
        }
        var obj=new zombie.iso.IsoObject(cell, site, cabinet);
        site.AddTileObject(obj);
        obj.flagForHotSave();
    }

    private static void furnish(IsoGridSquare origin, boolean couch) {
        var sprites=zombie.iso.sprite.IsoSpriteManager.instance.getNamedMap();
        String sheet=couch ? "furniture_seating_indoor_01_" : "furniture_bedding_01_";
        for (int i=0;i<256;i++) {
            var sprite=sprites.get(sheet+i);
            if (sprite==null) continue;
            String type=sprite.getProperty(zombie.core.properties.IsoPropertyType.CUSTOM_NAME);
            var grid=sprite.getSpriteGrid();
            if (grid==null || grid.getWidth()!=2 || grid.getHeight()!=1 || type==null) continue;
            if (couch ? !"Couch".equals(type) && !"Sofa".equals(type) : !type.endsWith("Bed")) continue;
            for (int dx=0;dx<2;dx++) {
                var tile=origin.getCell().getGridSquare(origin.getX()+dx,origin.getY(),0);
                if (tile==null || tile.getRoom()!=origin.getRoom()) throw new AssertionError("room lacks furniture space");
                for (int n=tile.getObjects().size()-1;n>=0;n--) {
                    var old=tile.getObjects().get(n);
                    if (old.getSprite()!=null && old.getSprite().getName()!=null && old.getSprite().getName().startsWith("furniture_"))
                        tile.RemoveTileObject(old);
                }
                var obj=new zombie.iso.IsoObject(tile.getCell(),tile,grid.getSprite(dx,0));
                tile.AddTileObject(obj);
                obj.flagForHotSave();
            }
            System.out.println("SLEEPPROBE furnished "+sheet+i+" "+type+" "+origin.getX()+","+origin.getY());
            return;
        }
        throw new AssertionError("missing two-tile "+sheet);
    }

    public static WildSurvivor place(IsoPlayer player) throws Exception {
        var cell = player.getCell();
        var entrance=cell.getGridSquare(10836,10150,0);
        var outside=cell.getGridSquare(10836,10151,0);
        var building=entrance.getBuildingDef();
        zombie.iso.sprite.IsoSprite cupboard=null;
        for (int x=building.getX(); x<building.getX2(); x++) for (int y=building.getY(); y<building.getY2(); y++) {
            var tile=cell.getGridSquare(x,y,0);
            if (tile==null || tile.getBuildingDef()!=building) continue;
            for (var dir : DIRECTIONS) {
                var next=tile.getAdjacentSquare(dir);
                if (next!=null && tile.getDoorTo(next) instanceof IsoDoor door) {
                    if (next.isOutside() && !(entrance.getDoorTo(outside) instanceof IsoDoor)) {
                        entrance=tile;
                        outside=next;
                    }
                    door.setIsLocked(false);
                    door.setLockedByKey(false);
                }
            }
            for (int i=0; cupboard==null && i<tile.getObjects().size(); i++) {
                var sprite=tile.getObjects().get(i).getSprite();
                if (sprite!=null && "counter".equals(sprite.getProperty(zombie.core.properties.IsoPropertyType.CONTAINER)))
                    cupboard=sprite;
            }
        }
        if (cupboard==null) {
            var sprites=zombie.iso.sprite.IsoSpriteManager.instance.getNamedMap();
            for (int i=0;i<100;i++) {
                var sprite=sprites.get("location_shop_accessories_01_"+i);
                if (sprite!=null && "counter".equals(sprite.getProperty(zombie.core.properties.IsoPropertyType.CONTAINER))) {
                    cupboard=sprite;
                    break;
                }
            }
        }
        if (cupboard==null) throw new AssertionError("fixture has no kitchen cupboard");
        if (!(entrance.getDoorTo(outside) instanceof IsoDoor)) throw new AssertionError("fixture has no exterior door");
        stockGarage(player,cupboard);
        furnish(cell.getGridSquare(10837,10153,0),false);
        building.setHasBeenVisited(false);
        return SupplyRunGameProbe.placeFirst(entrance,outside);
    }

    public static void schedule(WildSurvivor resident, boolean afterOuting) throws Exception {
        var runField=WildSurvivor.class.getDeclaredField("supplyRun");
        runField.setAccessible(true);
        var run=runField.get(resident);
        var sleepField=run.getClass().getDeclaredField("sleep");
        sleepField.setAccessible(true);
        var sleep=sleepField.get(run);
        var bedtime=sleep.getClass().getDeclaredMethod("bedtime",int.class,int.class);
        var due=sleep.getClass().getDeclaredMethod("due",double.class);
        bedtime.setAccessible(true);
        due.setAccessible(true);
        var b=resident.getCurrentSquare().getBuildingDef();
        double hour=(double)bedtime.invoke(null,b.getX(),b.getY());
        if (hour==(double)bedtime.invoke(null,b.getX()+1,b.getY())) throw new AssertionError("identical neighbor bedtimes");
        var time=GameTime.getInstance();
        float original=time.getTimeOfDay();
        var stats=resident.getStats();
        var fatigue=zombie.characters.CharacterStat.FATIGUE;
        float tired=stats.get(fatigue);
        try {
            time.setTimeOfDay((float)hour-.5f);
            stats.set(fatigue,0);
            if ((boolean)due.invoke(sleep,time.getWorldAgeHours()) != afterOuting) throw new AssertionError("outing fatigue did not affect bedtime");
            stats.set(fatigue,.8f);
            if (!(boolean)due.invoke(sleep,time.getWorldAgeHours())) throw new AssertionError("fatigue did not move bedtime earlier");
        } finally {
            time.setTimeOfDay(original);
            stats.set(fatigue,tired);
        }
    }

    public static void advanceTo(float hour) {
        var t = GameTime.getInstance();
        double before = t.getWorldAgeHours();
        t.setTimeOfDay(hour);
        t.setLastTimeOfDay(hour);
        if (t.getWorldAgeHours() < before) t.setNightsSurvived(t.getNightsSurvived() + 1);
    }

    public static void partialStream(WildSurvivor actor, IsoPlayer player) throws Exception {
        var home = ResidentGameProbe.home(actor);
        var wake = home.rawget("sleepWakeHour");
        for (String prefix : new String[]{"sleep", "sleepBed"}) {
            int x = ((Double)home.rawget(prefix+"X")).intValue();
            int y = ((Double)home.rawget(prefix+"Y")).intValue();
            var tile = player.getCell().getGridSquare(x,y,0);
            var chunk = tile.getChunk();
            int width = zombie.iso.IsoChunkMap.chunkWidthInTiles / zombie.iso.IsoChunkMap.chunkGridWidth;
            int lx = Math.floorMod(x,width), ly = Math.floorMod(y,width);
            try {
                chunk.setSquare(lx,ly,0,null);
                if (player.getCell().getGridSquare(x,y,0)!=null) throw new AssertionError("fixture square still loaded");
                com.cjstorrs.wildsurvivors.CJSWildEncounters.resume(player);
                if (restored(player)!=null || !wake.equals(home.rawget("sleepWakeHour")))
                    throw new AssertionError("partial stream woke resident early");
            } finally { chunk.setSquare(lx,ly,0,tile); }
        }
    }

    public static void openEntrance(WildSurvivor a) {
        var here = a.getCurrentSquare();
        for (var dir : DIRECTIONS) {
            var sq = here.getAdjacentSquare(dir);
            if (sq != null && sq.isOutside() && here.getDoorTo(sq) instanceof IsoDoor d) {
                door = d;
                if (!d.isOpen()) d.ToggleDoorSilent();
                if (!d.isOpen()) throw new AssertionError("fixture entrance closed");
                return;
            }
        }
        throw new AssertionError("unpacking outside the home entrance");
    }

    public static void reopen() {
        if (door == null) throw new AssertionError("no remembered entrance");
        if (!door.isOpen()) door.ToggleDoorSilent();
        if (!door.isOpen()) throw new AssertionError("failed to reopen the entrance");
    }

    public static boolean entranceClosed() { return door != null && !door.isOpen(); }

    public static void observe(WildSurvivor a, IsoPlayer player) {
        SupplyRunGameProbe.followInside(a,player);
        var here=a.getCurrentSquare();
        testedBed=a.getBed();
        for (var sw : here.getRoom().getLightSwitches()) sw.switchLight(true);
        for (var d : DIRECTIONS) {
            var next=here.getAdjacentSquare(d);
            if (next==null || next.getRoom()!=here.getRoom() || !next.isFree(true) || next==a.getBed().getSquare()) continue;
            player.setPosition(next.getX()+.5f,next.getY()+.5f,0);
            player.setCurrentSquareFromPosition();
            break;
        }
        zombie.ui.UIManager.suspend=true;
        zombie.ui.UIManager.setVisibleAllUI(false);
        zombie.ui.UIManager.setShowPausedMessage(false);
        var console=zombie.ui.UIManager.getDebugConsole();
        if (console!=null) console.setVisible(false);
    }

    public static boolean pose(WildSurvivor a) {
        if (!a.isOnBed() || a.getBed() == null || a.getSitOnFurnitureObject()!=a.getBed() || !"onbed".equals(a.getAnimationStateName())) return false;
        var site=a.getBed().getSquare();
        var here=a.getCurrentSquare();
        var sprite=a.getBed().getSprite();
        var grid=sprite.getSpriteGrid();
        float x=site.getX()+.5f,y=site.getY()+.5f;
        if (grid!=null) {
            x+=(grid.getWidth()-1)*.5f-grid.getSpriteGridPosX(sprite);
            y+=(grid.getHeight()-1)*.5f-grid.getSpriteGridPosY(sprite);
        }
        if (Math.abs(a.getX()-x)>.05 || Math.abs(a.getY()-y)>.05) return false;
        if (grid!=null && grid.getWidth()>grid.getHeight() && Math.abs(a.getForwardDirectionX())<.98f) return false;
        if (grid!=null && grid.getHeight()>grid.getWidth() && Math.abs(a.getForwardDirectionY())<.98f) return false;
        var tracks = a.getAdvancedAnimator().getRootLayer().getAnimationTrack();
        for (int i = 0; tracks != null && i < tracks.getTrackCount(); i++) {
            var t = tracks.getTrackAt(i);
            if ("Bob_Asleep".equalsIgnoreCase(t.getName()) && t.getCurrentTrackTime() > 0) return true;
        }
        return false;
    }

    private static IsoZombie zombie(IsoGridSquare sq) {
        var manager = VirtualZombieManager.instance;
        manager.choices.clear();
        manager.choices.add(sq);
        var z = manager.createRealZombieAlways(IsoDirections.N, false);
        z.setPosition(sq.getX() + .5f, sq.getY() + .5f, sq.getZ());
        z.setCurrentSquareFromPosition();
        z.setMovingSquareNow();
        return z;
    }

    public static IsoZombie outsideBedroom(WildSurvivor a) {
        var here = a.getCurrentSquare();
        for (int dx = -3; dx <= 3; dx++) for (int dy = -3; dy <= 3; dy++) {
            var inside = a.getCell().getGridSquare(here.getX()+dx, here.getY()+dy, 0);
            if (inside == null || inside.getRoom() != here.getRoom()) continue;
            for (var dir : DIRECTIONS) {
                var out = inside.getAdjacentSquare(dir);
                IsoWindow w = out == null ? null : inside.getWindowTo(out);
                if (w == null || w.isOpen() || w.isSmashed() || !out.isOutside() || Math.abs(out.getX()-here.getX()) > 3 || Math.abs(out.getY()-here.getY()) > 3) continue;
                var z = zombie(out);
                z.faceLocationF(inside.getX()+.5f,inside.getY()+.5f);
                z.setTarget(null);
                window = w;
                return z;
            }
        }
        throw new AssertionError("no bedroom window within hearing distance");
    }

    private static final java.util.ArrayList<zombie.iso.IsoMovingObject> exitBlockers=new java.util.ArrayList<>();

    public static void holdExits(WildSurvivor resident) throws Exception {
        var home=ResidentGameProbe.home(resident);
        var here=resident.getCurrentSquare();
        var bedside=resident.getCell().getGridSquare(((Double)home.rawget("sleepX")).intValue(),
                ((Double)home.rawget("sleepY")).intValue(),0);
        var exits=new java.util.HashSet<IsoGridSquare>();
        exits.add(bedside);
        for (var direction:DIRECTIONS) exits.add(here.getAdjacentSquare(direction));
        for (var tile:exits) {
            if (tile==null) continue;
            var sprite=zombie.iso.sprite.IsoSpriteManager.instance.getSprite("carpentry_01_16");
            var blocker=new zombie.iso.IsoMovingObject(sprite,false);
            blocker.setSquare(tile);
            blocker.setPosition(tile.getX()+.5f,tile.getY()+.5f,0);
            blocker.setCurrentSquareFromPosition();
            blocker.setMovingSquareNow();
            if (!tile.getMovingObjects().contains(blocker)) throw new AssertionError("unoccupied fixture exit");
            exitBlockers.add(blocker);
        }
    }

    public static void clearExits() {
        for (var blocker:exitBlockers) { blocker.removeFromWorld(); blocker.removeFromSquare(); }
        exitBlockers.clear();
    }

    public static void startPounding(WildSurvivor actor, IsoZombie first) {
        var outside=window.getOppositeSquare().isOutside() ? window.getOppositeSquare() : window.getSquare();
        first.setPosition(outside.getX()+.5f,outside.getY()+.5f,0);
        first.setCurrentSquareFromPosition();
        first.setMovingSquareNow();
        first.setTarget(actor);
        var zombie=zombie(outside);
        pounder=zombie;
        var occupants=outside.getMovingObjects();
        if (occupants.indexOf(first)<0 || occupants.indexOf(first)>=occupants.indexOf(zombie))
            throw new AssertionError("pounder did not follow blocked zombie on same square");
        zombie.setTarget(null);
        zombie.setThumpTarget(window);
        var context=zombie.getActionContext();
        context.setCurrentState(context.getGroup().findState("thump"));
    }

    public static void stageCouch(WildSurvivor actor, IsoZombie first) throws Exception {
        for (var z : new IsoZombie[]{first,pounder}) { z.removeFromWorld(); z.removeFromSquare(); }
        var here=actor.getCurrentSquare();
        var bedTile=testedBed.getSquare();
        var sprite=testedBed.getSprite();
        int originX=bedTile.getX()-sprite.getSpriteGrid().getSpriteGridPosX(sprite);
        furnish(actor.getCell().getGridSquare(originX,bedTile.getY(),0),true);
        var field=WildSurvivor.class.getDeclaredField("supplyRun");
        field.setAccessible(true);
        var run=field.get(actor);
        var sf=run.getClass().getDeclaredField("sleep");
        sf.setAccessible(true);
        var sleep=sf.get(run);
        var finder=sleep.getClass().getDeclaredMethod("beside",IsoGridSquare.class);
        finder.setAccessible(true);
        var couch=(zombie.iso.IsoObject)finder.invoke(null,here);
        if (couch==null || !"Couch".equals(couch.getSprite().getProperty(zombie.core.properties.IsoPropertyType.CUSTOM_NAME))
                && !"Sofa".equals(couch.getSprite().getProperty(zombie.core.properties.IsoPropertyType.CUSTOM_NAME)))
            throw new AssertionError("planner did not recognize couch");
        var begin=sleep.getClass().getDeclaredMethod("begin",zombie.iso.IsoObject.class,double.class);
        begin.setAccessible(true);
        begin.invoke(sleep,couch,GameTime.getInstance().getWorldAgeHours());
    }

    public static IsoZombie pursue(WildSurvivor a) {
        for (var dir : DIRECTIONS) {
            var sq = a.getCurrentSquare().getAdjacentSquare(dir);
            if (sq == null || !sq.isFree(false) || a.getCurrentSquare().testCollideAdjacent(a,sq.getX()-a.getXi(),sq.getY()-a.getYi(),0)) continue;
            var z = zombie(sq);
            z.spotted(a,true);
            z.setTarget(a);
            return z;
        }
        throw new AssertionError("missing pursuit square");
    }

    public static WildSurvivor restored(IsoPlayer player) throws Exception {
        var all = player.getCell().getObjectList();
        for (var candidate : all) {
            if (candidate instanceof WildSurvivor a && Boolean.TRUE.equals(ResidentGameProbe.home(a).rawget("supplyFixture"))) return a;
        }
        return null;
    }
}
