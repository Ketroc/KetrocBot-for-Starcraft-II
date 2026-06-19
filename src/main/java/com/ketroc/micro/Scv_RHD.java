package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.data.Units;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.bots.Bot;
import com.ketroc.utils.ActionHelper;
import com.ketroc.utils.Time;
import com.ketroc.utils.UnitUtils;

import java.util.Comparator;
import java.util.List;

public class Scv_RHD extends Scv {

    private boolean isAutoRepairOn;
    private boolean isUnloading;

    public boolean isUnloading() {
        return isUnloading;
    }

    public void setUnloading(boolean unloading) {
        isUnloading = unloading;
    }

    public Scv_RHD(Unit unit, String squadId) {
        super(unit, unit.getPosition().toPoint2d(), MicroPriority.DPS);
        super.squadId = squadId;
    }

    public Scv_RHD(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Scv_RHD(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    @Override
    public void onStep() {
        Medivac_RHD medivac = getSquadMembersOfType(Medivac_RHD.class).get(0);
        if (UnitUtils.isPassenger(medivac.unit.unit(), unit.getTag())) {
            if (isUnloading) { //TODO: delete this
                int sdlkf = 34;
            }
            return;
        }
        isUnloading = false;

        // turn on auto-repair
        if (!isAutoRepairOn) {
            Bot.ACTION.toggleAutocast(unit.getTag(), Abilities.EFFECT_REPAIR_SCV);
            isAutoRepairOn = true;
            return;
        }

        // enter medivac when unsafe
        if (doFleeToMedivac()) {
            ActionHelper.unitCommand(unit.unit(), Abilities.SMART, medivac.unit.unit(), false);
        }

        // repair
        if (doRepairMicro()) {
            return;
        }

        // enter medivac when time to leave
        ActionHelper.unitCommand(unit.unit(), Abilities.SMART, medivac.unit.unit(), false);
    }

    private boolean doRepairMicro() {
        // continue repairing existing target
        UnitInPool curRepairTarget = getRepairTarget();
        if (curRepairTarget != null && isSafe(curRepairTarget.unit().getPosition().toPoint2d())) {
            return true;
        }

        // find a safe repair target (preferring medivac)
        List<UnitInPool> repairTargets = getSquadMembers().stream()
                .map(unitMicro -> unitMicro.unit)
                .filter(squaddy -> squaddy.getLastSeenGameLoop() == Time.nowFrames())
                .filter(squaddy -> !UnitUtils.isFullHp(squaddy.unit()))
                .filter(squaddy -> isSafe(squaddy.unit().getPosition().toPoint2d()))
                .toList();
        if (repairTargets.isEmpty()) {
            return false;
        }
        UnitInPool target = repairTargets.stream()
                .filter(squaddy -> squaddy.unit().getType() == Units.TERRAN_MEDIVAC)
                .findFirst()
                .orElse(repairTargets.stream()
                        .min(Comparator.comparing(squaddy -> UnitUtils.getDistance(squaddy.unit(), unit.unit())))
                        .get()
                );
        ActionHelper.unitCommand(unit.unit(), Abilities.EFFECT_REPAIR_SCV, target.unit(), false);
        return true;
    }

    private boolean doFleeToMedivac() {
        return hasLockOnBuff() || requiresRepairs(44) || !isSafe();
    }

    private boolean isNoEnemiesLeft() {
        List<UnitInPool> nearbyEnemies = UnitUtils.getEnemyTargetsNear(unit.unit(), 15);
        return nearbyEnemies.isEmpty();
    }

}
