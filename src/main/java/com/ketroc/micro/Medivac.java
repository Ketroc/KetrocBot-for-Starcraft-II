package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.utils.*;

public class Medivac extends BasicUnitMicro {
    protected float prevStepHealth = 150f;
    protected float prevUnloadFrame;
    public static final int UNLOAD_DELAY_IN_FRAMES = 16;

    public Medivac(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Medivac(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    protected void castBoost() {
        ActionHelper.unitCommand(unit.unit(), Abilities.EFFECT_MEDIVAC_IGNITE_AFTERBURNERS, false);
    }

    protected boolean canBoost() {
        return MyUnitAbilities.isAbilityAvailable(unit.unit(), Abilities.EFFECT_MEDIVAC_IGNITE_AFTERBURNERS);
    }

    protected boolean canHeal() {
        return unit.unit().getEnergy().orElse(0f) >= 5 && UnitUtils.canCast(unit.unit());
    }

    protected boolean canUnload() {
        return prevUnloadFrame + UNLOAD_DELAY_IN_FRAMES < Time.nowFrames();
    }

    protected void doBoostFromDanger() {
        int shotsFromDead = isTakingDamage() ? 3 : 2;
        if (canBoost() && InfluenceMaps.getValue(InfluenceMaps.pointDamageToAirValue, unit.unit().getPosition().toPoint2d()) * shotsFromDead >=
                unit.unit().getHealth().orElse(0f)) {
            castBoost();
        }
    }

    protected boolean isTakingDamage() {
        return unit.unit().getHealth().orElse(9999f) < prevStepHealth + 0.1f;
    }

    @Override
    public void onStep() {
        super.onStep();
        prevStepHealth = unit.unit().getHealth().orElse(0f);
    }
}
