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
import com.linc.alteredaether.compat.SableLift;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Aether sail, with Create and Sable. The checks are in {@link AetherSailCheck}, which names their types, so this
 * holder loads without them (when each test passes at once). Run with
 * {@code -PoptionalMods=sable,create-1.21.1,create-aeronautics}.
 */
@GameTestHolder(AlteredAether.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AetherSailTests {
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aSheetNeedsEightSailsAndNoSignal(GameTestHelper helper) {
        if (loaded(helper)) {
            AetherSailCheck.sheet(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void sailsFacingAnotherWayAreAnotherSheet(GameTestHelper helper) {
        if (loaded(helper)) {
            AetherSailCheck.crossed(helper);
        }
    }

    @GameTest(template = "arena", timeoutTicks = 500)
    public static void aSheetPushesItsShipTheWayItFaces(GameTestHelper helper) {
        if (loaded(helper)) {
            AetherSailCheck.ships(helper);
        }
    }

    private static boolean loaded(GameTestHelper helper) {
        if (!ModList.get().isLoaded(CreateCompat.MOD) || !ModList.get().isLoaded(SableLift.MOD)) {
            helper.succeed();
            return false;
        }
        return true;
    }

    private AetherSailTests() {
    }
}
