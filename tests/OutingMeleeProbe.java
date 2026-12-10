package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import me.zed_0xff.zombie_buddy.Exposer;
import se.krka.kahlua.vm.KahluaTable;
import zombie.GameTime;
import zombie.Lua.LuaManager;
import zombie.iso.IsoGridSquare;
import zombie.inventory.types.HandWeapon;
import zombie.scripting.ScriptManager;

@Exposer.LuaClass
public final class OutingMeleeProbe {
    private static void check(boolean value, String reason) {
        if (!value) throw new AssertionError(reason);
    }

    private static Field tier() throws Exception {
        var field = WildSurvivor.class.getDeclaredField("earnedMeleeTier");
        field.setAccessible(true);
        return field;
    }

    private static void remember(WildSurvivor actor) throws Exception {
        var save = WildSurvivor.class.getDeclaredMethod("remember");
        save.setAccessible(true);
        save.invoke(actor);
    }

    private static void deliver(WildSurvivor actor, KahluaTable home, int serial, double hours) throws Exception {
        home.rawset("completedOutings", (double)serial);
        var policy = Class.forName("com.cjstorrs.wildsurvivors.OutingMelee", true, actor.getClass().getClassLoader());
        Method complete = policy.getDeclaredMethod("onCompleted", WildSurvivor.class, double.class);
        complete.setAccessible(true);
        complete.invoke(null, actor, hours);
    }

    public static boolean prepare(WildSurvivor actor) throws Exception {
        var home = ResidentGameProbe.home(actor);
        var start = (HandWeapon)actor.getPrimaryHandItem();
        int tier = start.getMaxDamage() < .8f ? 1 : start.getMaxDamage() < 1.6f ? 2 : 3;
        check(tier().getInt(actor) == tier, "wrong starting tier");
        double enrolled = (double)home.rawget("meleeEnrolledAt");
        var pin = actor.getInventory().AddItem("Base.RollingPin");
        actor.setPrimaryHandItem(pin);
        tier().setInt(actor, 1);
        remember(actor);
        home.rawset("probePin", (double)pin.getID());
        for (int i = 1; i <= 2; i++) deliver(actor, home, i, enrolled);
        check(actor.getPrimaryHandItem() == pin, "early tier 2");
        return true;
    }

    public static boolean prepareHeavy(WildSurvivor actor) throws Exception {
        var home = ResidentGameProbe.home(actor);
        var pipe = actor.getPrimaryHandItem();
        check("Base.LeadPipe".equals(pipe.getFullType()), "wrong tier 2 item");
        check(tier().getInt(actor) == 2, "tier 2 not earned");
        check(actor.getInventory().getItemWithID(((Double)home.rawget("probePin")).intValue()) != null, "discarded original weapon");
        double now = GameTime.getInstance().getWorldAgeHours();
        for (int i = 3; i <= 12; i++) deliver(actor, home, i, now);
        check(actor.getPrimaryHandItem() == pipe, "tier 3 awarded before two days");
        home.rawset("meleeEnrolledAt", now - 48);
        deliver(actor, home, 12, now);
        check(actor.getPrimaryHandItem() == pipe, "duplicate gained a tier");
        remember(actor);
        failedSnapshot(actor, home, now);
        return true;
    }

    private static void failedSnapshot(WildSurvivor actor, KahluaTable home, double now) throws Exception {
        var record = LuaManager.platform.newTable();
        var keys = home.iterator();
        while (keys.advance()) record.rawset(keys.getKey(), keys.getValue());
        var constructor = WildSurvivor.class.getDeclaredConstructor(IsoGridSquare.class, KahluaTable.class, boolean.class, boolean.class);
        constructor.setAccessible(true);
        var first = constructor.newInstance(actor.getCurrentSquare(), record, actor.isFemale(), true);
        try {
            var blocks = record.rawget("equipment");
            deliver(first, record, 13, now);
            check(tier().getInt(first) == 3, "fixture did not upgrade");
            ResidentGameProbe.failWrites(first);
            remember(first);
            check(record.rawget("equipment") == blocks && Double.valueOf(2).equals(record.rawget("earnedMeleeTier")),
                    "failed write separated the equipment and tier");
        } finally {
            first.removeFromWorld();
            first.removeFromSquare();
        }
        var restored = constructor.newInstance(actor.getCurrentSquare(), record, actor.isFemale(), true);
        try {
            check("Base.LeadPipe".equals(restored.getPrimaryHandItem().getFullType()) && tier().getInt(restored) == 2,
                    "restore lost the previous weapon or tier");
            deliver(restored, record, 14, now);
            check("Base.Machete".equals(restored.getPrimaryHandItem().getFullType()) && tier().getInt(restored) == 3,
                    "a failed equipment write permanently blocked the upgrade");
        } finally {
            restored.removeFromWorld();
            restored.removeFromSquare();
        }
    }

    public static boolean rendered(WildSurvivor actor) {
        var slot = actor.getSprite().modelSlot;
        var held = (HandWeapon)actor.getPrimaryHandItem();
        var model = actor.primaryHandModel;
        var expected = ScriptManager.instance.getModelScript(held.getStaticModel());
        return expected != null && slot != null && slot.active && model != null && slot.sub.contains(model)
                && model.modelScript == expected;
    }

    public static boolean verifyCap(WildSurvivor actor) throws Exception {
        var home = ResidentGameProbe.home(actor);
        var machete = actor.getPrimaryHandItem();
        check("Base.Machete".equals(machete.getFullType()), "missing machete");
        check(tier().getInt(actor) == 3, "lost tier 3");
        int count = actor.getInventory().getItems().size();
        double now = GameTime.getInstance().getWorldAgeHours();
        deliver(actor, home, 13, now);
        deliver(actor, home, 14, now);
        check(actor.getInventory().getItems().size() == count && actor.getPrimaryHandItem() == machete,
                "cap or duplicate generated another weapon");
        return true;
    }
}
