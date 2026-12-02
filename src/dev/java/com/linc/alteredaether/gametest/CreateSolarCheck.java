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

import com.linc.alteredaether.compat.CreateSolar;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlock;
import com.linc.alteredaether.compat.create.solar.SteamCoilBlockEntity;
import com.linc.alteredaether.config.AACommonConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.api.boiler.BoilerHeater;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The Create side of {@link CreateSolarTests}; loaded only when Create is. */
final class CreateSolarCheck {
    private static final BlockPos COIL = new BlockPos(5, 2, 5);

    /** A coil with plenty of steam under a tank runs at heat 2, the boiler reads it as 2, and water comes back. */
    static void coilHeatsBoiler(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, true);
        coil.fluids().fill(steam(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> {
            helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 2);
            float heat = BoilerHeater.findHeat(helper.getLevel(), helper.absolutePos(COIL),
                    helper.getBlockState(COIL));
            helper.assertValueEqual(heat, 2.0F, "the boiler heater's heat");
            helper.assertTrue(coil.waterTank().getFluidAmount() > 0, "the burnt steam comes back as water");
            helper.assertTrue(coil.fluids().drain(1, IFluidHandler.FluidAction.SIMULATE).is(Fluids.WATER),
                    "the water can be drawn off");
        });
    }

    /** Enough steam for one level but not two gives heat 1. */
    static void coilHalfSteam(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, true);
        int perLevel = AACommonConfig.SOLAR_STEAM_PER_HEAT.get() * 20;
        coil.fluids().fill(steam(perLevel + perLevel / 2), IFluidHandler.FluidAction.EXECUTE);
        helper.succeedWhen(() -> helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 1));
    }

    /** With no tank over it the coil stays cold and keeps its steam. */
    static void coilWithoutBoiler(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, false);
        coil.fluids().fill(steam(1_000), IFluidHandler.FluidAction.EXECUTE);
        helper.runAfterDelay(60, () -> {
            helper.assertBlockProperty(COIL, SteamCoilBlock.HEAT, 0);
            helper.assertValueEqual(coil.steamTank().getFluidAmount(), 1_000, "the steam it holds");
            helper.assertValueEqual(BoilerHeater.findHeat(helper.getLevel(), helper.absolutePos(COIL),
                    helper.getBlockState(COIL)), (float) BoilerHeater.NO_HEAT, "a cold coil's heat");
            helper.succeed();
        });
    }

    /** Steam goes in, water does not, and nothing comes out but water. */
    static void coilTakesOnlySteam(GameTestHelper helper) {
        SteamCoilBlockEntity coil = coil(helper, false);
        helper.assertValueEqual(coil.fluids().fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE),
                0, "water poured in");
        helper.assertValueEqual(coil.fluids().fill(steam(100), IFluidHandler.FluidAction.EXECUTE), 100, "steam poured in");
        helper.assertTrue(coil.fluids().drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty(),
                "steam can't be drawn back out");
        helper.succeed();
    }

    private static SteamCoilBlockEntity coil(GameTestHelper helper, boolean boiler) {
        helper.setBlock(COIL, CreateSolar.STEAM_COIL.get());
        if (boiler) {
            helper.setBlock(COIL.above(), BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "fluid_tank")));
        }
        return (SteamCoilBlockEntity) helper.getBlockEntity(COIL);
    }

    private static FluidStack steam(int amount) {
        return new FluidStack(CreateSolar.STEAM.get(), amount);
    }

    private CreateSolarCheck() {
    }
}
