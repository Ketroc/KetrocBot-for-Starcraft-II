package com.ketroc.bots;

import com.github.ocraft.s2client.bot.gateway.UnitInPool;
import com.github.ocraft.s2client.protocol.data.Abilities;
import com.github.ocraft.s2client.protocol.data.Units;
import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.query.QueryBuildingPlacement;
import com.github.ocraft.s2client.protocol.spatial.Point;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Alliance;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.geometry.Position;
import com.ketroc.micro.Cyclone;
import com.ketroc.utils.Error;
import com.ketroc.utils.*;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public class TestingBot extends Bot {
    public static final int NEUTRAL_PLAYER_ID = 11;
    public Point2d mySpawnPos;
    public Point2d enemySpawnPos;
    public Point2d midMyBasePos;
    public List<Point2d> possibleCcPosList;
    public UnitInPool zergling;
    public UnitInPool bunker;
    public UnitInPool medivac;
    public UnitInPool cyclone;

    public TestingBot(String opponentId) {
        super(opponentId);
    }

    @Override
    public void onGameStart() {
        DebugHelper.isDebugOn = true;
        super.onGameStart();
        mySpawnPos = OBS.getStartLocation().toPoint2d();
        enemySpawnPos = OBS.getGameInfo().getStartRaw().get().getStartLocations().stream()
                .filter(pos -> mySpawnPos.distance(pos) > 10)
                .findFirst().get();
        midMyBasePos = Position.towards(mySpawnPos, enemySpawnPos, 8);

//        Tester.calculateExpansionLocations(observation()).forEach(p -> DebugHelper.drawBox(p, Color.GREEN, 2.5f));
//        debug().sendDebug();
//        int asdrf=0;

        Point2d pos = Position.towards(mySpawnPos, enemySpawnPos, 3);
        DEBUG.debugCreateUnit(Units.ZERG_BANELING_NEST, pos, myId, 1);
        DEBUG.debugCreateUnit(Units.ZERG_SPAWNING_POOL, pos, myId, 1);
        DEBUG.debugCreateUnit(Units.ZERG_HYDRALISK, midMyBasePos, myId, 1);
        DEBUG.debugCreateUnit(Units.ZERG_OVERLORD, midMyBasePos, myId, 1);
//        DEBUG.debugCreateUnit(Units.TERRAN_MARINE, midMyBasePos, myId, 1);



//        for (int i=0; i<7; i++) {
//            Point2d randomLocation = OBS.getGameInfo().findRandomLocation();
//            DEBUG.debugCreateUnit(Units.PROTOSS_STALKER, randomLocation, enemyId, 4);
//            DEBUG.debugCreateUnit(Units.PROTOSS_OBSERVER, randomLocation, myId, 1);
//        }
        //DEBUG.debugCreateUnit(Units.PROTOSS_MOTHERSHIP, enemySpawnPos, myId, 1);
        //DEBUG.debugCreateUnit(Units.TERRAN_CYCLONE, enemySpawnPos, myId, 1);
//
//
//
//        //set enemy race
//        PosConstants.opponentRace = OBS.getGameInfo().getPlayersInfo().stream()
//                .filter(playerInfo -> playerInfo.getPlayerId() == enemyId)
//                .findFirst()
//                .get()
//                .getRequestedRace();
//
//        //start first scv
//        mainCC = OBS.getUnits(Alliance.SELF, cc -> cc.unit().getType() == Units.TERRAN_COMMAND_CENTER).get(0);
//        ActionHelper.unitCommand(mainCC.unit(), Abilities.TRAIN_SCV, false);
//        ACTION.sendActions();
//
//        //get map, get hardcoded map locations
//        PosConstants.onGameStart(mainCC);
//
//        //build unit lists
//        try {
//            GameCache.onStepStart();
//        } catch (Exception e) {
//            Error.onException(e);
//        }
//
//        PosConstants.onGameStart(OBS.getUnits(Alliance.SELF, cc -> cc.unit().getType() == Units.TERRAN_COMMAND_CENTER).get(0));
//
////        DebugHelper.onGameStart();
        debug().debugGiveAllResources().debugFastBuild().debugGiveAllTech();
////        MannerMule.doTrollMule = true;
//
//        broodlingPos = Position.towards(mySpawnPos, PosConstants.myRampPos, 9);
//        debug().debugCreateUnit(Units.TERRAN_MARINE, midMyBasePos, myId, 1);
//        debug().debugCreateUnit(Units.TERRAN_MEDIVAC, midMyBasePos, myId, 1);
//        debug().debugCreateUnit(Units.TERRAN_CYCLONE, midMyBasePos, myId, 1);
//        debug().debugCreateUnit(Units.ZERG_BROODLING, broodlingPos, myId, 1);
////        debug().debugCreateUnit(Units.PROTOSS_TEMPEST, mySpawnPos, enemyId, 1);
////        debug().debugCreateUnit(Units.PROTOSS_PROBE, mySpawnPos, myId, 1);
        debug().sendDebug();
////        MannerMule.onGameStart();

    }

    @Override
    public void onUnitCreated(UnitInPool unitInPool) {
        //printMuleMessagePointsUsingDrones();
    }

    @Override
    public void onBuildingConstructionComplete(UnitInPool unitInPool) {
        Unit unit = unitInPool.unit();
        System.out.println(unit.getType() + ".add(Point2d.of(" + unit.getPosition().getX() + "f, " + unit.getPosition().getY() + "f));");
    }

    @Override
    public void onStep() {
        if (zergling == null) {
            List<UnitInPool> zerglings = OBS.getUnits(u -> u.unit().getType() == Units.ZERG_HYDRALISK);
            if (!zerglings.isEmpty()) {
                zergling = zerglings.get(0);
            }
        }
//        if (bunker == null) {
//            List<UnitInPool> bunkers = OBS.getUnits(u -> u.unit().getType() == Units.TERRAN_MARINE);
//            if (!bunkers.isEmpty()) {
//                bunker = OBS.getUnits(u -> u.unit().getType() == Units.TERRAN_BUNKER).get(0);
//            }
//        }
        if (Time.at(200)) {
            actions().unitCommand(zergling.unit(), Abilities.MOVE, enemySpawnPos, false);
            System.out.println("");
            actions().sendActions();
        }
        if (Time.at(250)) {
            actions().unitCommand(zergling.unit(), Abilities.Other.of(4124), false);
            System.out.println("dash");
            actions().sendActions();
        }
//        if (Time.after(200)) {
//            ActionHelper.unload(bunker.unit(), marine.getTag());
//            ActionHelper.unitCommand(bunker.unit(), Abilities.SMART, enemySpawnPos, false);
//        }
//

//        OBS.getUnits(u -> u.unit().getType() == Units.PROTOSS_MOTHERSHIP).stream()
//                .findFirst()
//                .ifPresent(m -> ACTION.unitCommand(m.unit(), Abilities.Other.of(4122), false));
//        if (Time.nowFrames() == 150) {
//            observation().getUnits(Alliance.SELF, u -> u.unit().getType() == Units.TERRAN_MARINE)
//                    .forEach(marine -> actions().unitCommand(marine.unit(), Abilities.STOP_DANCE, false));
//        }
//        if (Time.nowFrames() == 450) {
//            observation().getUnits(Alliance.SELF, u -> u.unit().getType() == Units.TERRAN_MARINE)
//                    .forEach(marine -> actions().unitCommand(marine.unit(), Abilities.STOP_CHEER, false));
//        }
//        //build unit lists
//        try {
//            GameCache.onStepStart();
//
////            debug().debugCreateUnit(Units.ZERG_ROACH, GameCache.baseList.get(1).getCcPos(), enemyId, 1);
////            debug().sendDebug();
////
////            List<UnitInPool> broodLords = observation().getUnits(u -> u.unit().getType() == Units.ZERG_BROODLORD);
////            boolean isAllOffCooldown = broodLords.stream().allMatch(u -> u.unit().getWeaponCooldown().get() == 0);
////            List<Unit> broodUnits = broodLords.stream().map(UnitInPool::unit).collect(Collectors.toList());
////            List<UnitInPool> broodLings = observation().getUnits(u -> u.unit().getType() == Units.ZERG_BROODLING);
////            Unit broodlingTarget = broodLings.stream()
////                    .min(Comparator.comparing(u -> UnitUtils.getDistance(u.unit(), broodlingPos))).get().unit();
////
////            //BROOD LORDS
////            //if broods are all off cooldown shoot at "broodling"
////            if (isAllOffCooldown) {
////                actions().unitCommand(broodUnits, Abilities.ATTACK, broodlingTarget, false);
////            }
////            //group the brood lords
////            else {
////                actions().unitCommand(broodUnits, Abilities.MOVE, mySpawnPos, false);
////            }
////
////            //BROODLINGS
////            //keep longest duration broodling at base midpoint
////            actions().unitCommand(broodlingTarget, Abilities.MOVE, broodlingPos, false);
////
////            //a-move the rest to the enemy base
////            List<Unit> otherBroodlings = broodLings.stream()
////                    .filter(u -> !u.getTag().equals(broodlingTarget.getTag()))
////                    .map(UnitInPool::unit)
////                    .collect(Collectors.toList());
////            actions().unitCommand(otherBroodlings, Abilities.ATTACK, enemySpawnPos, false);
////
////
////
//        } catch (Exception e) {
//            Error.onException(e);
//        }
//
        ACTION.sendActions();
        FEATURE_LAYER.sendActions();
        DEBUG.sendDebug();
    }

    @Override
    public void onUnitIdle(UnitInPool unitInPool) {
    }

    @Override
    public void onGameEnd() {
        try {
            control().saveReplay(Path.of("./data/" + System.currentTimeMillis() + ".SC2Replay"));
        } catch (Exception e) {
            Error.onException(e);
        }
    }

    @Override
    public void onUnitDestroyed(UnitInPool unitInPool) {
        if (unitInPool.unit().getType() == Units.TERRAN_CYCLONE) {
            debug().debugCreateUnit(Units.TERRAN_CYCLONE, PosConstants.baseLocations.get(1), myId, 1);
        }
    }

    public static void printScvLetterPos() {
        List<Point2d> scvPosList = OBS.getUnits(Alliance.SELF, u -> u.unit().getType() == Units.TERRAN_MULE)
                .stream()
                .map(u -> u.unit().getPosition().toPoint2d())
                .collect(Collectors.toList());
        float minX = scvPosList.stream()
                .min(Comparator.comparing(p -> p.getX()))
                .map(p -> p.getX())
                .orElse(0f);
        float maxY = scvPosList.stream()
                .max(Comparator.comparing(p -> p.getY()))
                .map(p -> p.getY())
                .orElse(0f);
        StringBuilder str = new StringBuilder("float[][] letter = new float[][]{");
        for (Point2d scvPos : scvPosList) {
            str.append("{").append(scvPos.getX()-minX).append("f,").append(maxY-scvPos.getY()).append("f}, ");
        }
        str.deleteCharAt(str.length()-1).deleteCharAt(str.length()-1).append("};");
        System.out.println(str);
    }
}