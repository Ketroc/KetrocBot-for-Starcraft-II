package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.bots.Bot;
import com.ketroc.utils.ActionIssued;
import com.ketroc.utils.UnitUtils;

import java.util.Optional;

public class Scv extends BasicUnitMicro {
    public Scv(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Scv(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }


    @Override
    public void onArrival() { }

    protected UnitInPool getRepairTarget() {
        Optional<ActionIssued> curOrder = ActionIssued.getCurOrder(unit.unit());
        if (curOrder.isEmpty()) {
            return null;
        }
        if (curOrder.get().ability != Abilities.EFFECT_REPAIR_SCV) {
            return null;
        }
        if (curOrder.get().targetTag == null) {
            return null;
        }
        UnitInPool targetUnit = Bot.OBS.getUnit(curOrder.get().targetTag);
        return targetUnit;
    }
}
