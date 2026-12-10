package com.cjstorrs.wildsurvivors;

import zombie.GameTime;
import zombie.characters.*;
import zombie.core.random.Rand;
import zombie.core.skinnedmodel.visual.*;
import zombie.inventory.types.HandWeapon;
import zombie.iso.*;

public final class WildSurvivor extends IsoLivingCharacter implements IHumanVisual {
    private static final String[] OUTFITS = {"Farmer", "ConstructionWorker", "Police", "Fireman"};
    private final HumanVisual visual = new HumanVisual(this);
    private final ItemVisuals clothes = new ItemVisuals();
    private IsoPlayer aggressor;
    private IsoZombie opponent;
    private IsoGridSquare destination;
    private float decision;
    private float rest;
    private float attackDelay;
    private float swing;
    private int clearSightSamples;
    private boolean recognizedPlayer;
    private String pose;
    boolean present = true;

    WildSurvivor(IsoGridSquare square) {
        super(square.getCell(), square.getX(), square.getY(), square.getZ());
        // The base constructor registers three audio emitters globally. Ambient actors are silent.
        emitter.unregister();
        descriptor = new SurvivorDesc(false);
        descriptor.setFemale(Rand.NextBool(2));
        setFemale(descriptor.isFemale());
        SurvivorFactory.setTorso(descriptor);
        initWornItems("Human");
        initAttachedItems("Human");
        InitSpriteParts(descriptor);
        visual.dressInNamedOutfit(OUTFITS[Rand.Next(OUTFITS.length)], clothes);
        getWornItems().setFromItemVisuals(clothes);
        getWornItems().addItemsToItemContainer(getInventory());
        // The public equip setter fires player-only inventory listeners.
        primaryHandItem = getInventory().AddItem("Base.Hammer");
        primaryHandItem.setEquipParent(this);
        setUseHandWeapon((HandWeapon) primaryHandItem);
        setShootable(true);
        setHealth(2);
        setVariable("Weapon", "1handed");
        setVariable("CombatSpeed", 1f);
        setVariable("WalkSpeed", 1f);
        setSceneCulled(false);
        animate("idle");
    }

    // The vanilla overlay handles player speech and assumes a network AI even in debug single player.
    @Override public void renderlast() {}

    public void receiveBite(IsoZombie zombie) {
        if (present && !isDead() && DistToSquared(zombie) <= 1.69f && reachable(zombie.getCurrentSquare())) {
            setAttackedBy(zombie);
            applyDamage(0.28f);
            zombie.setVariable("AttackDidDamage", true);
        }
        if (!present || isDead()) zombie.setTarget(null);
    }

    @Override public String getObjectName() { return "WildSurvivor"; }
    @Override public String GetAnimSetName() { return "player"; }
    @Override public BaseVisual getVisual() { return visual; }
    @Override public HumanVisual getHumanVisual() { return visual; }
    @Override public ItemVisuals getItemVisuals() { return clothes; }
    @Override public boolean isSkeleton() { return false; }
    @Override public boolean Serialize() { return false; }

    @Override public void hitConsequences(HandWeapon weapon, IsoGameCharacter attacker, boolean shove, float damage, boolean remote) {
        if (attacker instanceof IsoPlayer player && player.isLocalPlayer()) aggressor = player;
        super.hitConsequences(weapon, attacker, shove, damage, remote);
    }

    @Override public void removeFromWorld() {
        present = false;
        emitter.stopAll();
        emitter.unregister();
        setSceneCulled(true);
        releaseOpponent();
        aggressor = null;
        destination = null;
        super.removeFromWorld();
    }

    private void leave() {
        removeFromWorld();
        removeFromSquare();
    }

    private void animate(String state) {
        if (state.equals(pose)) return;
        pose = state;
        getAdvancedAnimator().setState(state);
    }

    private boolean reachable(IsoGridSquare square) {
        IsoGridSquare here = getCurrentSquare();
        if (here == null || square == null || square.getZ() != here.getZ()) return false;
        int dx = square.getX() - here.getX();
        int dy = square.getY() - here.getY();
        return Math.abs(dx) <= 1 && Math.abs(dy) <= 1 && (dx == 0 && dy == 0 || !here.testCollideAdjacent(this, dx, dy, 0));
    }

    private IsoZombie nearbyZombie() {
        IsoZombie best = null;
        float distance = 16;
        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 3; y++) {
                IsoGridSquare square = getCell().getGridSquare(getXi() + x, getYi() + y, getZi());
                if (square == null) continue;
                var occupants = square.getMovingObjects();
                for (int i = 0; i < Math.min(occupants.size(), 6); i++) {
                    if (!(occupants.get(i) instanceof IsoZombie z) || z.isDead() || z.isReanimatedForGrappleOnly()) continue;
                    float d = DistToSquared(z);
                    if (d < distance && LosUtil.lineClear(getCell(), getXi(), getYi(), getZi(), z.getXi(), z.getYi(), z.getZi(), false) == LosUtil.TestResults.Clear) {
                        best = z;
                        distance = d;
                    }
                }
            }
        }
        return best;
    }

    private void releaseOpponent() {
        if (opponent != null && opponent.getTarget() == this) opponent.setTarget(null);
        opponent = null;
    }

    private boolean seesPlayer(IsoPlayer player) {
        if (player.isDead() || player.isInvisible() || player.getZi() != getZi()) return false;
        float distance = DistToSquared(player);
        if (distance > 12 * 12 || (distance > 2 * 2 && !isFacingObject(player, 0f))) return false;
        var sight = LosUtil.lineClear(getCell(), getXi(), getYi(), getZi(), player.getXi(), player.getYi(), getZi(), false);
        return sight == LosUtil.TestResults.Clear || sight == LosUtil.TestResults.ClearThroughOpenDoor
                || sight == LosUtil.TestResults.ClearThroughWindow;
    }

    private void decide(IsoPlayer player) {
        if (aggressor != null && (aggressor.isDead() || aggressor.getZi() != getZi() || DistToSquared(aggressor) > 100)) aggressor = null;
        IsoGameCharacter target = aggressor != null ? aggressor : nearbyZombie();
        if (opponent != null && opponent != target) releaseOpponent();
        if (!recognizedPlayer && target == null && seesPlayer(player)) {
            // Three sightings on the existing decision timer span about one second.
            if (++clearSightSamples < 3) {
                faceLocationF(player.getX(), player.getY());
                return;
            }
            recognizedPlayer = true;
        }
        clearSightSamples = 0;
        if (target != null && DistToSquared(target) <= 1.8f && reachable(target.getCurrentSquare())) {
            destination = null;
            faceLocationF(target.getX(), target.getY());
            if (attackDelay <= 0 && !target.isInvulnerable() && !target.isGodMod()) {
                swing = 0.6f;
                attackDelay = 1.5f;
                if (target instanceof IsoPlayer victim) {
                    victim.hitConsequences((HandWeapon) primaryHandItem, this, false, 0.34f, false);
                } else {
                    IsoZombie zombie = (IsoZombie) target;
                    zombie.setAttackedBy(this);
                    zombie.applyDamage(0.34f);
                    if (zombie.isDead()) {
                        zombie.Kill((HandWeapon) primaryHandItem, this);
                        zombie.die();
                    } else {
                        opponent = zombie;
                        zombie.setTarget(this);
                    }
                }
            }
            return;
        }
        if (target == null && (destination != null || rest > 0)) return;
        int dx = target == null ? Rand.Next(-1, 2) : Integer.compare(target.getXi(), getXi());
        int dy = target == null ? Rand.Next(-1, 2) : Integer.compare(target.getYi(), getYi());
        IsoGridSquare next = getCell().getGridSquare(getXi() + dx, getYi() + dy, getZi());
        destination = next != getCurrentSquare() && reachable(next) && next.isFree(false) && next.isSolidFloor() ? next : null;
        if (target == null) rest = Rand.Next(1, 5);
    }

    @Override public void update() {
        IsoPlayer player = IsoPlayer.getInstance();
        if (!present) return;
        if (isDead() && getCurrentSquare() != null) {
            die();
            return;
        }
        if (player == null || getCurrentSquare() == null || DistToSquared(player) > 64 * 64) {
            leave();
            return;
        }
        float dt = Math.min(0.25f, GameTime.getInstance().getMultipliedSecondsSinceLastUpdate());
        decision -= dt;
        rest -= dt;
        swing -= dt;
        attackDelay -= dt;
        if (decision <= 0) {
            decision = 0.55f;
            decide(player);
        }
        setLastX(getX());
        setLastY(getY());
        setSquare(getCurrentSquare());
        setTargetAlpha(0, getCurrentSquare().isCanSee(0) ? 1f : 0f);
        updateAlpha();
        boolean walking = destination != null && clearSightSamples == 0;
        if (walking && swing <= 0) {
            float dx = destination.getX() + 0.5f - getX();
            float dy = destination.getY() + 0.5f - getY();
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (distance < 0.08f || !reachable(destination)) destination = null;
            else {
                setForwardDirection(dx / distance, dy / distance);
                float scale = Math.min(1, 1.3f * dt / distance);
                setNextX(getX() + dx * scale);
                setNextY(getY() + dy * scale);
            }
        }
        setMoving(walking && destination != null);
        animate(clearSightSamples > 0 ? "aim" : swing > 0 ? "melee" : destination != null ? "movement" : "idle");
    }
}
