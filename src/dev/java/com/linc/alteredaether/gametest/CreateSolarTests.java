/*
 * Altered Aether
 * Copyright (C) 2026 Linc Stoel
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public
 * License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later
 * version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not, see
 * <https://www.gnu.org/licenses/>.
 */
package com.linc.alteredaether.gametest;

import com.linc.alteredaether.AlteredAether;
import com.linc.alteredaether.compat.CreateCompat;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The solar thermal plant with Create. The checks are in {@link CreateSolarCheck}, which names Create's types, so this
 * holder loads without Create (when each test passes at once). Run with {@code -PoptionalMods=create-1.21.1}.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateSolarTests {
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aSteamCoilHeatsTheBoilerOverIt(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.coilHeatsBoiler(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aSteamCoilOnHalfSteamGivesOneLevel(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.coilHalfSteam(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aSteamCoilWithNoBoilerBurnsNothing(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.coilWithoutBoiler(helper);
        }
    }

    @GameTest(template = "arena")
    public static void aSteamCoilTakesOnlySteam(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.coilTakesOnlySteam(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aOneWideReceiverTakesWaterOnItsTop(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.oneWideReceiver(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aThreeWideReceiverIsOneReceiver(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.threeWideReceiver(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void casingsWithNoControllerAreNoReceiver(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.noController(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aRaggedBottomLayerSplitsTheReceiver(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.raggedBottom(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 120)
    public static void breakingATopCasingShortensTheReceiverAndKeepsItsWater(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.breakTop(helper);
        }
    }

    @GameTest(template = "arena")
    public static void theSunRampsUpFromTheHorizon(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.sunRamp(helper);
        }
    }

    @GameTest(template = "arena")
    public static void heatIsMirrorsCappedByCasings(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.heatFormula(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "solar_radius")
    public static void lensesCountOutToTwiceTheReceiversHeight(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.fieldRadius(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "solar_blocked")
    public static void lensesNeedSkyAndASightLine(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.fieldBlocked(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "solar_height")
    public static void theNearestLensSetsTheFieldsHeight(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.fieldHeight(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "solar_boil")
    public static void aLitReceiverBoilsWaterIntoSteam(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.boils(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 200, batch = "solar_night")
    public static void aReceiverMakesNothingAtNight(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.night(helper);
        }
    }

    @GameTest(template = "arena")
    public static void theGogglesCountFullBoilers(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.boilerWording(helper);
        }
    }

    @GameTest(template = "arena")
    public static void lensesFaceBetweenSunAndReceiver(GameTestHelper helper) {
        if (create(helper)) {
            CreateSolarCheck.aim(helper);
        }
    }

    private static boolean create(GameTestHelper helper) {
        if (ModList.get().isLoaded(CreateCompat.MOD)) {
            return true;
        }
        helper.succeed();
        return false;
    }

    private CreateSolarTests() {
    }
}
