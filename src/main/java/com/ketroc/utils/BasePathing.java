package com.ketroc.utils;

import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.spatial.Point2d;
import com.github.ocraft.s2client.protocol.unit.Alliance;
import com.github.ocraft.s2client.protocol.unit.Unit;
import com.ketroc.bots.Bot;
import com.ketroc.gamestate.GameCache;
import com.ketroc.geometry.Position;
import org.apache.commons.lang3.tuple.Pair;
import org.xguzm.pathfinding.grid.GridCell;
import org.xguzm.pathfinding.grid.NavigationGrid;
import org.xguzm.pathfinding.grid.finders.AStarGridFinder;

import java.util.*;
import java.util.function.Predicate;

import static com.ketroc.utils.PosConstants.*;
import static com.ketroc.utils.PosConstants.MAX_Y;

public class BasePathing {
    public static Map<Pair<Point2d, Point2d>, List<GridCell>> map;
    public static Point2d myMainBasePos;
    public static Point2d enemyMainBasePos;
    public static Point2d myNaturalBasePos;
    public static Point2d enemyNaturalBasePos;
    public static Point2d myPocketBasePos;
    public static Point2d enemyPocketBasePos;
    public static Point2d myForward3rdBasePos;
    public static Point2d myFurther3rdBasePos;

    public static void initialize() {
        myMainBasePos = Bot.OBS.getStartLocation().toPoint2d();
        enemyMainBasePos = Bot.OBS.getGameInfo().getStartRaw().get().getStartLocations().stream()
                .filter(pos -> myMainBasePos.distance(pos) > 10)
                .sorted(Comparator.comparing(p -> 1000 - p.distance(myMainBasePos)))
                .findFirst().get();
        setMap();
        myPocketBasePos = baseLocations.stream().filter(basePos -> isMyPocketBase(basePos)).findFirst().orElse(null);
        enemyPocketBasePos = baseLocations.stream().filter(basePos -> isEnemyPocketBase(basePos)).findFirst().orElse(null);
        myNaturalBasePos = findClosestBaseByPath(
                myMainBasePos,
                pos -> !pos.equals(myPocketBasePos)
        );
        enemyNaturalBasePos = findClosestBaseByPath(
                enemyMainBasePos,
                pos -> !pos.equals(enemyPocketBasePos)
        );
        setMy3rdBases();
    }

    public static List<Point2d> orderBases() {
        baseLocations.remove(myMainBasePos);
        baseLocations.remove(enemyMainBasePos);
        baseLocations.remove(myNaturalBasePos);
        baseLocations.remove(enemyNaturalBasePos);
        baseLocations.remove(myForward3rdBasePos);
        baseLocations.remove(myFurther3rdBasePos);
        if (myPocketBasePos != null) {
            baseLocations.remove(myPocketBasePos);
        }
        if (enemyPocketBasePos != null) {
            baseLocations.remove(enemyPocketBasePos);
        }

        List<Point2d> orderedBasePosList =  new ArrayList<>();
        orderedBasePosList.add(myMainBasePos);
        orderedBasePosList.add(myNaturalBasePos);
        orderedBasePosList.add(myForward3rdBasePos);
        orderedBasePosList.add(myFurther3rdBasePos);
        if (myPocketBasePos != null) {
            orderedBasePosList.add(myPocketBasePos);
        }
        baseLocations.stream()
                .sorted(Comparator.comparing(
                        pos -> getPathDistance(myMainBasePos, pos) + pos.distance(myMainBasePos) -
                                (getPathDistance(enemyMainBasePos, pos) + pos.distance(enemyMainBasePos))*2))
                .forEach(pos -> orderedBasePosList.add(pos));
        orderedBasePosList.add(enemyNaturalBasePos);
        orderedBasePosList.add(enemyMainBasePos);
        if (enemyPocketBasePos != null) {
            orderedBasePosList.add(enemyPocketBasePos);
        }
        return orderedBasePosList;
    }

    private static void setMy3rdBases() {
        List<Point2d> _3rdBases = baseLocations.stream()
                .filter(pos -> !pos.equals(myMainBasePos) &&
                        !pos.equals(myPocketBasePos) &&
                        !pos.equals(myNaturalBasePos)
                )
                .sorted(Comparator.comparing(pos -> pos.distance(myNaturalBasePos)))
                .toList();
        if (getPathDistance(_3rdBases.get(0), enemyNaturalBasePos) <
                getPathDistance(_3rdBases.get(1), enemyNaturalBasePos)) {
            myForward3rdBasePos = _3rdBases.get(0);
            myFurther3rdBasePos = _3rdBases.get(1);
        }
        else {
            myForward3rdBasePos = _3rdBases.get(1);
            myFurther3rdBasePos = _3rdBases.get(0);
        }
    }

    public static void setMap() {
        GridCell[][] cells = new GridCell[200][200];
        // first fill the 2d array with unwalkable cells
        for (int x=0; x<200; x++) {
            for (int y=0; y<200; y++) {
                cells[x][y] = new GridCell(x, y, false);
            }
        }
        // then map the real sc2 map's pathable terrain
        for (int x=MIN_X; x<=MAX_X; x++) {
            for (int y=MIN_Y; y<=MAX_Y; y++) {
                cells[x][y] = new GridCell(x, y, Bot.OBS.isPathable(Point2d.of(x+0.5f, y+0.5f)));
            }
        }

        NavigationGrid<GridCell> navGrid = new NavigationGrid(cells, false);
        AStarGridFinder<GridCell> finder = new AStarGridFinder(GridCell.class);

        map = new HashMap<>();
        for (Point2d basePos1 : baseLocations) {
            for (Point2d basePos2 : baseLocations) {
                Point2d pos1 = getUnblockedPos(basePos1);
                Point2d pos2 = getUnblockedPos(basePos2);
                List<GridCell> path = finder.findPath((int) pos1.getX(), (int) pos1.getY(), (int) pos2.getX(), (int) pos2.getY(), navGrid);
                if (path != null) {
                    List<GridCell> pathToEnd = new ArrayList<>(path);
                    map.put(Pair.of(basePos1, basePos2), pathToEnd);
                }
                else {
//                    DebugHelper.drawBox(pos1, Color.RED, 1);
//                    DebugHelper.drawBox(pos2, Color.RED, 1);
//                    DebugHelper.drawLine(pos1, pos2, Color.RED);
//                    DebugHelper.sendDebug();
                    Chat.tag("Pathing_Error");
                    System.out.println("cannot find path from: " + pos1 + " -> " + pos2);
                }
            }
        }

    }

    private static Point2d getCcPos(int baseIndex) {
        Point2d ccPos = GameCache.baseList.get(baseIndex).getCcPos();
        if (baseIndex == 0) {
            return Position.towards(ccPos, mainBaseMidPos, 5f);
        }
        if (baseIndex == GameCache.baseList.size()-1) {
            return Position.towards(ccPos, enemyMainBaseMidPos, 5f);
        }
        return ccPos;
    }

    private static Point2d getUnblockedPos(Point2d inputPos) {
        if (inputPos.equals(myMainBasePos) || inputPos.equals(enemyMainBasePos)) {
            Point2d nearestMineralPos = UnitUtils.getClosestUnitOfType(Alliance.NEUTRAL, UnitUtils.MINERAL_NODE_TYPE, inputPos).getPosition().toPoint2d();
            DebugHelper.drawBox(nearestMineralPos.towards(inputPos, 2f), Color.BLUE, 0.5f);
            DebugHelper.sendDebug();
            return nearestMineralPos.towards(inputPos, 2f);
        }
        return inputPos;
    }

    public static boolean isPathSafe(Unit unit, Point2d endPos) {
        return isPathSafe(unit.getPosition().toPoint2d(), endPos);
    }

    public static boolean isPathSafe(Point2d startPos, Point2d endPos) {
        Point2d startBasePos = findClosestBaseByDistance(startPos);
        Point2d endBasePos = findClosestBaseByDistance(endPos);
        List<GridCell> path = map.get(Pair.of(startBasePos, endBasePos));
        return path.stream().noneMatch(cell -> InfluenceMaps.getValue(InfluenceMaps.pointThreatToGroundPlusBuffer, cell.x, cell.y));
    }

    private static int getPathDistance(Point2d startBasePos, Point2d endBasePos) {
        return map.get(Pair.of(startBasePos, endBasePos)).size();
    }

    public static void visualizeIsPath(Point2d startPos, Point2d endPos) {
        DebugHelper.drawText("START", startPos, Color.WHITE);
        DebugHelper.drawText("END", endPos, Color.WHITE);
        Point2d startBasePos = findClosestBaseByDistance(startPos);
        Point2d endBasePos = findClosestBaseByDistance(endPos);
        DebugHelper.drawLine(startPos, startBasePos, Color.GREEN);
        DebugHelper.drawLine(endPos, endBasePos, Color.GREEN);
        System.out.println("startPos = " + startPos);
        System.out.println("endPos = " + endPos);
        System.out.println("startBasePos = " + startBasePos);
        System.out.println("endBasePos = " + endBasePos);
        List<GridCell> path = map.get(Pair.of(startBasePos, endBasePos));
        path.forEach(cell -> DebugHelper.drawBox(cell.x, cell.y, Color.GREEN, 0.5f));
        DebugHelper.sendDebug();
    }

    public static void visualizeIsPathSafe(Point2d startPos, Point2d endPos) {
        DebugHelper.drawText("START", startPos, Color.WHITE);
        DebugHelper.drawText("END", endPos, Color.WHITE);
        Point2d startBasePos = findClosestBaseByDistance(startPos);
        Point2d endBasePos = findClosestBaseByDistance(endPos);
        DebugHelper.drawLine(startPos, startBasePos, Color.GREEN);
        DebugHelper.drawLine(endPos, endBasePos, Color.GREEN);
        System.out.println("startPos = " + startPos);
        System.out.println("endPos = " + endPos);
        System.out.println("startBasePos = " + startBasePos);
        System.out.println("endBasePos = " + endBasePos);
        List<GridCell> path = map.get(Pair.of(startBasePos, endBasePos));
        path.forEach(cell -> DebugHelper.drawBox(
                cell.x,
                cell.y,
                InfluenceMaps.getValue(InfluenceMaps.pointThreatToGroundPlusBuffer, cell.x, cell.y) ? Color.RED : Color.GREEN,
                0.5f
        ));
        DebugHelper.sendDebug();
    }

    private static Point2d findClosestBaseByDistance(Point2d startPos) {
        return findClosestBaseByDistance(startPos, filter -> true);
    }

    public static Point2d findClosestBaseByDistance(Point2d startPos, Predicate<Point2d> searchFilter) {
        final float startHeight = Bot.OBS.terrainHeight(startPos);
        return baseLocations.stream()
                .filter(searchFilter)
                .min(Comparator.comparing(basePos -> basePos.distance(startPos) +
                        (Math.abs(startHeight - Bot.OBS.terrainHeight(basePos)) < 1 ? 0 : 10)))
                .get();
    }

    public static Point2d findClosestBaseByPath(Point2d startBasePos) {
        return findClosestBaseByDistance(startBasePos, filter -> true);
    }

    public static Point2d findClosestBaseByPath(Point2d startBasePos, Predicate<Point2d> searchFilter) {
        return baseLocations.stream()
                .filter(pos -> !pos.equals(startBasePos))
                .filter(searchFilter)
                .min(Comparator.comparing(basePos -> getPathDistance(startBasePos, basePos)))
                .get();
    }

    private static boolean isMyPocketBase(Point2d pocketBasePos) {
        return findClosestBaseByPath(pocketBasePos).equals(myMainBasePos) &&
                getPathDistance(pocketBasePos, enemyMainBasePos) > getPathDistance(myMainBasePos, enemyMainBasePos);
    }

    private static boolean isEnemyPocketBase(Point2d pocketBasePos) {
        return findClosestBaseByPath(pocketBasePos).equals(enemyMainBasePos) &&
                getPathDistance(pocketBasePos, myMainBasePos) > getPathDistance(enemyMainBasePos, myMainBasePos);
    }

}
