package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.*;
import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.observation.raw.Visibility;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Alliance;
import com.github.ocraft.s2client.protocol.unit.DisplayType;
import com.github.ocraft.s2client.protocol.unit.Tag;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.gamestate.GameCache;
import com.ketroc.Switches;
import com.ketroc.bots.Bot;
import com.ketroc.geometry.Position;
import com.ketroc.managers.ArmyManager;
import com.ketroc.models.CycloneKillTracker;
import com.ketroc.utils.*;

import java.util.*;

public class Cyclone extends BasicUnitMicro {
    public static float ACQUIRE_LOCK_RANGE = 6f;
    public static float LOCK_LEASH_RANGE = 9f;

    //list of unit types to never lock-on to TODO: check if KD8Charge unit ever exists
    public static final Set<Units> NEVER_LOCK_TYPES = new HashSet<>(Set.of(
            Units.ZERG_PARASITIC_BOMB_DUMMY, Units.PROTOSS_INTERCEPTOR, Units.PROTOSS_ADEPT_PHASE_SHIFT,
            Units.PROTOSS_DISRUPTOR_PHASED, Units.TERRAN_KD8CHARGE, Units.ZERG_EGG, Units.ZERG_LARVA,
            Units.ZERG_CHANGELING, Units.ZERG_CHANGELING_MARINE, Units.ZERG_CHANGELING_MARINE_SHIELD,
            Units.TERRAN_SCV, Units.ZERG_DRONE, Units.ZERG_DRONE_BURROWED, Units.PROTOSS_PROBE, Units.TERRAN_MULE,
            Units.TERRAN_MISSILE_TURRET, Units.ZERG_SPORE_CRAWLER, Units.ZERG_SPORE_CRAWLER_UPROOTED, Units.ZERG_SPINE_CRAWLER_UPROOTED));

    //list of units to soft-lock-on (keep reassessing)
    public static final Set<Units> SOFT_LOCK_TYPES = new HashSet<>(Set.of(
            Units.ZERG_BROODLING, Units.ZERG_LOCUS_TMP, Units.ZERG_LOCUS_TMP_FLYING));

    public static final Set<Units> AUTOATTACK_WHEN_UNSAFE = new HashSet<>(Set.of(
            Units.ZERG_ZERGLING, Units.TERRAN_REAPER, Units.TERRAN_HELLION,
            Units.ZERG_MUTALISK, Units.PROTOSS_PHOENIX, //Units.PROTOSS_INTERCEPTOR,
            Units.TERRAN_SCV, Units.ZERG_DRONE, Units.ZERG_DRONE_BURROWED, Units.PROTOSS_PROBE));

    public static Map<Tag, CycloneKillTracker> cycloneKillTracker = new HashMap<>();
    protected UnitInPool lockTarget;
    protected long lastLockBrokenFrame;

    public Cyclone(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
        cycloneKillTracker.put(unit.getTag(), new CycloneKillTracker(Time.nowFrames()));
    }

    public Cyclone(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
        cycloneKillTracker.put(unit.getTag(), new CycloneKillTracker(Time.nowFrames()));
    }

    public Cyclone(Unit unit, Point2d targetPos) {
        super(unit, targetPos, MicroPriority.SURVIVAL);
        cycloneKillTracker.put(unit.getTag(), new CycloneKillTracker(Time.nowFrames()));
    }

    public Cyclone(UnitInPool unit, Point2d targetPos) {
        super(unit, targetPos, MicroPriority.SURVIVAL);
    }

    @Override
    public void onStep() {
//        printUnitTag();
        if (!isAlive()) {
            onDeath();
            return;
        }

        removeLockTarget();
        setTargetPos();
        visualizeLock();

        //if currently trying to lock on
        if (lockTarget != null && UnitUtils.getOrder(unit.unit()) == Abilities.EFFECT_LOCK_ON) {
            if (!isSafeToAttemptLock(lockTarget)) {
                lockTarget = null;
            }
            else {
                return;
            }
        }

        //if cyclone is immobile
        if (!UnitUtils.canMove(unit.unit())) {
            return;
        }

        //find new target for lock
        if (lockTarget == null && !isLockOnCooldown()) {
            if (setLockTarget()) {
                return;
            }
        }

        //use basic attack
        if (lockTarget == null && UnitUtils.isWeaponAvailable(unit.unit())) {
            if (UnitUtils.isAttacking(unit.unit())) { //allow attack animation to complete
                return;
            }
            Optional<Unit> autoAttackTarget = getAutoAttackTarget();
            if (autoAttackTarget.isPresent()) {
                ActionHelper.unitCommand(unit.unit(), Abilities.ATTACK, autoAttackTarget.get(), false);
                return;
            }
        }

        //detour if unsafe
        if (!isSafe() && !stayInDamageRange()) {
            Point2d towardsRetreatPos = Position.towards(unit.unit(), ArmyManager.retreatPos, 2);
            if (isSafe(towardsRetreatPos)) { //first try going straight back
                ActionHelper.unitCommand(unit.unit(), Abilities.MOVE, ArmyManager.retreatPos, false);
            }
            else {
                detour();
            }
            return;
        }

        //continue moving to target
        if (!isMovingToTargetPos()) {
            ActionHelper.unitCommand(unit.unit(), Abilities.MOVE, targetPos, false);
        }

        //super.onStep();
    }

    private boolean isWithinRangeOfLockTarget(float range) {
        return lockTarget != null && UnitUtils.getDistance(unit.unit(), lockTarget.unit()) < range;
    }

    private boolean stayInDamageRange() {
        //no lock on
        if (lockTarget == null) {
            return false;
        }

        //already outside of max lock range
        if (!isWithinRangeOfLockTarget(ACQUIRE_LOCK_RANGE + getUnitRadii(lockTarget.unit()))) {
            return false;
        }

        //not about to lose lock
        if (!aboutToLoseLock(lockTarget)) {
            return false;
        }

        //useless targets
        if (SOFT_LOCK_TYPES.contains(lockTarget.unit().getType())) {
            return false;
        }

        //always maintain lock vs tempests
        if (lockTarget.unit().getType() == Units.PROTOSS_TEMPEST
                || lockTarget.unit().getType() == Units.ZERG_BROODLORD
                || lockTarget.unit().getType() == Units.PROTOSS_CARRIER
                || lockTarget.unit().getType() == Units.PROTOSS_MOTHERSHIP
                || lockTarget.unit().getType() == Units.TERRAN_SIEGE_TANK_SIEGED) {
            return true;
        }

        //stay in range if threat is small
        int damageNearCyclone = InfluenceMaps.getValue(InfluenceMaps.pointDamageToGroundValue, unit.unit().getPosition().toPoint2d());
        if (damageNearCyclone < 20 && damageNearCyclone < unit.unit().getHealth().orElse(0f) * 2) {
            return true;
        }

        //abandon lock if too much damage nearby
        if (UnitUtils.myUnitWithin1ShotThreat(unit.unit())) {
            return false;
        }

        //maintain lock if target near dead
        return targetNearDeath();
    }

    //enemy near maxed lock range of about to step into fog of war
    private boolean aboutToLoseLock(UnitInPool target) {
        return UnitUtils.getRange(lockTarget.unit(), unit.unit()) > LOCK_LEASH_RANGE + getUnitRadii(target.unit()) - 1.5f ||
                Bot.OBS.getVisibility(
                        Position.towards(lockTarget.unit().getPosition().toPoint2d(),
                                unit.unit().getPosition().toPoint2d(),
                                -2)
                ) != Visibility.VISIBLE;
    }

    private boolean targetNearDeath() {
        if (lockTarget == null) {
            return false;
        }
        int hpThreshold = (UnitUtils.hasUpgrade(Upgrades.CYCLONE_LOCK_ON_DAMAGE_UPGRADE) &&
                UnitUtils.getAttributes(lockTarget.unit()).contains(UnitAttribute.MECHANICAL)) ? 30 : 24;
        return lockTarget.unit().getHealth().orElse(9999f) < hpThreshold;
    }

    //choose targets to auto-attack
    private Optional<Unit> getAutoAttackTarget() {
        //if unsafe, attack fast units like zerglings/workers/hellions/reapers/etc, or 1shot kills
        List<UnitInPool> enemiesInRange = UnitUtils.getEnemyTargetsInRange(
                unit.unit(),
                enemy -> (
                        enemy.unit().getType() != Units.ZERG_ROACH && //animation takes too long to kite these
                        enemy.unit().getType() != Units.PROTOSS_ARCHON && //animation takes too long to kite these
                        enemy.unit().getType() != Units.ZERG_ULTRALISK //animation takes too long to kite these
                ) || UnitUtils.canOneShotEnemy(unit.unit(), enemy.unit())
        );
        if (!isSafe()) {
            return enemiesInRange.stream()
                    .filter(enemyInRange -> AUTOATTACK_WHEN_UNSAFE.contains(enemyInRange.unit().getType()) ||
                            UnitUtils.canOneShotEnemy(unit.unit(), enemyInRange.unit()))
                    .min(Comparator.comparing(enemyInRange -> enemyInRange.unit().getHealth().orElse(9999f)))
                    .map(UnitInPool::unit);
        }
        //if safe, attack any unit within range TODO: include destructible neutral units??
        else {
            return enemiesInRange.stream()
                    .filter(enemyInRange -> !UnitUtils.IGNORED_TARGETS.contains(enemyInRange.unit().getType()))
                    .min(Comparator.comparing(enemyInRange -> enemyInRange.unit().getHealth().orElse(9999f)))
                    .map(UnitInPool::unit);
        }
    }

    private boolean isSafeToAttemptLock(UnitInPool lockTarget) {
        if (Switches.isDivingTempests ||
                lockTarget.unit().getType() == Units.PROTOSS_TEMPEST ||
                UnitUtils.THOR_TYPE.contains(lockTarget.unit().getType()) ||
                lockTarget.unit().getType() == Units.TERRAN_PLANETARY_FORTRESS ||
                lockTarget.unit().getType() == Units.TERRAN_SIEGE_TANK ||
                UnitUtils.getRange(lockTarget.unit(), unit.unit()) <= ACQUIRE_LOCK_RANGE) {
            return true;
        }
        Point2d posForLock = getPosForLock(lockTarget.unit());
        int dmgAtLockPos = InfluenceMaps.getValue(InfluenceMaps.pointDamageToGroundValue, posForLock);
        boolean isSplash = InfluenceMaps.getValue(InfluenceMaps.pointPersistentDamageToGround, posForLock);
        return !isSplash && dmgAtLockPos < unit.unit().getHealth().orElse(0f);
    }

    protected void setTargetPos() {
        if (this instanceof Cyclone_RHD) {
            super.setTargetPos();
            return;
        }

        //locked on
        if (lockTarget != null) {
            targetPos = Position.towards(unit.unit().getPosition().toPoint2d(),
                    lockTarget.unit().getPosition().toPoint2d(), 2);
            return;
        }

        //retreat if lock-on is on cooldown
        if (isLockOnCooldown()) {
            targetPos = PosConstants.insideMainWall;
            return;
        }

        //go to a repair bay
        Optional<Point2d> closestRepairBay = getClosestRepairBay();
        if (closestRepairBay.isPresent() && (requiresRepairs(70) || underRepair(closestRepairBay.get()))) {
            targetPos = closestRepairBay.get();
            return;
        }

        //lock is off cooldown
        super.setTargetPos();
    }

    private boolean setLockTarget() {
        UnitInPool target = null;
        if (Switches.enemyHasTempests) {
            target = GameCache.allVisibleEnemiesList.stream()
                    .filter(enemy -> enemy.unit().getType() == Units.PROTOSS_TEMPEST &&
                            !UnitUtils.isSnapshot(enemy.unit()) &&
                            UnitUtils.getDistance(enemy.unit(), unit.unit()) - enemy.unit().getRadius() <= 15)
                    .min(Comparator.comparing(enemy -> UnitUtils.getDistance(enemy.unit(), unit.unit())))
                    .orElse(null);
        }
        if (target == null) { //hard lock target
            target = GameCache.allVisibleEnemiesList.stream()
                    .filter(enemy -> !ignoreTargets(enemy) &&
                            !SOFT_LOCK_TYPES.contains(enemy.unit().getType()) &&
                            enemy.unit().getDisplayType() == DisplayType.VISIBLE &&
                            !UnitUtils.isSnapshot(enemy.unit()) &&
                            (!UnitUtils.isStructure(enemy.unit().getType()) || UnitUtils.canAttack(enemy.unit())) && //units or attacking structures
                            UnitUtils.getRange(enemy.unit(), unit.unit()) - enemy.unit().getRadius() <=
                                    getRangeToCheck((Units) enemy.unit().getType()) &&
                            targetAcceptingMoreLocks(enemy) &&
                            isSafeToAttemptLock(enemy))
                    .min(Comparator.comparing(enemy -> UnitUtils.getDistance(enemy.unit(), unit.unit())))
                    .orElse(null);
        }
        if (target == null) { //soft lock target
            target = GameCache.allVisibleEnemiesList.stream()
                    .filter(enemy -> !ignoreTargets(enemy) &&
                            enemy.unit().getDisplayType() == DisplayType.VISIBLE &&
                            !UnitUtils.isSnapshot(enemy.unit()) &&
                            UnitUtils.getRange(enemy.unit(), unit.unit()) - enemy.unit().getRadius() <=
                                    getRangeToCheck((Units) enemy.unit().getType()) &&
                            targetAcceptingMoreLocks(enemy) &&
                            isSafeToAttemptLock(enemy))
                    .min(Comparator.comparing(enemy -> UnitUtils.getDistance(enemy.unit(), unit.unit())))
                    .orElse(null);
        }
        if (target == null) {
            return false;
        }

        //give lock command
        if (UnitUtils.getDistance(target.unit(), unit.unit()) < ACQUIRE_LOCK_RANGE + getUnitRadii(target.unit())) {
            lockOn(target);
        }
        else { //move towards soft target but reassess every frame
            ActionHelper.unitCommand(unit.unit(), Abilities.MOVE, getMoveToLockPos(target), false);
        }
        return true;
    }

    private Point2d getMoveToLockPos(UnitInPool target) {
        float acquireRange = ACQUIRE_LOCK_RANGE - getUnitRadii(target.unit());
        Point2d closeToTargetPos = Position.towards(target.unit().getPosition().toPoint2d(), unit.unit().getPosition().toPoint2d(), acquireRange-2);
        Point2d farFromTargetPos = Position.towards(target.unit().getPosition().toPoint2d(), unit.unit().getPosition().toPoint2d(), acquireRange-0.1f);
        return Math.abs(Bot.OBS.terrainHeight(closeToTargetPos) - Bot.OBS.terrainHeight(farFromTargetPos)) > 1f
                ? farFromTargetPos
                : closeToTargetPos;
    }

    //return true for hatcheries, pylons, depots
    //return false for spines, cannons, batteries
    private boolean ignoreTargets(UnitInPool enemy) {
        if (NEVER_LOCK_TYPES.contains(enemy.unit().getType())) {
            return true;
        }
        return UnitUtils.isStructure(enemy.unit().getType()) &&
                enemy.unit().getType() != Units.PROTOSS_SHIELD_BATTERY &&
                !UnitUtils.CREEP_TUMOR_TYPES.contains(enemy.unit().getType()) &&
                !UnitUtils.canAttack(enemy.unit());
    }

    private float getRangeToCheck(Units type) {
        if (Switches.isDivingTempests || type == Units.PROTOSS_TEMPEST) {
            return 15;
        }
        return LOCK_LEASH_RANGE;
    }

    //1 lock per 50hp
    private boolean targetAcceptingMoreLocks(UnitInPool enemy) {
        if (enemy.unit().getType() == Units.PROTOSS_TEMPEST) { //max locks for tempests
            return true;
        }

        //1 lock per 50hp
        int numLocks = Cyclone.numLocks(enemy.getTag());
        return numLocks == 0 || UnitUtils.getCurHp(enemy.unit())/numLocks > 50;
    }

    private void lockOn(UnitInPool lockTarget) {
        this.lockTarget = lockTarget;
        ActionHelper.unitCommand(unit.unit(), Abilities.EFFECT_LOCK_ON, lockTarget.unit(), false);
    }

    protected boolean isLockOnCooldown() {
        return !MyUnitAbilities.isAbilityAvailable(unit.unit(), Abilities.EFFECT_LOCK_ON);
    }

    private void visualizeLock() {
        if (lockTarget != null) {
            DebugHelper.drawLine(unit.unit().getPosition(),
                    lockTarget.unit().getPosition(),
                    Color.YELLOW);
        }
    }

    private void removeLockTarget() {
        if (lockTarget != null) {
            if (!isLockedOn() && UnitUtils.getOrder(unit.unit()) != Abilities.EFFECT_LOCK_ON) {
                //add to tracked kills
                if (!lockTarget.isAlive()) {
                    CycloneKillTracker killTracker = cycloneKillTracker.get(unit.getTag());
                    killTracker.killCount++;
                    killTracker.totalKillValue.add(lockTarget.unit().getType(), 1);
                }
                lastLockBrokenFrame = Time.nowFrames();

                lockTarget = null;
            }
        }
    }

    @Override
    public void onArrival() {

    }

    public boolean isLockedOn() {
        return lockTarget != null &&
                lockTarget.isAlive() &&
                lockTarget.unit().getBuffs().contains(Buffs.LOCK_ON) &&
                lockTarget.getLastSeenGameLoop() == Time.nowFrames() &&
                lockTarget.unit().getDisplayType() == DisplayType.VISIBLE &&
                UnitUtils.getDistance(unit.unit(), lockTarget.unit()) - getUnitRadii(lockTarget.unit()) <= LOCK_LEASH_RANGE;
    }

    //TODO: move this???
    public static boolean containsTarget(Tag targetTag) {
        return UnitMicroList.getUnitListBySubClass(Cyclone.class).stream()
                .anyMatch(cyclone -> cyclone.lockTarget != null && cyclone.lockTarget.getTag().equals(targetTag));
    }

    //TODO: move this???
    public static int numLocks(Tag targetTag) {
        return (int)UnitMicroList.getUnitListBySubClass(Cyclone.class).stream()
                .filter(cyclone -> cyclone.lockTarget != null && cyclone.lockTarget.getTag().equals(targetTag))
                .count();
    }

    //TODO: move this???
    public static void cycloneKillReport() {
        System.out.println("Cyclone Kill Report");
        System.out.println("===================");
        cycloneKillTracker.values().stream()
                .sorted(Comparator.comparing(cyclone -> cyclone.createdFrame))
                .forEach(cyclone -> {
                    System.out.println(
                            "created on: " + cyclone.createdFrame +
                            "\t kills: " + cyclone.killCount +
                            "\t minerals: " + cyclone.totalKillValue.minerals +
                            "\t gas: " + cyclone.totalKillValue.gas +
                            "\t supply: " + cyclone.totalKillValue.supply);
                });
        int cyclonesDied = cycloneKillTracker.size() -
                Bot.OBS.getUnits(Alliance.SELF, u -> u.unit().getType() == Units.TERRAN_CYCLONE).size();
        int totalKillsMinerals = cycloneKillTracker.values().stream()
                .mapToInt(cyclone -> cyclone.totalKillValue.minerals)
                .sum();
        int totalKillsGas = cycloneKillTracker.values().stream()
                .mapToInt(cyclone -> cyclone.totalKillValue.gas)
                .sum();
        int numCyclones = cycloneKillTracker.size();
        int cycloneDeathCostMinerals = 150 * cyclonesDied;
        int cycloneDeathCostGas = 100 * cyclonesDied;
        System.out.println("Total cyclones produced: " + numCyclones);
        System.out.println("Total cyclones died: " + cyclonesDied);
        System.out.println("Cyclones death cost: " + cycloneDeathCostMinerals +  "/" + cycloneDeathCostGas);
        System.out.println("Cyclones kills value: " + totalKillsMinerals +  "/" + totalKillsGas);

    }

    //position for front of cyclone where lock will be established
    private Point2d getPosForLock(Unit targetUnit) {
        return Position.towards(targetUnit.getPosition().toPoint2d(), //target pos
                unit.unit().getPosition().toPoint2d(), //cyclone pos
                ACQUIRE_LOCK_RANGE + getUnitRadii(targetUnit)); //6 lock range + target radius + cyclone radius
    }

    public float getUnitRadii(Unit target) {
        return unit.unit().getRadius() + target.getRadius();
    }
}
