package com.ketroc.launchers;

import com.github.ocraft.s2client.bot.S2Coordinator;
import com.github.ocraft.s2client.protocol.Defaults;
import com.github.ocraft.s2client.protocol.game.*;
import com.github.ocraft.s2client.protocol.spatial.Size2dI;
import com.github.ocraft.s2client.protocol.spatial.SpatialCameraSetup;
import com.ketroc.bots.TestingBot;

import java.nio.file.Paths;

public class TestingBotLauncher {
    public static void main(String[] args) {
S2Coordinator s2Coordinator = S2Coordinator.setup()
        .loadSettings(args)
        .setRealtime(true)
        .setWindowLocation(900, 0)
        .setNeedsSupportDir(true)
        .setShowCloaked(true)
        .setShowBurrowed(true)
        .setFeatureLayers(
                SpatialCameraSetup.spatialSetup()
                        .width(10f)
                        .resolution(Size2dI.of(128, 128))
                        .minimap(Size2dI.of(16, 16))
                        .allowCheatingLayers(false)
                        .cropToPlayableArea(true)
                        .build()
        )
        .setRawAffectsSelection(true)
        .setTimeoutMS(600 * 1000)
        //.setProcessPath(Paths.get("C:\\Program Files (x86)\\StarCraft II\\Versions\\Base75689\\SC2_x64.exe"))
        .setParticipants(
                S2Coordinator.createParticipant(Race.ZERG, new TestingBot("")),
                S2Coordinator.createComputer(Race.PROTOSS, Difficulty.VERY_EASY, AiBuild.MACRO))
        .launchStarcraft()


//                .startGame(LocalMap.of(Paths.get("TorchesAIE.SC2Map")));
                .startGame(BattlenetMap.of("Abyssal Reef LE"));

//                .startGame(LocalMap.of(Paths.get("AbyssalReefAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("AcropolisAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("AutomatonAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("EphemeronAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("InterloperAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("ThunderbirdAIE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("SiteDelta512AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Oceanborn513AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("HardLead512AIE.SC2Map")));
//        .startGame(LocalMap.of(Paths.get("Equilibrium513AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Goldenaura513AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Gresvan513AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("GresvanLE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("SiteDelta512AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Oceanborn512V2AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("HardLead512AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Equilibrium512AIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Goldenaura512AIE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("AncientCisternLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("DragonScalesAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("GoldenauraAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("GresvanAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("InfestationStationAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("EquilibriumAIE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("BerlingradAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("HardwireAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("InsideAndOutAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("MoondanceAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("StargazersAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("WaterfallAIE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("2000AtmospheresAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("BerlingradAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("BlackburnAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("CuriousMindsAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("GlitteringAshesAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("HardwireAIE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("2000AtmospheresAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("BlackburnAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("JagannathaAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("LightshadeAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("OxideAIE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("RomanticideAIE.SC2Map")));


//                .startGame(LocalMap.of(Paths.get("AscensiontoAiurLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("CatalystLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("DeathAura506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("EternalEmpire506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("EverDream506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("GoldenWall506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("IceandChrome506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("NightshadeLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("PillarsOfGold506.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Submarine506.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("AcropolisLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("DiscoBloodbathLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("Ephemeron.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("EphemeronLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("SimulacrumLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("ThunderbirdLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("TritonLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("WintersGateLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("WorldofSleepersLE.SC2Map")));
//                .startGame(LocalMap.of(Paths.get("ZenLE.SC2Map")));

//                .startGame(LocalMap.of(Paths.get("Flat482Spawns.SC2Map")));

        while (s2Coordinator.update()) {

        }
        s2Coordinator.quit();

    }

}