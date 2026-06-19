package com.ketroc.micro;

import com.github.ocraft.s2client.protocol.debug.Color;
import com.github.ocraft.s2client.protocol.unit.Tag;
import com.ketroc.models.Ignored;
import com.ketroc.models.IgnoredUnit;
import com.ketroc.utils.DebugHelper;
import com.ketroc.utils.Time;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class UnitMicroList {
    public static List<BasicUnitMicro> unitMicroList = new ArrayList<>();

    public static void onStep() {
        unitMicroList.stream()
                .filter(basicUnitMicro -> !basicUnitMicro.removeMe)
                .forEach(BasicUnitMicro::onStep);

        List<Tag> removeList = unitMicroList.stream()
                .filter(basicUnitMicro -> basicUnitMicro.removeMe)
                .map(basicUnitMicro -> basicUnitMicro.unit.getTag())
                .toList();
        removeList.forEach(tag -> UnitMicroList.remove(tag));
        unitMicroList.forEach(unitMicro -> {
            if (unitMicro.unit.getLastSeenGameLoop() == Time.nowFrames()) {
                String unitTag = unitMicro.unit.getTag().getValue().toString();
                DebugHelper.drawText(
                        unitMicro.getClass().getSimpleName() + "(" + unitTag.substring(unitTag.length() - 4) + ")",
                        unitMicro.unit.unit().getPosition().toPoint2d().add(-1f, 1f),
                        Color.WHITE,
                        10
                );
            }
        });
    }

    public static void add(BasicUnitMicro microUnit) {
        Ignored.add(new IgnoredUnit(microUnit.unit.getTag()));
        unitMicroList.add(microUnit);
    }

    public static void remove(Tag microUnitTag) {
        Ignored.remove(microUnitTag);
        unitMicroList.removeIf(basicUnitMicro -> basicUnitMicro.unit.getTag().equals(microUnitTag));
    }

    public static <T extends BasicUnitMicro> void removeAll(Class<T> cls) {
        unitMicroList.stream()
                .filter(basicUnitMicro -> basicUnitMicro.getClass().equals(cls))
                .forEach(basicUnitMicro -> Ignored.remove(basicUnitMicro.unit.getTag()));
        unitMicroList.removeIf(basicUnitMicro -> basicUnitMicro.getClass().equals(cls));
    }

    public static <T extends BasicUnitMicro> List<T> getUnitListBySubClass(Class<T> cls, Predicate<? super BasicUnitMicro> subFilter) {
        return unitMicroList.stream()
                .filter(cls::isInstance)
                .filter(subFilter)
                .map(basicUnit -> cls.cast(basicUnit))
                .collect(Collectors.toList());
    }

    public static <T extends BasicUnitMicro> List<T> getUnitListBySubClass(Class<T> cls) {
        return unitMicroList.stream()
                .filter(cls::isInstance)
                .map(cls::cast)
                .toList();
    }

    public static List<BasicUnitMicro> getSquadMembers(String squadId) {
        if (squadId == null) {
            return Collections.EMPTY_LIST;
        }
        return unitMicroList.stream()
                .filter(basicUnit -> squadId.equals(basicUnit.squadId))
                .toList();
    }

    public static <T extends BasicUnitMicro> List<T> getSquadMembersOfType(String squadId, Class<T> microClass) {
        if (squadId == null) {
            return Collections.EMPTY_LIST;
        }
        return unitMicroList.stream()
                .filter(basicUnit -> squadId.equals(basicUnit.squadId))
                .filter(microClass::isInstance)
                .map(microClass::cast)
                .toList();
    }

    public static <T extends BasicUnitMicro> int numOfUnitClass(Class<T> cls) {
        return (int)unitMicroList.stream()
                .filter(basicUnit -> cls.isInstance(basicUnit))
                .count();
    }
}
