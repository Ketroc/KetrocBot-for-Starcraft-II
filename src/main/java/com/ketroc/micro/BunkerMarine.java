package com.ketroc.micro;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.geometry.Position;
import com.ketroc.utils.ActionHelper;
import com.ketroc.utils.BasePathing;
import com.ketroc.utils.PosConstants;
import com.ketroc.utils.UnitUtils;

public class BunkerMarine extends Marine {
    UnitInPool bunker;
    public BunkerMarine(Unit unit, Point2d bunkerPos, UnitInPool bunker) {
        super(unit, Position.towards(bunkerPos, BasePathing.enemyNaturalBasePos, 2f), MicroPriority.GET_TO_DESTINATION);
        this.bunker = bunker;
    }

    public BunkerMarine(UnitInPool unit, Point2d bunkerPos, UnitInPool bunker) {
        super(unit, Position.towards(bunkerPos, BasePathing.enemyNaturalBasePos, 2f), MicroPriority.GET_TO_DESTINATION);
        this.bunker = bunker;
    }

    @Override
    public void onStep() {
        // abandon when bunker dies
        if (!bunker.isAlive()) {
            removeMe = true;
            return;
        }

        // enter bunker on cooldown
        if (bunker.unit().getCargoSpaceTaken().orElse(4) < 4 &&
                unit.unit().getWeaponCooldown().orElse(0f) > 0.2f) {
            enterBunker();
        }

        // attack
        super.onStep();
    }

    private void enterBunker() {
        ActionHelper.unitCommand(unit.unit(), Abilities.SMART, bunker.unit(), false);
    }
}
