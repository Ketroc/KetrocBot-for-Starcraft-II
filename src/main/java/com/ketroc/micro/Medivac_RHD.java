package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.data.Units;
import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Tag;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.bots.Bot;
import com.ketroc.gamestate.GameCache;
import com.ketroc.managers.ArmyManager;
import com.ketroc.models.Base;
import com.ketroc.utils.*;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class Medivac_RHD extends Medivac {

    public Base baseTarget;

    public Medivac_RHD(Unit unit, String squadId) {
        super(unit, unit.getPosition().toPoint2d(), MicroPriority.DPS);
        super.squadId = squadId;
    }

    public Medivac_RHD(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Medivac_RHD(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    @Override
    public void onStep() {
        // assign target base
        if (baseTarget == null || !baseTarget.isEnemyBase) {
            baseTarget = UnitUtils.getRandomEnemyBase();
        }
        List<BasicUnitMicro> squadMembers = getSquadMembers();

        unloadUnits(squadMembers);

        // pick up units that are asking for a pick-up
        Optional<BasicUnitMicro> unitEnteringMedivac = squadMembers.stream()
                .filter(squadUnit -> {
                    Optional<ActionIssued> curOrder = ActionIssued.getCurOrder(squadUnit.unit);
                    return curOrder.isPresent() && curOrder.get().targetTag == unit.getTag();
                })
                .sorted(Comparator.comparing(squadUnit -> UnitUtils.getDistance(unit.unit(), squadUnit.unit.unit())))
                .findFirst();
        if (unitEnteringMedivac.isPresent()) {
            if (canBoost() && !isSafe(unitEnteringMedivac.get().unit.unit().getPosition().toPoint2d())) {
                castBoost();
            }
            ActionHelper.unitCommand(unit.unit(), Abilities.SMART, unitEnteringMedivac.get().unit.unit(), false);
            prevStepHealth = unit.unit().getHealth().orElse(0f);
            return;
        }

        doBoostFromDanger();
        setTargetPos();
        super.onStep();
    }

    private void unloadUnits(List<BasicUnitMicro> squadMembers) {
        if (canUnload()) {
            // get cyclone
            Cyclone_RHD cyclone = squadMembers.stream()
                    .filter(squadUnit -> squadUnit instanceof Cyclone_RHD)
                    .map(squadUnit -> (Cyclone_RHD) squadUnit)
                    .findFirst()
                    .get();

            // drop cyclone vs enemies
            if (isInMedivac(cyclone.unit) && UnitUtils.isFullHp(unit.unit(), cyclone.unit.getTag())) {
                List<UnitInPool> enemyTargets = UnitUtils.getEnemyTargetsNear(unit.unit(), 12);
                if (!enemyTargets.isEmpty()) {
                    ActionHelper.unload(unit.unit(), cyclone.unit.getTag());
                    prevUnloadFrame = Time.nowFrames();
                    cyclone.setUnloading(true);
                }
            }

            // get scvs
            List<Scv_RHD> scvs = squadMembers.stream()
                    .filter(squadUnit -> squadUnit instanceof Scv_RHD)
                    .map(squadUnit -> (Scv_RHD) squadUnit)
                    .toList();

            // drop scvs for repairs
            for (Scv_RHD scv : scvs) {
                if (isInMedivac(scv.unit)) {
                    List<UnitInPool> repairTargets = squadMembers.stream()
                            .map(unitMicro -> unitMicro.unit)
                            .filter(squaddy -> squaddy.getLastSeenGameLoop() == Time.nowFrames())
                            .filter(squaddy -> !UnitUtils.isFullHp(squaddy.unit()))
                            .filter(squaddy -> isSafe(squaddy.unit().getPosition().toPoint2d()))
                            .filter(squaddy -> !InfluenceMaps.getValue(InfluenceMaps.pointThreatToGround, squaddy.unit().getPosition().toPoint2d()))
                            .toList();
                    if (!repairTargets.isEmpty()) {
                        ActionHelper.unload(unit.unit(), scv.unit.getTag());
                        scv.setUnloading(true);
                        prevUnloadFrame = Time.nowFrames();
                        break;
                    }
                }
            }

            if (scvs.stream().anyMatch(scv -> scv.isUnloading()) || cyclone.isUnloading()) {
                DebugHelper.drawText(
                        "unloading",
                        unit.unit().getPosition().toPoint2d().add(-1f, 2f),
                        Color.WHITE,
                        10
                );
            }
        }
    }

    @Override
    protected void setTargetPos() {
        // give vision for lock on
        List<Cyclone_RHD> cyclones = getSquadMembersOfType(Cyclone_RHD.class);
        if (cyclones.stream().anyMatch(cycloneRhd -> cycloneRhd.isLockedOn())) {
            targetPos = cyclones.get(0).lockTarget.unit().getPosition().toPoint2d();
            return;
        }

        // stay near dropped units
        List<BasicUnitMicro> squadMembers = getSquadMembers();
        Optional<BasicUnitMicro> droppedUnit = squadMembers.stream()
                .filter(unitMicro -> !(unitMicro instanceof Medivac_RHD))
                .filter(unitMicro -> !isInMedivac(unitMicro.unit))
                .max(Comparator.comparing(u -> u.unit.unit().getHealthMax().orElse(0f)));
        if (droppedUnit.isPresent()) { // any unit is currently dropped, then get close to that unit
            targetPos = droppedUnit.get().unit.unit().getPosition().toPoint2d();
            return;
        }

        // retreat while cyclone is loaded in medivac and repairing
        if (cyclones.stream().anyMatch(cycloneRhd -> UnitUtils.isPassenger(unit.unit(), cycloneRhd.unit.getTag()) &&
                !UnitUtils.isFullHp(unit.unit(), cycloneRhd.unit.getTag()))) {
            targetPos = ArmyManager.retreatPos;
            return;
        }

        // fly to assigned enemy base
        targetPos = baseTarget.getCcPos();
    }

    private boolean isInMedivac(UnitInPool passengerUnit) {
        return UnitUtils.getPassengerIndex(unit.unit(), passengerUnit.getTag()) != -1;
    }


    @Override
    public void onArrival() { }

}
