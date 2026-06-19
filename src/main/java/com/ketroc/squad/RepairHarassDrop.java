package com.ketroc.squad;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Units;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.ketroc.managers.WorkerManager;
import com.ketroc.micro.*;
import com.ketroc.utils.PosConstants;
import com.ketroc.utils.UnitUtils;

import java.util.List;

public class RepairHarassDrop extends Squad {

    public static final int MAX_MEDIVACS = 1;
    public static final int MAX_CYCLONES = 1;
    public static final int MAX_HELLIONS = 1;
    public static final int MAX_SCVS = 2;

    public Point2d destinationPos = PosConstants.mainBaseMidPos; //TODO: set to medivac pos

    public RepairHarassDrop() {
        super();
    }

    public void onStep() {
        //assess whether to retreat (location target for retreat)
        //assess whether to pick up replacement unit (location target)
        //assess where to attack (location target for offense)
        //assess whether to scrap the squad entirely
        //add new units to squad
        // TODO: disband squad if medivac has no BaseTarget
        addNewUnits();
    }

    private void addNewUnits() { //TODO: this is just a stub
        List<Hellion_RHD> hellions = UnitMicroList.getSquadMembersOfType(squadId, Hellion_RHD.class);
        if (hellions.size() < MAX_HELLIONS) {
            UnitUtils.myUnitsOfType(Units.TERRAN_HELLION).stream().findFirst()
                    .ifPresent(microUnit -> UnitMicroList.add(new Hellion_RHD(microUnit, squadId)));
        }

        List<Medivac_RHD> medivacs = UnitMicroList.getSquadMembersOfType(squadId, Medivac_RHD.class);
        if (medivacs.size() < MAX_MEDIVACS) {
            UnitUtils.myUnitsOfType(Units.TERRAN_MEDIVAC).stream().findFirst()
                    .ifPresent(microUnit -> UnitMicroList.add(new Medivac_RHD(microUnit, squadId)));
        }

        List<Cyclone_RHD> cyclones = UnitMicroList.getSquadMembersOfType(squadId, Cyclone_RHD.class);
        if (cyclones.size() < MAX_CYCLONES) {
            UnitUtils.myUnitsOfType(Units.TERRAN_CYCLONE).stream().findFirst()
                    .ifPresent(microUnit -> UnitMicroList.add(new Cyclone_RHD(microUnit, squadId)));
        }

        List<Scv_RHD> scvs = UnitMicroList.getSquadMembersOfType(squadId, Scv_RHD.class);
        if (scvs.size() < MAX_SCVS) {
            UnitInPool newScv = WorkerManager.getScvEmptyHands(destinationPos);
            if (newScv != null) {
                UnitMicroList.add(new Scv_RHD(newScv.unit(), squadId));
            }
        }
    }
}
