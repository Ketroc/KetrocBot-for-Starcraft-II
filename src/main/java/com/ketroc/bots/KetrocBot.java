package com.ketroc.bots;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.data.Units;
import com.github.ocraft.s2client.protocol.data.Upgrade;
import com.github.ocraft.s2client.protocol.data.Upgrades;
import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.observation.Alert;
import com.github.ocraft.s2client.protocol.observation.PlayerResult;
import com.github.ocraft.s2client.protocol.observation.Result;
import com.github.ocraft.s2client.protocol.score.CategoryScoreDetails;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Alliance;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.gamestate.EnemyCache;
import com.ketroc.gamestate.GameCache;
import com.ketroc.GameResult;
import com.ketroc.Switches;
import com.ketroc.geometry.Position;
import com.ketroc.gson.JsonUtil;
import com.ketroc.launchers.Launcher;
import com.ketroc.managers.*;
import com.ketroc.micro.*;
import com.ketroc.models.*;
import com.ketroc.purchases.Purchase;
import com.ketroc.purchases.PurchaseResult;
import com.ketroc.purchases.PurchaseStructure;
import com.ketroc.squad.RepairHarassDrop;
import com.ketroc.strategies.*;
import com.ketroc.strategies.defenses.*;
import com.ketroc.utils.Error;
import com.ketroc.utils.*;

import java.nio.file.Path;
import java.time.Duration;
import java.util.*;

public class KetrocBot extends Bot {

    public static LinkedList<Purchase> purchaseQueue = new LinkedList<Purchase>();
    public static RepairHarassDrop repairHarassDrop;
    private boolean isOnGameStartComplete;

    public KetrocBot(String opponentId) {
        super(opponentId);
    }

    @Override
    public void onAlert(Alert alert) {
        try {

        }
        catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onGameStart() {
        try {
            super.onGameStart();
            Print.print("opponentId = " + opponentId);
            Print.print("onGameStart gameFrame = " + Time.nowFrames());

            //set enemy race
            PosConstants.opponentRace = OBS.getGameInfo().getPlayersInfo().stream()
                    .filter(playerInfo -> playerInfo.getPlayerId() != OBS.getPlayerId())
                    .findFirst()
                    .get()
                    .getRequestedRace();

            //get map, get hardcoded map locations
            PosConstants.onGameStart();

            //choose strategy
            Strategy.onGameStart();

            GameCache.baseList.forEach(Base::setTurretInFrontPositions);
            PlacementMap.onGameStart();
            Strategy.setOpeningStructureOrdering();

            //build unit lists
            GameCache.onGameStart();
            GameCache.setInitialEnemyBases();
            PosConstants.setRepairBayLocation();

            //remove 3x3 positions outside of main/nat TODO: move this code
            if (Strategy.gamePlan == GamePlan.BC_RUSH) {
                PosConstants._3x3AddonPosList.removeIf(pos -> !UnitUtils.isInMyMain(pos));
                PosConstants._3x3Structures.removeIf(pos -> !UnitUtils.isInMyMain(pos) && !PosConstants.natWall3x3s.contains(pos));
                Point2d hiddenPos = Position.towards(
                        Position.towards(GameCache.baseList.get(0).getCcPos(), GameCache.baseList.get(0).getResourceMidPoint(), 8),
                        GameCache.baseList.get(1).getResourceMidPoint(),
                        5);
                Collections.sort(PosConstants._3x3AddonPosList, Comparator.comparing(p -> p.distance(hiddenPos)));
            }

            //build factories deep TODO: move this code
            if (Strategy.gamePlan == GamePlan.HELLBAT_ALL_IN) {
                Collections.sort(PosConstants._3x3AddonPosList, Comparator.comparing(p -> p.distance(PosConstants.spawnCorner)));
            }

            BuildOrder.onGameStart();
            BunkerContain.onGameStart();
            MarineAllIn.onGameStart();
            WorkerRushDefense2.onGameStart();
            Base.onGameStart();
            MannerMule.onGameStart();

            Strategy.printStrategySettings();

            //initialize starting scvs
            WorkerManager.sendScvsToMine(OBS.getUnits(Alliance.SELF, u -> u.unit().getType() == Units.TERRAN_SCV));

            if (!Launcher.isRealTime && !Strategy.TOURNAMENT_MODE) {
                JsonUtil.chatAllWinRates(true);
            }
            else {
                JsonUtil.chatTotalWinLossRecord(true);
            }

            printCurrentGameInfo();

            //TODO: (cyclone drop test)
            DEBUG.debugCreateUnit(Units.TERRAN_CYCLONE, PosConstants.mainBaseMidPos, myId, 1);
            DEBUG.debugCreateUnit(Units.TERRAN_SCV, PosConstants.mainBaseMidPos, myId, 2);
            DEBUG.debugCreateUnit(
                    Units.TERRAN_MEDIVAC,
                    PosConstants.mainBaseMidPos.towards(PosConstants.enemyMainBaseMidPos, 6f), myId,
                    1
            );
            DEBUG.debugCreateUnit(Units.ZERG_ROACH, PosConstants.enemyMainBaseMidPos, enemyId, 5);
            DEBUG.debugCreateUnit(Units.ZERG_HYDRALISK, PosConstants.enemyMainBaseMidPos, enemyId, 4);
            DEBUG.debugCreateUnit(Units.PROTOSS_STALKER, PosConstants.enemyMainBaseMidPos, enemyId, 4);
            DEBUG.debugCreateUnit(Units.PROTOSS_VOIDRAY, PosConstants.enemyMainBaseMidPos, enemyId, 3);

            DebugHelper.sendDebug();
            ACTION.sendActions();
            isOnGameStartComplete = true;
        }
        catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onStep() {
        try {
            if (!isOnGameStartComplete) {
                onGameStart();
                return;
            }
            //************************************
            //********* DO EVERY FRAME ***********
            //************************************
            super.onStep();

            if (ActionHelper.unloadOnlyThisFrame()) {
                return;
            }

            OBS.getChatMessages().stream()
                    .filter(chat -> chat.getPlayerId() != OBS.getPlayerId())
                    .forEach(chat -> Chat.respondToBots(chat));
            OBS.getChatMessages().stream()
                    .filter(chat -> chat.getPlayerId() == OBS.getPlayerId())
                    .forEach(chat -> Chat.runChatCommands(chat));

            if (Launcher.isRealTime &&
                    Strategy.gamePlan == GamePlan.MARINE_RUSH) {
                if (Time.at(Time.toFrames(120))) {
                    Chat.chatNeverRepeat("Expanding to ninja base.");
                }
                else if (Time.at(Time.toFrames(160))) {
                    Chat.chatNeverRepeat("java.lang.NullPointerException: production stalled");
                }
            }

            //mandatory frame delay for real-time
            if (doSkipFrame) {
                doSkipFrame = false;
                return;
            }

            EnemyCache.onStepStart();
            TurretingRaven.onStepStart();
            MyUnitAbilities.onStepStart();
            FutureDamageMap.onStep(); //calculate future damage vs enemy units
            Ignored.onStepStart(); //free up ignored units
            EnemyScan.onStepStart(); //remove expired enemy scans
            GameCache.onStepStart(); //rebuild unit cache every frame
            WorkerManager.onStepStart(); //fix workers, make refineries
            NukeTracker.onStep();

            //TODO: cyclone drop testing
            if (repairHarassDrop == null) {
                repairHarassDrop = new RepairHarassDrop();
            }
            repairHarassDrop.onStep();


            switch (PosConstants.opponentRace) {
                case ZERG:
                    BileTracker.onStep();
                    break;
                case PROTOSS:
                    AdeptShadeTracker.onStep();
                    break;
            }
            //PlacementMap.visualizePlacementMap();

            ActionIssued.onStep(); //remove saved actions that are >12 frames old
            if (Strategy.gamePlan != GamePlan.GHOST_HELLBAT &&
                    Strategy.gamePlan != GamePlan.MARINE_RUSH &&
                    Strategy.gamePlan != GamePlan.BUNKER_CONTAIN_STRONG &&
                    Strategy.gamePlan != GamePlan.BUNKER_CONTAIN_WEAK) {
                OverlordHunter.manageOverlordHunter(); //send marines and barracks to clear scout overlords
            }

//            StructureScv.updateBank(); //update bank for build commands which haven't been given yet
            GasStealDefense.onStep(); //check for early-game gas steal and respond
            ActionErrorManager.onStep(); //handle action errors like "cannot place building"
            ExpansionClearing.onStep(); //micro to clear expansion positions
            Switches.onStep(); //check switches
            DelayedAction.onStep(); //execute actions queued to this game frame
            DelayedChat.onStep(); //execute chat queued to this game frame
            FlyingCC.onStep(); //move flying CCs

            //print report of current game state
            if (Time.periodic(0.5f)) {
                printCurrentGameInfo();
            }

            //update status of scvs building structures
            StructureScv.checkScvsActivelyBuilding();

            //don't build up during probe rush
//            WorkerRushDefense3.onStep();
            if (!Strategy.WALL_OFF_IMMEDIATELY) {
//                if (WorkerRushDefense.onStep()) {
//                    return;
//                }
                WorkerRushDefense3.onStep();
            }
            else {
                WorkerRushDefense2.onStep();
            }

            //scv rush opener
            if (!Switches.scvRushComplete) {
                Switches.scvRushComplete = ScvRush.onStep();
            }

            CannonRushDefense.onStep();
            ProxyHatchDefense.onStep();
            ScvTarget.onStep();
            ProxyBunkerDefense.onStep();
            BunkerContain.onStep();
            MarineAllIn.onStep();
            EnemyManager.onStep();
            GameCache.baseList.forEach(Base::onStep); //clearing bases that have just dried up or died
            GameCache.baseList.forEach(base -> base.onStepEnd()); //speed mining

            //purchase from queue
            Purchase toRemove = null;
            Strategy.onStep();
            if (Switches.fastDepotBarracksOpener) {
                Strategy.onStep_Faststart();
            }
            else {
                purchaseLoop:
                for (int i = 0; i < purchaseQueue.size(); i++) {
                    PurchaseResult result = purchaseQueue.get(i).build();
                    switch (result) {
                        case SUCCESS:
                            toRemove = purchaseQueue.get(i); // delay removal of purchase so that the other onStep()s don't add it back
                            break purchaseLoop;
                        case WAITING:
                            break;
                        case CANCEL:
                            if (toRemove instanceof PurchaseStructure) {
                                Print.print(((PurchaseStructure)toRemove).getStructureType() + " failed to build at: " + ((PurchaseStructure)toRemove).getPosition());
                            }
                            purchaseQueue.remove(i--);
                            break;
                    }
                }
            }

            //Strategy.onStep(); //effect game strategy
            UpgradeManager.onStep();
            BuildManager.onStep(); //build structures
            CreepClearManager.onStep(); //add banshee/raven to creep-killing role
            ArmyManager.onStep(); //decide army movements (GroundUnitKillSquad required to run before UnitMicroList)
            UnitMicroList.onStep(); //do individual unit micro
            AirUnitKillSquad.onStep(); //micro anti-air kill squads
            GroundUnitKillSquad.onStep(); //micro kill squads for solo enemy ground units
            Harassers.onStep();
            MannerMule.onStep(); //make minimap troll messages with mules
            PosConstants.onStep(); //manage which enemy base to target

            purchaseQueue.remove(toRemove);

            TurretingRaven.onStepEnd();
            EnemyCache.onStepEnd();

            DebugHelper.onStep();
            ACTION.sendActions();
        }
        catch (Throwable e) {
            Print.print("Bot.onStep() error");
            Error.onException(e);
        }
    }

    public void onBuildingConstructionComplete(UnitInPool unitInPool) {
        try {
            Unit unit = unitInPool.unit();
            Print.print(unit.getType().toString() + " = (" + unit.getPosition().getX() + ", " + unit.getPosition().getY() + ") at: " + Time.nowClock());


            if (unit.getType() instanceof Units) {
                Units unitType = (Units) unit.getType();

                //remove scv that built it from the tracking list
                StructureScv.onStructureCompleted(unitInPool.unit());

                switch (unitType) {
                    case TERRAN_BARRACKS:
                        if (BunkerContain.proxyBunkerLevel != 0) {
                            BunkerContain.onBarracksComplete();
                        }
                        break;
                    case TERRAN_BARRACKS_TECHLAB: //queue up marauders after the 2nd depot
                        break;
                    case TERRAN_BUNKER:
                        if (BunkerContain.proxyBunkerLevel != 0 && UnitUtils.getDistance(unit, PosConstants.proxyBunkerPos) < 1) {
                            BunkerContain.onBunkerComplete();
                        }
                        else {
                            //rally bunker to inside main base wall
                            ActionHelper.unitCommand(unit, Abilities.SMART, PosConstants.insideMainWall, false);

                            //load bunker with nearby marines
                            List<UnitInPool> nearbyMarines = UnitUtils.getUnitsNearbyOfType(Alliance.SELF, Units.TERRAN_MARINE, unit.getPosition().toPoint2d(), 60);
                            if (!nearbyMarines.isEmpty()) {
                                ActionHelper.unitCommand(UnitUtils.toUnitList(nearbyMarines), Abilities.SMART, unit, false);
                            }
                        }
                        break;
                    case TERRAN_STARPORT:
                        ActionHelper.unitCommand(unit, Abilities.RALLY_BUILDING, ArmyManager.retreatPos, false);
                        break;
//                    case TERRAN_SUPPLY_DEPOT:
//                        ActionHelper.unitCommand(unit, Abilities.MORPH_SUPPLY_DEPOT_LOWER, false); //lower depot
//                        break;
                    case TERRAN_COMMAND_CENTER:
                        //start mining out mineral wall
                        if (PosConstants.MAP.contains("Golden Wall") &&
                                UnitUtils.numMyUnits(UnitUtils.COMMAND_STRUCTURE_TYPE_TERRAN, false)
                                        >= (Strategy.MASS_RAVENS ? 3 : 4)) {
                            IgnoredMineralWallScv.addScv();
                        }
                        break;
                    case TERRAN_ORBITAL_COMMAND:
                        //set rally point main base mineral patch (next base if main is dry)
//                        for (Base base : GameCache.baseList) {
//                            if (base.isMyBase() && !base.getMineralPatchUnits().isEmpty()) {
//                                ActionHelper.unitCommand(unit, Abilities.RALLY_COMMAND_CENTER, base.getFullestMineralPatch(), false);
//                                break;
//                            }
//                        }
                        break;
                    case TERRAN_PLANETARY_FORTRESS:
                        //set rally point to nearest mineral patch
//                        List<UnitInPool> bigMinerals = Bot.OBS.getUnits(Alliance.NEUTRAL,
//                                u -> UnitUtils.MINERAL_NODE_TYPE_LARGE.contains(u.unit().getType()) && UnitUtils.getDistance(unit, u.unit()) < 10);
//                        if (!bigMinerals.isEmpty()) {
//                            ActionHelper.unitCommand(unit, Abilities.RALLY_COMMAND_CENTER, bigMinerals.get(0).unit(), false);
//                        }
                        break;
                }
            }
        }
        catch (Throwable e) {
            Print.print(unitInPool.unit().getType() + " at " + unitInPool.unit().getPosition().toPoint2d());
            Error.onException(e);
        }
    }

    @Override
    public void onUnitIdle(UnitInPool unitInPool) {
        try {
            //WorkerManager.onUnitIdle(unitInPool);
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onUnitCreated(UnitInPool uip) {
        try {
            if (Time.nowFrames() == 1) { //hack so this is never called on game start (since it does and doesn't depending on how it run)
                return;
            }

            if (uip.unit().getAlliance() == Alliance.SELF) {
                GameCache.allMyUnitsSet.add(uip);
            }

            Unit unit = uip.unit();
            if (unit.getType() instanceof Units.Other) {
                System.out.println("****************************************************************");
                System.out.println("Units.Other type for in Ketrocbot.onUnitCreated:" + OBS.getUnitTypeData(false).get(unit.getType()).getName());
                System.out.println("****************************************************************");
                return;
            }

            switch ((Units) unit.getType()) {
                case TERRAN_AUTO_TURRET:
                    PlacementMap.makeUnavailable(unit);
                    break;
                case TERRAN_SIEGE_TANK:
                    if (BunkerContain.proxyBunkerLevel == 2) {
                        BunkerContain.onTankCreated(uip);
                    }
                    break;
                case TERRAN_CYCLONE:
                    Bot.ACTION.toggleAutocast(unit.getTag(), Abilities.EFFECT_LOCK_ON);
                    break;
                case TERRAN_MARINE:
                    if (BunkerContain.proxyBunkerLevel > 0) {
                        BunkerContain.onMarineCreated(uip);
                    }
                    break;
                case TERRAN_RAVEN:
                    //TODO: add to control group 1 - ActionUi needs to be made accessible in ocraft
                    break;
                case TERRAN_SCV:
                    //ignore scvs that exited the refinery as they are considered "created"
                    if (OBS.getUnits(Alliance.SELF, u ->
                            UnitUtils.REFINERY_TYPE.contains(u.unit().getType()) &&
                                    UnitUtils.getDistance(u.unit(), unit) < 3.5f).isEmpty()) {
                        if (!Switches.fastDepotBarracksOpener || Bot.OBS.getFoodWorkers() != 13 || Time.nowSeconds() > 15) { //don't add first created scv if needed for depot
                            WorkerManager.sendScvsToMine(uip);
                        }
                    }
                    break;
                case TERRAN_MULE:
                    Base.getMyMinerals().stream()
                            .filter(MineralPatch::isClosePatch)
                            .filter(mineralPatch -> mineralPatch.getMule() == null)
                            .filter(mineralPatch -> mineralPatch.getScvs().stream()
                                    .filter(scv -> UnitUtils.getDistance(scv.unit(), mineralPatch.getNodePos()) < 5)
                                    .count() >= 2)
                            .filter(mineralPatch -> UnitUtils.getDistance(unit, mineralPatch.getByNodePos()) < 0.9f)
                            .findFirst()
                            .ifPresent(mineralPatch ->  mineralPatch.setMule(uip));
                    break;
                case TERRAN_BARRACKS:
                    if (Strategy.gamePlan != GamePlan.GHOST_HELLBAT) {
                        ActionHelper.unitCommand(unit, Abilities.RALLY_BUILDING, PosConstants.insideMainWall, false);
                    } else {
                        //set rally on factories to left side
                        Bot.ACTION.unitCommand(unit, Abilities.RALLY_BUILDING, unit.getPosition().toPoint2d().add(-2, -1), false);
                    }
                    break;
                case TERRAN_FACTORY:
                    //set rally on factories to left side
                    Bot.ACTION.unitCommand(unit, Abilities.RALLY_BUILDING, unit.getPosition().toPoint2d().add(-2, -1), false);
                    break;
            }
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onUnitDestroyed(UnitInPool uip) { //this is called for enemy player too
        try {
            Unit unit = uip.unit();
            Alliance alliance = unit.getAlliance();

            if (alliance == Alliance.SELF) {
                GameCache.allMyUnitsSet.remove(uip);
            }

            //make available non-flying structures
            if ((UnitUtils.isStructure(unit.getType()) || unit.getType() == Units.TERRAN_AUTO_TURRET) &&
                    !unit.getFlying().orElse(true) &&
                    !UnitUtils.GAS_STRUCTURE_TYPES.contains(unit.getType())) {
                PlacementMap.makeAvailable(unit);
            }

            //cancelled structures are handled in requeueCancelledStructure(), not here
            if (alliance == Alliance.SELF && unit.getBuildProgress() < 1) {
                return;
            }

            if (unit.getType() instanceof Units) {
                switch (alliance) {
                    case SELF:
                        switch ((Units) unit.getType()) {
                            case TERRAN_COMMAND_CENTER: //ignore CCs in enemy territory
                                Point2d enemyNatPos = PosConstants.baseLocations.get(PosConstants.baseLocations.size() - 2);
                                if (UnitUtils.getDistance(unit, enemyNatPos) <= PosConstants.minProductionDistanceFromEnemy) { //ignore offensive CCs
                                    break;
                                }
                            case TERRAN_ORBITAL_COMMAND:
                                //if macro OC
                                if (GameCache.baseList.stream().noneMatch(base -> UnitUtils.getDistance(unit, base.getCcPos()) < 1)) {
                                    PosConstants.exposedMacroOcList.add(Position.toHalfPoint(unit.getPosition().toPoint2d()));
                                }
                                break;
                            case TERRAN_SUPPLY_DEPOT: //add this location to build new depot locations list
                                if (UnitUtils.isWallingStructure(unit)) {
                                    PosConstants.extraDepots.add(0, Position.toWholePoint(unit.getPosition().toPoint2d()));
                                }
                                else {
                                    PosConstants.extraDepots.add(Position.toWholePoint(unit.getPosition().toPoint2d()));
                                }
                                if (UnitUtils.getDistance(unit, PosConstants.WALL_2x2) < 2.5f) {
                                    Chat.tag("main_base_breached");
                                    Strategy.WALL_OFF_IMMEDIATELY = false;
                                    Chat.chatNeverRepeat("What are you doing in my SWAMP?");
                                }
                                break;
                            case TERRAN_BUNKER:
                                if (Strategy.DO_WALL_NAT && UnitUtils.isNatWallStructure(unit)) {
                                    PosConstants._3x3Structures.add(0, Position.toWholePoint(unit.getPosition().toPoint2d()));
                                }
                                break;
                            case TERRAN_BARRACKS: case TERRAN_ENGINEERING_BAY: case TERRAN_GHOST_ACADEMY: case TERRAN_ARMORY:
                                if (UnitUtils.isWallingStructure(unit)) {
                                    PosConstants._3x3Structures.add(0, Position.toWholePoint(unit.getPosition().toPoint2d()));
                                }
                                else if (unit.getType() == Units.TERRAN_BARRACKS && (Strategy.gamePlan == GamePlan.GHOST_HELLBAT || Strategy.gamePlan == GamePlan.MARINE_RUSH)) {
                                    PosConstants._3x3AddonPosList.add(Position.toHalfPoint(unit.getPosition().toPoint2d()));
                                }
                                else {
                                    PosConstants._3x3Structures.add(Position.toHalfPoint(unit.getPosition().toPoint2d()));
                                }
                                purchaseQueue.addFirst(new PurchaseStructure((Units) unit.getType()));
                                break;
                            case TERRAN_FACTORY: case TERRAN_STARPORT:
                                PosConstants._3x3AddonPosList.add(Position.toHalfPoint(unit.getPosition().toPoint2d()));
                                break;
                            case TERRAN_SIEGE_TANK: case TERRAN_SIEGE_TANK_SIEGED:
                                //remove from base defense tank
                                for (Base base : GameCache.baseList) {
                                    for (DefenseUnitPosition unitPos : base.getInMineralLinePositions()) {
                                        if (unitPos.getUnit() != null && unit.getTag().equals(unitPos.getUnit().getTag())) {
                                            unitPos.setUnit(null, base);
                                        }
                                    }
                                }
                                break;
                            case TERRAN_LIBERATOR: case TERRAN_LIBERATOR_AG:
                                //remove from base defense liberator
                                for (Base base : GameCache.baseList) {
                                    for (DefenseUnitPosition libPos : base.getLiberatorPositions()) {
                                        if (libPos.getUnit() != null && unit.getTag().equals(libPos.getUnit().getTag())) {
                                            libPos.setUnit(null, base);
                                        }
                                    }
                                }
                                break;
                            case TERRAN_SCV:
                                Base.releaseScv(unit);
                        }
                        break;

                    case ENEMY:
                        //attempt to count banshee kills
                        Harassers.onEnemyUnitDeath(unit);

                        //turn on trolling if game is all but over
                        // (check to turn on when command structure dies)
                        // (check to turn off when any enemy unit dies)
                        if (MannerMule.doTrollMule ||
                                (ArmyManager.doOffense && UnitUtils.COMMAND_STRUCTURE_TYPE.contains(unit.getType()))) {
                            MannerMule.checkIfGameIsWon();
                        }

                        if (UnitUtils.CREEP_TUMOR_TYPES.contains(unit.getType())) {
                            UnitMicroList.getUnitListBySubClass(BansheeCreepClear.class)
                                    .stream()
                                    .filter(banshee -> UnitUtils.getDistance(banshee.unit.unit(), unit) < 10f)
                                    .findFirst()
                                    .ifPresent(banshee -> banshee.incrementTumorCount());
                        }
                }
            }
        }
        catch (Throwable e) {
            Print.print(uip.unit().getType() + " at " + uip.unit().getPosition().toPoint2d());
            Error.onException(e);
        }
    }

    @Override
    public void onUpgradeCompleted(Upgrade upgrade) {
        try {
            Print.print(upgrade + " finished at: " + Time.nowClock());

            if (upgrade == Upgrades.LIBERATOR_AG_RANGE_UPGRADE) {
                Liberator.castRange = 8;
            }
            UpgradeManager.updateUpgradeList(upgrade); //remove for upgrade lists
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onUnitEnterVision(UnitInPool uip) {
        try {
            Unit unit = uip.unit();

// cache new enemy units
EnemyCache.onUnitEnteredVision(uip);

// make placement positions unavailable for (non-flying) enemy structures
if (unit.getAlliance() == Alliance.ENEMY &&
        UnitUtils.isStructure(unit.getType()) &&
        !UnitUtils.GAS_STRUCTURE_TYPES.contains(unit.getType())) {
    PlacementMap.makeUnavailable(unit);
}

// track adept shade timers
if (uip.unit().getType() == Units.PROTOSS_ADEPT_PHASE_SHIFT) {
    AdeptShadeTracker.add(uip);
}
            if (Strategy.gamePlan == GamePlan.RAVEN && UnitUtils.HYDRALISK_TYPE.contains(uip.unit().getType())) {
                Strategy.MIN_BANSHEES = 1;
            }
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onNydusDetected() { //called when you hear the scream
        try {
            Chat.tag("vs_Nydus");
            GameResult.setNydusRushed(); //TODO: temp for Spiny
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onNuclearLaunchDetected() { //called when you hear "nuclear launch detected"
        try {
            Chat.tag("vs_Nuke");
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    @Override
    public void onGameEnd() {
        try {
            Duration timeElapsed = Duration.ofMillis(System.currentTimeMillis() - startTime);
            Print.print("real time elapsed: " + timeElapsed.toMinutes() + ":" + timeElapsed.toSecondsPart());
            if (timeElapsed.toHours() >= 1) {
                Chat.tag("REALTIME_OVER_1HR");
            }
            Cyclone.cycloneKillReport();
            recordGameResult();

            CategoryScoreDetails lostMinerals = OBS.getScore().getDetails().getLostMinerals();
            if (lostMinerals.getArmy() + lostMinerals.getEconomy() +
                    lostMinerals.getTechnology() + lostMinerals.getUpgrade() + lostMinerals.getNone() == 0) {
                Chat.tag("PERFECT_GAME");
            }
            Print.print("opponentId = " + opponentId);
            GameCache.allEnemiesMap.forEach((unitType, unitList) -> Print.print(unitType + ": " + unitList.size()));
            EnemyCache.print();
            control().saveReplay(Path.of("./data/" + System.currentTimeMillis() + ".SC2Replay"));
            Print.print("Mule +25 rate: " + MineralPatch.muleSuccesses + "-" + MineralPatch.muleFails);
        } catch (Throwable e) {
            Error.onException(e);
        }
    }

    private void recordGameResult() {

        Result result = OBS.getResults().stream()
                .filter(playerResult -> playerResult.getPlayerId() == OBS.getPlayerId())
                .map(PlayerResult::getResult)
                .findFirst()
                .orElse(Result.VICTORY);

        //if (result == Result.TIE || result == Result.UNDECIDED) { //removed to treat ties as losses
        if (result == Result.UNDECIDED) {
            return;
        }

        JsonUtil.setGameResult(Strategy.gamePlan, result == Result.VICTORY);

        //old text file save
//        Path path = Paths.get("./data/prevResult.txt");
//        char charResult = (result == Result.VICTORY) ? 'W' : 'L';
//        try {
//            String newFileText = opponentId + "~" + Strategy.gamePlan + "~" + charResult;
//            String prevFileText = Files.readString(Paths.get("./data/prevResult.txt"));
//            if (prevFileText.contains(opponentId)) {
//                newFileText = prevFileText + "\r\n" + newFileText;
//            }
//            Files.write(path, newFileText.getBytes());
//            Print.print("New File Text = " + newFileText);
//        }
//        catch (IOException e) {
//            Error.onException(e);
//        }
        Print.print("==========================");
        Print.print("  Result: " + result);
        Print.print("==========================");
    }

    public static void printCurrentGameInfo() {
        Print.print("\n\nGame info");
        Print.print("===================\n");
        Duration timeElapsed = Duration.ofMillis(System.currentTimeMillis() - startTime);
        Print.print("real time elapsed: " + timeElapsed.toMinutes() + ":" + timeElapsed.toSecondsPart());
        Print.print("ArmyManager.doOffense = " + ArmyManager.doOffense);
        Print.print("ArmyManager.attackGroundUnit = " + ArmyManager.attackGroundUnit);
        Print.print("ArmyManager.attackGroundPos = " + ArmyManager.attackGroundPos);
        Print.print("ArmyManager.attackAirPos = " + ArmyManager.attackAirPos);
        Print.print("ArmyManager.attackEitherPos = " + ArmyManager.attackEitherPos);
        if (timeElapsed.toHours() >= 1) {
            Chat.tag("REALTIME_OVER_1HR");
        }
        Print.print("GameState.liberatorList.size() = " + GameCache.liberatorList.size());
        Print.print("GameState.siegeTankList.size() = " + GameCache.siegeTankList.size());
        Print.print("GameState.vikingList.size() = " + GameCache.vikingList.size());
        Print.print("GameState.bansheeList.size() = " + GameCache.bansheeList.size());
        Print.print("Strategy.DO_INCLUDE_LIBS = " + Strategy.DO_DEFENSIVE_LIBS);
        Print.print("Strategy.DO_DEFENSIVE_TANKS = " + Strategy.DO_DEFENSIVE_TANKS);
        Print.print("Strategy.DO_OFFENSIVE_TANKS = " + Strategy.DO_OFFENSIVE_TANKS);
        Print.print("Strategy.maxScvs = " + Strategy.maxScvs);
        Print.print("Switches.enemyCanProduceAir = " + Switches.enemyCanProduceAir);
        Print.print("Switches.phoenixAreReal = " + Switches.phoenixAreReal);
        Print.print("Switches.isDivingTempests = " + Switches.isDivingTempests);
        Print.print("Switches.includeTanks = " + Switches.includeTanks);
        Print.print("Switches.vikingDiveTarget == null? = " + Boolean.valueOf(Switches.vikingDiveTarget == null).toString());
        Print.print("Switches.bansheeDiveTarget == null? = " + Boolean.valueOf(Switches.bansheeDiveTarget == null).toString());
        Print.print("UnitUtils.getEnemyUnitsOfType(Units.TERRAN_VIKING_FIGHTER) = " + UnitUtils.getEnemyUnitsOfType(Units.TERRAN_VIKING_FIGHTER));
        Print.print("UnitUtils.getEnemyUnitsOfType(Units.PROTOSS_TEMPEST) = " + UnitUtils.getEnemyUnitsOfType(Units.PROTOSS_TEMPEST));
        Print.print("PosConstants._3x3AddonPosList = " + PosConstants._3x3AddonPosList);
        Print.print("PosConstants.MACRO_OCS.toString() = " + PosConstants.MACRO_OCS.toString());
        Print.print("PosConstants.exposedMacroOcList.toString() = " + PosConstants.exposedMacroOcList.toString());
        Print.print("UpgradeManager.armoryArmorUpgrades = " + UpgradeManager.mechArmorUpgrades);
        Print.print("UpgradeManager.armoryAttackUpgrades = " + UpgradeManager.airAttackUpgrades);
        Print.print("KetrocBot.purchaseQueue contents:");
        KetrocBot.purchaseQueue.forEach(purchase -> Print.print(purchase.getType()));
        Print.print("\n\n");
        for (int i=0; i<GameCache.baseList.size(); i++) {
            Base base = GameCache.baseList.get(i);
            Print.print("\nBase " + i);
            if (base.isMyBase()) {
                Print.print("isMyBase");
            }
            if (base.isEnemyBase) {
                Print.print("isEnemyBase");
            }
            if (base.isUntakenBase()) {
                Print.print("isUntakenBase()");
            }
            Print.print("base.isDryedUp = " + base.isDriedUp);
            Print.print("Bot.QUERY.placement(Abilities.BUILD_COMMAND_CENTER, base.getCcPos()) = " + QUERY.placement(Abilities.BUILD_COMMAND_CENTER, base.getCcPos()));
            Print.print("base.lastScoutedFrame = " + base.lastScoutedFrame);
            Print.print("Bot.OBS.getVisibility(base.getCcPos()).toString() = " + OBS.getVisibility(base.getCcPos()).toString());
            if (!base.isEnemyBase) {
                base.getMineralPatches().forEach(patch -> {
                    Print.print("Patch " + patch.getNode().getTag() + ": ");
                    patch.getScvs().forEach(scv -> Print.print(scv.getTag()));
                });
            }
        }
        Print.print("\n\n");

        Print.print("Ignored.ignoredUnits");
        Print.print("====================");
        Ignored.ignoredUnits.forEach(ignored -> {
            UnitInPool unit = Bot.OBS.getUnit(ignored.unitTag);
            if (unit == null) {
                Print.print("null unit: " + ignored.unitTag);
            }
            else {
                Print.print(unit.unit().getAlliance() + " " +
                        unit.unit().getType() + " " +
                        unit.unit().getPosition() + ": " +
                        ignored.unitTag);
            }
        });
        Print.print("\n\n");

        Print.print("UnitMicroList.unitMicroList");
        Print.print("===========================");
        UnitMicroList.unitMicroList.forEach(micro -> {
            Print.print(micro.getClass().toString() + " " +
                    micro.unit.unit().getType() + " " +
                    micro.unit.unit().getTag() + " " +
                    micro.unit.unit().getPosition());
        });
        Print.print("\n\n");

        Print.print("ExpansionClearing.expoClearList");
        Print.print("===============================");
        ExpansionClearing.expoClearList.forEach(exp -> {
            Print.print(exp.expansionPos +
                    (exp.raven != null ? exp.raven.unit.getTag() + " " : ""));
        });
        Print.print("\n\n");
        EnemyCache.print();
        Print.print("\n\n");

        //memory usage
        Print.print("\n\n");
        Runtime runtime = Runtime.getRuntime();
        Print.print("Max memory (mb): " + runtime.maxMemory() / 1_048_576L);
        Print.print("Total memory (mb): " + runtime.totalMemory() / 1_048_576L);
        Print.print("Free memory (mb): " + runtime.freeMemory() / 1_048_576L);
        Print.print("\n\n");
    }
}
