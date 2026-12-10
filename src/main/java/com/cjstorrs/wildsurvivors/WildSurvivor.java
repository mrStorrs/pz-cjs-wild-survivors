package com.cjstorrs.wildsurvivors;

import java.io.IOException;
import java.io.UncheckedIOException;
import se.krka.kahlua.vm.KahluaTable;
import zombie.GameTime;
import zombie.ai.states.ClimbOverFenceState;
import zombie.ai.states.ClimbThroughWindowState;
import zombie.characters.*;
import zombie.core.random.Rand;
import zombie.debug.DebugLog;
import zombie.core.skinnedmodel.visual.*;
import zombie.inventory.InventoryItem;
import zombie.inventory.types.HandWeapon;
import zombie.inventory.types.WeaponType;
import zombie.iso.*;

public final class WildSurvivor extends IsoLivingCharacter implements IHumanVisual {
    private final HumanVisual visual = new HumanVisual(this);
    private final ItemVisuals clothes = new ItemVisuals();
    private IsoPlayer aggressor;
    private final IsoZombie[] pursuers = new IsoZombie[9];
    private int pursuerCount;
    private final byte[] hiddenSamples = new byte[9];
    private int recoverySamples;
    private int sightCursor;
    private IsoGridSquare sprintThrough;
    private boolean sprinting;
    private int escapeDX, escapeDY;
    final int homeX, homeY;
    private final byte[] biteRecovery = new byte[9];
    private final boolean[] closingBite = new boolean[9];
    private final ThreatAssessment threats = new ThreatAssessment();
    private ThreatAssessment.Response response = ThreatAssessment.Response.ROUTINE;
    private IsoGridSquare escapeStep;
    private IsoGameCharacter pendingStrike;
    private TerrainCrossing crossing;
    private boolean vaulting, groundSwing;
    private float terrainTime, terrainSearchDelay;
    private float windup;
    private MeleeProfile melee;
    private IsoGridSquare destination;
    private float decision;
    private float rest;
    private float attackDelay;
    private float swing;
    private float shoveDelay;
    private boolean backpedaling;
    private float retreatX, retreatY;
    private int clearSightSamples;
    private boolean recognizedPlayer;
    private String pose;
    private String idlePose = "idle";
    private final SupplyRun supplyRun;
    boolean present = true;

    final KahluaTable home;
    int earnedMeleeTier;
    ResidentRanged ranged;
    private boolean saveFailureReported;

    WildSurvivor(IsoGridSquare square, KahluaTable home, boolean female, boolean restore) {
        super(square.getCell(), square.getX(), square.getY(), square.getZ());
        this.home = home;
        homeX = home.rawget("homeX") instanceof Number x ? x.intValue() : Integer.MIN_VALUE;
        homeY = home.rawget("homeY") instanceof Number y ? y.intValue() : Integer.MIN_VALUE;
        supplyRun = new SupplyRun(this);
        // The base constructor registers three audio emitters globally. Ambient actors are silent.
        emitter.unregister();
        descriptor = new SurvivorDesc(false);
        descriptor.setFemale(female);
        setFemale(descriptor.isFemale());
        SurvivorFactory.setTorso(descriptor);
        initWornItems("Human");
        initAttachedItems("Human");
        InitSpriteParts(descriptor);
        setHealth(2);
        if (restore) {
            try {
                ResidentState.restore(this, (KahluaTable) home.rawget("equipment"));
                ranged = ResidentRanged.restore(this);
            } catch (IOException | RuntimeException failure) {
                present = false;
                leave();
                if (failure instanceof IOException io) throw new UncheckedIOException(io);
                throw (RuntimeException) failure;
            }
        } else {
            visual.dressInNamedOutfit(StartingLoadout.outfit(Rand::Next), clothes);
            getWornItems().setFromItemVisuals(clothes);
            getWornItems().getItemVisuals(clothes);
            getWornItems().addItemsToItemContainer(getInventory());
            setPrimaryHandItem(getInventory().AddItem(StartingLoadout.weapon(Rand::Next)));
        }
        earnedMeleeTier = home.rawget("earnedMeleeTier") instanceof Double saved ? saved.intValue() : equippedMeleeTier();
        if (earnedMeleeTier > 0 && home.rawget("meleeEnrolledAt") == null)
            home.rawset("meleeEnrolledAt", GameTime.getInstance().getWorldAgeHours());
        setShootable(true);
        setVariable("CombatSpeed", 1f);
        setVariable("WalkSpeed", 1f);
        setSceneCulled(false);
        if (restore) supplyRun.resumeSleep(square);
        animate(idlePose);
    }

    @Override public void setPrimaryHandItem(InventoryItem item) {
        if (primaryHandItem == item) return;
        // The vanilla setter calls player-only Lua listeners; this actor owns its own equipment.
        setEquipParent(primaryHandItem, item, item != getSecondaryHandItem());
        primaryHandItem = item;
        HandWeapon weapon = item instanceof HandWeapon held ? held : null;
        setUseHandWeapon(weapon);
        pendingStrike = null;
        groundSwing = false;
        melee = null;
        WeaponType type = weapon == null ? WeaponType.UNARMED : WeaponType.getWeaponType(weapon);
        if (weapon != null && weapon.isMelee() && !weapon.isRanged() && type != WeaponType.THROWING) {
            melee = MeleeProfile.fromStats(weapon.getMaxDamage(), weapon.getMaxRange(this) * weapon.getRangeMod(this),
                    Math.max(weapon.getMinimumSwingTime(), weapon.getSwingTime()) * weapon.getSpeedMod(this),
                    weapon.getBaseSpeed());
        }
        setVariable("Weapon", type.getType());
        resetEquippedHandsModels();
    }

    int equippedMeleeTier() { return melee == null ? 0 : melee.tier(); }

    @Override public void setSecondaryHandItem(InventoryItem item) {
        if (secondaryHandItem == item) return;
        setEquipParent(secondaryHandItem, item, item != getPrimaryHandItem());
        secondaryHandItem = item;
        resetEquippedHandsModels();
    }

    // The vanilla overlay handles player speech and assumes a network AI even in debug single player.
    @Override public void renderlast() {}

    public void receiveBite(IsoZombie zombie) {
        if (!present || isDead()) {
            zombie.setTarget(null);
            return;
        }
        if (isInvulnerable() || isGodMod() || zombie.isNoTeeth() || DistToSquared(zombie) > 1.69f || !reachable(zombie.getCurrentSquare())) return;
        int slot = pursuerSlot(zombie);
        if (slot >= 0) {
            if (biteRecovery[slot] > 0) return;
            biteRecovery[slot] = 3;
            closingBite[slot] = false;
        } else if (zombie.getVariableBoolean("AttackDidDamage")) {
            return;
        }
        setAttackedBy(zombie);
        applyDamage(0.28f);
        zombie.setVariable("AttackDidDamage", true);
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

    void remember() {
        try {
            ResidentState.save(this);
            saveFailureReported = false;
        } catch (RuntimeException failure) {
            if (!saveFailureReported) {
                DebugLog.log("CJS Wild Survivors: keeping previous snapshot at "
                        + home.rawget("homeX") + "," + home.rawget("homeY") + ": " + failure);
                saveFailureReported = true;
            }
        }
    }

    @Override public void removeFromWorld() {
        if (present) remember();
        supplyRun.unload();
        present = false;
        emitter.stopAll();
        emitter.unregister();
        setSceneCulled(true);
        prunePursuers(true);
        pendingStrike = null;
        aggressor = null;
        crossing = null;
        vaulting = groundSwing = false;
        destination = null;
        super.removeFromWorld();
    }

    private void leave() {
        removeFromWorld();
        removeFromSquare();
    }

    boolean pursued() { return pursuerCount > 0 || breakingContact(); }

    boolean walkingToSquare() { return destination != null; }

    void walkTo(IsoGridSquare square) { destination = square; }

    void actionPose(String action) {
        idlePose = "sleep".equals(action) ? "onbed" : action != null ? "actions" : "idle";
        String prop = "eat".equals(action) ? "Apple_Ground" : "drink".equals(action) ? "WaterBottle" : null;
        if (!java.util.Objects.equals(overrideSecondaryHandModel, prop)) {
            overrideSecondaryHandModel = prop;
            resetEquippedHandsModels();
        }
        if ("eat".equals(action)) setVariable("FoodType", "EatSmall");
        else clearVariable("FoodType");
        if (action != null) setVariable("PerformingAction", action);
        else clearVariable("PerformingAction");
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

    private IsoZombie assessThreats() {
        int alerts = 0;
        threats.reset(getXi() + 0.5f - getX(), getYi() + 0.5f - getY());
        IsoZombie best = null;

        for (int x = -3; x <= 3; x++) {
            for (int y = -3; y <= 3; y++) {
                IsoGridSquare square = getCell().getGridSquare(getXi() + x, getYi() + y, getZi());
                if (square == null) continue;
                var occupants = square.getMovingObjects();
                boolean visible = false, blocked = false;
                for (int i = 0; i < Math.min(occupants.size(), 6); i++) {
                    if (!(occupants.get(i) instanceof IsoZombie z) || z.isDead() || z.isReanimatedForGrappleOnly()) continue;
                    if (isAsleep()) supplyRun.wakeForPounding(z);
                    if (blocked) continue;
                    float dx = z.getX() - getX(), dy = z.getY() - getY();
                    if (dx*dx + dy*dy >= 16f || !ThreatAssessment.approaching(dx, dy,
                            z.getX()-z.getLastX(), z.getY()-z.getLastY(), z.getTarget() == this)) continue;
                    if (!visible) {
                        var sight = LosUtil.lineClear(getCell(), getXi(), getYi(), getZi(), square.getX(), square.getY(), getZi(), false);
                        if (sight != LosUtil.TestResults.Clear && sight != LosUtil.TestResults.ClearThroughOpenDoor) {
                            if (!isAsleep()) break;
                            blocked = true;
                            continue;
                        }
                        visible = true;
                    }
                    if (z.getTarget() == this) {
                        if (pursuerSlot(z) >= 0) z.timeSinceSeenFlesh = 0;
                    } else if (alerts < 2 && z.getTarget() == null && dx*dx + dy*dy <= 2.25f && pursuerSlot(z) >= 0) {
                        z.timeSinceSeenFlesh = 0;
                        z.spotted(this, true);
                        alerts++;
                    }
                    boolean fast = z.running || z.getSpeedType() == IsoZombie.SPEED_SPRINTER;
                    if (threats.observe(dx, dy, fast)) best = z;
                }
            }
        }
        escapeStep = null;
        if (best == null) {
            response = ThreatAssessment.Response.ROUTINE;
            return null;
        }
        int exits = 0;
        IsoGridSquare splitStep = null;
        float splitClearance = -1f, bestSide = -Float.MAX_VALUE;
        float bestClearance = -1f;
        float bestAway = -Float.MAX_VALUE;
        for (int dir = 0; dir < 8; dir++) {
            int dx = ThreatAssessment.DX[dir], dy = ThreatAssessment.DY[dir];
            var next = getCell().getGridSquare(getXi()+dx, getYi()+dy, getZi());
            if (!reachable(next) || !next.isSolidFloor() || !next.isFree(false)) continue;
            float clearance = threats.clearance(dir);
            if (clearance < 2.25f) continue;
            exits++;
            float away = (dx*(getX()-best.getX()) + dy*(getY()-best.getY())) * (dx*dy == 0 ? 1f : 0.7071f);
            float lateral = Math.abs(dx*(getY()-best.getY()) - dy*(getX()-best.getX())) * (dx*dy == 0 ? 1f : 0.7071f);
            if (away >= 0 && (lateral > bestSide || (lateral == bestSide && clearance > splitClearance))) {
                splitClearance = clearance;
                bestSide = lateral;
                splitStep = next;
            }
            if (clearance > bestClearance || (clearance == bestClearance && away > bestAway)) {
                bestClearance = clearance;
                bestAway = away;
                escapeStep = next;
            }
        }
        boolean depleted = getHealth() < 1.2f || getStats().get(CharacterStat.ENDURANCE) < 0.35f
                || getStats().get(CharacterStat.FATIGUE) > 0.7f;
        response = threats.response(exits, depleted);
        if (response == ThreatAssessment.Response.SPLIT && splitStep != null) escapeStep = splitStep;
        return best;
    }

    private int pursuerSlot(IsoZombie zombie) {
        for (int i = 0; i < pursuerCount; i++) if (pursuers[i] == zombie) return i;
        if (pursuerCount == pursuers.length) return -1;
        pursuers[pursuerCount] = zombie;
        biteRecovery[pursuerCount] = 0;
        closingBite[pursuerCount] = false;
        hiddenSamples[pursuerCount] = 0;
        return pursuerCount++;
    }

    private void prunePursuers(boolean leaving) {
        if (sightCursor >= pursuerCount) sightCursor = 0;
        int firstSight = sightCursor;
        sightCursor += 2;
        for (int i = pursuerCount - 1; i >= 0; i--) {
            IsoZombie z = pursuers[i];
            if (!leaving && !z.isDead() && z.getCurrentSquare() != null && z.getTarget() == this
                    && z.getZi() == getZi() && DistToSquared(z) <= (breakingContact() ? 24*24f : 64f)
                    && (i < firstSight || i >= firstSight+2 || !lostBehindCover(i, z))) {
                if (biteRecovery[i] > 0) biteRecovery[i]--;
                // Non-player targets can remain in the bite state without a collision event.
                boolean contact = biteRecovery[i] == 0 && z.isZombieAttacking(this) && DistToSquared(z) <= 0.72f*0.72f
                        && !z.isStaggerBack() && !z.isOnFloor() && z.isFacingLocation(getX(), getY(), 0.4f);
                if (contact && closingBite[i]) receiveBite(z);
                closingBite[i] = contact && biteRecovery[i] == 0;
                continue;
            }
            if (z.getTarget() == this) z.setTarget(null);
            pursuers[i] = pursuers[--pursuerCount];
            biteRecovery[i] = biteRecovery[pursuerCount];
            closingBite[i] = closingBite[pursuerCount];
            hiddenSamples[i] = hiddenSamples[pursuerCount];
            pursuers[pursuerCount] = null;
        }
    }

    boolean breakingContact() { return recoverySamples > 0; }

    private boolean lostBehindCover(int slot, IsoZombie zombie) {
        if (!breakingContact()) return false;
        if (blockedSight(zombie, getCurrentSquare())) return ++hiddenSamples[slot] >= 2;
        hiddenSamples[slot] = 0;
        return false;
    }

    private boolean blockedSight(IsoZombie zombie, IsoGridSquare square) {
        return LosUtil.lineClear(getCell(), zombie.getXi(), zombie.getYi(), getZi(),
                square.getX(), square.getY(), getZi(), false) == LosUtil.TestResults.Blocked;
    }

    private boolean fleeTile(IsoGridSquare from, IsoGridSquare to, int dx, int dy) {
        if (to == null || !to.isSolidFloor() || !to.isFree(false)
                || from.testCollideAdjacent(this, dx, dy, 0)) return false;
        var building = to.getBuilding();
        return building == null || building.getDef() == null || building.getDef().getX() != homeX
                || building.getDef().getY() != homeY || building == getCurrentSquare().getBuilding();
    }

    private void escape(IsoZombie threat) {
        backpedaling = false;
        clearSightSamples = 0;
        destination = sprintThrough = null;
        sprinting = false;
        if (threat == null && pursuerCount == 0) {
            pendingStrike = null;
            --recoverySamples;
            return;
        }
        recoverySamples = 10;
        if (threat == null) {
            for (int i = 0; i < pursuerCount; i++)
                if (threat == null || DistToSquared(pursuers[i]) < DistToSquared(threat)) threat = pursuers[i];
        }
        var here = getCurrentSquare();
        float awayX = getX() - threat.getX(), awayY = getY() - threat.getY();
        float length = Math.max(.1f, (float)Math.hypot(awayX, awayY));
        float best = -Float.MAX_VALUE;
        int checkedSight = 0;
        int awayDir = Math.floorMod(Math.round((float)(Math.atan2(awayY,awayX) * 4 / Math.PI)),8);
        for (int n = 0; n < 8; n++) {
            int dir = (awayDir + (n%2==0 ? -n/2 : (n+1)/2)) & 7;
            int dx = ThreatAssessment.DX[dir], dy = ThreatAssessment.DY[dir];
            float clearance = threats.clearance(dir);
            if (!threats.canFlee(dir)) continue;
            float unit = dx*dy == 0 ? 1f : .7071f;
            float score = unit*(dx*awayX+dy*awayY)/length*4f + Math.min(9f,clearance)*.2f
                    + unit*(dx*escapeDX+dy*escapeDY)*.3f;
            if (homeX != Integer.MIN_VALUE && DistToSquared(homeX+.5f, homeY+.5f) < 100f
                    && dx*(homeX-getX())+dy*(homeY-getY()) > 0) score -= 3f;
            boolean checkSight = checkedSight < 3 && length <= 6f;
            if (score + (checkSight ? 7f : 1f) <= best) continue;
            var first = getCell().getGridSquare(getXi()+dx,getYi()+dy,getZi());
            if (!fleeTile(here,first,dx,dy)) continue;
            var second = getCell().getGridSquare(first.getX()+dx,first.getY()+dy,getZi());
            if (!safeSecondStep(clearance,dx*dy!=0) || !fleeTile(first,second,dx,dy)) second = null;
            if (second != null) score += 1f;
            if (checkSight) {
                checkedSight++;
                if (blockedSight(threat,second == null ? first : second)) score += 6f;
            }
            if (score <= best || first.isVehicleIntersecting()) continue;
            best = score;
            destination = first;
            sprintThrough = second == null || second.isVehicleIntersecting() ? null : second;
        }
        if (destination != null) {
            pendingStrike = null;
            swing = 0;
            escapeDX = destination.getX() - getXi();
            escapeDY = destination.getY() - getYi();
            sprinting = true;
        } else if (canStrike(threat)) {
            prepareStrike(threat);
        }
    }

    // Leave room for the entire second stride, even when the closest threat is directly ahead.
    static boolean safeSecondStep(float firstClearanceSquared, boolean diagonal) {
        return firstClearanceSquared >= (diagonal ? 6.84f : 4.85f);
    }

    private void prepareStrike(IsoGameCharacter target) {
        faceLocationF(target.getX(), target.getY());
        if (attackDelay > 0 || pendingStrike != null || target.isInvulnerable() || target.isGodMod()) return;
        if (target instanceof IsoZombie z && !safeOrdinaryStrike(z)) return;
        setVariable("AimFloorAnim",target.isOnFloor());
        startStrike(target);
    }

    private boolean seesPlayer(IsoPlayer player) {
        if (player.isDead() || player.isInvisible() || player.getZi() != getZi()) return false;
        float distance = DistToSquared(player);
        if (distance > 12 * 12 || (distance > 2 * 2 && !isFacingObject(player, 0f))) return false;
        var sight = LosUtil.lineClear(getCell(), getXi(), getYi(), getZi(), player.getXi(), player.getYi(), getZi(), false);
        return sight == LosUtil.TestResults.Clear || sight == LosUtil.TestResults.ClearThroughOpenDoor
                || sight == LosUtil.TestResults.ClearThroughWindow;
    }

    void stepAside(IsoZombie target, IsoPlayer player) {
        destination = escapeStep;
        if (destination != null) return;
        int dx = Integer.compare(target.getYi(), getYi());
        int dy = Integer.compare(getXi(), target.getXi());
        for (int sign = 1; sign >= -1; sign -= 2) {
            var next = getCell().getGridSquare(getXi() + sign * dx, getYi() + sign * dy, getZi());
            if (next != player.getCurrentSquare() && reachable(next) && next.isSolidFloor() && next.isFree(false)) {
                destination = next;
                return;
            }
        }
    }

    void drawPursuer(IsoZombie z) {
        if (pursuerSlot(z) >= 0) {
            z.timeSinceSeenFlesh = 0f;
            z.setTarget(this);
        }
    }

    private boolean canStrike(IsoGameCharacter target) {
        if (melee == null || target.isDead() || target.getCurrentSquare() == null || target.getZi() != getZi()) return false;
        float reachSquared = target instanceof IsoPlayer ? 1.8f : melee.reachSquared();
        if (DistToSquared(target) > reachSquared) return false;
        IsoGridSquare square = target.getCurrentSquare();
        if (Math.abs(getXi() - square.getX()) <= 1 && Math.abs(getYi() - square.getY()) <= 1) return reachable(square);
        return !LosUtil.lineClearCollide(square.getX(), square.getY(), square.getZ(), getXi(), getYi(), getZi(), false);
    }

    private void landStrike() {
        IsoGameCharacter target = pendingStrike;
        pendingStrike = null;
        if (target instanceof IsoZombie z && !groundSwing && !safeOrdinaryStrike(z)) return;
        if (groundSwing) {
            boolean safe = crossing != null && crossing.fallenOnLanding() && crossing.safeLanding(this, true);
            finishCrossing();
            if (!safe) return;
        }
        if (!canStrike(target) || target.isInvulnerable() || target.isGodMod()) return;
        var forward = getForwardDirection();
        if (forward.x * (target.getX() - getX()) + forward.y * (target.getY() - getY()) < 0f) return;
        if (target instanceof IsoPlayer victim) {
            victim.hitConsequences(getUseHandWeapon(), this, false, 0.34f, false);
        } else {
            IsoZombie zombie = (IsoZombie) target;
            zombie.setAttackedBy(this);
            zombie.applyDamage(melee.damage(Rand.Next(0f, 1f)));
            if (zombie.isDead()) {
                zombie.Kill(getUseHandWeapon(), this);
                zombie.die();
            } else if (pursuerSlot(zombie) >= 0) {
                zombie.timeSinceSeenFlesh = 0f;
                zombie.setTarget(this);
            }
        }
    }

    private void finishCrossing() {
        crossing = null;
        vaulting = false;
        destination = null;
        terrainTime = 2f;
        if (groundSwing) {
            groundSwing = false;
            pendingStrike = null;
        }
    }

    private boolean continueCrossing() {
        if (terrainTime <= 0 || aggressor != null || crossing.pursuer.isDead()
                || !vaulting && crossing.lungeAtLanding() || !crossing.safeLanding(this,!vaulting)) {
            finishCrossing();
            return false;
        }
        if (vaulting) return true;
        if (getCurrentSquare() != crossing.clear || DistToSquared(crossing.clear.getX()+0.5f,crossing.clear.getY()+0.5f) > 0.11f) {
            destination = crossing.clear;
            return true;
        }
        destination = null;
        var target = crossing.pursuer;
        faceLocationF(target.getX(),target.getY());
        if (crossing.fallenOnLanding() && canStrike(target) && attackDelay <= 0 && pendingStrike == null) {
            startStrike(target);
            groundSwing = true;
            setVariable("AimFloorAnim",true);
        }
        return true;
    }

    private boolean safeOrdinaryStrike(IsoZombie z) {
        if (z.isOnFloor()) return terrainTime <= 0 && !TerrainCrossing.lunging(z) && !threats.crowded();
        return !z.isCurrentState(ClimbOverFenceState.instance())
                && !z.isCurrentState(ClimbThroughWindowState.instance());
    }

    private void startStrike(IsoGameCharacter target) {
        attackDelay = target instanceof IsoPlayer ? 1.5f : melee.recovery();
        swing = Math.min(0.6f, attackDelay);
        windup = swing / 3f;
        pendingStrike = target;
    }

    private void vault(float dt) {
        float x = crossing.landing.getX()+0.5f, y = crossing.landing.getY()+0.5f;
        float dx = x-getX(), dy = y-getY();
        float distance = (float)Math.sqrt(dx*dx+dy*dy);
        if (distance < 0.06f) {
            vaulting = false;
            destination = crossing.clear;
            var pursuer = crossing.pursuer;
            if (pursuer.getTarget() == this && !pursuer.isOnFloor()
                    && !pursuer.isCurrentState(ClimbOverFenceState.instance())
                    && !pursuer.isCurrentState(ClimbThroughWindowState.instance())) {
                // The pursuit target moved behind the obstacle during the native repath delay.
                pursuer.allowRepathDelay = 0;
                pursuer.spotted(this, true);
            }
            return;
        }
        float scale = Math.min(1f,1.8f*dt/distance);
        x = getX()+dx*scale;
        y = getY()+dy*scale;
        if (getCurrentSquare() == crossing.takeoff && ((int)x != getXi() || (int)y != getYi()) && !crossing.canCross(this)) {
            finishCrossing();
            return;
        }
        setForwardDirection(dx/distance,dy/distance);
        setNextX(x);
        setNextY(y);
    }

    private void decide(IsoPlayer player) {
        prunePursuers(false);
        if (aggressor != null && (aggressor.isDead() || aggressor.getZi() != getZi() || DistToSquared(aggressor) > 100)) aggressor = null;
        IsoGameCharacter target = aggressor != null ? aggressor : assessThreats();
        if (target == null && ranged != null && !isAsleep() && !breakingContact()) target = ranged.distantThreat();
        if (target != null || breakingContact() || pursuerCount > 0 && supplyRun.retiring()) supplyRun.interrupt();
        if (isOnBed() && !isAsleep() && !supplyRun.getUp()) return;
        if (ranged != null && ranged.decide(target instanceof IsoZombie z ? z : null, player,
                aggressor != null || breakingContact() || crossing != null || response == ThreatAssessment.Response.WITHDRAW,
                response == ThreatAssessment.Response.SPLIT || threats.flanked() || threats.crowded())) {
            clearSightSamples = 0;
            return;
        }
        if (aggressor == null && (breakingContact() || response == ThreatAssessment.Response.WITHDRAW)) {
            if (crossing != null) finishCrossing();
            escape((IsoZombie) target);
            return;
        }
        sprintThrough = null;
        sprinting = false;
        if (crossing != null && continueCrossing()) return;
        if (!isAsleep() && !recognizedPlayer && target == null && seesPlayer(player)) {
            // Three sightings on the existing decision timer span about one second.
            if (++clearSightSamples < 3) {
                faceLocationF(player.getX(), player.getY());
                return;
            }
            recognizedPlayer = true;
        }
        clearSightSamples = 0;
        boolean stalled = backpedaling && destination != null && DistToSquared(retreatX, retreatY) < 0.02f;
        backpedaling = false;
        if (target instanceof IsoZombie zombie) {
            boolean contact = canStrike(target);
            if (threats.crowded() && shoveDelay <= 0 && contact && DistToSquared(zombie) <= 1.44f && !zombie.isOnFloor()
                    && !zombie.isGodMod() && !zombie.isInvulnerable()) {
                faceLocationF(zombie.getX(), zombie.getY());
                zombie.setAttackedBy(this);
                zombie.getHitDir().set(zombie.getX() - getX(), zombie.getY() - getY()).normalize();
                zombie.setHitForce(0.5f);
                zombie.setStaggerBack(true);
                zombie.setHitReaction("");
                zombie.reportEvent("wasHit");
                shoveDelay = 3f;
                attackDelay = Math.max(attackDelay, 0.4f);
            }
            boolean disengage = response == ThreatAssessment.Response.WITHDRAW || response == ThreatAssessment.Response.SPLIT;
            boolean spacing = attackDelay > 0 || threats.flanked();
            if ((disengage || spacing) && terrainTime <= 0 && terrainSearchDelay <= 0 && pendingStrike == null) {
                terrainSearchDelay = 2f;
                crossing = TerrainCrossing.choose(this, zombie);
                if (crossing != null) {
                    vaulting = true;
                    destination = null;
                    terrainTime = 7f;
                    setVariable(crossing.window ? "ClimbWindowStarted" : "ClimbFenceStarted",false);
                    setVariable(crossing.window ? "ClimbWindowOutcome" : "ClimbFenceOutcome","success");
                    return;
                }
            }
            if ((disengage || spacing) && (!contact || (escapeStep != null && !stalled))) {
                destination = escapeStep;
                backpedaling = escapeStep != null;
                retreatX = getX();
                retreatY = getY();
                faceLocationF(zombie.getX(), zombie.getY());
                return;
            }
        }
        if (target != null && canStrike(target)) {
            destination = null;
            prepareStrike(target);
            return;
        }
        if (target instanceof IsoZombie && response != ThreatAssessment.Response.ENGAGE && escapeStep == null) {
            destination = null;
            return;
        }
        if (target == null && (supplyRun.calm(player) || destination != null || rest > 0)) return;
        int dx = target == null ? Rand.Next(-1, 2) : Integer.compare(target.getXi(), getXi());
        int dy = target == null ? Rand.Next(-1, 2) : Integer.compare(target.getYi(), getYi());
        IsoGridSquare next = getCell().getGridSquare(getXi() + dx, getYi() + dy, getZi());
        destination = next != getCurrentSquare() && reachable(next) && next.isFree(false) && next.isSolidFloor() ? next : null;
        if (target == null) rest = Rand.Next(1, 5);
    }

    @Override public void postupdate() {
        if (!vaulting || !isCollidable()) {
            super.postupdate();
            return;
        }
        // The actor's own controlled vault replaces collision only during this checked one-edge move.
        setCollidable(false);
        try {
            super.postupdate();
        } finally {
            setCollidable(true);
        }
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
        terrainTime -= dt;
        terrainSearchDelay -= dt;
        decision -= dt;
        rest -= dt;
        swing -= dt;
        attackDelay -= dt;
        shoveDelay -= dt;
        if (pendingStrike != null) {
            windup -= dt;
            if (windup <= 0) landStrike();
        }
        if (decision <= 0) {
            decision = 0.55f;
            decide(player);
        }
        setLastX(getX());
        setLastY(getY());
        setSquare(getCurrentSquare());
        setTargetAlpha(0, getCurrentSquare().isCanSee(0) ? 1f : 0f);
        updateAlpha();
        if (vaulting) {
            setMoving(false);
            animate(crossing.window ? "climbwindow" : "climbfence");
            vault(dt);
            return;
        }
        boolean walking = destination != null && clearSightSamples == 0;
        if (walking && swing <= 0) {
            float dx = destination.getX() + 0.5f - getX();
            float dy = destination.getY() + 0.5f - getY();
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            if (!reachable(destination)) destination = sprintThrough = null;
            else if (distance < 0.08f) {
                destination = sprintThrough;
                sprintThrough = null;
            }
            else {
                if (!backpedaling) setForwardDirection(dx / distance, dy / distance);
                float scale = Math.min(1, (sprinting ? 3.8f : 1.3f) * dt / distance);
                setNextX(getX() + dx * scale);
                setNextY(getY() + dy * scale);
            }
        }
        setSprinting(sprinting && walking && destination != null);
        setMoving(walking && destination != null);
        animate(clearSightSamples > 0 ? "aim" : shoveDelay > 2.65f ? "shove" : swing > 0 ? "melee" : destination != null ? "movement" : idlePose);
    }
}
