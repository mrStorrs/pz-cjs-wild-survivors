package com.cjstorrs.wildsurvivors;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.BufferOverflowException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Base64;
import se.krka.kahlua.vm.KahluaTable;
import zombie.GameWindow;
import zombie.Lua.LuaManager;
import zombie.inventory.InventoryItem;
import zombie.inventory.ItemContainer;
import zombie.inventory.types.HandWeapon;
import zombie.inventory.types.InventoryContainer;
import zombie.iso.IsoWorld;
import zombie.scripting.objects.ItemBodyLocation;
import zombie.scripting.objects.ResourceLocation;

final class ResidentState {
    private static final int BLOCK = 12000;
    private static final int LIMIT = 4 * 1024 * 1024;

    static void save(WildSurvivor actor) {
        var home = actor.home;
        if (actor.isDead()) {
            home.rawset("dead", true);
            home.rawset("equipment", null);
            return;
        }
        for (int size = 4096; size <= LIMIT; size *= 2) {
            var buffer = ByteBuffer.allocate(size);
            try {
                write(actor, buffer);
            } catch (BufferOverflowException full) {
                continue;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            // B42 strings have a signed-short byte length in global mod data.
            var blocks = LuaManager.platform.newTable();
            for (int offset = 0; offset < buffer.position(); offset += BLOCK) {
                byte[] bytes = Arrays.copyOfRange(buffer.array(), offset, Math.min(offset + BLOCK, buffer.position()));
                blocks.rawset(1 + offset / BLOCK, Base64.getEncoder().encodeToString(bytes));
            }
            home.rawset("equipment", blocks);
            home.rawset("earnedMeleeTier", (double)actor.earnedMeleeTier);
            return;
        }
        throw new IllegalStateException("Wild resident equipment exceeds snapshot limit");
    }

    // The native reader skips unavailable scripts, including items in a carried bag.
    private static int inventorySize(ItemContainer container) {
        int count = container.getItems().size();
        for (var item : container.getItems()) {
            if (item instanceof InventoryContainer bag) count += inventorySize(bag.getInventory());
            if (item instanceof HandWeapon weapon) count += weapon.getAllWeaponParts().size();
        }
        return count;
    }

    private static void write(WildSurvivor actor, ByteBuffer out) throws IOException {
        out.putInt(1).putInt(IsoWorld.getWorldVersion()).putFloat(actor.getHealth());
        actor.getHumanVisual().save(out);
        out.putInt(inventorySize(actor.getInventory()));
        actor.getInventory().save(out);
        writeItem(out, actor.getPrimaryHandItem());
        writeItem(out, actor.getSecondaryHandItem());
        var worn = actor.getWornItems();
        out.putInt(worn.size());
        for (var slot : worn.getItems()) {
            GameWindow.WriteString(out, slot.getLocation().toString());
            writeItem(out, slot.getItem());
        }
        var attached = actor.getAttachedItems();
        out.putInt(attached.size());
        for (int i = 0; i < attached.size(); i++) {
            var item = attached.getItemByIndex(i);
            GameWindow.WriteString(out, attached.getLocation(item));
            writeItem(out, item);
        }
    }

    private static void writeItem(ByteBuffer out, InventoryItem item) {
        out.put((byte)(item == null ? 0 : 1));
        if (item != null) out.putInt(item.getID());
    }

    private static InventoryItem readItem(WildSurvivor actor, ByteBuffer in) throws IOException {
        if (in.get() == 0) return null;
        int id = in.getInt();
        var item = actor.getInventory().getItemWithID(id);
        if (item == null) throw new IOException("Missing resident inventory item " + id);
        return item;
    }

    static void restore(WildSurvivor actor, KahluaTable blocks) throws IOException {
        int count = blocks.len();
        if (count < 1 || count > (LIMIT + BLOCK - 1) / BLOCK) throw new IOException("Invalid resident snapshot length");
        var in = ByteBuffer.allocate(count * BLOCK);
        for (int i = 1; i <= count; i++) {
            if (!(blocks.rawget(i) instanceof String block) || block.length() > BLOCK * 4 / 3)
                throw new IOException("Invalid resident snapshot block " + i);
            in.put(Base64.getDecoder().decode(block));
        }
        in.flip();
        if (in.getInt() != 1) throw new IOException("Unsupported resident snapshot version");
        int version = in.getInt();
        actor.setHealth(in.getFloat());
        actor.getHumanVisual().load(in, version);
        int expected = in.getInt();
        actor.getInventory().load(in, version);
        if (inventorySize(actor.getInventory()) != expected) throw new IOException("Resident inventory item unavailable");
        actor.setPrimaryHandItem(readItem(actor, in));
        actor.setSecondaryHandItem(readItem(actor, in));
        int worn = in.getInt();
        for (int i = 0; i < worn; i++) {
            var slot = ItemBodyLocation.get(ResourceLocation.of(GameWindow.ReadString(in)));
            if (slot == null) throw new IOException("Unknown resident clothing slot");
            actor.getWornItems().setItem(slot, readItem(actor, in));
        }
        actor.getWornItems().getItemVisuals(actor.getItemVisuals());
        int attached = in.getInt();
        for (int i = 0; i < attached; i++) {
            actor.getAttachedItems().setItem(GameWindow.ReadString(in), readItem(actor, in));
        }
        if (in.hasRemaining()) throw new IOException("Trailing resident snapshot data");
    }
}
