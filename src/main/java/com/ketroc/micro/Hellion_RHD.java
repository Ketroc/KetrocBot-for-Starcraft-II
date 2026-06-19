package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;

public class Hellion_RHD extends Hellion {

    public Hellion_RHD(Unit unit, String squadId) {
        super(unit, unit.getPosition().toPoint2d(), MicroPriority.DPS);
        super.squadId = squadId;
    }

    public Hellion_RHD(Unit unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }

    public Hellion_RHD(UnitInPool unit, Point2d targetPos, MicroPriority priority) {
        super(unit, targetPos, priority);
    }
}
