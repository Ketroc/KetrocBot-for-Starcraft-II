package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.geometry.Position;
import com.ketroc.utils.ActionHelper;
import com.ketroc.utils.PosConstants;
import com.ketroc.utils.UnitUtils;

import java.util.List;

public class Cyclone_RHD extends Cyclone {

    private boolean isUnloading;

    public boolean isUnloading() {
        return isUnloading;
    }

    public void setUnloading(boolean unloading) {
        isUnloading = unloading;
    }

    public Cyclone_RHD(Unit unit, String squadId) {
        super(unit, unit.getPosition().toPoint2d(), MicroPriority.DPS);
        super.squadId = squadId;
    }

    public Cyclone_RHD(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Cyclone_RHD(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    @Override
    public void onStep() {
        Medivac_RHD medivac = getSquadMembersOfType(Medivac_RHD.class).get(0);
        if (UnitUtils.isPassenger(medivac.unit.unit(), unit.getTag())) {
            if (isUnloading) {
                int sdlkf = 34;
            }
            return;
        }
        isUnloading = false;

        //enter the medivac when low hp
        if (doEnterMedivac()) {
            ActionHelper.unitCommand(unit.unit(), Abilities.SMART, medivac.unit.unit(), false);
            return;
        }

        super.onStep();
    }

    @Override
    protected void setTargetPos() {
        // locked on
        if (lockTarget != null) {
            targetPos = Position.towards(unit.unit().getPosition().toPoint2d(),
                    lockTarget.unit().getPosition().toPoint2d(), 2);
            return;
        }

        // otherwise
        Medivac_RHD medivac = getSquadMembersOfType(Medivac_RHD.class).get(0);
        targetPos = medivac.baseTarget.getCcPos();

    }

    private boolean doEnterMedivac() {
        // break enemy lock on
        if (hasLockOnBuff()) {
            return true;
        }

        // when low hp
        int healthToRepairAt = isLockedOn() ? 50 : 100;
        if (requiresRepairs(healthToRepairAt)) {
            return true;
        }

        // when no enemies left
        List<UnitInPool> nearbyEnemies = UnitUtils.getEnemyTargetsNear(unit.unit(), 15);
        if (nearbyEnemies.isEmpty()) {
            return true;
        }

        // when within a 2shot of death
        return UnitUtils.myUnitWithin2ShotThreat(unit.unit());
    }

}
