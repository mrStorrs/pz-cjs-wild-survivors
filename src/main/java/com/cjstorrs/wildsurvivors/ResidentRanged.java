package com.cjstorrs.wildsurvivors;

import java.util.ArrayDeque;
import se.krka.kahlua.vm.KahluaTable;
import zombie.Lua.LuaManager;
import zombie.WorldSoundManager;
import zombie.characters.IsoPlayer;
import zombie.characters.IsoZombie;
import zombie.core.random.Rand;
import zombie.inventory.InventoryItem;
import zombie.inventory.InventoryItemFactory;
import zombie.inventory.types.HandWeapon;
import zombie.iso.IsoWorld;
import zombie.iso.LosUtil;
import zombie.iso.IsoGridSquare;
import zombie.scripting.ScriptManager;

final class ResidentRanged {
    static final String BOW = "Fletcher.SimpleBow";
    static final String ARROW = "Fletcher.WoodenArrow";
    static final String PISTOL = "MarzGuns.M92FS";
    private static final String REST = "Fletcher.BowVisualRest";
    private static final String DRAWN = "Fletcher.BowVisualDraw";
    private static final String NOCK = "Fletcher.ArrowVisual_WoodenArrow";

    enum Phase { IDLE, DRAW, AIM, RELEASE, RELOAD }
    private final WildSurvivor actor;
    private final HandWeapon backup;
    private HandWeapon weapon;
    private double bowSince;
    private int bowShots;
    private final ArrayDeque<InventoryItem> arrows = new ArrayDeque<>();
    private InventoryItem rest, drawn, nock, spare;
    private Phase phase = Phase.IDLE;
    private IsoZombie target;
    private int remaining;
    private int searchCursor;
    private IsoZombie distant;

    private boolean usableRange(IsoZombie z) {
        if (z == null || z.isDead() || z.isReanimatedForGrappleOnly() || z.getCurrentSquare() == null || actor.getZi() != z.getZi()) return false;
        float dx = z.getX() - actor.getX(), dy = z.getY() - actor.getY();
        float range2 = dx*dx + dy*dy;
        return range2 >= 16 && range2 <= 64 && ThreatAssessment.approaching(dx, dy,
                z.getX()-z.getLastX(), z.getY()-z.getLastY(), z.getTarget() == actor);
    }

    IsoZombie distantThreat() {
        if (!loaded() && (spare == null || spare.getCurrentAmmoCount() == 0)) return null;
        if (usableRange(distant)) {
            if (worldClear(distant)) return distant;
            distant = null;
            return null;
        }
        distant = null;
        float nearest = Float.MAX_VALUE;
        // Rotate through an eight-tile disk over six decisions; only the selected occupant needs a sight test.
        for (int n = 0; n < 48; n++) {
            int cell = searchCursor;
            if (++searchCursor == 289) searchCursor = 0;
            int dx = cell % 17 - 8, dy = cell / 17 - 8, distance = dx*dx + dy*dy;
            if (distance < 10 || distance > 81) continue;
            IsoGridSquare sq = actor.getCell().getGridSquare(actor.getXi()+dx, actor.getYi()+dy, actor.getZi());
            if (sq == null) continue;
            var occupants = sq.getMovingObjects();
            for (int i = 0; i < Math.min(occupants.size(), 6); i++) {
                if (!(occupants.get(i) instanceof IsoZombie z) || !usableRange(z)) continue;
                float gap = actor.DistToSquared(z);
                if (gap < nearest) { nearest = gap; distant = z; }
            }
        }
        if (distant != null && !worldClear(distant)) distant = null;
        return distant;
    }

    private ResidentRanged(WildSurvivor actor, HandWeapon backup, HandWeapon weapon, double hours) {
        this.actor = actor;
        this.backup = backup;
        this.weapon = weapon;
        bowSince = hours;
    }

    static void onCompleted(WildSurvivor actor, double hours) {
        var home = actor.home;
        if (!(home.rawget("completedOutings") instanceof Double outings) || outings < 18 || actor.earnedMeleeTier < 3) return;
        if (home.rawget("rangedOuting") instanceof Double last && outings <= last) return;
        home.rawset("rangedOuting", outings);
        var kit = actor.ranged;
        if (kit == null) {
            if (home.rawget("rangeItem") != null || actor.equippedMeleeTier() != 3 || ScriptManager.instance.getItem(BOW) == null || Rand.Next(4) != 0) return;
            var bow = (HandWeapon)InventoryItemFactory.CreateItem(BOW);
            kit = new ResidentRanged(actor, (HandWeapon)actor.getPrimaryHandItem(), bow, hours);
            kit.rest = InventoryItemFactory.CreateItem(REST);
            kit.drawn = InventoryItemFactory.CreateItem(DRAWN);
            kit.nock = InventoryItemFactory.CreateItem(NOCK);
            if (kit.rest == null || kit.drawn == null || kit.nock == null || ScriptManager.instance.getItem(ARROW) == null) return;
            var inv = actor.getInventory();
            inv.AddItem(bow);
            inv.AddItem(kit.rest);
            inv.AddItem(kit.drawn);
            inv.AddItem(kit.nock);
            for (int i = 0; i < 8; i++) kit.arrows.add(inv.AddItem(ARROW));
            actor.ranged = kit;
            kit.equip();
        } else if (kit.bow() && outings >= 30 && hours - kit.bowSince >= 72 && kit.bowShots >= 2
                && ScriptManager.instance.getItem(PISTOL) != null && Rand.Next(12) == 0) {
            kit.upgradePistol();
        }
    }

    private static boolean configure(HandWeapon gun, boolean restore) {
        Object table = LuaManager.env.rawget("CJSWildRangedItems");
        return table instanceof KahluaTable api && Boolean.TRUE.equals(LuaManager.caller.protectedCallBoolean(
                LuaManager.thread, api.rawget("configure"), gun, restore));
    }

    private void upgradePistol() {
        var gun = (HandWeapon)InventoryItemFactory.CreateItem(PISTOL);
        if (gun == null || !configure(gun, false)) return;
        String magType = gun.getMagazineType();
        if (magType == null || gun.getMaxAmmo() <= 0) return;
        var mag = InventoryItemFactory.CreateItem(magType);
        if (mag == null || mag.getAmmoType() != gun.getAmmoType() || mag.getMaxAmmo() <= 0) return;
        var inv = actor.getInventory();
        end();
        visual(null, false);
        gun.setContainsClip(true);
        gun.setRoundChambered(gun.haveChamber());
        gun.setCurrentAmmoCount(Math.min(mag.getMaxAmmo(), 6) - (gun.isRoundChambered() ? 1 : 0));
        mag.setCurrentAmmoCount(Math.min(mag.getMaxAmmo(), 6));
        inv.AddItem(gun);
        inv.AddItem(mag);
        spare = mag;
        weapon = gun;
        equip();
    }

    private boolean bow() { return BOW.equals(weapon.getFullType()); }

    private void equip() {
        actor.setPrimaryHandItem(weapon);
        if (bow()) {
            actor.setSecondaryHandItem(weapon);
            visual(rest, false);
        } else if (actor.getSecondaryHandItem() != null && BOW.equals(actor.getSecondaryHandItem().getFullType())) {
            actor.setSecondaryHandItem(null);
        }
    }

    private void visual(InventoryItem bowItem, boolean showArrow) {
        var worn = actor.getWornItems();
        if (rest == null || (worn.getItem(rest.getBodyLocation()) == bowItem && worn.contains(nock) == showArrow)) return;
        worn.setItem(rest.getBodyLocation(), bowItem);
        worn.setItem(nock.getBodyLocation(), showArrow ? nock : null);
        worn.getItemVisuals(actor.getItemVisuals());
        actor.resetModelNextFrame();
    }

    private void end() {
        if (phase != Phase.IDLE) {
            actor.actionPose(null);
            if (bow() && actor.getPrimaryHandItem() == weapon) visual(rest, false);
        }
        target = null;
        phase = Phase.IDLE;
        remaining = 0;
    }

    private void melee() {
        end();
        if (actor.getPrimaryHandItem() != weapon) return;
        if (bow()) {
            visual(null, false);
            actor.setSecondaryHandItem(null);
        }
        actor.setPrimaryHandItem(backup);
    }

    private boolean loaded() {
        if (bow()) return !arrows.isEmpty();
        return weapon.isContainsClip() && (weapon.isRoundChambered() || weapon.getCurrentAmmoCount() > 0);
    }

    // Allow for the player’s body width when testing a crossing between tile centers.
    private boolean clear(IsoZombie z, IsoPlayer player) {
        if (z == null || z.isDead() || z.isReanimatedForGrappleOnly() || z.getCurrentSquare() == null || z.getZi() != actor.getZi()
                || actor.DistToSquared(z) > 64f || z.isInvulnerable() || z.isGodMod()) return false;
        if (player.getZi() == actor.getZi() && java.awt.geom.Line2D.ptSegDistSq(actor.getX(), actor.getY(),
                z.getX(), z.getY(), player.getX(), player.getY()) <= 0.42 * 0.42) return false;
        // Distant candidates already passed a fresh native sight check during this decision.
        return z == distant && actor.DistToSquared(z) >= 16f || worldClear(z);
    }

    private boolean worldClear(IsoZombie z) {
        var sight = LosUtil.lineClear(actor.getCell(), actor.getXi(), actor.getYi(), actor.getZi(),
                z.getXi(), z.getYi(), z.getZi(), false);
        return sight == LosUtil.TestResults.Clear || sight == LosUtil.TestResults.ClearThroughOpenDoor;
    }

    boolean decide(IsoZombie selected, IsoPlayer player, boolean danger, boolean pressured) {
        if (danger || (selected != null && (pressured || actor.DistToSquared(selected) < 4f))) {
            melee();
            return false;
        }
        if (selected == null) {
            end();
            return false;
        }
        if (actor.getPrimaryHandItem() != weapon && actor.getPrimaryHandItem() != backup) {
            end();
            return false;
        }
        if (!loaded() && (bow() || spare == null || spare.getCurrentAmmoCount() == 0)) {
            melee();
            return false;
        }
        if (actor.getPrimaryHandItem() != weapon) equip();
        if (phase == Phase.RELEASE) {
            end();
            return true;
        }
        if (phase != Phase.IDLE && target != selected) end();
        actor.walkTo(null);
        actor.faceLocationF(selected.getX(), selected.getY());
        if (phase == Phase.RELOAD) {
            if (--remaining == 0) {
                int rounds = spare.getCurrentAmmoCount();
                spare.setCurrentAmmoCount(0);
                weapon.setContainsClip(true);
                weapon.setRoundChambered(weapon.haveChamber());
                weapon.setCurrentAmmoCount(rounds - (weapon.isRoundChambered() ? 1 : 0));
                end();
            }
            return true;
        }
        if (!loaded()) {
            target = selected;
            phase = Phase.RELOAD;
            remaining = 4;
            actor.actionPose("CJSWildPistolReload");
            return true;
        }
        if (!clear(selected, player)) {
            distant = null;
            end();
            actor.stepAside(selected, player);
            return true;
        }
        if (phase == Phase.IDLE) {
            target = selected;
            phase = bow() ? Phase.DRAW : Phase.AIM;
            remaining = bow() ? 2 : 1;
            if (bow()) visual(drawn, true);
            actor.actionPose(bow() ? "FletcherBow_Draw" : "CJSWildPistolAim");
        } else if (--remaining == 0) {
            release(selected);
        }
        return true;
    }

    private void release(IsoZombie z) {
        if (bow()) {
            actor.getInventory().Remove(arrows.removeFirst());
            bowShots++;
            visual(drawn, false);
        } else if (weapon.getCurrentAmmoCount() > 0) {
            weapon.setCurrentAmmoCount(weapon.getCurrentAmmoCount() - 1);
        } else {
            weapon.setRoundChambered(false);
        }
        actor.actionPose(bow() ? "CJSWildBowRelease" : "CJSWildPistolFire");
        phase = Phase.RELEASE;
        target = null;
        int radius = weapon.getSoundRadius();
        WorldSoundManager.instance.addSound(actor, actor.getXi(), actor.getYi(), actor.getZi(), radius, weapon.getSoundVolume());
        var sound = weapon.getSwingSound();
        if (sound != null) IsoWorld.instance.getFreeEmitter(actor.getX(), actor.getY(), actor.getZ()).playSound(sound);
        if (Rand.Next(100) >= weapon.getHitChance()) return;
        z.setAttackedBy(actor);
        z.applyDamage(Rand.Next(weapon.getMinDamage(), weapon.getMaxDamage()));
        if (z.isDead()) {
            z.Kill(weapon, actor);
            z.die();
        } else {
            actor.drawPursuer(z);
        }
    }

    void snapshot(KahluaTable home) {
        home.rawset("rangeItem", (double)weapon.getID());
        home.rawset("rangeWasEquipped", actor.getPrimaryHandItem() == weapon);
        home.rawset("rangeBackup", (double)backup.getID());
        home.rawset("rangeReserve", spare == null ? null : (double)spare.getID());
        home.rawset("bowSince", bowSince);
        home.rawset("bowShots", (double)bowShots);
    }

    private static ResidentRanged retire(WildSurvivor actor, HandWeapon backup) {
        actor.setPrimaryHandItem(backup);
        actor.setSecondaryHandItem(null);

        return null;
    }

    static ResidentRanged restore(WildSurvivor actor) {
        var home = actor.home;
        if (!(home.rawget("rangeItem") instanceof Double id)) return null;
        var inv = actor.getInventory();
        var gun = (HandWeapon)inv.getItemWithID(id.intValue());
        var backup = (HandWeapon)inv.getItemWithID(((Double)home.rawget("rangeBackup")).intValue());
        if (backup == null) throw new IllegalStateException("Missing saved resident melee weapon");
        if (gun == null || home.rawget("rangeDormant") != null) return retire(actor, backup);
        var kit = new ResidentRanged(actor, backup, gun, (double)home.rawget("bowSince"));
        kit.bowShots = ((Double)home.rawget("bowShots")).intValue();
        if (kit.bow()) {
            kit.rest = inv.getFirstType(REST);
            kit.drawn = inv.getFirstType(DRAWN);
            kit.nock = inv.getFirstType(NOCK);
            if (kit.rest == null || kit.drawn == null || kit.nock == null) return retire(actor, backup);
            for (var item : inv.getItems()) if (ARROW.equals(item.getFullType())) kit.arrows.add(item);
            kit.visual(actor.getPrimaryHandItem() == gun ? kit.rest : null, false);
        } else {
            if (!PISTOL.equals(gun.getFullType()) || !configure(gun, true))
                return retire(actor, backup);
            kit.spare = inv.getItemWithID(((Double)home.rawget("rangeReserve")).intValue());
            if (kit.spare == null || !gun.getMagazineType().equals(kit.spare.getFullType()))
                return retire(actor, backup);
        }
        return kit;
    }
}
