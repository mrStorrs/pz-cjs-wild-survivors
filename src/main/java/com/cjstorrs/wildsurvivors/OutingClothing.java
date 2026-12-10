package com.cjstorrs.wildsurvivors;

import java.util.Set;
import zombie.core.random.Rand;
import zombie.inventory.InventoryItem;
import zombie.inventory.InventoryItemFactory;
import zombie.inventory.types.Clothing;
import zombie.iso.weather.ClimateManager;
import zombie.scripting.objects.ItemBodyLocation;

final class OutingClothing {
    private static final Set<String> PANTS = Set.of("Base.Trousers_Denim", "Base.Trousers_JeanBaggy",
            "Base.Trousers_WhiteTINT", "Base.Trousers_Padded", "Base.Trousers_Sport", "Base.Trousers_OliveDrab");
    private static final Set<String> SHOES = Set.of("Base.Shoes_Black", "Base.Shoes_Brown", "Base.Shoes_Random",
            "Base.Shoes_TrainerTINT", "Base.Shoes_BlueTrainers", "Base.Shoes_RedTrainers", "Base.Shoes_FlipFlop",
            "Base.Shoes_Sandals", "Base.Shoes_Slippers", "Base.Shoes_HikingBoots", "Base.Shoes_Wellies");
    private static final Set<String> SOCKS = Set.of("Base.Socks_Ankle", "Base.Socks_Ankle_Black", "Base.Socks_Ankle_White",
            "Base.Socks_Long", "Base.Socks_Long_Black", "Base.Socks_Long_White", "Base.Socks_Heavy");

    private OutingClothing() {}

    static void onCompleted(WildSurvivor actor, double hours) {
        var home = actor.home;
        if (!(home.rawget("completedOutings") instanceof Double completed) || completed <= 0) return;
        if (home.rawget("clothingOuting") instanceof Double processed && processed >= completed) return;
        home.rawset("clothingOuting", completed);
        if (home.rawget("clothingChangedAt") instanceof Double last && hours - last < 72) return;
        if (Rand.Next(4) != 0) return;
        var climate = ClimateManager.getInstance();
        if (changeForWeather(actor, climate.getTemperature(), climate.getPrecipitationIntensity() > 0))
            home.rawset("clothingChangedAt", hours);
    }

    private static boolean changeForWeather(WildSurvivor actor, float celsius, boolean wet) {
        var pants = actor.getWornItems().getItem(ItemBodyLocation.PANTS);
        if (pants != null && PANTS.contains(pants.getFullType())) {
            String type = "Base.Trousers_Denim";
            if (celsius < 10) type = "Base.Trousers_Padded";
            else if (wet) type = "Base.Trousers_OliveDrab";
            else if (celsius >= 22) type = "Base.Trousers_Sport";
            if (replace(actor, pants, type)) return true;
        }
        var shoes = actor.getWornItems().getItem(ItemBodyLocation.SHOES);
        if (shoes != null && SHOES.contains(shoes.getFullType())) {
            String type = "Base.Shoes_BlueTrainers";
            if (wet) type = "Base.Shoes_Wellies";
            else if (celsius < 10) type = "Base.Shoes_HikingBoots";
            if (replace(actor, shoes, type)) return true;
        }
        var socks = actor.getWornItems().getItem(ItemBodyLocation.SOCKS);
        if (socks == null || !SOCKS.contains(socks.getFullType())) return false;
        String type = "Base.Socks_Ankle_Black";
        if (celsius < 10) type = "Base.Socks_Heavy";
        else if (wet) type = "Base.Socks_Long_Black";
        return replace(actor, socks, type);
    }

    private static boolean replace(WildSurvivor actor, InventoryItem old, String type) {
        if (old.getFullType().equals(type) && old.getCondition() >= old.getConditionMax()) return false;
        if (actor.getPrimaryHandItem() == old || actor.getSecondaryHandItem() == old || actor.getAttachedItems().contains(old)) return false;
        var slot = actor.getWornItems().getLocation(old);
        var inventory = actor.getInventory();
        InventoryItem item = InventoryItemFactory.CreateItem(type);
        if (!(item instanceof Clothing) || item.getBodyLocation() != slot) return false;
        var visual = item.getVisual();
        if (visual == null) return false;
        if (item.getClothingItem().getAllowRandomTint()) {
            var original = old.getVisual();
            if (original == null) return false;
            visual.setTint(original.getTint());
        }
        inventory.AddItem(item);
        actor.getWornItems().setItem(slot, item);
        inventory.Remove(old);
        actor.getWornItems().getItemVisuals(actor.getItemVisuals());
        actor.resetModelNextFrame();
        return true;
    }
}
