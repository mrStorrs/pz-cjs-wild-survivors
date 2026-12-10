package com.cjstorrs.wildaudit;

import java.io.IOException;
import java.nio.ByteBuffer;
import se.krka.kahlua.vm.KahluaTable;
import zombie.inventory.InventoryItem;
import com.cjstorrs.wildsurvivors.WildSurvivor;
import me.zed_0xff.zombie_buddy.Exposer;

@Exposer.LuaClass
public final class ResidentGameProbe {
    public static KahluaTable home(WildSurvivor actor) throws ReflectiveOperationException {
        var field = WildSurvivor.class.getDeclaredField("home");
        field.setAccessible(true);
        return (KahluaTable)field.get(actor);
    }

    public static void failWrites(WildSurvivor actor) {
        actor.getInventory().getItems().add(new InventoryItem("Base", "Probe", "Probe", "Item_Hammer") {
            @Override public void save(ByteBuffer buffer, boolean net) throws IOException {
                throw new IOException("resident fixture write failure");
            }
        });
    }

    public static String appearance(WildSurvivor actor) {
        var v = actor.getHumanVisual();
        var result = new StringBuilder().append(actor.isFemale()).append('/').append(v.getSkinTexture())
                .append('/').append(v.getHairModel()).append('/').append(v.getBeardModel())
                .append('/').append(v.getHairColor().getRedByte()).append('/').append(v.getHairColor().getGreenByte())
                .append('/').append(v.getHairColor().getBlueByte());
        for (var worn : actor.getWornItems().getItems()) {
            var item = worn.getItem();
            var visual = item.getVisual();
            var tint = visual.getTint();
            result.append('|').append(worn.getLocation()).append('/').append(item.getID())
                    .append('/').append(tint.getRedByte()).append('/').append(tint.getGreenByte())
                    .append('/').append(tint.getBlueByte()).append('/').append(visual.getBaseTexture())
                    .append('/').append(visual.getTextureChoice());
        }
        return result.toString();
    }
}
