package com.cjstorrs.wildaudit;

import com.cjstorrs.wildsurvivors.WildSurvivor;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import me.zed_0xff.zombie_buddy.Exposer;
import se.krka.kahlua.vm.KahluaTable;
import zombie.scripting.objects.ItemBodyLocation;
import zombie.characters.IsoPlayer;

@Exposer.LuaClass
public final class OutingClothingProbe {
    private static void check(boolean expected, String message) {
        if (!expected) throw new AssertionError(message);
    }

    private static Map<ItemBodyLocation, String> appearance(WildSurvivor actor) {
        var result = new HashMap<ItemBodyLocation,String>();
        for (var worn : actor.getWornItems().getItems()) {
            var item = worn.getItem();
            var visual = item.getVisual();
            check(actor.getItemVisuals().contains(visual), "missing worn visual: " + item);
            var tint = visual.getTint();
            result.put(worn.getLocation(), item.getID() + "/" + visual.getBaseTexture() + "/" + visual.getTextureChoice()
                    + "/" + tint.getRedByte() + "/" + tint.getGreenByte() + "/" + tint.getBlueByte());
        }
        return result;
    }

    private static void dress(WildSurvivor actor, String type) {
        var item = actor.getInventory().AddItem(type);
        var slot = item.getBodyLocation();
        var old = actor.getWornItems().getItem(slot);
        actor.getWornItems().setItem(slot, item);
        if (old != null) actor.getInventory().Remove(old);
        actor.getWornItems().getItemVisuals(actor.getItemVisuals());
    }

    private static void weather(WildSurvivor actor, Method change, float celsius, boolean wet,
                                ItemBodyLocation slot, String expected) throws Exception {
        var before = appearance(actor);
        var old = actor.getWornItems().getItem(slot);
        int count = actor.getInventory().getItems().size();
        check((boolean)change.invoke(null, actor, celsius, wet), "weather selection skipped");
        var fresh = actor.getWornItems().getItem(slot);
        check(fresh != old && expected.equals(fresh.getFullType()), "wrong replacement: " + fresh);
        check(!actor.getInventory().contains(old) && actor.getInventory().contains(fresh)
                && actor.getInventory().getItems().size() == count, "inventory mismatch");
        var after = appearance(actor);
        before.remove(slot);
        after.remove(slot);
        check(before.equals(after), "changed another garment, color or texture");
    }

    public static boolean verify(WildSurvivor actor) throws Exception {
        var policy = Class.forName("com.cjstorrs.wildsurvivors.OutingClothing", true, actor.getClass().getClassLoader());
        var change = policy.getDeclaredMethod("changeForWeather", WildSurvivor.class, float.class, boolean.class);
        var completed = policy.getDeclaredMethod("onCompleted", WildSurvivor.class, double.class);
        change.setAccessible(true);
        completed.setAccessible(true);
        var homeField = WildSurvivor.class.getDeclaredField("home");
        homeField.setAccessible(true);
        var home = (KahluaTable)homeField.get(actor);
        check(Double.valueOf(1d).equals(home.rawget("clothingOuting")), "unpacking did not process the outing");
        home.rawset("clothingOuting", null);
        home.rawset("completedOutings", null);
        home.rawset("clothingChangedAt", null);
        dress(actor, "Base.Trousers_Fireman");
        dress(actor, "Base.Shoes_Slippers");
        dress(actor, "Base.Socks_Long");
        weather(actor, change, 8, false, ItemBodyLocation.SHOES, "Base.Shoes_HikingBoots");
        weather(actor, change, 22, true, ItemBodyLocation.SHOES, "Base.Shoes_Wellies");
        weather(actor, change, 24, false, ItemBodyLocation.SHOES, "Base.Shoes_BlueTrainers");
        dress(actor, "Base.Trousers_JeanBaggy");
        weather(actor, change, -1, true, ItemBodyLocation.PANTS, "Base.Trousers_Padded");
        weather(actor, change, 17, false, ItemBodyLocation.PANTS, "Base.Trousers_Denim");
        weather(actor, change, 17, true, ItemBodyLocation.PANTS, "Base.Trousers_OliveDrab");
        weather(actor, change, 26, false, ItemBodyLocation.PANTS, "Base.Trousers_Sport");
        dress(actor, "Base.Trousers_Fireman");
        dress(actor, "Base.Shoes_ArmyBoots");
        weather(actor, change, -5, true, ItemBodyLocation.SOCKS, "Base.Socks_Heavy");
        weather(actor, change, 15, true, ItemBodyLocation.SOCKS, "Base.Socks_Long_Black");
        weather(actor, change, 25, false, ItemBodyLocation.SOCKS, "Base.Socks_Ankle_Black");
        dress(actor, "Base.Shoes_Slippers");
        completed.invoke(null, actor, 100d);
        check(home.rawget("clothingOuting") == null, "interrupted or absent completion accepted");
        int serial = 0;
        var beforeRoll = appearance(actor);
        boolean sawMiss = false;
        while (home.rawget("clothingChangedAt") == null && serial < 200) {
            home.rawset("completedOutings", (double)++serial);
            completed.invoke(null, actor, 100d);
            if (home.rawget("clothingChangedAt") == null) {
                for (int repeat = 0; repeat < 100; repeat++) completed.invoke(null, actor, 100d);
                check(beforeRoll.equals(appearance(actor)), "a failed roll was retried");
                sawMiss = true;
            } else if (!sawMiss) {
                // Start another independent eligible outing if the first roll won immediately.
                home.rawset("clothingChangedAt", null);
                dress(actor, "Base.Shoes_Slippers");
                beforeRoll = appearance(actor);
            }
        }
        check(sawMiss, "no failed roll exercised");
        check(Double.valueOf(100d).equals(home.rawget("clothingChangedAt")), "successful roll never equipped");
        dress(actor, "Base.Shoes_Slippers");
        var unchanged = appearance(actor);
        for (int i = 0; i < 100; i++) completed.invoke(null, actor, 172d);
        check(unchanged.equals(appearance(actor)), "same outing rolled again");
        for (int i = 0; i < 100; i++) {
            home.rawset("completedOutings", (double)++serial);
            completed.invoke(null, actor, 171.999d);
        }
        check(unchanged.equals(appearance(actor)), "early second change");
        for (int i = 0; i < 200 && Double.valueOf(100d).equals(home.rawget("clothingChangedAt")); i++) {
            home.rawset("completedOutings", (double)++serial);
            completed.invoke(null, actor, 172d);
        }
        check(Double.valueOf(172d).equals(home.rawget("clothingChangedAt")), "failed to reopen at 72 hours");
        var player = IsoPlayer.getInstance();
        actor.setPosition(player.getX() + 1f, player.getY());
        actor.setCurrentSquareFromPosition();
        dress(actor, "Base.Trousers_WhiteTINT");
        var tint = actor.getWornItems().getItem(ItemBodyLocation.PANTS).getVisual().getTint();
        weather(actor, change, -5, false, ItemBodyLocation.PANTS, "Base.Trousers_Padded");
        var trousers = actor.getWornItems().getItem(ItemBodyLocation.PANTS);
        check(tint.equals(trousers.getVisual().getTint()), "padded trousers changed the original tint");
        return true;
    }

    public static boolean wearingModel(WildSurvivor actor) {
        var slot = actor.getSprite().modelSlot;
        if (slot == null || !slot.active) return false;
        var pants = actor.getWornItems().getItem(ItemBodyLocation.PANTS);
        if (!"Base.Trousers_Padded".equals(pants.getFullType())) return false;
        var expected = pants.getVisual();
        return slot.sub.stream().anyMatch(model -> model.getItemVisual() == expected);
    }
}
